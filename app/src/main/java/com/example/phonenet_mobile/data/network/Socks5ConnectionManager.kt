package com.example.phonenet_mobile.data.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.net.Socket
import javax.net.ssl.SSLParameters
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

class HttpResponseException(message: String) : IOException(message)

data class InternetTestResult(
    val protocol: String,
    val statusCode: Int,
    val statusLine: String
)

open class Socks5ConnectionManager(
    private val socks5Client: PhoneNetSocks5Client = PhoneNetSocks5Client(),
    private val sslSocketFactory: SSLSocketFactory = SSLSocketFactory.getDefault() as SSLSocketFactory
) {
    open suspend fun testHttp(): InternetTestResult = withContext(Dispatchers.IO) {
        socks5Client.connect(HTTP_HOST, HTTP_PORT).use { socket ->
            writeHttpRequest(socket, HTTP_HOST)
            readHttpResponse(socket, "HTTP")
        }
    }

    open suspend fun testHttps(): InternetTestResult = withContext(Dispatchers.IO) {
        socks5Client.connect(HTTPS_HOST, HTTPS_PORT).use { proxySocket ->
            val tlsSocket = sslSocketFactory.createSocket(
                proxySocket,
                HTTPS_HOST,
                HTTPS_PORT,
                true
            ) as SSLSocket
            tlsSocket.use { socket ->
                configureTls(socket)
                socket.startHandshake()
                writeHttpRequest(socket, HTTPS_HOST)
                readHttpResponse(socket, "HTTPS")
            }
        }
    }

    private fun writeHttpRequest(socket: Socket, host: String) {
        val request = "GET / HTTP/1.1\r\nHost: $host\r\nConnection: close\r\n\r\n"
        val output = socket.getOutputStream()
        output.write(request.toByteArray(Charsets.US_ASCII))
        output.flush()
    }

    private fun readHttpResponse(socket: Socket, protocol: String): InternetTestResult {
        val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.ISO_8859_1))
        val statusLine = reader.readLine() ?: throw HttpResponseException("$protocol server returned no status line")
        val parts = statusLine.split(' ', limit = 3)
        val statusCode = parts.getOrNull(1)?.toIntOrNull() ?: -1
        if (!statusLine.startsWith("HTTP/") || statusCode !in 100..599) {
            throw HttpResponseException("Invalid $protocol response status: $statusLine")
        }
        while (true) {
            val header = reader.readLine() ?: throw HttpResponseException("Incomplete $protocol response headers")
            if (header.isEmpty()) break
        }
        return InternetTestResult(protocol, statusCode, statusLine)
    }

    private fun configureTls(socket: SSLSocket) {
        val parameters: SSLParameters = socket.sslParameters
        parameters.endpointIdentificationAlgorithm = "HTTPS"
        socket.sslParameters = parameters
    }

    companion object {
        const val HTTP_HOST = "example.com"
        const val HTTP_PORT = 80
        const val HTTPS_HOST = "example.com"
        const val HTTPS_PORT = 443
    }
}