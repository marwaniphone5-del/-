package com.example.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.UUID
import kotlin.math.abs

fun String.latinDigits() = map { it.digitToIntOrNull()?.digitToChar() ?: it }
    .joinToString("").replace('٫', '.').replace("٬", "")

fun String.normalized() = latinDigits().lowercase().replace(Regex("[أإآ]"), "ا")
    .replace(Regex("[\\u064B-\\u065Fـ]"), "").replace(Regex("[^\\p{L}\\p{N}.]+"), " ").trim()

fun String.codes() = latinDigits().split(Regex("[,،;\\s]+")).filter(String::isNotBlank).distinct()
fun String.amount() = latinDigits().trim().toDoubleOrNull()?.takeIf { it.isFinite() } ?: -1.0

data class PurchaseLine(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val category: String = "عام",
    val barcode: String = "",
    val unit: String = "حبة",
    val pieces: String = "1",
    val quantity: String = "1",
    val freePieces: String = "0",
    val price: String = "",
    val discount: String = "0",
    val percent: Boolean = true,
    val eligible: Boolean = true,
    val uncertain: Boolean = false,
    // Empty = auto match, "+" = explicitly distinct, otherwise a catalog id.
    val link: String = ""
)

data class BillDraft(
    val id: String = UUID.randomUUID().toString(),
    val number: String = "",
    val date: String = "",
    val vendor: String = "",
    val currency: CurrencyCode,
    val rate: String,
    val discount: String = "0",
    val percent: Boolean = true,
    val pricesAreNet: Boolean = false,
    val total: String = "",
    val lines: List<PurchaseLine> = listOf(PurchaseLine()),
    val files: List<String> = emptyList(),
    val warning: String = ""
)

data class Cost(
    val productId: String,
    val row: PurchaseLine,
    val gross: Double,
    val lineDiscount: Double,
    val share: Double,
    val net: Double
) {
    val pieces get() = row.pieces.toInt()
    val paid get() = pieces.toLong() * row.quantity.toInt()
    val received get() = paid + row.freePieces.toInt()
    val netPiece get() = net / received
    val grossPiece get() = gross / paid
    val percentOff get() = if (gross > 0) 100 * (lineDiscount + share) / gross else 0.0
}

data class Bill(
    val supplierId: String,
    val supplierName: String,
    val draft: BillDraft,
    val costs: List<Cost>,
    val saved: Long = System.currentTimeMillis(),
    val opening: Boolean = false
) {
    val rate get() = draft.rate.toDouble()
    val total get() = costs.sumOf { it.net }
    val discount get() = costs.sumOf { it.share }
    fun duplicateOf(other: Bill): Boolean {
        if (opening || other.opening) return false
        if (draft.id == other.draft.id || draft.files.any { it in other.draft.files }) return true
        if (supplierId != other.supplierId) return false
        fun String.key() = normalized().filter { it.isLetterOrDigit() }
        if (draft.number.key().isNotBlank() && draft.number.key() == other.draft.number.key()) return true
        if (draft.date.key() != other.draft.date.key() || draft.currency != other.draft.currency) return false
        fun Bill.signature() = costs.map { it.productId to it.received }.sortedBy { it.first }
        return abs(total - other.total) < 0.005 && signature() == other.signature()
    }
}

data class Offer(val bill: Bill, val cost: Cost) {
    val yer get() = cost.netPiece * bill.rate
    fun current(settings: AppSettings) = PricingEngine.toYer(cost.netPiece, bill.draft.currency, settings)
}

fun List<Bill>.history() = flatMap { bill -> bill.costs.map { Offer(bill, it) } }
    .groupBy { it.cost.productId }

enum class Movement(val label: String) {
    NEW("جديد"), UP("ارتفع"), DOWN("انخفض"), SAME("ثابت"), CHECK("يحتاج مراجعة")
}

fun movement(old: Double?, now: Double): Movement = when {
    old == null -> Movement.NEW
    abs(now - old) < 0.005 -> Movement.SAME
    now > old -> Movement.UP
    else -> Movement.DOWN
}

data class Match(val id: String?, val review: Boolean, val suggestions: List<ProductWithDetails>)

fun match(row: PurchaseLine, products: List<ProductWithDetails>): Match {
    val name = row.name.normalized()
    val byCode = products.filter { p -> p.product.barcode.codes().any { it in row.barcode.codes() } }
    val exact = products.filter { it.product.name.normalized() == name }
    val words = name.split(" ").filter { it.length > 2 }
    val near = products.filter { p ->
        val other = p.product.name.normalized()
        name.isNotEmpty() && (name.contains(other) || other.contains(name) ||
            words.any { it in other.split(" ") })
    }
    val suggestions = (byCode + exact + near).distinctBy { it.product.id }
    fun result(id: String?, review: Boolean) = Match(id, review, suggestions)
    if (row.link == "+") return result(null, byCode.isNotEmpty())
    if (row.link.isNotBlank()) return result(row.link, products.none { it.product.id == row.link } ||
        byCode.any { it.product.id != row.link })
    val candidate = (byCode.ifEmpty { exact }).singleOrNull() ?: return result(null, suggestions.isNotEmpty())
    val p = candidate.product
    val conflict = p.name.normalized() != name ||
        (row.barcode.isNotBlank() && p.barcode.isNotBlank() && byCode.isEmpty()) ||
        (row.category != "عام" && row.category.normalized() != p.category.normalized()) ||
        candidate.units.none { it.piecesPerUnit == row.pieces.toIntOrNull() }
    return result(p.id, conflict)
}

private fun Double.dec() = BigDecimal.valueOf(this)
private fun BigDecimal.money() = setScale(2, RoundingMode.HALF_UP)
private fun String.count(min: Int) = toIntOrNull()?.takeIf { it in min..1000000 }
    ?: error("راجع الكمية وعدد الحبات والبونص")

private fun BigDecimal.deduction(input: String, percent: Boolean): BigDecimal {
    val amount = input.amount()
    require(amount >= 0 && (!percent || amount <= 100)) { "راجع قيمة الخصم" }
    val value = (if (percent) multiply(amount.dec()).movePointLeft(2) else amount.dec()).money()
    require(value <= this) { "الخصم أكبر من المبلغ" }
    return value
}

// Allocate using cumulative rounded shares so residual cents are never lost.
fun calculate(draft: BillDraft, supplier: Supplier, products: List<ProductWithDetails>): Bill {
    require(draft.lines.isNotEmpty() && draft.rate.amount() > 0 && draft.rate.amount() <= 1e9 &&
        (draft.currency != CurrencyCode.YER || draft.rate.amount() == 1.0)) { "راجع الأصناف وسعر الصرف" }
    val used = mutableSetOf<String>()
    val codes = mutableSetOf<String>()
    val names = mutableSetOf<String>()
    val rows = draft.lines.map { row ->
        require(row.name.normalized().isNotBlank() && row.unit.isNotBlank() &&
            row.price.amount() > 0 && row.price.amount() <= 1e12) { "أكمل اسم الصنف والوحدة وسعر الشراء" }
        row.pieces.count(1)
        row.freePieces.count(0)
        val gross = row.price.amount().dec().multiply(row.quantity.count(1).toBigDecimal()).money()
        val discount = if (draft.pricesAreNet) BigDecimal.ZERO else gross.deduction(row.discount, row.percent)
        val found = match(row, products)
        val id = found.id ?: row.id
        require(used.add(id) && row.barcode.codes().all(codes::add) &&
            (found.id != null || names.add(row.name.normalized()))) {
            "الصنف مكرر في الفاتورة. اجمع الكميات أو ميّز الحجم والنوع"
        }
        Cost(id, row, gross.toDouble(), discount.toDouble(), 0.0, (gross - discount).toDouble())
    }
    val base = rows.filter { it.row.eligible }.sumOf { it.net.dec() }
    val discount = if (draft.pricesAreNet) BigDecimal.ZERO else base.deduction(draft.discount, draft.percent)
    var running = BigDecimal.ZERO
    var allocated = BigDecimal.ZERO
    val costs = rows.map { cost ->
        if (!cost.row.eligible || base.signum() == 0) cost else {
            running += cost.net.dec()
            val due = discount.multiply(running).divide(base, 2, RoundingMode.HALF_UP)
            val share = due - allocated
            allocated = due
            cost.copy(share = share.toDouble(), net = (cost.net.dec() - share).toDouble())
        }
    }
    return Bill(supplier.id, supplier.name, draft, costs)
}

fun Bill.validate(products: List<ProductWithDetails>) {
    require(draft.number.isNotBlank() && draft.date.isNotBlank()) { "أدخل رقم الفاتورة وتاريخها" }
    require(draft.total.isBlank() || abs(total - draft.total.amount()) < 0.005) { "الصافي لا يطابق إجمالي الفاتورة" }
    require(costs.none { it.row.uncertain || match(it.row, products).review }) { "راجع المطابقات والقراءات غير المؤكدة" }
}

fun openingBill(p: ProductWithDetails, settings: AppSettings): Bill? {
    val supplier = p.supplier ?: return null
    val unit = p.units.minByOrNull { it.piecesPerUnit } ?: return null
    val row = PurchaseLine(name = p.product.name, category = p.product.category, unit = unit.unitName,
        price = unit.purchasePrice.toString(), pieces = unit.piecesPerUnit.toString(), link = p.product.id)
    val currency = supplier.defaultCurrency
    val draft = BillDraft(currency = currency, rate = PricingEngine.toYer(1.0, currency, settings).toString(),
        discount = supplier.invoiceDiscountPercent.toString(), lines = listOf(row))
    return calculate(draft, supplier, listOf(p)).copy(opening = true)
}
