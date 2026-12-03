package com.example.phonenet_mobile.data.network

import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.ConnectException
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class PhoneNetProtocolException(message: String) : IOException(message)

open class PhoneNetTcpClient(
    private val host: String = DEFAULT_HOST,
    private val port: Int = DEFAULT_PORT,
    private val connectTimeoutMs: Int = DEFAULT_CONNECT_TIMEOUT_MS,
    private val readTimeoutMs: Int = DEFAULT_READ_TIMEOUT_MS
) {
    open suspend fun sendPing(): String = withContext(Dispatchers.IO) {
        sendCommand(command = "PING", expectedResponse = "PONG")
    }

    open suspend fun sendHello(): String = withContext(Dispatchers.IO) {
        sendCommand(command = "HELLO", expectedResponse = "PHONENET_READY")
    }

    private fun sendCommand(command: String, expectedResponse: String): String {
        try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), connectTimeoutMs)
                socket.soTimeout = readTimeoutMs

                val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))

                writer.use { output ->
                    reader.use { input ->
                        output.write(command)
                        output.newLine()
                        output.flush()

                        val rawResponse = input.readLine()
                            ?: throw PhoneNetProtocolException("Server closed connection without a response")
                        logResponseDiagnostics(rawResponse)

                        // .NET StreamWriter(Encoding.UTF8) can prefix its first line with U+FEFF.
                        val response = rawResponse.removePrefix("\uFEFF")
                        if (response != expectedResponse) {
                            throw PhoneNetProtocolException(
                                "Unexpected response: $response; expected $expectedResponse"
                            )
                        }
                        return response
                    }
                }
            }
        } catch (exception: SocketTimeoutException) {
            throw SocketTimeoutException("Timed out communicating with PhoneNet server")
        } catch (exception: ConnectException) {
            throw ConnectException("Could not connect to PhoneNet server at $host:$port")
        }
    }

    private fun logResponseDiagnostics(response: String) {
        val codes = response.map { "${it.code}(${it})" }.joinToString(", ")
        println("PhoneNetTcpClient response raw=${response.toDebugString()}, length=${response.length}, chars=[$codes]")
    }

    private fun String.toDebugString(): String = buildString {
        append('"')
        for (character in this@toDebugString) {
            when (character) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\r' -> append("\\r")
                '\n' -> append("\\n")
                '\t' -> append("\\t")
                else -> if (character.isISOControl() || character == '\uFEFF') {
                    append("\\u%04X".format(character.code))
                } else {
                    append(character)
                }
            }
        }
        append('"')
    }

    companion object {
        const val DEFAULT_HOST = "127.0.0.1"
        const val DEFAULT_PORT = 27183
        const val DEFAULT_CONNECT_TIMEOUT_MS = 5_000
        const val DEFAULT_READ_TIMEOUT_MS = 5_000
    }
}