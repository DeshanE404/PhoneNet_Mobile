package com.example.phonenet_mobile.data.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.ConnectException
import java.net.Inet6Address
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import javax.net.SocketFactory

class Socks5ProtocolException(message: String) : IOException(message)

open class PhoneNetSocks5Client(
    private val proxyHost: String = DEFAULT_PROXY_HOST,
    private val proxyPort: Int = DEFAULT_PROXY_PORT,
    private val connectTimeoutMs: Int = DEFAULT_CONNECT_TIMEOUT_MS,
    private val readTimeoutMs: Int = DEFAULT_READ_TIMEOUT_MS,
    private val socketFactory: SocketFactory = SocketFactory.getDefault()
) {
    open suspend fun connect(destinationHost: String, destinationPort: Int): Socket =
        withContext(Dispatchers.IO) {
            require(destinationHost.isNotBlank()) { "Destination host must not be blank" }
            require(destinationPort in 1..65535) { "Destination port must be 1..65535" }
            val socket = socketFactory.createSocket()
            try {
                socket.connect(InetSocketAddress(proxyHost, proxyPort), connectTimeoutMs)
                socket.soTimeout = readTimeoutMs
                negotiate(socket)
                connectToDestination(socket, destinationHost, destinationPort)
                socket
            } catch (exception: SocketTimeoutException) {
                socket.close()
                throw SocketTimeoutException("Timed out communicating with SOCKS5 proxy")
            } catch (exception: ConnectException) {
                socket.close()
                throw ConnectException("Could not connect to SOCKS5 proxy at $proxyHost:$proxyPort")
            } catch (exception: IOException) {
                socket.close()
                throw exception
            } catch (exception: RuntimeException) {
                socket.close()
                throw exception
            }
        }

    private fun negotiate(socket: Socket) {
        val input = socket.getInputStream()
        val output = socket.getOutputStream()
        output.write(byteArrayOf(VERSION.toByte(), 1, METHOD_NO_AUTH.toByte()))
        output.flush()
        val response = readExact(input, 2)
        if (response[0] != VERSION.toByte()) {
            throw Socks5ProtocolException("Invalid SOCKS5 greeting version: ${response[0].toInt() and 0xFF}")
        }
        if (response[1] != METHOD_NO_AUTH.toByte()) {
            throw Socks5ProtocolException("SOCKS5 proxy does not support no authentication")
        }
    }

    private fun connectToDestination(socket: Socket, host: String, port: Int) {
        val input = socket.getInputStream()
        val output = socket.getOutputStream()
        val address = encodeAddress(host)
        output.write(byteArrayOf(VERSION.toByte(), COMMAND_CONNECT.toByte(), RESERVED.toByte(), address.type.toByte()))
        output.write(address.bytes)
        output.write(byteArrayOf((port ushr 8).toByte(), port.toByte()))
        output.flush()
        val response = readExact(input, 4)
        if (response[0] != VERSION.toByte()) {
            throw Socks5ProtocolException("Invalid SOCKS5 response version: ${response[0].toInt() and 0xFF}")
        }
        if (response[2] != RESERVED.toByte()) {
            throw Socks5ProtocolException("Invalid SOCKS5 reserved byte: ${response[2].toInt() and 0xFF}")
        }
        readBoundAddress(input, response[3].toInt() and 0xFF)
        readExact(input, 2)
        if (response[1] != REPLY_SUCCEEDED.toByte()) {
            throw Socks5ProtocolException("SOCKS5 CONNECT failed: ${replyDescription(response[1].toInt() and 0xFF)}")
        }
    }

    private fun readBoundAddress(input: java.io.InputStream, type: Int) {
        when (type) {
            ADDRESS_IPV4 -> readExact(input, 4)
            ADDRESS_DOMAIN -> {
                val length = readExact(input, 1)[0].toInt() and 0xFF
                if (length == 0) throw Socks5ProtocolException("SOCKS5 response has empty domain address")
                readExact(input, length)
            }
            ADDRESS_IPV6 -> readExact(input, 16)
            else -> throw Socks5ProtocolException("Unsupported SOCKS5 address type: $type")
        }
    }

    private fun encodeAddress(host: String): EncodedAddress {
        parseIpv4Literal(host)?.let { return EncodedAddress(ADDRESS_IPV4, it) }
        if (host.contains(':')) {
            val address = runCatching { java.net.InetAddress.getByName(host) }.getOrNull()
            if (address is Inet6Address) return EncodedAddress(ADDRESS_IPV6, address.address)
            throw Socks5ProtocolException("Invalid IPv6 destination: $host")
        }
        val bytes = host.toByteArray(Charsets.UTF_8)
        if (bytes.isEmpty() || bytes.size > 255) throw Socks5ProtocolException("SOCKS5 domain must contain 1..255 UTF-8 bytes")
        return EncodedAddress(ADDRESS_DOMAIN, byteArrayOf(bytes.size.toByte()) + bytes)
    }

    private fun parseIpv4Literal(host: String): ByteArray? {
        val parts = host.split('.')
        if (parts.size != 4 || parts.any { it.isEmpty() || it.any { character -> !character.isDigit() } }) return null
        val values = parts.map { it.toIntOrNull() ?: return null }
        if (values.any { it !in 0..255 }) return null
        return values.map(Int::toByte).toByteArray()
    }

    private fun readExact(input: java.io.InputStream, count: Int): ByteArray {
        val bytes = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val read = input.read(bytes, offset, count - offset)
            if (read < 0) throw Socks5ProtocolException("SOCKS5 proxy closed connection early")
            offset += read
        }
        return bytes
    }

    private fun replyDescription(code: Int): String = when (code) {
        1 -> "general SOCKS server failure"
        2 -> "connection not allowed by ruleset"
        3 -> "network unreachable"
        4 -> "host unreachable"
        5 -> "connection refused"
        6 -> "TTL expired"
        7 -> "command not supported"
        8 -> "address type not supported"
        else -> "unknown reply code $code"
    }

    private data class EncodedAddress(val type: Int, val bytes: ByteArray)

    companion object {
        const val DEFAULT_PROXY_HOST = "127.0.0.1"
        const val DEFAULT_PROXY_PORT = 27184
        const val DEFAULT_CONNECT_TIMEOUT_MS = 5_000
        const val DEFAULT_READ_TIMEOUT_MS = 5_000
        private const val VERSION = 5
        private const val COMMAND_CONNECT = 1
        private const val RESERVED = 0
        private const val METHOD_NO_AUTH = 0
        private const val REPLY_SUCCEEDED = 0
        private const val ADDRESS_IPV4 = 1
        private const val ADDRESS_DOMAIN = 3
        private const val ADDRESS_IPV6 = 4
    }
}