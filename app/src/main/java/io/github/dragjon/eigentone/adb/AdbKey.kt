package io.github.dragjon.eigentone.adb

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.math.BigInteger
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.Principal
import java.security.PrivateKey
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import java.security.spec.RSAKeyGenParameterSpec
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLEngine
import javax.net.ssl.X509ExtendedKeyManager
import javax.net.ssl.X509ExtendedTrustManager
import javax.security.auth.x500.X500Principal

/**
 * Eigentone's ADB key. It's made in Android's keystore, so the private key never leaves it, and comes with a
 * self-signed certificate, which wireless debugging takes as the key once it has been paired.
 */
object AdbKey {
    private const val ALIAS = "eigentone-adb-2"

    /** A first key that Android's TLS couldn't sign with. It was never paired, so it's only removed. */
    private const val OLD_ALIAS = "eigentone-adb"
    private const val KEY_BITS = 2048

    /** The name the phone's list of paired devices shows. */
    private const val NAME = "Eigentone"

    private val keyStore: KeyStore by lazy { KeyStore.getInstance("AndroidKeyStore").apply { load(null) } }

    @Synchronized
    private fun ensure() {
        if (keyStore.containsAlias(OLD_ALIAS)) keyStore.deleteEntry(OLD_ALIAS)
        if (keyStore.containsAlias(ALIAS)) return
        val generator = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA, "AndroidKeyStore")
        generator.initialize(
            // Android's TLS signs some handshakes as a raw RSA operation on padding it adds itself, which the
            // keystore offers as decrypting without padding.
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_DECRYPT)
                .setAlgorithmParameterSpec(RSAKeyGenParameterSpec(KEY_BITS, RSAKeyGenParameterSpec.F4))
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE, KeyProperties.ENCRYPTION_PADDING_RSA_PKCS1)
                // TLS 1.3 signs with PSS, and older handshakes with PKCS #1.
                .setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PSS, KeyProperties.SIGNATURE_PADDING_RSA_PKCS1)
                .setDigests(KeyProperties.DIGEST_NONE, KeyProperties.DIGEST_SHA256, KeyProperties.DIGEST_SHA384, KeyProperties.DIGEST_SHA512)
                .setCertificateSubject(X500Principal("CN=$NAME"))
                .setCertificateSerialNumber(BigInteger.ONE)
                .build(),
        )
        generator.generateKeyPair()
    }

    private fun certificate(): X509Certificate {
        ensure()
        return keyStore.getCertificate(ALIAS) as X509Certificate
    }

    private fun privateKey(): PrivateKey {
        ensure()
        return keyStore.getKey(ALIAS, null) as PrivateKey
    }

    /** Forgets the key, so the phone no longer recognises Eigentone until it's paired again. */
    @Synchronized
    fun delete() {
        if (keyStore.containsAlias(ALIAS)) keyStore.deleteEntry(ALIAS)
    }

    /**
     * The public key as ADB writes it: Android's RSA public key layout, in Base64, followed by a name. Pairing
     * sends this, and the phone adds it to its list of trusted keys.
     */
    fun adbPublicKey(): ByteArray {
        val key = certificate().publicKey as RSAPublicKey
        val words = KEY_BITS / 32
        val modulus = key.modulus
        val r32 = BigInteger.ONE.shiftLeft(32)
        val n0inv = modulus.mod(r32).modInverse(r32).negate().mod(r32)
        val rr = BigInteger.ONE.shiftLeft(KEY_BITS * 2).mod(modulus)
        val buffer = ByteBuffer.allocate(4 + 4 + KEY_BITS / 8 * 2 + 4).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putInt(words)
        buffer.putInt(n0inv.toInt())
        buffer.put(littleEndian(modulus, KEY_BITS / 8))
        buffer.put(littleEndian(rr, KEY_BITS / 8))
        buffer.putInt(key.publicExponent.toInt())
        val base64 = Base64.encodeToString(buffer.array(), Base64.NO_WRAP)
        return "$base64 $NAME@${Build.MODEL.replace(' ', '_')}".toByteArray(Charsets.UTF_8)
    }

    private fun littleEndian(value: BigInteger, size: Int): ByteArray {
        val big = value.toByteArray().let { if (it.size > size) it.copyOfRange(it.size - size, it.size) else it }
        val out = ByteArray(size)
        for (i in big.indices) out[i] = big[big.size - 1 - i]
        return out
    }

    /**
     * TLS that presents this key. The phone's certificate isn't checked: it's the phone itself, reached on this
     * device only, and pairing is what proves the two to each other.
     */
    fun sslContext(): SSLContext {
        val cert = certificate()
        val key = privateKey()
        val keyManager = object : X509ExtendedKeyManager() {
            override fun chooseClientAlias(keyType: Array<out String>?, issuers: Array<out Principal>?, socket: Socket?) = ALIAS
            override fun chooseEngineClientAlias(keyType: Array<out String>?, issuers: Array<out Principal>?, engine: SSLEngine?) = ALIAS
            override fun getClientAliases(keyType: String?, issuers: Array<out Principal>?) = arrayOf(ALIAS)
            override fun getCertificateChain(alias: String?) = arrayOf(cert)
            override fun getPrivateKey(alias: String?) = key
            override fun getServerAliases(keyType: String?, issuers: Array<out Principal>?) = null
            override fun chooseServerAlias(keyType: String?, issuers: Array<out Principal>?, socket: Socket?) = null
        }
        val trustAll = object : X509ExtendedTrustManager() {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?, socket: Socket?) = Unit
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?, engine: SSLEngine?) = Unit
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?, socket: Socket?) = Unit
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?, engine: SSLEngine?) = Unit
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
        return SSLContext.getInstance("TLSv1.3").apply { init(arrayOf(keyManager), arrayOf(trustAll), null) }
    }
}
