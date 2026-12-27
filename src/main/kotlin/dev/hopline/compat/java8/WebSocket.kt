// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.compat.java8

import java.io.DataInputStream
import java.io.IOException
import java.net.URI
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Duration
import java.util.Base64
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionStage
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.Semaphore
import java.util.concurrent.atomic.AtomicBoolean

/** The server answered the WebSocket upgrade with something else, e.g. 401. */
class WebSocketHandshakeException(val response: HttpResponse<Void?>) : IOException("handshake failed: HTTP ${response.statusCode()}")

/** Client side of a WebSocket (RFC 6455), binary messages only. One thread reads and one writes. */
class WebSocket private constructor(private val connection: Connection, private val listener: Listener) {
    interface Listener {
        fun onOpen(webSocket: WebSocket) = webSocket.request(1)
        fun onBinary(webSocket: WebSocket, data: ByteBuffer, last: Boolean): CompletionStage<*>? = null
        fun onClose(webSocket: WebSocket, statusCode: Int, reason: String): CompletionStage<*>? = null
        fun onError(webSocket: WebSocket, error: Throwable) = Unit
    }

    private class Outgoing(val opcode: Int, val payload: ByteArray, val last: Boolean, val done: CompletableFuture<WebSocket>)

    private val outgoing = LinkedBlockingQueue<Outgoing>()
    private val demand = Semaphore(0)
    private val closed = AtomicBoolean()
    private val closeSent = AtomicBoolean()
    private val ended = AtomicBoolean() // onClose or onError was delivered, or abort() was called
    private val random = SecureRandom()
    private val writer = Thread(::writeLoop, "Hopline-ws-write").apply { isDaemon = true }
    private val reader = Thread(::readLoop, "Hopline-ws-read").apply { isDaemon = true }

    /** Lets the listener receive [n] more messages. */
    fun request(n: Long) = demand.release(n.toInt())

    fun sendBinary(data: ByteBuffer, last: Boolean): CompletableFuture<WebSocket> {
        val bytes = ByteArray(data.remaining()).also { data.get(it) }
        return enqueue(OP_BINARY, bytes, last)
    }

    fun sendClose(statusCode: Int, reason: String): CompletableFuture<WebSocket> {
        if (!closeSent.compareAndSet(false, true)) return failed(IOException("Output closed"))
        val text = reason.toByteArray(Charsets.UTF_8)
        val payload = byteArrayOf((statusCode shr 8).toByte(), statusCode.toByte()) + text
        return enqueue(OP_CLOSE, payload, true)
    }

    /** Drops the connection at once; the listener hears nothing more. */
    fun abort() {
        ended.set(true)
        shutdown()
    }

    private fun enqueue(opcode: Int, payload: ByteArray, last: Boolean): CompletableFuture<WebSocket> {
        if (closed.get()) return failed(IOException("Output closed"))
        val item = Outgoing(opcode, payload, last, CompletableFuture())
        outgoing.add(item)
        // Closed between the check and the add: nobody will write it.
        if (closed.get()) failQueued()
        return item.done
    }

    private fun failed(error: Throwable): CompletableFuture<WebSocket> =
        CompletableFuture<WebSocket>().apply { completeExceptionally(error) }

    private fun failQueued() {
        while (true) (outgoing.poll() ?: return).done.completeExceptionally(IOException("closed"))
    }

    private fun shutdown() {
        if (!closed.compareAndSet(false, true)) return
        connection.close()
        writer.interrupt()
        demand.release()
        failQueued()
    }

    private fun start() {
        writer.start()
        reader.start()
    }

    private fun writeLoop() {
        val continuation = AtomicBoolean()
        while (!closed.get()) {
            val item = try {
                outgoing.take()
            } catch (_: InterruptedException) {
                continue
            }
            try {
                writeFrame(item, continuation)
                // Under load several frames go out in one TLS record.
                if (outgoing.isEmpty()) connection.output.flush()
            } catch (e: Exception) {
                item.done.completeExceptionally(e)
                fail(e)
                return
            }
            item.done.complete(this)
        }
    }

    private fun writeFrame(item: Outgoing, continuation: AtomicBoolean) {
        val control = item.opcode >= OP_CLOSE
        val opcode = if (!control && continuation.get()) OP_CONTINUATION else item.opcode
        if (!control) continuation.set(!item.last)
        val size = item.payload.size
        val out = ByteBuffer.allocate(14 + size)
        out.put(((if (item.last) 0x80 else 0) or opcode).toByte())
        when {
            size < 126 -> out.put((0x80 or size).toByte())
            size <= 0xFFFF -> out.put((0x80 or 126).toByte()).putShort(size.toShort())
            else -> out.put((0x80 or 127).toByte()).putLong(size.toLong())
        }
        val mask = ByteArray(4).also(random::nextBytes)
        out.put(mask)
        for (i in 0 until size) out.put((item.payload[i].toInt() xor mask[i and 3].toInt()).toByte())
        connection.output.write(out.array(), 0, out.position())
    }

    private fun readLoop() {
        try {
            listener.onOpen(this)
            val input = DataInputStream(connection.input)
            while (!closed.get()) {
                val first = input.readUnsignedByte()
                val second = input.readUnsignedByte()
                val opcode = first and 0x0F
                val last = first and 0x80 != 0
                if (first and 0x70 != 0 || second and 0x80 != 0) throw IOException("invalid frame")
                val size = when (val short = second and 0x7F) {
                    126 -> input.readUnsignedShort().toLong()
                    127 -> input.readLong()
                    else -> short.toLong()
                }
                if (size !in 0..MAX_FRAME || (opcode >= OP_CLOSE && (size > 125 || !last))) throw IOException("frame too large")
                val payload = ByteArray(size.toInt()).also(input::readFully)
                when (opcode) {
                    OP_BINARY, OP_CONTINUATION -> {
                        demand.acquireUninterruptibly()
                        if (!closed.get()) listener.onBinary(this, ByteBuffer.wrap(payload), last)
                    }
                    OP_PING -> enqueue(OP_PONG, payload, true)
                    OP_PONG -> Unit
                    OP_CLOSE -> {
                        finishClose(payload)
                        return
                    }
                    else -> throw IOException("unexpected frame type $opcode")
                }
            }
        } catch (e: Exception) {
            fail(e)
        }
    }

    /** The server closes: answer once, give the answer a moment to go out, and tell the listener. */
    private fun finishClose(payload: ByteArray) {
        val code = if (payload.size >= 2) (payload[0].toInt() and 0xFF shl 8) or (payload[1].toInt() and 0xFF) else NO_STATUS
        val reason = if (payload.size > 2) String(payload, 2, payload.size - 2, Charsets.UTF_8) else ""
        if (closeSent.compareAndSet(false, true)) {
            runCatching { enqueue(OP_CLOSE, payload.copyOf(minOf(payload.size, 2)), true).get(1, java.util.concurrent.TimeUnit.SECONDS) }
        }
        shutdown()
        if (ended.compareAndSet(false, true)) listener.onClose(this, code, reason)
    }

    private fun fail(error: Throwable) {
        shutdown()
        if (ended.compareAndSet(false, true)) listener.onError(this, error)
    }

    class Builder internal constructor(private var connectTimeout: Duration) {
        private val headers = ArrayList<Pair<String, String>>()
        private var protocols: List<String> = emptyList()

        fun subprotocols(mostPreferred: String, vararg others: String): Builder = apply { protocols = listOf(mostPreferred) + others }
        fun connectTimeout(value: Duration): Builder = apply { connectTimeout = value }

        fun header(name: String, value: String): Builder = apply {
            require((name + value).none { it == '\r' || it == '\n' }) { "invalid header" }
            headers.add(name to value)
        }

        /** Connects on its own thread. [Listener.onOpen] may run right after the future completes. */
        fun buildAsync(uri: URI, listener: Listener): CompletableFuture<WebSocket> {
            val future = CompletableFuture<WebSocket>()
            Thread({
                val socket = try {
                    open(uri, listener)
                } catch (t: Throwable) {
                    future.completeExceptionally(t)
                    return@Thread
                }
                socket.start()
                future.complete(socket)
            }, "Hopline-ws-open").apply { isDaemon = true }.start()
            return future
        }

        private fun open(uri: URI, listener: Listener): WebSocket {
            val timeout = connectTimeout.toMillis().toInt()
            val connection = Connection(uri, timeout)
            try {
                connection.socket.soTimeout = timeout
                val key = Base64.getEncoder().encodeToString(ByteArray(16).also(SecureRandom()::nextBytes))
                val text = StringBuilder()
                text.append("GET ").append(pathOf(uri)).append(" HTTP/1.1\r\n")
                text.append("Host: ").append(hostHeader(uri)).append("\r\n")
                text.append("Upgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Version: 13\r\n")
                text.append("Sec-WebSocket-Key: ").append(key).append("\r\n")
                if (protocols.isNotEmpty()) text.append("Sec-WebSocket-Protocol: ").append(protocols.joinToString(", ")).append("\r\n")
                for ((name, value) in headers) text.append(name).append(": ").append(value).append("\r\n")
                text.append("\r\n")
                connection.output.write(text.toString().toByteArray(Charsets.UTF_8))
                connection.output.flush()
                val head = ResponseHead.read(connection.input)
                if (head.status != 101) throw WebSocketHandshakeException(HttpResponse(head.status, null))
                val expected = Base64.getEncoder().encodeToString(
                    MessageDigest.getInstance("SHA-1").digest((key + ACCEPT_GUID).toByteArray(Charsets.US_ASCII)),
                )
                if (head.header("sec-websocket-accept") != expected) throw IOException("invalid WebSocket handshake")
                val protocol = head.header("sec-websocket-protocol")
                if (protocol != null && protocol !in protocols) throw IOException("unexpected WebSocket protocol")
                connection.socket.soTimeout = 0
                return WebSocket(connection, listener)
            } catch (t: Throwable) {
                connection.close()
                throw t
            }
        }
    }

    companion object {
        const val NORMAL_CLOSURE = 1000
        private const val NO_STATUS = 1005
        private const val ACCEPT_GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"
        private const val MAX_FRAME = 16L * 1024 * 1024
        private const val OP_CONTINUATION = 0
        private const val OP_BINARY = 2
        private const val OP_CLOSE = 8
        private const val OP_PING = 9
        private const val OP_PONG = 10
    }
}
