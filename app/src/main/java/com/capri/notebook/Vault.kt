package com.capri.notebook

import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Секретная фраза в коде НЕ хранится — только её PBKDF2-хэш.
 * Записи Goon Note шифруются AES-256-GCM ключом, выведенным из фразы.
 * Без фразы файл goon.bin — просто мусор.
 *
 * Сменить фразу: см. README (пересчитать HASH и LEN).
 */
object Vault {
    private const val SALT = "capri-capricorn-v1"
    private const val HASH = "864a1022b878b1efbf16ae00eb06a82383f77aaeccb7c2bc0c69fb6fd55f995a"
    private const val ITER = 120_000
    private const val LEN = 30 // длина нормализованной фразы
    private val WS = Regex("\\s+")

    fun normalize(s: String): String = s.trim().lowercase().replace(WS, " ")

    /** Быстрый фильтр, чтобы не гонять PBKDF2 на каждой строке. */
    fun looksLikePhrase(line: String): Boolean = normalize(line).length == LEN

    private fun pbkdf2(pass: String, salt: ByteArray, bits: Int): ByteArray {
        val f = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return f.generateSecret(PBEKeySpec(pass.toCharArray(), salt, ITER, bits)).encoded
    }

    fun verify(line: String): Boolean {
        val h = pbkdf2(normalize(line), SALT.toByteArray(), 256)
            .joinToString("") { "%02x".format(it) }
        return MessageDigest.isEqual(h.toByteArray(), HASH.toByteArray())
    }

    class Session(private val file: File, private val salt: ByteArray, private val key: SecretKey) {
        fun load(): String? {
            if (!file.exists()) return null
            val b = file.readBytes()
            if (b.size < 16 + 12 + 16) return null
            val iv = b.copyOfRange(16, 28)
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            return String(c.doFinal(b, 28, b.size - 28), Charsets.UTF_8)
        }

        fun save(json: String) {
            val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
            val data = salt + iv + c.doFinal(json.toByteArray(Charsets.UTF_8))
            val tmp = File(file.path + ".tmp")
            tmp.writeBytes(data)
            if (!tmp.renameTo(file)) {
                file.writeBytes(data)
                tmp.delete()
            }
        }
    }

    fun open(dir: File, phrase: String): Session {
        val f = File(dir, "goon.bin")
        val salt = if (f.exists() && f.length() >= 16) f.readBytes().copyOfRange(0, 16)
        else ByteArray(16).also { SecureRandom().nextBytes(it) }
        val key = SecretKeySpec(pbkdf2(normalize(phrase), salt, 256), "AES")
        return Session(f, salt, key)
    }
}
