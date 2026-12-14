package com.example.data.local

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object OwnerCode {
    private fun derive(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, 120000, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).encoded
    }

    fun encode(pin: String): String {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        return "v2:" + Base64.encodeToString(salt + derive(pin, salt), Base64.NO_WRAP)
    }

    fun matches(pin: String, saved: String): Boolean {
        if (saved.isEmpty()) return false
        if (!saved.startsWith("v2:")) return pin == saved
        val bytes = Base64.decode(saved.substring(3), Base64.NO_WRAP)
        return MessageDigest.isEqual(bytes.copyOfRange(16, bytes.size), derive(pin, bytes.copyOf(16)))
    }
}
