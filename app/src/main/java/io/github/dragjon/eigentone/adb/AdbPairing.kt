package io.github.dragjon.eigentone.adb

import android.net.ssl.SSLSockets
import android.os.Build
import io.github.muntashirakon.crypto.spake2.Spake2Context
import io.github.muntashirakon.crypto.spake2.Spake2Role
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.net.ssl.SSLSocket

/**
 * Pairs with wireless debugging's "Pair device with pairing code", so the phone trusts [AdbKey] from then on.
 * Follows ADB's pairing protocol: TLS, then SPAKE2 on the code and the TLS session, then each side's public key
 * sent under AES-GCM. A wrong code fails at the last step.
 */
object AdbPairing {
    private const val VERSION: Byte = 1
    private const val TYPE_SPAKE2_MSG: Byte = 0
    private const val TYPE_PEER_INFO: Byte = 1
    private const val HEADER_SIZE = 6
    private const val PEER_INFO_SIZE = 8192
    private const val PEER_TYPE_RSA_PUB_KEY: Byte = 0
    private const val MAX_PAYLOAD = 2 * PEER_INFO_SIZE

    // As ADB has them, including the final NUL.
    private val CLIENT_NAME = "adb pair client\u0000".toByteArray()
    private val SERVER_NAME = "adb pair server\u0000".toByteArray()
    private const val EXPORT_LABEL = "adb-label\u0000"
    private const val EXPORT_SIZE = 64
    private val HKDF_INFO = "adb pairing_auth aes-128-gcm key".toByteArray()

    class PairingException(message: String) : Exception(message)

    /** Blocks until paired, or throws. Run off the main thread. */
    fun pair(host: String, port: Int, code: String) {
        val plain = Socket()
        plain.connect(InetSocketAddress(host, port), CONNECT_TIMEOUT_MS)
        plain.soTimeout = READ_TIMEOUT_MS
        val socket = AdbKey.sslContext().socketFactory.createSocket(plain, host, port, true) as SSLSocket
        socket.use {
            socket.startHandshake()
            val input = DataInputStream(socket.inputStream)
            val output = DataOutputStream(socket.outputStream)

            val password = code.trim().toByteArray() + exportKeyingMaterial(socket)
            val spake = Spake2Context(Spake2Role.Alice, CLIENT_NAME, SERVER_NAME)
            writePacket(output, TYPE_SPAKE2_MSG, spake.generateMessage(password))
            val theirMsg = readPacket(input, TYPE_SPAKE2_MSG)
            val keyMaterial = spake.processMessage(theirMsg)
            val cipher = Aes128Gcm(hkdf(keyMaterial, HKDF_INFO, 16))

            val peerInfo = ByteArray(PEER_INFO_SIZE)
            peerInfo[0] = PEER_TYPE_RSA_PUB_KEY
            val key = AdbKey.adbPublicKey()
            System.arraycopy(key, 0, peerInfo, 1, minOf(key.size, PEER_INFO_SIZE - 2))
            writePacket(output, TYPE_PEER_INFO, cipher.encrypt(peerInfo))
            val theirs = readPacket(input, TYPE_PEER_INFO)
            // A wrong code gives a different key, so the phone's reply doesn't decrypt.
            if (runCatching { cipher.decrypt(theirs) }.isFailure) throw PairingException("wrong code")
        }
    }

    private fun exportKeyingMaterial(socket: SSLSocket): ByteArray =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SSLSockets.exportKeyingMaterial(socket, EXPORT_LABEL, null, EXPORT_SIZE)
                ?: throw PairingException("no keying material")
        } else {
            // Android 11 has the same method only on its own TLS socket class.
            socket.javaClass.getMethod("exportKeyingMaterial", String::class.java, ByteArray::class.java, Int::class.javaPrimitiveType)
                .invoke(socket, EXPORT_LABEL, null, EXPORT_SIZE) as ByteArray
        }

    private fun writePacket(output: DataOutputStream, type: Byte, payload: ByteArray) {
        output.writeByte(VERSION.toInt())
        output.writeByte(type.toInt())
        output.writeInt(payload.size)
        output.write(payload)
        output.flush()
    }

    private fun readPacket(input: DataInputStream, expected: Byte): ByteArray {
        val header = ByteArray(HEADER_SIZE)
        input.readFully(header)
        val version = header[0]
        val type = header[1]
        val size = ByteBuffer.wrap(header, 2, 4).int
        if (version != VERSION || type != expected || size <= 0 || size > MAX_PAYLOAD) {
            throw PairingException("unexpected reply")
        }
        return ByteArray(size).also { input.readFully(it) }
    }

    /** HKDF with SHA-256 and no salt, as BoringSSL's HKDF does when given none. */
    private fun hkdf(ikm: ByteArray, info: ByteArray, length: Int): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(ByteArray(32), "HmacSHA256"))
        val prk = mac.doFinal(ikm)
        mac.init(SecretKeySpec(prk, "HmacSHA256"))
        val out = ByteArray(length)
        var previous = ByteArray(0)
        var written = 0
        var counter = 1
        while (written < length) {
            mac.update(previous)
            mac.update(info)
            mac.update(counter.toByte())
            previous = mac.doFinal()
            val n = minOf(previous.size, length - written)
            System.arraycopy(previous, 0, out, written, n)
            written += n
            counter++
        }
        return out
    }

    /** ADB's AES-128-GCM: each direction counts its messages, and the count, little-endian, is the nonce. */
    private class Aes128Gcm(key: ByteArray) {
        private val secret = SecretKeySpec(key, "AES")
        private var encryptCount = 0L
        private var decryptCount = 0L

        private fun nonce(count: Long) = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN).putLong(count).array()

        fun encrypt(data: ByteArray): ByteArray = Cipher.getInstance("AES/GCM/NoPadding").run {
            init(Cipher.ENCRYPT_MODE, secret, GCMParameterSpec(128, nonce(encryptCount++)))
            doFinal(data)
        }

        fun decrypt(data: ByteArray): ByteArray = Cipher.getInstance("AES/GCM/NoPadding").run {
            init(Cipher.DECRYPT_MODE, secret, GCMParameterSpec(128, nonce(decryptCount++)))
            doFinal(data)
        }
    }

    private const val CONNECT_TIMEOUT_MS = 5_000
    private const val READ_TIMEOUT_MS = 15_000
}
