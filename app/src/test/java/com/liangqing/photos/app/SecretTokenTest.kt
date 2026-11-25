package com.liangqing.photos.app

import javax.crypto.KeyGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r834 护栏：NAS 密码的加解密核心（纯 JVM，不依赖 Android Keystore）。
 *
 * 事故背景：密码以前以明文写进 SharedPreferences —— 未 root 读不到，但 adb backup / 换机迁移会带出去。
 * 这里钉三件事：能来回、密文与明文不同、密文格式带可识别前缀。
 */
class SecretTokenTest {

    private fun key() = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    @Test
    fun `round trip`() {
        val k = key()
        listOf("lqtest", "带中文的口令", "a".repeat(200), "").forEach { plain ->
            val (iv, cipherText) = SecretToken.encrypt(k, plain)
            assertEquals("iv 必须是 12 字节", 12, iv.size)
            assertEquals("解回来必须一致", plain, SecretToken.decrypt(k, iv, cipherText))
        }
    }

    @Test
    fun `cipher text differs from plain`() {
        val k = key()
        val plain = "lqtest"
        val (_, cipherText) = SecretToken.encrypt(k, plain)
        assertNotEquals(plain, String(cipherText, Charsets.ISO_8859_1))
        assertFalse("密文里不许出现明文子串", String(cipherText, Charsets.ISO_8859_1).contains(plain))
    }

    @Test
    fun `different iv each time`() {
        val k = key()
        val (iv1, _) = SecretToken.encrypt(k, "same")
        val (iv2, _) = SecretToken.encrypt(k, "same")
        assertNotEquals("每次加密都要新 iv", iv1.toList(), iv2.toList())
    }

    @Test
    fun `other key cannot decrypt`() {
        val (iv, cipherText) = SecretToken.encrypt(key(), "lqtest")
        val ok = runCatching { SecretToken.decrypt(key(), iv, cipherText) }.isSuccess
        assertFalse("换一把密钥必须解不开", ok)
    }

    @Test
    fun `prefix marks ciphertext`() {
        assertTrue(SecretBox.isEncrypted(SecretBox.PREFIX + "AAAA"))
        assertFalse("旧明文不能被当密文", SecretBox.isEncrypted("lqtest"))
        assertEquals("旧明文原样返回（交给调用方迁移）", "lqtest", SecretBox.decryptIfNeeded("lqtest"))
    }
}
