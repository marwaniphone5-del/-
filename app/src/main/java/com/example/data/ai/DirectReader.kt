package com.example.data.ai

import android.util.Base64
import com.example.domain.*
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okio.BufferedSink
import org.json.JSONArray
import org.json.JSONObject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal class ReaderError(val notice: String) : IOException(notice)

private val http = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
    .retryOnConnectionFailure(false).callTimeout(120, TimeUnit.SECONDS).readTimeout(105, TimeUnit.SECONDS).build()

private val instruction = invoiceInstructions + """
Return exactly one JSON object, no prose or markdown. Use strings for all numbers and JSON booleans for flags.
{"vendor":"","number":"","date":"","currency":"","total":"","discount":"0","percent":true,"pricesAreNet":false,
"warning":"","items":[{"name":"","category":"","barcode":"","quantity":"","unit":"","pieces":"","price":"",
"freePieces":"0","discount":"0","percent":true,"eligible":true,"uncertain":true}]}
No invoice means an empty items array. Never infer prices from other lines.
"""

private fun mime(file: File): String {
    val h = file.inputStream().use { input -> ByteArray(12).also { java.io.DataInputStream(input).readFully(it) } }
    return when {
        h.take(3) == listOf<Byte>(-1,-40,-1) -> "image/jpeg"
        h.copyOfRange(0,8).contentEquals(byteArrayOf(-119,80,78,71,13,10,26,10)) -> "image/png"
        String(h,0,4) == "RIFF" && String(h,8,4) == "WEBP" -> "image/webp"
        String(h,0,5) == "%PDF-" -> "application/pdf"
        else -> throw ReaderError("اختر صور JPG أو PNG أو WebP أو ملف PDF.")
    }
}

// Only the fixed JSON envelope is held in memory. Base64 is emitted in multiples of three.
private class DocumentBody(json: String, val files: List<File>) : RequestBody() {
    val parts = json.split("@@PAYLOAD@@").map { it.toByteArray() }
    init { require(parts.size == files.size + 1) }
    override fun contentType() = "application/json; charset=utf-8".toMediaType()
    override fun contentLength() = parts.sumOf { it.size.toLong() } + files.sumOf { (it.length()+2)/3*4 }
    override fun isOneShot() = true
    override fun writeTo(sink: BufferedSink) {
        val buffer = ByteArray(24 * 1024)
        files.forEachIndexed { index, file ->
            sink.write(parts[index])
            file.inputStream().buffered().use { stream ->
                val input = java.io.DataInputStream(stream)
                var left = file.length()
                while (left > 0) {
                    val n = minOf(left, buffer.size.toLong()).toInt()
                    input.readFully(buffer, 0, n)
                    sink.write(Base64.encode(buffer, 0, n, Base64.NO_WRAP))
                    left -= n
                }
            }
        }
        sink.write(parts.last())
    }
}

internal fun readerRequest(target: AiTarget, secret: String, files: List<File>): Request {
    require(validSecret(target.provider, secret))
    require(files.size <= 20 && files.sumOf { it.length() } <= 12L * 1024 * 1024)
    val prompt = if (files.isEmpty()) """Return only this JSON object: {"ok":true}""" else instruction
    val req = Request.Builder()
    val parts = JSONArray()
    val payload = JSONObject()
    val types = files.map(::mime)
    when (target.provider) {
        Provider.GEMINI -> {
            req.url("https://generativelanguage.googleapis.com/v1beta/models/${target.model}:generateContent")
                .header("x-goog-api-key", secret)
            parts.put(JSONObject().put("text",prompt))
            types.forEach { parts.put(JSONObject().put("inlineData", JSONObject().put("mimeType",it).put("data","@@PAYLOAD@@"))) }
            payload.put("contents", JSONArray().put(JSONObject().put("role","user").put("parts",parts)))
                .put("generationConfig", JSONObject().put("responseMimeType","application/json"))
        }
        Provider.OPENAI -> {
            req.url("https://api.openai.com/v1/responses").header("Authorization","Bearer $secret")
            parts.put(JSONObject().put("type","input_text").put("text",prompt))
            types.forEachIndexed { i, type ->
                val url = "data:$type;base64,@@PAYLOAD@@"
                parts.put(if (type == "application/pdf") JSONObject().put("type","input_file")
                    .put("filename","page$i.pdf").put("file_data",url)
                else JSONObject().put("type","input_image").put("image_url",url))
            }
            payload.put("model",target.model).put("store",false)
                .put("input",JSONArray().put(JSONObject().put("role","user").put("content",parts)))
                .put("text",JSONObject().put("format",JSONObject().put("type","json_object")))
        }
        Provider.ROUTER -> {
            req.url("https://openrouter.ai/api/v1/chat/completions").header("Authorization","Bearer $secret")
            parts.put(JSONObject().put("type","text").put("text",prompt))
            types.forEachIndexed { i, type ->
                val url = "data:$type;base64,@@PAYLOAD@@"
                parts.put(if (type == "application/pdf") JSONObject().put("type","file")
                    .put("file",JSONObject().put("filename","page$i.pdf").put("file_data",url))
                else JSONObject().put("type","image_url").put("image_url",JSONObject().put("url",url)))
            }
            payload.put("model",target.model).put("messages",JSONArray().put(JSONObject().put("role","user").put("content",parts)))
                .put("provider",JSONObject().put("data_collection","deny"))
                .put("response_format",JSONObject().put("type","json_object"))
        }
    }
    return req.post(DocumentBody(payload.toString(),files)).build()
}

internal fun readerResult(provider: Provider, root: JSONObject): JSONObject {
    val text = when (provider) {
        Provider.GEMINI -> {
            val candidate = root.getJSONArray("candidates").getJSONObject(0)
            require(candidate.optString("finishReason") == "STOP")
            val parts = candidate.getJSONObject("content").getJSONArray("parts")
            (0 until parts.length()).map { parts.getJSONObject(it) }.filterNot { it.optBoolean("thought") }
                .joinToString("") { it.optString("text") }
        }
        Provider.OPENAI -> {
            require(root.optString("status") == "completed")
            val output = root.getJSONArray("output")
            val message = (0 until output.length()).map { output.getJSONObject(it) }.first { it.optString("type") == "message" }
            message.getJSONArray("content").getJSONObject(0).getString("text")
        }
        Provider.ROUTER -> {
            val choice = root.getJSONArray("choices").getJSONObject(0)
            require(choice.optString("finish_reason") == "stop")
            choice.getJSONObject("message").getString("content")
        }
    }
    return JSONObject(text)
}

internal fun statusError(code: Int) = ReaderError(when (code) {
    401,403 -> "راجع المفتاح وصلاحية النموذج وتوفر الخدمة في منطقتك."
    402,429 -> "راجع رصيد API وحدود الاستخدام أو حاول لاحقًا."
    400,404,422 -> "تحقق من المفتاح واسم النموذج ودعم نوع الملف وJSON."
    413 -> "حجم الملف أكبر من حد المزوّد."
    else -> "تعذّر الاتصال بالمزوّد ($code)."
})

internal suspend fun requestJson(target: AiTarget, key: String, files: List<File>): JSONObject {
    currentCoroutineContext().ensureActive()
    val call = http.newCall(readerRequest(target,key,files))
    return suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                continuation.resumeWithException(ReaderError("تعذّر الاتصال. تحقق من الإنترنت والمهلة."))
            }
            override fun onResponse(call: Call, response: Response) {
                val parsed = try {
                    response.use {
                        if (!it.isSuccessful) throw statusError(it.code)
                        val source = requireNotNull(it.body).source()
                        require(!source.request(2_000_001))
                        readerResult(target.provider, JSONObject(source.readUtf8()))
                    }
                } catch (e: Exception) {
                    continuation.resumeWithException(e as? ReaderError ?: ReaderError("رد غير مكتمل. تحقق من دعم النموذج للطلب."))
                    return
                }
                continuation.resume(parsed)
            }
        })
    }
}
