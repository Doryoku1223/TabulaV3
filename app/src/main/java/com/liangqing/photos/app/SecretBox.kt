package com.liangqing.photos.app

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * r834：把敏感字符串（目前只有 NAS 密码）加密后落盘。
 *
 * 为什么要做：`NasPreferences` 以前直接 `putString(KEY_PASSWORD, …)` 存明文。应用私有目录未 root
 * 读不到，但 **`adb backup` / 云备份 / 换机迁移会把明文带出去** —— 而 NAS 密码往往是路由器/账号级的。
 *
 * 设计取舍：
 * - **不加新依赖**：用 Android Keystore 里的 AES-256-GCM 密钥（不可导出），不引 `security-crypto`
 *   （该库已进入维护模式）。
 * - **迁移友好**：识别 `enc:v1:` 前缀。读到旧明文时**自动加密回写并删明文**，用户无感知；
 *   写入失败一律退回明文 —— 宁可少一层保护，也不能让用户"密码读不出来、NAS 连不上"。
 * - **可测性**：真正加解密的 `SecretToken` 不依赖 Android，单测直接跑；只有拿密钥需要 Keystore。
 */
object SecretBox {

    /** 密文前缀：带它才是密文，不带的当历史明文处理（也是迁移的判据）。 */
    const val PREFIX = "enc:v1:"

    private const val KEY_ALIAS = "lq_nas_secret_v1"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"

    /** 解不开（换机丢密钥、备份恢复到新机器）时返回 null，调用方按"没配过"处理并提示重填。 */
    fun decryptIfNeeded(raw: String): String? {
        if (raw.isEmpty()) return ""
        if (!raw.startsWith(PREFIX)) return raw   // 旧明文：原样返回，由调用方决定是否迁移
        return runCatching {
            val key = keyOrNull() ?: return null
            val bytes = Base64.decode(raw.removePrefix(PREFIX), Base64.NO_WRAP)
            if (bytes.size <= SecretToken.IV_LENGTH) return null
            val iv = bytes.copyOfRange(0, SecretToken.IV_LENGTH)
            val cipherText = bytes.copyOfRange(SecretToken.IV_LENGTH, bytes.size)
            SecretToken.decrypt(key, iv, cipherText)
        }.getOrNull()
    }

    fun isEncrypted(raw: String): Boolean = raw.startsWith(PREFIX)

    /** 加密；任何一步失败都返回 null，调用方退回明文存储。 */
    fun encrypt(plain: String): String? = runCatching {
        val key = keyOrNull() ?: return null
        val (iv, cipherText) = SecretToken.encrypt(key, plain)
        PREFIX + Base64.encodeToString(iv + cipherText, Base64.NO_WRAP)
    }.getOrNull()

    private fun keyOrNull(): SecretKey? = runCatching {
        val store = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (store.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey ?: generateKey()
    }.getOrNull()

    private fun generateKey(): SecretKey? = runCatching {
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                // 不要求用户锁屏/生物识别：NAS 密码要在后台 Worker 里用（开机自动同步）。
                .setUserAuthenticationRequired(false)
                .build()
        )
        generator.generateKey()
    }.getOrNull()
}

/**
 * 纯 Kotlin 的 AES-GCM 加解密（不依赖 Android），便于单测。
 *
 * 密文格式：`iv(12B) || cipherText+tag`。
 */
object SecretToken {

    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    const val IV_LENGTH = 12
    private const val TAG_BITS = 128

    fun encrypt(key: SecretKey, plain: String): Pair<ByteArray, ByteArray> {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        require(iv.size == IV_LENGTH) { "unexpected GCM iv size: ${iv.size}" }
        return iv to cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
    }

    fun decrypt(key: SecretKey, iv: ByteArray, cipherText: ByteArray): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        return String(cipher.doFinal(cipherText), Charsets.UTF_8)
    }
}
