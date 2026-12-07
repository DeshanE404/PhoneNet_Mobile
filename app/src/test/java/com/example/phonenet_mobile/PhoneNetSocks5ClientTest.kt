package com.example.phonenet_mobile

import com.example.phonenet_mobile.data.network.PhoneNetSocks5Client
import com.example.phonenet_mobile.data.network.Socks5ProtocolException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ServerSocket
import java.net.SocketTimeoutException
import kotlin.concurrent.thread

class PhoneNetSocks5ClientTest {
    @Test
    fun domainConnect_encodesGreetingAndRequest() {
        proxy({ input, output ->
            assertArrayEquals(byteArrayOf(5, 1, 0), read(input, 3))
            output.write(byteArrayOf(5, 0)); output.flush()
            assertArrayEquals(byteArrayOf(5, 1, 0, 3, 11), read(input, 5))
            assertEquals("example.com", String(read(input, 11), Charsets.UTF_8))
            assertArrayEquals(byteArrayOf(0, 80), read(input, 2))
            success(output, 3, "proxy.example".toByteArray(), 3210)
        }) { port -> runBlocking { PhoneNetSocks5Client(proxyPort = port).connect("example.com", 80).close() } }
    }

    @Test
    fun ipv4Connect_encodesIpv4Address() {
        proxy({ input, output ->
            negotiate(input, output)
            assertArrayEquals(byteArrayOf(5, 1, 0, 1, 127, 0, 0, 1, 1, 187.toByte()), read(input, 10))
            success(output, 1, byteArrayOf(127, 0, 0, 1), 443)
        }) { port -> runBlocking { PhoneNetSocks5Client(proxyPort = port).connect("127.0.0.1", 443).close() } }
    }

    @Test
    fun ipv6Connect_encodesIpv6Address() {
        proxy({ input, output ->
            negotiate(input, output)
            val request = read(input, 22)
            assertEquals(4, request[3].toInt())
            assertEquals(1, request[19].toInt())
            assertEquals(1, request[20].toInt())
            assertEquals(187.toByte(), request[21])
            success(output, 4, ByteArray(16), 443)
        }) { port -> runBlocking { PhoneNetSocks5Client(proxyPort = port).connect("::1", 443).close() } }
    }

    @Test
    fun unsupportedAuthentication_fails() {
        proxy({ input, output ->
            assertArrayEquals(byteArrayOf(5, 1, 0), read(input, 3))
            output.write(byteArrayOf(5, 2)); output.flush()
        }) { port -> runBlocking { failure<Socks5ProtocolException> { PhoneNetSocks5Client(proxyPort = port).connect("example.com", 80) } } }
    }

    @Test
    fun refusedConnect_reportsFailure() {
        proxy({ input, output ->
            negotiate(input, output); connectRequest(input)
            response(output, 5, 1, byteArrayOf(0, 0, 0, 0), 0)
        }) { port -> runBlocking {
            val error = failure<Socks5ProtocolException> { PhoneNetSocks5Client(proxyPort = port).connect("example.com", 80) }
            assertTrue(error.message!!.contains("connection refused"))
        } }
    }

    @Test
    fun invalidVersion_fails() {
        proxy({ input, output ->
            negotiate(input, output); connectRequest(input)
            output.write(byteArrayOf(4, 0, 0, 1, 0, 0, 0, 0, 0, 0)); output.flush()
        }) { port -> runBlocking { failure<Socks5ProtocolException> { PhoneNetSocks5Client(proxyPort = port).connect("example.com", 80) } } }
    }

    @Test
    fun readTimeout_fails() {
        proxy({ input, _ -> read(input, 3); Thread.sleep(300) }) { port -> runBlocking {
            failure<SocketTimeoutException> { PhoneNetSocks5Client(proxyPort = port, readTimeoutMs = 50).connect("example.com", 80) }
        } }
    }

    private fun negotiate(input: java.io.InputStream, output: java.io.OutputStream) {
        assertArrayEquals(byteArrayOf(5, 1, 0), read(input, 3))
        output.write(byteArrayOf(5, 0)); output.flush()
    }

    private fun connectRequest(input: java.io.InputStream) {
        val header = read(input, 4)
        when (header[3].toInt()) {
            1 -> read(input, 4)
            3 -> read(input, read(input, 1)[0].toInt() and 0xFF)
            4 -> read(input, 16)
            else -> error("Unexpected address type")
        }
        read(input, 2)
    }

    private fun success(output: java.io.OutputStream, type: Int, address: ByteArray, port: Int) =
        response(output, 0, type, address, port)

    private fun response(output: java.io.OutputStream, reply: Int, type: Int, address: ByteArray, port: Int) {
        output.write(byteArrayOf(5, reply.toByte(), 0, type.toByte()))
        if (type == 3) output.write(address.size)
        output.write(address)
        output.write(byteArrayOf((port ushr 8).toByte(), port.toByte()))
        output.flush()
    }

    private fun proxy(handler: (java.io.InputStream, java.io.OutputStream) -> Unit, test: (Int) -> Unit) {
        ServerSocket(0).use { server ->
            val thread = thread { server.accept().use { handler(it.getInputStream(), it.getOutputStream()) } }
            test(server.localPort)
            thread.join(2_000)
            check(!thread.isAlive) { "Mock SOCKS5 server did not stop" }
        }
    }

    private fun read(input: java.io.InputStream, count: Int): ByteArray {
        val bytes = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val length = input.read(bytes, offset, count - offset)
            check(length >= 0) { "Incomplete request" }
            offset += length
        }
        return bytes
    }

    private inline fun <reified T : Throwable> failure(block: () -> Unit): T {
        try {
            block()
            throw AssertionError("Expected ${T::class.java.simpleName}")
        } catch (error: Throwable) {
            if (error is T) return error
            throw error
        }
    }
}
