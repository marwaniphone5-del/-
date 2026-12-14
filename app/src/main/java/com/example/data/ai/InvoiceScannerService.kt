package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.domain.CurrencyCode
import com.example.domain.ScannedInvoiceItem
import com.example.domain.Supplier
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "InvoiceScannerService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class InvoiceScannerService {

    private val invoiceSchema = Schema.obj(
        properties = mapOf(
            "items" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "اسم الصنف التجاري بوضوح باللغة العربية"),
                        "category" to Schema.string(description = "تصنيف الصنف مثل: شامبو، عطور، كريمات، عناية، أو تصنيف مناسب"),
                        "unitName" to Schema.string(description = "الوحدة أو الحجم مثل: حبة 400مل، درزن، كرتون 24 حبة"),
                        "quantity" to Schema.integer(description = "الكمية الواردة في الفاتورة (رقم صحيح >= 1)"),
                        "piecesPerUnit" to Schema.integer(description = "عدد الحبات داخل الوحدة إن أمكن استنتاجه (1 للحبة، 12 للدرزن، 24 للكرتون)"),
                        "purchasePrice" to Schema.double(description = "سعر شراء الوحدة الواحدة قبل الخصم بالرقم الصافي")
                    ),
                    optionalProperties = listOf("category", "piecesPerUnit")
                ),
                description = "قائمة الأصناف المستخرجة من صورة الفاتورة"
            )
        )
    )

    private fun buildGenerationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = invoiceSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildGenerationConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildGenerationConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private fun scaleBitmapSafely(bitmap: Bitmap, maxDimension: Int = 1600): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        val longest = max(width, height)
        if (longest <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / longest.toFloat()
        val targetW = (width * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    suspend fun extractInvoiceItems(
        bitmap: Bitmap,
        supplier: Supplier
    ): List<ScannedInvoiceItem> {
        val resized = scaleBitmapSafely(bitmap)
        val currencyHint = when (supplier.defaultCurrency) {
            CurrencyCode.YER -> "الريال اليمني (YER)"
            CurrencyCode.SAR -> "الريال السعودي (SAR)"
            CurrencyCode.USD -> "الدولار الأمريكي (USD)"
        }

        val prompt = content {
            image(resized)
            text(
                """
                أنت خبير في قراءة فواتير الموردين التجارية باللغتين العربية والإنجليزية.
                استخرج جميع الأصناف الموجودة في صورة فاتورة المورد "${supplier.name}" (عملة التاجر الافتراضية: $currencyHint).
                لكل صنف في الفاتورة، استخرج بدقة:
                - name: اسم الصنف بوضوح.
                - category: التصنيف المناسب (مثل: شامبو، عطور، كريمات، عناية، أو غيره).
                - unitName: الحجم أو الوحدة (مثل: حبة، حبة 400مل، درزن، كرتون 24 حبة).
                - quantity: العدد في الفاتورة (رقم صحيح).
                - piecesPerUnit: عدد الحبات في الوحدة (مثلاً 1 للحبة، 12 للدرزن، 24 للكرتون).
                - purchasePrice: سعر شراء الوحدة الواحدة (سعر الإفرادي للوحدة المذكورة وليس الإجمالي الكلي للسطر إذا كان هناك عمود سعر وحدة).
                تجاهل الإجماليات والضرائب والترويسة وأرجع الأصناف فقط.
                """.trimIndent()
            )
        }

        val rawJson = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val text = chunk.text
                if (!text.isNullOrEmpty()) {
                    buffer.append(text)
                }
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("لم يُرجع نموذج الذكاء الاصطناعي أي بيانات من الصورة.")
        }

        val root = JSONObject(rawJson)
        val array = root.optJSONArray("items")
            ?: throw IllegalStateException("لم يتم العثور على أصناف واضحة في الفاتورة.")

        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val name = obj.optString("name", "").trim()
                if (name.isEmpty()) continue
                val category = obj.optString("category", "عام").trim().ifEmpty { "عام" }
                val unitName = obj.optString("unitName", "حبة").trim().ifEmpty { "حبة" }
                val quantity = obj.optInt("quantity", 1).coerceAtLeast(1)
                val piecesPerUnit = obj.optInt("piecesPerUnit", inferPieces(unitName)).coerceAtLeast(1)
                val purchasePrice = obj.optDouble("purchasePrice", 0.0).let {
                    if (it.isNaN() || it < 0.0) 0.0 else it
                }
                add(
                    ScannedInvoiceItem(
                        name = name,
                        category = category,
                        unitName = unitName,
                        quantity = quantity,
                        piecesPerUnit = piecesPerUnit,
                        purchasePrice = purchasePrice,
                        selected = true
                    )
                )
            }
        }
    }

    private fun inferPieces(unitName: String): Int {
        return when {
            unitName.contains("درزن") -> 12
            unitName.contains("كرتون") -> 24
            else -> 1
        }
    }
}
