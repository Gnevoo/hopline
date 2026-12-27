// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.compat

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.net.http.HttpTimeoutException
import java.nio.file.Files
import java.time.Duration
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Java's HTTP client and, on Java 8, the stand-in for it (compat.java8): both have to behave like this. */
class HttpClientTest {
    private val http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(5)).build()
    private val closing = ArrayList<() -> Unit>()

    @AfterTest
    fun close() = closing.forEach { it() }

    private fun server(answer: (HttpExchange) -> Unit): URI {
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        server.createContext("/") { exchange ->
            answer(exchange)
            exchange.responseBody.close()
        }
        server.start()
        closing.add { server.stop(0) }
        return URI("http://127.0.0.1:${server.address.port}/")
    }

    /** Sends back what it got: the body, and the method and length as headers. */
    private fun echo(exchange: HttpExchange) {
        val body = exchange.requestBody.readBytes()
        exchange.responseHeaders.add("X-Method", exchange.requestMethod)
        exchange.responseHeaders.add("X-Length", exchange.requestHeaders.getFirst("Content-Length") ?: "none")
        if (exchange.requestMethod == "HEAD") {
            exchange.sendResponseHeaders(200, -1)
        } else {
            exchange.sendResponseHeaders(200, body.size.toLong().let { if (it == 0L) -1L else it })
            // Without content even an empty write fails on Java 8, and its server then closes the connection just after answering
            if (body.isNotEmpty()) exchange.responseBody.write(body)
        }
    }

    private fun raw(handle: (ServerSocket) -> Unit): URI {
        val server = ServerSocket(0, 5, InetAddress.getLoopbackAddress())
        closing.add { server.close() }
        thread(isDaemon = true) { runCatching { handle(server) } }
        return URI("http://127.0.0.1:${server.localPort}/")
    }

    private fun InputStream.skipHead() {
        var last = 0
        while (last != 0x0D0A0D0A) {
            val next = read()
            if (next < 0) throw IOException("closed")
            last = (last shl 8) or next
        }
    }

    private fun request(uri: URI) = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(10))

    @Test
    fun `every kind of body arrives whole`() {
        val uri = server(::echo)
        val content = Random(1).nextBytes(300_000)
        val file = Files.createTempFile("hopline", ".bin")
        closing.add { Files.delete(file) }
        Files.write(file, content)
        val bodies = listOf(
            "300000" to HttpRequest.BodyPublishers.ofByteArray(content),
            "300000" to HttpRequest.BodyPublishers.ofFile(file),
            "none" to HttpRequest.BodyPublishers.ofInputStream { ByteArrayInputStream(content) },
            "300000" to HttpRequest.BodyPublishers.fromPublisher(HttpRequest.BodyPublishers.ofInputStream { ByteArrayInputStream(content) }, 300_000),
        )
        for ((length, body) in bodies) {
            val response = http.send(request(uri).PUT(body).build(), HttpResponse.BodyHandlers.ofByteArray())
            assertEquals("PUT", response.headers().firstValue("x-method").orElse(null))
            assertEquals(length, response.headers().firstValue("X-Length").orElse(null))
            assertContentEquals(content, response.body())
        }
        assertTrue(!http.send(request(uri).GET().build(), HttpResponse.BodyHandlers.ofString()).headers().firstValue("X-Other").isPresent)
    }

    @Test
    fun `methods without content`() {
        val uri = server(::echo)
        for (round in 1..2) {
            for ((method, builder) in listOf(
                "HEAD" to request(uri).method("HEAD", HttpRequest.BodyPublishers.noBody()),
                "DELETE" to request(uri).DELETE(),
                "POST" to request(uri).POST(HttpRequest.BodyPublishers.noBody()),
                "GET" to request(uri).GET(),
            )) {
                val response = http.send(builder.build(), HttpResponse.BodyHandlers.ofByteArray())
                assertEquals(200, response.statusCode())
                assertEquals(method, response.headers().firstValue("X-Method").orElse(null))
                assertEquals(0, response.body().size)
            }
        }
    }

    @Test
    fun `the length of a HEAD answer is not waited for`() {
        val uri = raw { server ->
            server.accept().use { socket ->
                socket.getInputStream().skipHead()
                socket.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Length: 5000\r\nETag: \"a\"\r\n\r\n".toByteArray())
                Thread.sleep(8_000)
            }
        }
        val response = http.send(request(uri).method("HEAD", HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.discarding())
        assertEquals("\"a\"", response.headers().firstValue("ETag").orElse(null))
    }

    @Test
    fun `an upload nobody reads ends with a timeout`() {
        val uri = raw { server ->
            server.accept().use { Thread.sleep(20_000) }
        }
        val endless = HttpRequest.BodyPublishers.fromPublisher(
            HttpRequest.BodyPublishers.ofInputStream {
                object : InputStream() {
                    override fun read(): Int = 0
                    override fun read(bytes: ByteArray, offset: Int, count: Int): Int = count
                }
            },
            4L shl 30,
        )
        val start = System.nanoTime()
        assertFailsWith<HttpTimeoutException> {
            http.send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(2)).PUT(endless).build(), HttpResponse.BodyHandlers.discarding())
        }
        assertTrue(System.nanoTime() - start < 10_000_000_000L)
    }

    @Test
    fun `a write is not repeated when the connection drops`() {
        val writes = AtomicInteger()
        val uri = raw { server ->
            while (true) {
                server.accept().use { socket ->
                    val input = socket.getInputStream()
                    input.skipHead()
                    socket.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Length: 0\r\n\r\n".toByteArray())
                    // The next request on this connection is read and never answered.
                    input.skipHead()
                    writes.incrementAndGet()
                }
            }
        }
        http.send(request(uri).GET().build(), HttpResponse.BodyHandlers.discarding())
        assertFailsWith<IOException> {
            http.send(request(uri).POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.discarding())
        }
        Thread.sleep(300)
        assertEquals(1, writes.get())
    }

    @Test
    fun `a write after the server closed the idle connection takes a new one`() {
        val uri = raw { server ->
            while (true) {
                server.accept().use { socket ->
                    socket.getInputStream().skipHead()
                    socket.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Length: 0\r\n\r\n".toByteArray())
                }
            }
        }
        repeat(3) {
            val response = http.send(request(uri).POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.discarding())
            assertEquals(200, response.statusCode())
            Thread.sleep(200)
        }
    }

    @Test
    fun `cut answers are errors`() {
        val uri = raw { server ->
            server.accept().use { socket ->
                socket.getInputStream().skipHead()
                socket.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Length: 100\r\n\r\nshort".toByteArray())
            }
        }
        assertFailsWith<IOException> { http.send(request(uri).GET().build(), HttpResponse.BodyHandlers.ofByteArray()) }
    }
}
