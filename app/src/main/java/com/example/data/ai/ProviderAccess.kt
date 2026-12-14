package com.example.data.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class Provider(val label: String, val models: List<String>) {
    GEMINI("Gemini", listOf("gemini-3.5-flash", "gemini-2.5-flash")),
    OPENAI("OpenAI", listOf("gpt-4.1-mini", "gpt-4.1")),
    ROUTER("OpenRouter", listOf("openai/gpt-4.1-mini", "google/gemini-3.5-flash"));

    fun valid(model: String): Boolean {
        val part = "[A-Za-z0-9][A-Za-z0-9._-]{0,79}"
        return if (this == ROUTER) model.matches(Regex("$part/$part(:[A-Za-z0-9_-]+)?"))
        else model.matches(Regex(part))
    }
}

data class AiTarget(val provider: Provider, val model: String) {
    init { require(provider.valid(model)) }
    val title get() = "${provider.label} · $model"
}

internal fun validSecret(provider: Provider, key: String): Boolean =
    key.length in 12..1024 && key.all { it.code in 33..126 } && when {
        key.startsWith("sk-or-") -> provider == Provider.ROUTER
        key.startsWith("sk-") -> provider == Provider.OPENAI
        key.startsWith("AIza") || key.startsWith("AQ.") -> provider == Provider.GEMINI
        else -> true
    }

// Keep only one active credential. Provider and model are authenticated alongside it.
class ProviderAccess(context: Context) {
    private val prefs = context.getSharedPreferences("private_reader", Context.MODE_PRIVATE)
    private val alias = "invoice-provider-v1"
    private fun store() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    private fun key(create: Boolean): SecretKey {
        val current = store().getKey(alias, null) as? SecretKey
        if (current != null) return current
        check(create)
        return KeyGenerator.getInstance("AES", "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(256).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }

    fun target(): AiTarget? = runCatching {
        AiTarget(Provider.valueOf(prefs.getString("provider", "").orEmpty()), prefs.getString("model", "").orEmpty())
    }.getOrNull()

    @Synchronized fun save(target: AiTarget, secret: String) {
        require(validSecret(target.provider, secret))
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(true))
        cipher.updateAAD(target.title.toByteArray())
        val encrypted = cipher.iv + cipher.doFinal(secret.toByteArray())
        check(prefs.edit().clear().putString("provider", target.provider.name).putString("model", target.model)
            .putString("sealed", Base64.encodeToString(encrypted, Base64.NO_WRAP)).commit())
    }

    @Synchronized fun unlock(expected: AiTarget): String {
        check(target() == expected)
        val blob = Base64.decode(prefs.getString("sealed", ""), Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(false), GCMParameterSpec(128, blob, 0, 12))
        cipher.updateAAD(expected.title.toByteArray())
        return cipher.doFinal(blob, 12, blob.size - 12).decodeToString()
    }

    @Synchronized fun clear() {
        check(prefs.edit().clear().commit())
        store().deleteEntry(alias)
    }
}
