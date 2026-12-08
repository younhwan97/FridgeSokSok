package com.yh.fridgesoksok.local.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.yh.fridgesoksok.common.Logger
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject

/**
 * 로그인 토큰을 기기 안에 암호화해 저장하기 위한 암복호화기
 */
interface TokenCipher {
    /** 평문 → 저장용 문자열 (빈 문자열은 그대로) */
    fun encrypt(plain: String): String

    /**
     * 저장된 문자열 → 평문
     * - 암호화 이전 버전이 저장한 평문은 그대로 돌려준다 (자동 이전용)
     * - 복호화할 수 없으면 null (키가 사라진 경우 등 → 다시 로그인)
     */
    fun decrypt(stored: String): String?

    /** 암호화되지 않은 옛 형식인지 */
    fun isLegacyPlain(stored: String): Boolean = stored.isNotEmpty() && !stored.startsWith(PREFIX)

    companion object {
        const val PREFIX = "enc1:"
    }
}

/**
 * Android Keystore 의 AES-256 키(기기 밖으로 꺼낼 수 없음)로 AES/GCM 암호화
 * 저장 형식: "enc1:" + Base64(IV 12바이트 + 암호문)
 */
class KeystoreTokenCipher internal constructor(
    private val keyProvider: () -> SecretKey
) : TokenCipher {

    @Inject
    constructor() : this(::androidKeystoreKey)

    override fun encrypt(plain: String): String {
        if (plain.isEmpty()) return plain
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, keyProvider())
        val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return TokenCipher.PREFIX + Base64.getEncoder().encodeToString(cipher.iv + encrypted)
    }

    override fun decrypt(stored: String): String? {
        if (stored.isEmpty() || isLegacyPlain(stored)) return stored
        return try {
            val bytes = Base64.getDecoder().decode(stored.removePrefix(TokenCipher.PREFIX))
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                keyProvider(),
                GCMParameterSpec(TAG_BITS, bytes, 0, IV_SIZE)
            )
            String(cipher.doFinal(bytes, IV_SIZE, bytes.size - IV_SIZE), Charsets.UTF_8)
        } catch (e: Exception) {
            Logger.e(TAG, "토큰 복호화 실패 → 다시 로그인 필요", e)
            null
        }
    }

    private companion object {
        const val TAG = "TokenCipher"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
        const val TAG_BITS = 128
    }
}

private const val KEYSTORE = "AndroidKeyStore"
private const val KEY_ALIAS = "fridgesoksok_token_key"

private fun androidKeystoreKey(): SecretKey {
    val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
    (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }

    val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
    generator.init(
        KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
    )
    return generator.generateKey()
}
