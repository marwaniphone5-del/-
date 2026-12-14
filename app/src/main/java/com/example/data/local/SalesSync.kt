package com.example.data.local

import android.content.Context
import com.example.domain.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.MutableStateFlow

data class SyncState(
    val device: String = "",
    val owner: String = "",
    val published: Boolean = false,
    val status: String = "",
    val prices: List<ProductWithDetails> = emptyList(),
    val updated: Long = 0
)

// A seller receives a separate sales-only projection. Never serialize a Product or a Bill here.
fun salesRow(p: ProductWithDetails) = mapOf(
    "name" to p.product.name, "category" to p.product.category, "barcode" to p.product.barcode,
    "units" to p.units.map { mapOf("name" to it.unitName, "sale" to it.manualSellingPrice) }
)

class SalesSync(context: Context) {
    private val prefs = context.getSharedPreferences("sales_sync", Context.MODE_PRIVATE)
    private val db get() = FirebaseFirestore.getInstance()
    private var registration: ListenerRegistration? = null
    val state = MutableStateFlow(SyncState(owner = prefs.getString("owner", "").orEmpty(),
        published = prefs.getBoolean("publish", false)))
    private fun message(s: String) { state.value = state.value.copy(status = s) }

    fun connect() {
        runCatching {
            val auth = FirebaseAuth.getInstance()
            fun start(uid: String) {
                state.value = state.value.copy(device = uid, status = "الجهاز متصل")
                if (state.value.owner.isNotBlank()) follow(state.value.owner)
            }
            val current = auth.currentUser
            if (current != null) start(current.uid)
            else auth.signInAnonymously().addOnSuccessListener { it.user?.uid?.let(::start) }
                .addOnFailureListener { message("تعذّر ربط الجهاز. تحقق من الاتصال وتفعيل الدخول المجهول.") }
        }.onFailure { message("يلزم إعداد Firebase لتوصيل الأجهزة") }
    }

    private fun shop(owner: String) = db.collection("priceLists").document(owner)

    fun allow(uid: String, enabled: Boolean) {
        val me = state.value.device
        if (me.isBlank() || !valid(uid)) return message("أدخل معرّف جهاز البائع")
        val ref = shop(me).collection("readers").document(uid)
        val task = if (enabled) ref.set(mapOf("active" to true)) else ref.delete()
        task.addOnSuccessListener { message(if (enabled) "سُمح للجهاز بقراءة أسعار البيع" else "أُلغي الوصول") }
            .addOnFailureListener { message("تعذّر تعديل صلاحية الجهاز") }
    }

    fun toggle(enabled: Boolean) {
        prefs.edit().putBoolean("publish", enabled).apply()
        state.value = state.value.copy(published = enabled)
    }

    fun publish(products: List<ProductWithDetails>) {
        val me = state.value.device
        if (me.isBlank() || !state.value.published || state.value.owner.isNotBlank()) return
        message("بانتظار مزامنة الأسعار")
        val list = products.associate { it.product.id to salesRow(it) }
        runCatching {
            shop(me).set(mapOf("sales" to list, "updated" to System.currentTimeMillis()))
                .addOnSuccessListener { message("تم تحديث قائمة البيع") }
                .addOnFailureListener { message("لم تصل الأسعار. تحقق من قواعد المزامنة وحجم القائمة.") }
        }.onFailure { message("تعذّر إرسال الأسعار") }
    }

    private fun valid(id: String) = id.matches(Regex("[A-Za-z0-9_-]{10,128}"))

    fun follow(owner: String) {
        if (state.value.device.isBlank() || owner == state.value.device || (owner.isNotEmpty() && !valid(owner)))
            return message("تحقق من معرّف المالك")
        close()
        prefs.edit().putString("owner", owner).apply()
        state.value = state.value.copy(owner = owner, prices = emptyList(), updated = 0, status = "")
        if (owner.isEmpty()) return
        message("بانتظار قائمة البيع")
        registration = shop(owner).addSnapshotListener { doc, error ->
            if (state.value.owner != owner) return@addSnapshotListener
            if (error != null) {
                state.value = state.value.copy(prices = emptyList(), updated = 0, status = "تعذر الوصول، راجع إذن المالك")
                return@addSnapshotListener
            }
            val sales = doc?.get("sales") as? Map<*, *>
            if (sales == null || doc == null) {
                state.value = state.value.copy(prices = emptyList(), updated = 0, status = "لا توجد قائمة بيع")
                return@addSnapshotListener
            }
            val prices = sales.mapNotNull { (id, data) ->
                val p = data as? Map<*, *> ?: return@mapNotNull null
                val product = Product(id = id.toString(), name = p["name"].toString(),
                    category = p["category"].toString(), barcode = p["barcode"].toString(), supplierId = "")
                val units = (p["units"] as? List<*>)?.filterIsInstance<Map<*, *>>().orEmpty().map {
                    ProductUnit(unitName = it["name"].toString(), purchasePrice = 0.0,
                        manualSellingPrice = (it["sale"] as? Number)?.toDouble())
                }
                ProductWithDetails(product, null, units)
            }
            state.value = state.value.copy(prices = prices.sortedBy { it.product.name },
                updated = doc.getLong("updated") ?: 0, status = if (doc.metadata.isFromCache) "نسخة محفوظة" else "متصل")
        }
    }

    fun close() { registration?.remove() }
}
