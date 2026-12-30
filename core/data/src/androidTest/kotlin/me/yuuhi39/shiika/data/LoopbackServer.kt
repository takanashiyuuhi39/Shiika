package me.yuuhi39.shiika.data

import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/** A single-request-per-connection HTTP fixture. No DNS or external interface. */
internal class LoopbackServer : AutoCloseable {
    private val server = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
    val url = "http://127.0.0.1:${server.localPort}/dav"
    val requests = AtomicInteger()
    @Volatile var body = byteArrayOf()
    @Volatile var status = 200
    @Volatile var authorization: String? = null
    @Volatile var requestLine = ""
    @Volatile private var failure: Throwable? = null

    private val worker = thread(isDaemon = true) {
        try {
            while (!server.isClosed) server.accept().use { serve(it) }
        } catch (e: Exception) {
            if (!server.isClosed) failure = e
        }
    }

    private fun serve(socket: Socket) {
        requests.incrementAndGet()
        socket.soTimeout = 5000
        val input = socket.getInputStream().buffered()
        fun line() = buildString {
            while (true) {
                val c = input.read()
                check(c >= 0)
                if (c == 10) break
                if (c != 13) append(c.toChar())
            }
        }
        requestLine = line()
        val headers = generateSequence { line().takeIf(String::isNotEmpty) }
            .associate { it.substringBefore(':').lowercase() to it.substringAfter(':').trim() }
        authorization = headers["authorization"]
        val code = status
        if (requestLine.startsWith("PUT ") && code in 200..299) {
            body = ByteArray(headers.getValue("content-length").toInt()).also {
                java.io.DataInputStream(input).readFully(it)
            }
        }
        val data = if (requestLine.startsWith("GET ") && code == 200) body else byteArrayOf()
        socket.getOutputStream().apply {
            write("HTTP/1.1 $code Test\r\nContent-Length: ${data.size}\r\nConnection: close\r\n\r\n".toByteArray())
            write(data)
            flush()
        }
    }

    override fun close() {
        server.close()
        worker.join(6000)
        failure?.let { throw it }
    }
}
