package com.example.phonenet_mobile

import com.example.phonenet_mobile.data.network.PhoneNetProtocolException
import com.example.phonenet_mobile.data.network.PhoneNetTcpClient
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.net.ServerSocket
import kotlin.concurrent.thread

class PhoneNetTcpClientTest {
    @Test
    fun sendPing_sendsCommandAndReadsPong() {
        withServer("PING", "PONG") { port ->
            runBlocking {
                assertEquals("PONG", PhoneNetTcpClient(port = port).sendPing())
            }
        }
    }

    @Test
    fun sendHello_sendsCommandAndReadsReady() {
        withServer("HELLO", "PHONENET_READY") { port ->
            runBlocking {
                assertEquals("PHONENET_READY", PhoneNetTcpClient(port = port).sendHello())
            }
        }
    }

    @Test
    fun utf8BomBeforeResponse_isIgnored() {
        withRawServer("PING", byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + "PONG\r\n".toByteArray()) { port ->
            runBlocking {
                assertEquals("PONG", PhoneNetTcpClient(port = port).sendPing())
            }
        }
    }

    @Test
    fun unexpectedResponse_throwsProtocolException() {
        withServer("PING", "WRONG") { port ->
            runBlocking {
                try {
                    PhoneNetTcpClient(port = port).sendPing()
                    throw AssertionError("Expected PhoneNetProtocolException")
                } catch (_: PhoneNetProtocolException) {
                    // Expected protocol failure.
                }
            }
        }
    }

    private fun withServer(expectedCommand: String, response: String, test: (Int) -> Unit) {
        withRawServer(expectedCommand, "$response\r\n".toByteArray(), test)
    }

    private fun withRawServer(expectedCommand: String, response: ByteArray, test: (Int) -> Unit) {
        ServerSocket(0).use { server ->
            val serverThread = thread {
                server.accept().use { socket ->
                    val command = socket.getInputStream().bufferedReader().readLine()
                    check(command == expectedCommand) { "Expected $expectedCommand, received $command" }
                    socket.getOutputStream().use { output ->
                        output.write(response)
                        output.flush()
                    }
                }
            }
            test(server.localPort)
            serverThread.join(2_000)
            check(!serverThread.isAlive) { "Test server did not stop" }
        }
    }
}