package io.github.dragjon.eigentone.adb

import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.DataInputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.net.ssl.SSLSocket

/**
 * A connection to this phone's own wireless debugging, signed in with [AdbKey], for running shell commands.
 * Only what Eigentone needs: connect, then run a command and read what it prints.
 */
class AdbConnection private constructor(private val socket: Socket, private val input: InputStream, private val output: OutputStream) : Closeable {
    private var nextLocalId = 1

    class AdbException(message: String) : Exception(message)

    /** Runs [command] in a shell and returns what it printed once it ends, up to [timeoutMs]. */
    fun exec(command: String, timeoutMs: Int = 15_000): String {
        socket.soTimeout = timeoutMs
        val localId = nextLocalId++
        write(A_OPEN, localId, 0, "exec:$command\u0000".toByteArray())
        val out = ByteArrayOutputStream()
        var remoteId = 0
        while (true) {
            val message = read()
            when (message.command) {
                A_OKAY -> remoteId = message.arg0
                A_WRTE -> {
                    out.write(message.data)
                    write(A_OKAY, localId, message.arg0, ByteArray(0))
                }
                A_CLSE -> {
                    if (remoteId != 0) write(A_CLSE, localId, remoteId, ByteArray(0))
                    return out.toString(Charsets.UTF_8.name())
                }
                else -> throw AdbException("unexpected ${message.command.toString(16)}")
            }
        }
    }

    override fun close() {
        runCatching { socket.close() }
    }

    private class Message(val command: Int, val arg0: Int, val arg1: Int, val data: ByteArray)

    private fun write(command: Int, arg0: Int, arg1: Int, data: ByteArray) = writeTo(output, command, arg0, arg1, data)

    private fun read(): Message = readFrom(input)

    companion object {
        private const val A_CNXN = 0x4e584e43
        private const val A_OPEN = 0x4e45504f
        private const val A_OKAY = 0x59414b4f
        private const val A_CLSE = 0x45534c43
        private const val A_WRTE = 0x45545257
        private const val A_STLS = 0x534c5453
        private const val A_AUTH = 0x48545541
        private const val VERSION = 0x01000001
        private const val STLS_VERSION = 0x01000000
        private const val MAX_PAYLOAD = 1024 * 1024
        private const val CONNECT_TIMEOUT_MS = 5_000
        private const val SCAN_THREADS = 32

        /** Connects to wireless debugging on this phone. Throws if it's off or the key isn't paired. */
        /**
         * Finds wireless debugging's port by trying this phone's own ports, for when it isn't announced, as happens
         * once it has been on a while. A port counts only if it answers adb's hello by asking for TLS, as adbd does.
         */
        fun findPort(from: Int = 30_000, to: Int = 65_535): Int? {
            val found = java.util.concurrent.atomic.AtomicInteger(0)
            val next = java.util.concurrent.atomic.AtomicInteger(from)
            val threads = List(SCAN_THREADS) {
                Thread {
                    while (found.get() == 0) {
                        val port = next.getAndIncrement()
                        if (port > to) break
                        if (answersLikeAdbd(port)) found.compareAndSet(0, port)
                    }
                }.apply { isDaemon = true; start() }
            }
            threads.forEach { it.join() }
            return found.get().takeIf { it != 0 }
        }

        private fun answersLikeAdbd(port: Int): Boolean = try {
            Socket().use { s ->
                s.connect(java.net.InetSocketAddress("127.0.0.1", port), 200)
                s.soTimeout = 800
                writeTo(s.getOutputStream(), A_CNXN, VERSION, MAX_PAYLOAD, "host::\u0000".toByteArray())
                readFrom(s.getInputStream()).command == A_STLS
            }
        } catch (e: Exception) {
            false
        }

        fun open(port: Int, host: String = "127.0.0.1"): AdbConnection {
            val plain = Socket()
            plain.connect(InetSocketAddress(host, port), CONNECT_TIMEOUT_MS)
            plain.soTimeout = 10_000
            writeTo(plain.getOutputStream(), A_CNXN, VERSION, MAX_PAYLOAD, "host::\u0000".toByteArray())
            val first = readFrom(plain.getInputStream())
            when (first.command) {
                A_STLS -> Unit
                A_AUTH -> {
                    plain.close()
                    throw AdbException("asked for a key without TLS")
                }
                else -> {
                    plain.close()
                    throw AdbException("unexpected ${first.command.toString(16)}")
                }
            }
            writeTo(plain.getOutputStream(), A_STLS, STLS_VERSION, 0, ByteArray(0))
            val tls = AdbKey.sslContext().socketFactory.createSocket(plain, host, port, true) as SSLSocket
            tls.soTimeout = 10_000
            try {
                tls.startHandshake()
                val input = tls.inputStream
                val output = tls.outputStream
                // An unpaired key is turned away here, as the phone closes the connection.
                val connected = readFrom(input)
                if (connected.command != A_CNXN) throw AdbException("not accepted")
                return AdbConnection(tls, input, output)
            } catch (e: Exception) {
                runCatching { tls.close() }
                throw if (e is AdbException) e else AdbException("not accepted: ${e.message}")
            }
        }

        private fun writeTo(output: OutputStream, command: Int, arg0: Int, arg1: Int, data: ByteArray) {
            val header = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
            header.putInt(command)
            header.putInt(arg0)
            header.putInt(arg1)
            header.putInt(data.size)
            header.putInt(data.fold(0) { sum, b -> sum + (b.toInt() and 0xff) })
            header.putInt(command.inv())
            synchronized(output) {
                output.write(header.array())
                output.write(data)
                output.flush()
            }
        }

        private fun readFrom(input: InputStream): Message {
            val data = DataInputStream(input)
            val header = ByteArray(24)
            data.readFully(header)
            val buffer = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
            val command = buffer.int
            val arg0 = buffer.int
            val arg1 = buffer.int
            val length = buffer.int
            buffer.int // checksum, which newer versions don't fill in
            val magic = buffer.int
            if (magic != command.inv() || length < 0 || length > MAX_PAYLOAD) throw AdbException("bad message")
            val payload = ByteArray(length)
            data.readFully(payload)
            return Message(command, arg0, arg1, payload)
        }
    }
}
