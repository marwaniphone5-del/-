package com.example

import com.example.data.ai.*
import com.example.domain.*
import okio.Buffer
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReaderApiTest {
    private val token = "dummy-credential-123"
    private fun target(provider: Provider) = AiTarget(provider,provider.models.first())

    @Test fun requestBodiesUseFixedHostsAndNeverIncludeKeysOrOriginalNames() {
        val pdf = File.createTempFile("privatefile", ".pdf")
        val image = File.createTempFile("privatefile", ".img")
        try {
            pdf.writeText("%PDF-1.4 example")
            val bytes = byteArrayOf(-1,-40,-1) + ByteArray(50002) { (it%255).toByte() }
            image.writeBytes(bytes)
            for (provider in Provider.entries) {
                val req = readerRequest(target(provider),token,listOf(pdf,image))
                val host = when (provider) {
                    Provider.OPENAI -> "api.openai.com"
                    Provider.GEMINI -> "generativelanguage.googleapis.com"
                    Provider.ROUTER -> "openrouter.ai"
                }
                assertEquals(host, req.url.host)
                assertTrue(req.url.isHttps)
                assertFalse(req.url.toString().contains(token))
                if (provider == Provider.GEMINI) assertEquals(token,req.header("x-goog-api-key"))
                else assertEquals("Bearer $token",req.header("Authorization"))
                val buffer = Buffer()
                val body = requireNotNull(req.body)
                body.writeTo(buffer)
                assertEquals(body.contentLength(),buffer.size)
                val raw = buffer.readUtf8()
                val json = JSONObject(raw)
                assertFalse(raw.contains("privatefile"))
                assertFalse(raw.contains(token))
                assertFalse(raw.contains("@@PAYLOAD@@"))
                assertTrue(raw.contains(android.util.Base64.encodeToString(bytes,2)))
                assertTrue(raw.contains(android.util.Base64.encodeToString(pdf.readBytes(),2)))
                if (provider == Provider.OPENAI) assertFalse(json.getBoolean("store"))
            }
        } finally { image.delete(); pdf.delete() }
    }

    @Test fun connectionTestContainsNoDocumentsOrInvoicePrompt() {
        for (provider in Provider.entries) {
            val buffer = Buffer()
            readerRequest(target(provider),token,emptyList()).body!!.writeTo(buffer)
            val raw = buffer.readUtf8()
            assertTrue(raw.contains("ok"))
            assertFalse(raw.contains("base64") || raw.contains("items") || raw.contains(token))
        }
    }

    @Test fun providersParseDraftAndRequireReviewOnUnknownCurrency() {
        val invoice = JSONObject().put("currency","???").put("items",JSONArray().put(
            JSONObject().put("name","منتج").put("quantity","٢").put("uncertain",false)))
        val part = JSONObject().put("text",invoice.toString())
        val gemini = JSONObject().put("candidates", JSONArray().put(JSONObject().put("finishReason","STOP")
            .put("content",JSONObject().put("parts",JSONArray().put(part)))))
        val ai = JSONObject().put("status","completed").put("output",JSONArray().put(JSONObject().put("type","message")
            .put("content", JSONArray().put(part))))
        val router = JSONObject().put("choices",JSONArray().put(JSONObject().put("finish_reason","stop")
            .put("message",JSONObject().put("content",invoice.toString()))))
        for ((provider, response) in listOf(Provider.GEMINI to gemini,Provider.OPENAI to ai,Provider.ROUTER to router)) {
            val draft = invoiceDraft(readerResult(provider,response),emptyList(),Supplier(name="test"),AppSettings())
            assertEquals("2",draft.lines.single().quantity)
            assertTrue(draft.lines.single().uncertain && draft.warning.isNotBlank())
        }
        assertThrows(IllegalArgumentException::class.java) { readerResult(Provider.OPENAI,ai.put("status","incomplete")) }
    }

    @Test fun rejectsWrongProviderAndInvalidFilesBeforeNetwork() {
        assertFalse(validSecret(Provider.OPENAI,"sk-or-" + token))
        assertFalse(validSecret(Provider.GEMINI,"sk-" + token))
        assertFalse(Provider.GEMINI.valid("model?key=example"))
        assertFalse(Provider.ROUTER.valid("https://invalid"))
        val f = File.createTempFile("invalid", ".pdf")
        try {
            f.writeText("not an invoice file")
            assertThrows(ReaderError::class.java) { readerRequest(target(Provider.OPENAI),token,listOf(f)) }
        } finally { f.delete() }
        assertTrue(statusError(429).notice.contains("رصيد"))
    }
}
