package com.goryavrumyan.mediaplayer

import android.util.Base64
import java.io.BufferedInputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URLEncoder
import java.security.SecureRandom
import java.util.concurrent.Executors

class SimpleWsClient(
    private val host: String,
    private val port: Int,
    private val roomCode: String,
    private val accountId: String,
    private val nickname: String,
    private val onOpen: () -> Unit = {},
    private val onMessage: (String) -> Unit = {},
    private val onClose: () -> Unit = {}
) {
    @Volatile
    private var running = false
    private var socket: Socket? = null
    private var out: OutputStream? = null
    private val sendExecutor = Executors.newSingleThreadExecutor()
    private val random = SecureRandom()

    val isConnected: Boolean
        get() = running && socket?.isConnected == true && socket?.isClosed == false

    fun connect() {
        if (running) return
        running = true
        Thread {
            try {
                val s = Socket()
                s.tcpNoDelay = true
                s.connect(InetSocketAddress(host, port), 4000)
                socket = s
                val input = BufferedInputStream(s.getInputStream())
                val output = s.getOutputStream()
                out = output

                val keyBytes = ByteArray(16)
                random.nextBytes(keyBytes)
                val wsKey = Base64.encodeToString(keyBytes, Base64.NO_WRAP)

                val qRoom = URLEncoder.encode(roomCode, "UTF-8")
                val qAcc = URLEncoder.encode(accountId, "UTF-8")
                val qNick = URLEncoder.encode(nickname, "UTF-8")
                val req = "GET /?room_code=$qRoom&account_id=$qAcc&nickname=$qNick HTTP/1.1\r\n" +
                    "Host: $host:$port\r\n" +
                    "Upgrade: websocket\r\n" +
                    "Connection: Upgrade\r\n" +
                    "Sec-WebSocket-Key: $wsKey\r\n" +
                    "Sec-WebSocket-Version: 13\r\n\r\n"
                output.write(req.toByteArray(Charsets.UTF_8))
                output.flush()

                // Read HTTP response headers until \r\n\r\n
                val hdrBuf = StringBuilder()
                var prev = 0
                while (running) {
                    val b = input.read()
                    if (b == -1) throw IllegalStateException("EOF during handshake")
                    hdrBuf.append(b.toChar())
                    if (hdrBuf.endsWith("\r\n\r\n")) break
                    if (hdrBuf.length > 8192) throw IllegalStateException("Header too large")
                    prev = b
                }
                if (!hdrBuf.toString().contains("101")) {
                    throw IllegalStateException("WS upgrade rejected")
                }

                onOpen()

                // Read frames
                while (running) {
                    val b0 = input.read()
                    if (b0 == -1) break
                    val b1 = input.read()
                    if (b1 == -1) break
                    val opcode = b0 and 0x0F
                    val masked = (b1 and 0x80) != 0
                    var len = (b1 and 0x7F).toLong()
                    if (len == 126L) {
                        val hi = input.read()
                        val lo = input.read()
                        if (hi == -1 || lo == -1) break
                        len = ((hi shl 8) or lo).toLong()
                    } else if (len == 127L) {
                        var v = 0L
                        for (i in 0 until 8) {
                            val x = input.read()
                            if (x == -1) { v = -1; break }
                            v = (v shl 8) or x.toLong()
                        }
                        if (v < 0) break
                        len = v
                    }
                    val mask = if (masked) ByteArray(4).also {
                        if (!readExact(input, it)) return@Thread
                    } else null
                    val payloadLen = len.toInt().coerceAtLeast(0)
                    val payload = ByteArray(payloadLen)
                    if (payloadLen > 0 && !readExact(input, payload)) break
                    if (mask != null) {
                        for (i in 0 until payloadLen) {
                            payload[i] = (payload[i].toInt() xor mask[i and 3].toInt()).toByte()
                        }
                    }
                    when (opcode) {
                        0x8 -> break // close
                        0x9 -> sendFrame(0xA, payload) // pong
                        0x1 -> onMessage(String(payload, Charsets.UTF_8))
                    }
                }
            } catch (_: Exception) {
            } finally {
                close()
            }
        }.apply { isDaemon = true }.start()
    }

    private fun readExact(input: BufferedInputStream, buf: ByteArray): Boolean {
        var off = 0
        while (off < buf.size) {
            val n = input.read(buf, off, buf.size - off)
            if (n <= 0) return false
            off += n
        }
        return true
    }

    fun sendText(text: String) {
        if (!running) return
        val data = text.toByteArray(Charsets.UTF_8)
        sendFrame(0x1, data)
    }

    private fun sendFrame(opcode: Int, payload: ByteArray) {
        sendExecutor.execute {
            try {
                val o = out ?: return@execute
                val mask = ByteArray(4)
                random.nextBytes(mask)
                val len = payload.size
                val header = when {
                    len < 126 -> byteArrayOf((0x80 or opcode).toByte(), (0x80 or len).toByte())
                    len <= 65535 -> byteArrayOf(
                        (0x80 or opcode).toByte(),
                        (0x80 or 126).toByte(),
                        ((len shr 8) and 0xFF).toByte(),
                        (len and 0xFF).toByte()
                    )
                    else -> return@execute
                }
                val maskedPayload = ByteArray(len)
                for (i in 0 until len) {
                    maskedPayload[i] = (payload[i].toInt() xor mask[i and 3].toInt()).toByte()
                }
                synchronized(o) {
                    o.write(header)
                    o.write(mask)
                    o.write(maskedPayload)
                    o.flush()
                }
            } catch (_: Exception) {
            }
        }
    }

    fun close() {
        val wasRunning = running
        running = false
        try { socket?.close() } catch (_: Exception) {}
        socket = null
        out = null
        if (wasRunning) {
            try { onClose() } catch (_: Exception) {}
        }
    }
}
