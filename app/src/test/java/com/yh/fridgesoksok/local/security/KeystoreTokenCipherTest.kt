package com.yh.fridgesoksok.local.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.KeyGenerator

class KeystoreTokenCipherTest {

    // JVM 테스트에서는 Android Keystore 대신 일반 AES 키 사용
    private val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    private val cipher = KeystoreTokenCipher { key }

    @Test
    fun `암호화한 토큰은 평문이 보이지 않고 복호화하면 원래 값`() {
        val token = "eyJhbGciOiJIUzI1NiJ9.payload.signature"
        val stored = cipher.encrypt(token)

        assertTrue(stored.startsWith(TokenCipher.PREFIX))
        assertFalse(stored.contains(token))
        assertEquals(token, cipher.decrypt(stored))
    }

    @Test
    fun `같은 토큰도 매번 다른 값으로 저장된다`() {
        assertNotEquals(cipher.encrypt("same"), cipher.encrypt("same"))
    }

    @Test
    fun `옛 버전의 평문 토큰은 그대로 읽고 이전 대상으로 표시`() {
        assertEquals("plain-token", cipher.decrypt("plain-token"))
        assertTrue(cipher.isLegacyPlain("plain-token"))
        assertFalse(cipher.isLegacyPlain(cipher.encrypt("x")))
    }

    @Test
    fun `빈 값은 빈 값`() {
        assertEquals("", cipher.encrypt(""))
        assertEquals("", cipher.decrypt(""))
        assertFalse(cipher.isLegacyPlain(""))
    }

    @Test
    fun `다른 키로 저장된 값은 복호화 실패 null`() {
        val otherKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val stored = KeystoreTokenCipher { otherKey }.encrypt("token")
        assertNull(cipher.decrypt(stored))
    }
}
