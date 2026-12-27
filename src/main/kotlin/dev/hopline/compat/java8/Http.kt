// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.compat.java8

import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URI
import java.nio.charset.Charset
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import java.util.Optional
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.function.BiPredicate
import java.util.stream.Stream
import javax.net.ssl.SSLSocket

// This package is only compiled for Minecraft versions that run on Java 8 (see the build scripts):
// the part of java.net.http (Java 11) that Hopline and PermaLAN use, with the same names and signatures.
// It speaks HTTP/1.1 on plain sockets, because closing a socket is the only way to interrupt a
// blocked read from another thread (HttpURLConnection's streams lock while reading).

class HttpTimeoutException(message: String) : IOException(message)

class HttpRequest private constructor(
    internal val uri: URI,
    internal val method: String,
    internal val headers: List<Pair<String, String>>,
    internal val body: BodyPublisher?,
    internal val timeout: Duration?,
) {
    fun uri(): URI = uri
    fun method(): String = method

    /** [length] bytes read from a new stream for each attempt; without a length they are sent in chunks. */
    class BodyPublisher internal constructor(private val length: Long, internal val open: () -> InputStream) {
        fun contentLength(): Long = length
    }

    object BodyPublishers {
        fun noBody(): BodyPublisher = ofByteArray(ByteArray(0))

        fun ofString(text: String): BodyPublisher = ofString(text, Charsets.UTF_8)

        fun ofString(text: String, charset: Charset): BodyPublisher = ofByteArray(text.toByteArray(charset))

        fun ofByteArray(bytes: ByteArray): BodyPublisher = BodyPublisher(bytes.size.toLong()) { bytes.inputStream() }

        fun ofFile(file: Path): BodyPublisher = BodyPublisher(Files.size(file)) { Files.newInputStream(file) }

        fun ofInputStream(open: () -> InputStream): BodyPublisher = BodyPublisher(-1L, open)

        /** [publisher]'s content with a length known beforehand, so that it is not sent in chunks. */
        fun fromPublisher(publisher: BodyPublisher, length: Long): BodyPublisher = BodyPublisher(length, publisher.open)
    }

    class Builder internal constructor(private val uri: URI) {
        private var method = "GET"
        private var body: BodyPublisher? = null
        private var timeout: Duration? = null
        private val headers = ArrayList<Pair<String, String>>()

        fun timeout(value: Duration): Builder = apply { timeout = value }

        fun header(name: String, value: String): Builder = apply {
            require((name + value).none { it == '\r' || it == '\n' }) { "invalid header" }
            headers.add(name to value)
        }

        fun GET(): Builder = method("GET", null)
        fun DELETE(): Builder = method("DELETE", null)
        fun POST(publisher: BodyPublisher): Builder = method("POST", publisher)
        fun PUT(publisher: BodyPublisher): Builder = method("PUT", publisher)

        fun method(name: String, publisher: BodyPublisher?): Builder = apply {
            require(name.isNotEmpty() && name.all { it in 'A'..'Z' }) { "invalid method" }
            method = name
            body = publisher
        }

        fun build(): HttpRequest = HttpRequest(uri, method, headers.toList(), body, timeout)
    }

    companion object {
        fun newBuilder(uri: URI): Builder {
            val scheme = uri.scheme?.lowercase()
            require(scheme == "http" || scheme == "https") { "invalid URI scheme $scheme" }
            require(uri.host != null) { "unsupported URI $uri" }
            return Builder(uri)
        }
    }
}

class HttpHeaders internal constructor(private val all: List<Pair<String, String>>) {
    fun firstValue(name: String): Optional<String> = Optional.ofNullable(all.firstOrNull { it.first.equals(name, ignoreCase = true) }?.second)
    fun allValues(name: String): List<String> = all.filter { it.first.equals(name, ignoreCase = true) }.map { it.second }

    companion object {
        fun of(headers: Map<String, List<String>>, filter: BiPredicate<String, String>): HttpHeaders =
            HttpHeaders(headers.flatMap { (name, values) -> values.map { name to it } }.filter { filter.test(it.first, it.second) })
    }
}

class HttpResponse<T>(private val status: Int, private val content: T, private val headers: HttpHeaders = HttpHeaders(emptyList())) {
    fun statusCode(): Int = status
    fun body(): T = content
    fun headers(): HttpHeaders = headers

    fun interface BodyHandler<T> {
        fun read(body: InputStream): T
    }

    object BodyHandlers {
        fun discarding(): BodyHandler<Void?> = BodyHandler { body ->
            body.use { it.drain() }
            null
        }

        fun ofByteArray(): BodyHandler<ByteArray> = BodyHandler { body -> body.use { it.drain() } }

        fun ofString(): BodyHandler<String> = ofString(Charsets.UTF_8)

        fun ofString(charset: Charset): BodyHandler<String> = BodyHandler { body ->
            String(body.use { it.drain() }, charset)
        }

        fun ofInputStream(): BodyHandler<InputStream> = BodyHandler { it }

        fun ofLines(): BodyHandler<Stream<String>> = BodyHandler { body ->
            body.bufferedReader(Charsets.UTF_8).lines().onClose { body.close() }
        }
    }
}

/** Open, like the real one, so that tests can answer the requests themselves. */
open class HttpClient(private val connectTimeout: Duration = Duration.ofSeconds(30), private val redirect: Redirect = Redirect.NEVER) {
    enum class Redirect { NEVER, NORMAL }

    /** Only HTTP/1.1 is spoken: servers accept it whatever was asked for. */
    enum class Version { HTTP_1_1, HTTP_2 }

    class Builder internal constructor() {
        private var connectTimeout = Duration.ofSeconds(30)
        private var redirect = Redirect.NEVER

        fun connectTimeout(value: Duration): Builder = apply { connectTimeout = value }
        fun followRedirects(value: Redirect): Builder = apply { redirect = value }
        fun version(@Suppress("UNUSED_PARAMETER") value: Version): Builder = this
        fun build(): HttpClient = HttpClient(connectTimeout, redirect)
    }

    /** Keep-alive connections nobody is using, by origin, with the time they were left. */
    private val idle = HashMap<String, ArrayDeque<Idle>>()

    private class Idle(val connection: Connection, val since: Long)

    private fun takeIdle(origin: String, maxAgeMillis: Long): Connection? = synchronized(idle) {
        val waiting = idle[origin] ?: return null
        val now = System.nanoTime()
        fun age(entry: Idle) = (now - entry.since) / 1_000_000
        while (waiting.isNotEmpty() && age(waiting.first()) > IDLE_MILLIS) waiting.removeFirst().connection.close()
        if (waiting.isEmpty() || age(waiting.last()) > maxAgeMillis) null else waiting.removeLast().connection
    }

    private fun leaveIdle(origin: String, connection: Connection) = synchronized(idle) {
        val waiting = idle.getOrPut(origin) { ArrayDeque() }
        waiting.addLast(Idle(connection, System.nanoTime()))
        if (waiting.size > MAX_IDLE) waiting.removeFirst().connection.close()
    }

    fun newWebSocketBuilder(): WebSocket.Builder = WebSocket.Builder(connectTimeout)

    open fun <T> send(request: HttpRequest, handler: HttpResponse.BodyHandler<T>): HttpResponse<T> =
        exchange(request, handler, Cancellation())

    open fun <T> sendAsync(request: HttpRequest, handler: HttpResponse.BodyHandler<T>): CompletableFuture<HttpResponse<T>> {
        val cancellation = Cancellation()
        val future = CompletableFuture<HttpResponse<T>>()
        // Cancelling (or timing out) the future closes the socket, which ends the blocked read.
        future.whenComplete { _, _ -> if (future.isCancelled) cancellation.cancel() }
        Thread({
            try {
                future.complete(exchange(request, handler, cancellation))
            } catch (t: Throwable) {
                future.completeExceptionally(t)
            }
        }, "Hopline-http").apply { isDaemon = true }.start()
        return future
    }

    private fun <T> exchange(request: HttpRequest, handler: HttpResponse.BodyHandler<T>, cancellation: Cancellation): HttpResponse<T> {
        var uri = request.uri
        // The socket's timeout only covers reads: a stalled upload also has to end. Like the real client's
        // timeout, this one runs until the response starts.
        val deadline = request.timeout?.let { timeout ->
            Deadlines.schedule({ cancellation.timeOut() }, timeout.toMillis(), TimeUnit.MILLISECONDS)
        }
        try {
            for (hop in 0..MAX_REDIRECTS) {
                val (head, body) = open(request, uri, cancellation)
                val location = head.header("location")
                if (redirect == Redirect.NORMAL && hop < MAX_REDIRECTS && location != null && request.method == "GET" && head.status in REDIRECTS) {
                    val next = uri.resolve(location)
                    val nextScheme = next.scheme?.lowercase()
                    // Like Redirect.NORMAL: anywhere except from https to http.
                    if (next.host != null && (nextScheme == "https" || (nextScheme == "http" && uri.scheme.lowercase() == "http"))) {
                        body.close()
                        uri = next
                        continue
                    }
                }
                deadline?.cancel(false)
                return HttpResponse(head.status, handler.read(body), HttpHeaders(head.headers))
            }
            throw IOException("too many redirects")
        } catch (e: SocketTimeoutException) {
            throw HttpTimeoutException("request timed out")
        } catch (e: IOException) {
            throw if (cancellation.timedOut) HttpTimeoutException("request timed out") else e
        } catch (e: IllegalArgumentException) {
            throw IOException("invalid response: ${e.message}")
        } finally {
            deadline?.cancel(false)
        }
    }

    private fun open(request: HttpRequest, uri: URI, cancellation: Cancellation): Pair<ResponseHead, InputStream> {
        val timeoutMillis = request.timeout?.toMillis()?.toInt() ?: 0
        val origin = "${uri.scheme.lowercase()}://${uri.host}:${portOf(uri)}"
        // A server may close an idle connection while a request is on its way. Only reading can be asked for
        // again: a write may already have been done, so it takes a connection used a moment ago or a new one.
        val repeatable = request.method == "GET" || request.method == "HEAD"
        val reused = takeIdle(origin, if (repeatable) IDLE_MILLIS else FRESH_MILLIS)?.let { waiting ->
            if (repeatable || waiting.isOpen()) waiting else null.also { waiting.close() }
        }
        if (reused != null) {
            try {
                return exchangeOn(reused, request, uri, origin, timeoutMillis, cancellation)
            } catch (e: SocketTimeoutException) {
                throw e
            } catch (e: IOException) {
                // The server closed the idle connection meanwhile: once more on a new one.
                if (cancellation.cancelled || !repeatable) throw e
            }
        }
        val connect = connectTimeout.toMillis().toInt().let { if (timeoutMillis > 0) minOf(it, timeoutMillis) else it }
        return exchangeOn(Connection(uri, connect), request, uri, origin, timeoutMillis, cancellation)
    }

    private fun exchangeOn(
        connection: Connection,
        request: HttpRequest,
        uri: URI,
        origin: String,
        timeoutMillis: Int,
        cancellation: Cancellation,
    ): Pair<ResponseHead, InputStream> {
        try {
            cancellation.onCancel(connection)
            connection.socket.soTimeout = timeoutMillis
            val text = StringBuilder()
            text.append(request.method).append(' ').append(pathOf(uri)).append(" HTTP/1.1\r\n")
            text.append("Host: ").append(hostHeader(uri)).append("\r\n")
            if (request.headers.none { it.first.equals("User-Agent", true) }) text.append("User-Agent: Hopline\r\n")
            for ((name, value) in request.headers) text.append(name).append(": ").append(value).append("\r\n")
            val sent = request.body?.takeUnless { it.contentLength() == 0L && request.method !in setOf("POST", "PUT", "PATCH") }
            when {
                sent == null -> Unit
                sent.contentLength() < 0 -> text.append("Transfer-Encoding: chunked\r\n")
                else -> text.append("Content-Length: ").append(sent.contentLength()).append("\r\n")
            }
            text.append("\r\n")
            connection.output.write(text.toString().toByteArray(Charsets.UTF_8))
            sent?.let { write(it, connection.output) }
            connection.output.flush()

            var head = ResponseHead.read(connection.input)
            while (head.status in 100..199 && head.status != 101) head = ResponseHead.read(connection.input)
            val chunked = head.header("transfer-encoding")?.lowercase()?.contains("chunked") == true
            val length = head.header("content-length")?.trim()?.toLongOrNull()
            val empty = request.method == "HEAD" || head.status == 204 || head.status == 304
            val framed = chunked || length != null || empty
            val keepAlive = framed && head.keepAlive
            val body = BodyStream(
                connection.input,
                chunked = chunked && !empty,
                length = if (empty) 0L else length,
            ) { complete ->
                if (complete && keepAlive && !cancellation.cancelled) {
                    leaveIdle(origin, connection)
                } else {
                    connection.close()
                }
            }
            return head to body
        } catch (t: Throwable) {
            connection.close()
            throw t
        }
    }

    private fun write(body: HttpRequest.BodyPublisher, output: OutputStream) = body.open().use { input ->
        val length = body.contentLength()
        val buffer = ByteArray(16 * 1024)
        var left = length
        while (left != 0L) {
            val n = input.read(buffer, 0, if (length < 0) buffer.size else minOf(left, buffer.size.toLong()).toInt())
            if (n < 0) break
            if (length < 0) output.write("${n.toString(16)}\r\n".toByteArray(Charsets.US_ASCII))
            output.write(buffer, 0, n)
            if (length < 0) output.write("\r\n".toByteArray(Charsets.US_ASCII)) else left -= n
        }
        if (length < 0) output.write("0\r\n\r\n".toByteArray(Charsets.US_ASCII))
        // The file got shorter meanwhile: the server must not take it as complete.
        if (left > 0) throw EOFException("the content ended $left bytes too soon")
    }

    companion object {
        private const val MAX_IDLE = 4
        private const val IDLE_MILLIS = 30_000L
        private const val FRESH_MILLIS = 3_000L

        private val Deadlines = ScheduledThreadPoolExecutor(1) { task ->
            Thread(task, "Hopline-http-deadlines").apply { isDaemon = true }
        }.apply { removeOnCancelPolicy = true }

        private const val MAX_REDIRECTS = 5
        private val REDIRECTS = setOf(301, 302, 303, 307, 308)

        fun newBuilder(): Builder = Builder()
        fun newHttpClient(): HttpClient = Builder().build()
    }
}

/** Closes the connection of a request when its future is cancelled or it takes too long. */
internal class Cancellation {
    @Volatile
    var cancelled = false
        private set

    @Volatile
    var timedOut = false
        private set
    private var connection: Connection? = null

    @Synchronized
    fun timeOut() {
        timedOut = true
        cancel()
    }

    @Synchronized
    fun onCancel(target: Connection) {
        connection = target
        if (cancelled) throw IOException("cancelled")
    }

    @Synchronized
    fun cancel() {
        cancelled = true
        connection?.close()
    }
}

/** A TCP connection to [uri]'s host, with TLS (and the certificate checked against the host) for https and wss. */
internal class Connection(uri: URI, connectTimeoutMillis: Int) {
    val socket: Socket
    val input: InputStream
    val output: OutputStream
    private val plain = Socket()

    init {
        val secure = uri.scheme.lowercase().let { it == "https" || it == "wss" }
        val port = portOf(uri)
        try {
            plain.tcpNoDelay = true
            plain.connect(InetSocketAddress(uri.host.trim('[', ']'), port), connectTimeoutMillis)
            if (secure) {
                // The handshake must not hang either.
                plain.soTimeout = connectTimeoutMillis
                val tls = Tls.context.socketFactory.createSocket(plain, uri.host, port, true) as SSLSocket
                tls.sslParameters = tls.sslParameters.apply { endpointIdentificationAlgorithm = "HTTPS" }
                tls.startHandshake()
                tls.soTimeout = 0
                socket = tls
            } else {
                socket = plain
            }
            input = java.io.BufferedInputStream(socket.getInputStream(), 16 * 1024)
            output = java.io.BufferedOutputStream(socket.getOutputStream(), 16 * 1024)
        } catch (t: Throwable) {
            runCatching { plain.close() }
            throw t
        }
    }

    /** Whether the server left this idle connection open: a closed one has its end waiting to be read. */
    fun isOpen(): Boolean = try {
        socket.soTimeout = 1
        input.read()
        false // the end, or something nobody asked for
    } catch (_: SocketTimeoutException) {
        true
    } catch (_: IOException) {
        false
    }

    /**
     * Safe from any thread, also while another one is blocked reading or writing: closing Java 8's TLS socket
     * waits for the write to end, so the one below is closed.
     */
    fun close() {
        try {
            plain.close()
        } catch (_: IOException) {
        }
    }
}

internal class ResponseHead(private val version: String, val status: Int, val headers: List<Pair<String, String>>) {
    fun header(name: String): String? = headers.firstOrNull { it.first.equals(name, ignoreCase = true) }?.second

    val keepAlive: Boolean
        get() {
            val connection = header("connection")?.lowercase().orEmpty()
            return if (version == "HTTP/1.1") "close" !in connection else "keep-alive" in connection
        }

    companion object {
        private const val MAX_HEAD = 64 * 1024

        fun read(input: InputStream): ResponseHead {
            var budget = MAX_HEAD
            fun line(): String = readLine(input, budget).also { budget -= it.length + 2 }
            val status = line().split(' ', limit = 3)
            val code = status.getOrNull(1)?.toIntOrNull()
            if (!status[0].startsWith("HTTP/") || code == null) throw IOException("not an HTTP response")
            val headers = ArrayList<Pair<String, String>>()
            while (true) {
                val text = line()
                if (text.isEmpty()) break
                val colon = text.indexOf(':')
                if (colon > 0) headers.add(text.substring(0, colon).trim() to text.substring(colon + 1).trim())
            }
            return ResponseHead(status[0], code, headers)
        }
    }
}

/** The response body: [length] bytes, chunks, or everything until the server closes. [onEnd] runs once. */
private class BodyStream(
    private val source: InputStream,
    private val chunked: Boolean,
    length: Long?,
    private val onEnd: (complete: Boolean) -> Unit,
) : InputStream() {
    private var left: Long = if (chunked) 0L else length ?: -1L // -1: until the end of the connection
    private var firstChunk = true
    private var finished = false
    private val ended = AtomicBoolean()

    init {
        if (!chunked && left == 0L) finish()
    }

    override fun read(): Int {
        val one = ByteArray(1)
        return if (read(one, 0, 1) < 0) -1 else one[0].toInt() and 0xFF
    }

    override fun read(bytes: ByteArray, offset: Int, count: Int): Int {
        if (count == 0) return 0
        if (finished) return -1
        if (ended.get()) throw IOException("closed")
        if (chunked && left == 0L && !nextChunk()) return -1
        val n = source.read(bytes, offset, if (left < 0) count else minOf(count.toLong(), left).toInt())
        if (n < 0) {
            if (left < 0) {
                finish()
                return -1
            }
            throw EOFException("connection closed before the end of the response")
        }
        if (left > 0) {
            left -= n
            if (left == 0L && !chunked) finish()
        }
        return n
    }

    private fun nextChunk(): Boolean {
        if (!firstChunk) readLine(source, 2)
        firstChunk = false
        left = readLine(source, 1024).substringBefore(';').trim().toLongOrNull(16)?.takeIf { it >= 0 }
            ?: throw IOException("invalid chunk")
        if (left > 0L) return true
        while (readLine(source, 8 * 1024).isNotEmpty()) Unit // trailers
        finish()
        return false
    }

    private fun finish() {
        finished = true
        if (ended.compareAndSet(false, true)) onEnd(true)
    }

    /** Not read to the end: the connection cannot be used again. */
    override fun close() {
        if (ended.compareAndSet(false, true)) onEnd(false)
    }
}

/** Certificates: the ones Java trusts plus the roots of the services Hopline uses, which early Java 8 updates lack. */
internal object Tls {
    val context: javax.net.ssl.SSLContext by lazy {
        val system = trustManager(null)
        val extra = try {
            trustManager(bundledRoots())
        } catch (e: Exception) {
            dev.hopline.Hopline.LOG.warn("Hopline: bundled certificates not usable: {}", e.toString())
            null
        }
        javax.net.ssl.SSLContext.getInstance("TLSv1.2").apply {
            init(null, arrayOf(if (extra == null) system else Either(system, extra)), null)
        }
    }

    private fun bundledRoots(): java.security.KeyStore {
        val store = java.security.KeyStore.getInstance(java.security.KeyStore.getDefaultType())
        store.load(null, null)
        val stream = Tls::class.java.getResourceAsStream("/assets/hopline/certs/extra-roots.pem")
            ?: throw IOException("missing certificate file")
        stream.use {
            java.security.cert.CertificateFactory.getInstance("X.509").generateCertificates(it)
                .forEachIndexed { i, certificate -> store.setCertificateEntry("root$i", certificate) }
        }
        return store
    }

    private fun trustManager(store: java.security.KeyStore?): javax.net.ssl.X509ExtendedTrustManager {
        val factory = javax.net.ssl.TrustManagerFactory.getInstance(javax.net.ssl.TrustManagerFactory.getDefaultAlgorithm())
        factory.init(store)
        return factory.trustManagers.filterIsInstance<javax.net.ssl.X509ExtendedTrustManager>().first()
    }

    /** Accepts a server that either manager accepts; each one also checks the host name. */
    private class Either(
        private val first: javax.net.ssl.X509ExtendedTrustManager,
        private val second: javax.net.ssl.X509ExtendedTrustManager,
    ) : javax.net.ssl.X509ExtendedTrustManager() {
        private inline fun check(test: (javax.net.ssl.X509ExtendedTrustManager) -> Unit) {
            try {
                test(first)
            } catch (e: java.security.cert.CertificateException) {
                try {
                    test(second)
                } catch (_: java.security.cert.CertificateException) {
                    throw e
                }
            }
        }

        override fun checkServerTrusted(chain: Array<java.security.cert.X509Certificate>, type: String, socket: Socket) =
            check { it.checkServerTrusted(chain, type, socket) }

        override fun checkServerTrusted(chain: Array<java.security.cert.X509Certificate>, type: String, engine: javax.net.ssl.SSLEngine) =
            check { it.checkServerTrusted(chain, type, engine) }

        override fun checkServerTrusted(chain: Array<java.security.cert.X509Certificate>, type: String) =
            check { it.checkServerTrusted(chain, type) }

        override fun checkClientTrusted(chain: Array<java.security.cert.X509Certificate>, type: String, socket: Socket) =
            first.checkClientTrusted(chain, type, socket)

        override fun checkClientTrusted(chain: Array<java.security.cert.X509Certificate>, type: String, engine: javax.net.ssl.SSLEngine) =
            first.checkClientTrusted(chain, type, engine)

        override fun checkClientTrusted(chain: Array<java.security.cert.X509Certificate>, type: String) =
            first.checkClientTrusted(chain, type)

        override fun getAcceptedIssuers(): Array<java.security.cert.X509Certificate> = first.acceptedIssuers + second.acceptedIssuers
    }
}

internal fun portOf(uri: URI): Int = when {
    uri.port > 0 -> uri.port
    uri.scheme.lowercase().let { it == "https" || it == "wss" } -> 443
    else -> 80
}

internal fun hostHeader(uri: URI): String = if (uri.port > 0) "${uri.host}:${uri.port}" else uri.host

internal fun pathOf(uri: URI): String =
    (uri.rawPath?.takeIf { it.isNotEmpty() } ?: "/") + (uri.rawQuery?.let { "?$it" } ?: "")

private fun InputStream.drain(): ByteArray {
    val out = ByteArrayOutputStream()
    copyTo(out)
    return out.toByteArray()
}

/** One CRLF-terminated line of at most [max] characters. */
private fun readLine(input: InputStream, max: Int): String {
    val out = StringBuilder()
    while (true) {
        val c = input.read()
        if (c < 0) throw EOFException("connection closed")
        if (c == '\n'.code) break
        if (c != '\r'.code) out.append(c.toChar())
        if (out.length > max) throw IOException("line too long")
    }
    return out.toString()
}
