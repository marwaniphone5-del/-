package com.example.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.UUID
import java.util.Locale
import kotlin.math.abs

fun String.latinDigits() = map { it.digitToIntOrNull()?.digitToChar() ?: it }
    .joinToString("").replace('٫', '.').replace("٬", "")

private val alif = Regex("[أإآ]")
private val marks = Regex("""[\u064B-\u065Fـ]""")
private val punctuation = Regex("""[^\p{L}\p{N}.]+""")
private val separators = Regex("""[,،;\s]+""")

fun String.normalized() = latinDigits().lowercase(Locale.ROOT).replace(alif, "ا")
    .replace(marks, "").replace(punctuation, " ").trim()

fun String.codes() = latinDigits().split(separators).filter(String::isNotBlank).distinct()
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
    val opening: Boolean = false,
    val manualUnits: Map<String, Double>? = null
) {
    val rate get() = draft.rate.amount()
    val total get() = costs.sumOf { it.net.decimalValue() }.toDouble()
    val discount get() = costs.sumOf { it.share.decimalValue() }.toDouble()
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
    fun unitYer(unit: ProductUnit) = bill.manualUnits?.get(unit.id) ?: yer * unit.piecesPerUnit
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

private val volume = Regex("""[0-9]+(?:[.][0-9]+)?\s*(?:ملل?|ملي|لتر|جرام|غرام|جم|كجم|ml|kg|g|l)""")

private fun sizeKey(text: String) = volume.findAll(text.normalized()).map { it.value.replace(" ", "").replace("ml", "مل") }.toList()

private fun similar(a: String, b: String): Boolean {
    if (a.length < 4 || b.length < 4 || abs(a.length - b.length) > 1) return false
    val index = a.commonPrefixWith(b).length
    if (index == minOf(a.length,b.length)) return true
    return when {
        a.length > b.length -> a.drop(index + 1) == b.drop(index)
        a.length < b.length -> b.drop(index + 1) == a.drop(index)
        else -> a.drop(index + 1) == b.drop(index + 1)
    }
}

// Older catalogs sometimes kept several bottle sizes in one product.
// Only apply a new price to the matching size and its packs.
fun PurchaseLine.size() = sizeKey("$name $unit").firstOrNull()
fun ProductWithDetails.sizes() = units.flatMap { sizeKey(it.unitName) }.distinct()

fun List<Offer>.priceFor(unit: ProductUnit, supplier: String? = null): Double? {
    val size = sizeKey(unit.unitName).firstOrNull()
    return firstOrNull { offer ->
        (supplier == null || supplier == offer.bill.supplierId) &&
            (offer.bill.opening || size == null || offer.cost.row.size() == null || size == offer.cost.row.size())
    }?.unitYer(unit)
}

fun match(row: PurchaseLine, products: List<ProductWithDetails>): Match {
    val name = row.name.normalized()
    val codes = row.barcode.codes()
    val byCode = if (codes.isEmpty()) emptyList() else products.filter { p -> p.product.barcode.codes().any { it in codes } }
    val exact = products.filter { it.product.name.normalized() == name }
    val words = name.split(" ").filter { it.length > 2 }
    val near = products.filter { p ->
        val other = p.product.name.normalized()
        name.isNotEmpty() && (name.contains(other) || other.contains(name) ||
            similar(name, other) || words.any { it in other.split(" ") })
    }
    val suggestions = (byCode + exact + near).distinctBy { it.product.id }
    fun result(id: String?, review: Boolean) = Match(id, review, suggestions)
    if (row.link == "+") return result(null, byCode.isNotEmpty())
    fun ambiguous(product: ProductWithDetails): Boolean {
        val sizes = product.sizes()
        return sizes.size > 1 && row.size() !in sizes
    }
    if (row.link.isNotBlank()) {
        val linked = products.find { it.product.id == row.link }
        return result(row.link, linked == null || ambiguous(linked) || byCode.any { it.product.id != row.link })
    }
    val candidate = (byCode.ifEmpty { exact }).singleOrNull() ?: return result(null, suggestions.isNotEmpty())
    val p = candidate.product
    val rowSize = sizeKey(row.name + " " + row.unit)
    val knownSizes = sizeKey(p.name + " " + candidate.units.joinToString(" ") { it.unitName })
    val conflict = ambiguous(candidate) || (rowSize.isNotEmpty() && knownSizes.isNotEmpty() && rowSize.any { it !in knownSizes }) ||
        p.name.normalized() != name ||
        (row.barcode.isNotBlank() && p.barcode.isNotBlank() && byCode.isEmpty()) ||
        (row.category != "عام" && row.category.normalized() != p.category.normalized()) ||
        candidate.units.none { it.piecesPerUnit == row.pieces.toIntOrNull() }
    return result(p.id, conflict)
}

private fun Double.decimalValue() = BigDecimal.valueOf(this)
private fun BigDecimal.money() = setScale(2, RoundingMode.HALF_UP)
// Parse the entered decimal before multiplying. Bound scale as well as length
// because a short exponent could otherwise request a huge BigDecimal allocation.
private fun String.invoiceDecimal(): BigDecimal {
    require(length <= 64) { "القيمة الرقمية طويلة جدًا" }
    return latinDigits().trim().toBigDecimalOrNull()?.takeIf { it.scale() in -20..24 }
        ?: throw IllegalArgumentException("راجع صيغة القيمة الرقمية")
}

// Existing records store amounts as Double. Reject any cent lost on conversion.
private fun BigDecimal.storedMoney(): Double {
    val value = toDouble()
    require(value.isFinite() && value.decimalValue().compareTo(this) == 0) {
        "المبلغ كبير جدًا للحفظ بدقة"
    }
    return value
}

private fun String.count(min: Int) = toIntOrNull()?.takeIf { it in min..1000000 }
    ?: error("راجع الكمية وعدد الحبات والبونص")

private fun BigDecimal.deduction(input: String, percent: Boolean): BigDecimal {
    val amount = input.invoiceDecimal()
    require(amount.signum() >= 0 && (!percent || amount <= 100.toBigDecimal())) { "راجع قيمة الخصم" }
    val value = (if (percent) multiply(amount).movePointLeft(2) else amount).money()
    require(value <= this) { "الخصم أكبر من المبلغ" }
    return value
}

// Allocate using cumulative rounded shares so residual cents are never lost.
fun calculate(draft: BillDraft, supplier: Supplier, products: List<ProductWithDetails>): Bill {
    val rate = draft.rate.invoiceDecimal()
    require(draft.lines.isNotEmpty() && rate.signum() > 0 && rate <= 1_000_000_000.toBigDecimal() &&
        (draft.currency != CurrencyCode.YER || rate.compareTo(BigDecimal.ONE) == 0)) { "راجع الأصناف وسعر الصرف" }
    val used = mutableSetOf<String>()
    val codes = mutableSetOf<String>()
    val names = mutableSetOf<String>()
    val rows = draft.lines.map { row ->
        val price = row.price.invoiceDecimal()
        require(row.name.normalized().isNotBlank() && row.unit.isNotBlank() &&
            price.signum() > 0 && price <= 1_000_000_000_000L.toBigDecimal()) { "أكمل اسم الصنف والوحدة وسعر الشراء" }
        row.pieces.count(1)
        row.freePieces.count(0)
        val gross = price.multiply(row.quantity.count(1).toBigDecimal()).money()
        val discount = if (draft.pricesAreNet) BigDecimal.ZERO else gross.deduction(row.discount, row.percent)
        val found = if (row.link.isBlank()) match(row, products) else Match(row.link.takeUnless { it == "+" }, false, emptyList())
        val id = found.id ?: row.id
        require(used.add(id) && row.barcode.codes().all(codes::add) &&
            (found.id != null || names.add(row.name.normalized()))) {
            "الصنف مكرر في الفاتورة. اجمع الكميات أو ميّز الحجم والنوع"
        }
        Cost(id, row, gross.storedMoney(), discount.storedMoney(), 0.0, (gross - discount).storedMoney())
    }
    val base = rows.filter { it.row.eligible }.sumOf { it.net.decimalValue() }
    val discount = if (draft.pricesAreNet) BigDecimal.ZERO else base.deduction(draft.discount, draft.percent)
    var running = BigDecimal.ZERO
    var allocated = BigDecimal.ZERO
    val costs = rows.map { cost ->
        if (!cost.row.eligible || base.signum() == 0) cost else {
            running += cost.net.decimalValue()
            val due = discount.multiply(running).divide(base, 2, RoundingMode.HALF_UP)
            val share = due - allocated
            allocated = due
            cost.copy(share = share.storedMoney(), net = (cost.net.decimalValue() - share).storedMoney())
        }
    }
    return Bill(supplier.id, supplier.name, draft, costs)
}

fun Bill.validate(products: List<ProductWithDetails>) {
    require(draft.number.isNotBlank() && draft.date.isNotBlank()) { "أدخل رقم الفاتورة وتاريخها" }
    require(draft.total.isBlank() || draft.total.invoiceDecimal().let { entered ->
        entered.signum() >= 0 && entered.money().compareTo(costs.sumOf { it.net.decimalValue() }) == 0
    }) { "الصافي لا يطابق إجمالي الفاتورة" }
    require(costs.none { it.row.uncertain || match(it.row, products).review }) { "راجع المطابقات والقراءات غير المؤكدة" }
}

fun openingBill(p: ProductWithDetails, settings: AppSettings): Bill? {
    val supplier = p.supplier ?: return null
    val unit = p.units.minByOrNull { it.piecesPerUnit } ?: return null
    val row = PurchaseLine(name = p.product.name, category = p.product.category, unit = unit.unitName,
        price = unit.purchasePrice.toString(), pieces = unit.piecesPerUnit.toString(), link = p.product.id)
    val currency = supplier.defaultCurrency
    val draft = BillDraft(date = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US)
        .format(java.util.Date(p.product.updatedAt)), currency = currency, rate = PricingEngine.toYer(1.0, currency, settings).toString(),
        discount = supplier.invoiceDiscountPercent.toString(), lines = listOf(row))
    return calculate(draft, supplier, listOf(p)).copy(opening = true,
        manualUnits = p.units.associate { it.id to PricingEngine.computeUnitPricing(it, supplier, settings).netCostInYer })
}
