package com.example.util

import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Real salted PBKDF2WithHmacSHA256 passcode hashing for optional local profile lock & password change.
 * Never stores plaintext passcodes or hardcoded secrets.
 */
object SecurityUtils {

    private const val ITERATIONS = 12_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private const val BASE64_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

    fun generateSalt(): String {
        val salt = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(salt)
        return encode(salt)
    }

    fun hashPassword(password: String, saltBase64: String): String {
        val salt = decode(saltBase64)
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val bytes = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return encode(bytes)
    }

    fun verifyPassword(password: String, saltBase64: String, expectedHashBase64: String): Boolean {
        if (saltBase64.isBlank() || expectedHashBase64.isBlank()) return false
        val actual = runCatching { hashPassword(password, saltBase64) }.getOrNull() ?: return false
        return constantTimeEquals(actual, expectedHashBase64)
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var diff = 0
        for (i in a.indices) {
            diff = diff or (a[i].code xor b[i].code)
        }
        return diff == 0
    }

    private fun encode(bytes: ByteArray): String =
        runCatching { android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP) }
            .getOrElse { encodeBase64Pure(bytes) }

    private fun decode(value: String): ByteArray =
        runCatching { android.util.Base64.decode(value, android.util.Base64.NO_WRAP) }
            .getOrElse { decodeBase64Pure(value) }

    private fun encodeBase64Pure(input: ByteArray): String {
        if (input.isEmpty()) return ""
        val out = StringBuilder(((input.size + 2) / 3) * 4)
        var i = 0
        while (i < input.size) {
            val b0 = input[i++].toInt() and 0xFF
            val hasB1 = i < input.size
            val b1 = if (hasB1) input[i++].toInt() and 0xFF else 0
            val hasB2 = i < input.size
            val b2 = if (hasB2) input[i++].toInt() and 0xFF else 0
            val triple = (b0 shl 16) or (b1 shl 8) or b2
            out.append(BASE64_ALPHABET[(triple ushr 18) and 0x3F])
            out.append(BASE64_ALPHABET[(triple ushr 12) and 0x3F])
            out.append(if (hasB1) BASE64_ALPHABET[(triple ushr 6) and 0x3F] else '=')
            out.append(if (hasB2) BASE64_ALPHABET[triple and 0x3F] else '=')
        }
        return out.toString()
    }

    private fun decodeBase64Pure(input: String): ByteArray {
        val clean = input.filter { !it.isWhitespace() }
        if (clean.isEmpty()) return ByteArray(0)
        val out = ArrayList<Byte>((clean.length * 3) / 4)
        var i = 0
        while (i + 3 < clean.length) {
            val c0 = BASE64_ALPHABET.indexOf(clean[i++])
            val c1 = BASE64_ALPHABET.indexOf(clean[i++])
            val ch2 = clean[i++]
            val ch3 = clean[i++]
            val c2 = if (ch2 == '=') 0 else BASE64_ALPHABET.indexOf(ch2)
            val c3 = if (ch3 == '=') 0 else BASE64_ALPHABET.indexOf(ch3)
            if (c0 < 0 || c1 < 0 || c2 < 0 || c3 < 0) throw IllegalArgumentException("Invalid Base64")
            val triple = (c0 shl 18) or (c1 shl 12) or (c2 shl 6) or c3
            out.add(((triple ushr 16) and 0xFF).toByte())
            if (ch2 != '=') out.add(((triple ushr 8) and 0xFF).toByte())
            if (ch3 != '=') out.add((triple and 0xFF).toByte())
        }
        return out.toByteArray()
    }
}
