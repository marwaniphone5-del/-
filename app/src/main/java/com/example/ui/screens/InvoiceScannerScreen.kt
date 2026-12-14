@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.*
import com.example.domain.PricingEngine.formatNumber as num
import com.example.ui.*
import com.example.ui.components.ProductThumbnail
import com.example.ui.theme.*
import com.example.ui.components.AmountCard
import com.example.ui.components.PriceChange
import androidx.compose.ui.res.painterResource
import com.example.R

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.TakePicture
import androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.core.content.FileProvider
import java.io.File

@Composable
fun InvoiceScannerScreen(state: TaseerahUiState, vm: TaseerahViewModel) {
    val context = LocalContext.current
    val scan by vm.scan.collectAsState()
    val s = state.suppliers.find { it.id == scan.supplierId } ?: state.suppliers.firstOrNull()
    if (s == null) {
        Button({ vm.selectTab(AppTab.SUPPLIERS) }) { Text("أضف تاجرًا أولاً") }
        return
    }
    val d = scan.draft
    if (scan.busy) {
        Column(Modifier.padding(28.dp)) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(if (d == null) "جارٍ قراءة جميع الصفحات…" else "جارٍ اعتماد الفاتورة…")
        }
        return
    }
    var archive by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var camera by rememberSaveable { mutableStateOf<Uri?>(null) }
    val take = rememberLauncherForActivityResult(TakePicture()) { ok ->
        if (ok) camera?.let { vm.readInvoice(listOf(it), s) }
    }
    val choose = rememberLauncherForActivityResult(OpenMultipleDocuments()) { vm.readInvoice(it, s) }
    fun change(value: BillDraft) { vm.scan.value = Scan(s.id, value) }
    val calculation = remember(d, s, state.allProducts) { d?.let { runCatching { calculate(it, s, state.allProducts) } } }
    val bill = calculation?.getOrNull()
    val duplicate = bill?.let { b -> state.bills.find { b.duplicateOf(it) } }
    var previous by remember { mutableStateOf<Bill?>(null) }
    val check = remember(bill, state.allProducts) { bill?.let { runCatching { it.validate(state.allProducts) }.exceptionOrNull()?.message } }
    val reviews = remember(bill, state.offers, state.allProducts) {
        bill?.costs.orEmpty().associate { cost ->
            val match = match(cost.row, state.allProducts)
            val history = state.offers[cost.productId].orEmpty()
            val multipleSizes = state.allProducts.find { it.product.id == cost.productId }?.sizes().orEmpty().size > 1
            val old = history.find {
                it.bill.supplierId == s.id && (!multipleSizes || it.cost.row.size() == cost.row.size())
            }
            val status = when {
                match.review || cost.row.uncertain -> Movement.CHECK
                old != null && old.bill.draft.currency == bill?.draft?.currency &&
                    movement(old.cost.grossPiece, cost.grossPiece) != Movement.SAME ->
                    movement(old.cost.grossPiece, cost.grossPiece)
                else -> movement(old?.yer, cost.netPiece * requireNotNull(bill).rate)
            }
            cost.row.id to Review(cost, old, status)
        }
    }
    var verified by remember(d, s.id) { mutableStateOf(false) }
    val needsCheck = d != null && d.files.isNotEmpty()
    var filter by remember(d?.id) { mutableStateOf<Movement?>(null) }
    val scroll = rememberLazyListState()
    LaunchedEffect(d?.id) { scroll.scrollToItem(0) }
    LazyColumn(Modifier.fillMaxSize().background(AppBackground).imePadding(), state = scroll,
        contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Panel {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Title(if (d == null) "إدخال فاتورة" else "مراجعة الفاتورة")
                    TextButton({ archive = true }) { Text("الأرشيف") }
                }
                Text("التاجر  •  ${s.name}", Modifier.testTag("invoice_supplier_selector"))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.suppliers.forEach { vendor ->
                        FilterChip(s.id == vendor.id, {
                            vm.scan.value = Scan(vendor.id, if (d != null && d.files.isEmpty()) d.copy(
                                currency = vendor.defaultCurrency, rate = vm.manual(vendor).rate,
                                discount = vendor.invoiceDiscountPercent.toString(), percent = true) else d)
                        }, { Text(vendor.name) })
                    }
                }
                if (scan.error.isNotEmpty()) Text(scan.error, color = DangerRed)
                if (d == null) {
                    Surface(color = EmeraldSurface, shape = RoundedCornerShape(22.dp)) {
                        Column(Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(painterResource(R.drawable.ic_ts_camera), null, Modifier.size(40.dp), tint = EmeraldPriceDark)
                            Title("صوّر فاتورة المورد")
                            Text("راجع الأصناف والأسعار والخصم قبل الحفظ", color = TextSecondary)
                        }
                    }
                    Text("تُرسل الصور وملفات PDF المحددة إلى Firebase AI للقراءة. اختر صفحات فاتورة واحدة حتى 12 ميغابايت.")
                    Button({
                        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
                        camera = FileProvider.getUriForFile(context, context.packageName + ".fileprovider",
                            File.createTempFile("invoice", ".jpg", dir))
                        runCatching { take.launch(camera!!) }.onFailure { vm.scan.value = Scan(s.id, error = "الكاميرا غير متاحة") }
                    }, Modifier.fillMaxWidth()) { Text("تصوير الفاتورة") }
                    OutlinedButton({ choose.launch(arrayOf("image/*")) }, Modifier.fillMaxWidth()) {
                        Icon(painterResource(R.drawable.ic_ts_image), null)
                        Spacer(Modifier.width(8.dp))
                        Text("اختيار صور من الجهاز")
                    }
                    OutlinedButton({ choose.launch(arrayOf("application/pdf")) }, Modifier.fillMaxWidth()) {
                        Icon(painterResource(R.drawable.ic_ts_file_text), null)
                        Spacer(Modifier.width(8.dp))
                        Text("استيراد ملف PDF")
                    }
                    OutlinedButton({ change(vm.manual(s)) }, Modifier.fillMaxWidth().testTag("manual_invoice")) { Icon(painterResource(R.drawable.ic_ts_pencil), null); Spacer(Modifier.width(8.dp)); Text("إدخال يدوي") }
                } else {
                    if (d.vendor.isNotBlank()) Text("المورد المقروء  •  ${d.vendor}",
                        color = if (d.vendor.normalized() == s.name.normalized()) EmeraldPriceDark else AmberBest)
                    if (d.warning.isNotBlank()) Text(d.warning, color = DangerRed)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Field("رقم الفاتورة", d.number, modifier = Modifier.weight(1f)) { change(d.copy(number = it)) }
                        Field("التاريخ", d.date, modifier = Modifier.weight(1f)) { change(d.copy(date = it)) }
                    }
                    Row {
                        CurrencyCode.entries.forEach { code ->
                            FilterChip(d.currency == code, { change(d.copy(currency = code,
                                rate = PricingEngine.toYer(1.0, code, state.settings).toString())) }, { Text(code.name) })
                        }
                    }
                    if (d.currency != CurrencyCode.YER) Field("سعر الصرف باليمني", d.rate, true) { change(d.copy(rate = it)) }
                    Discount("خصم الفاتورة", d.discount, d.percent) { n, percent -> change(d.copy(discount = n, percent = percent)) }
                    if (!d.percent || d.discount.amount() != s.invoiceDiscountPercent)
                        Text("راجع الخصم. الافتراضي للتاجر ${num(s.invoiceDiscountPercent)}%", color = AmberBest)
                    Tick("الأسعار صافية بعد كل الخصومات", d.pricesAreNet) { change(d.copy(pricesAreNet = it)) }
                    Field("الإجمالي الصافي للمطابقة", d.total, true) { change(d.copy(total = it)) }
                    if (bill != null) {
                        AmountCard("صافي الفاتورة", yer(bill.total * bill.rate), "${num(bill.total)} ${d.currency.shortSymbol}")
                        Text(if (d.pricesAreNet) "تم اعتماد الأسعار الصافية دون خصم جديد" else
                            "خُصم ${num(bill.discount)} من الفاتورة و${num(bill.costs.sumOf { it.lineDiscount })} من السطور")
                        FlowRow {
                            Movement.entries.forEach { m ->
                                val count = reviews.values.count { it.status == m }
                                if (count > 0) FilterChip(filter == m, { filter = if (filter == m) null else m },
                                    { Text("${m.label}  $count") })
                            }
                            if (filter != null) TextButton({ filter = null }) { Text("عرض الكل") }
                        }
                    }
                    TextButton({ confirm = true }) { Text("إلغاء المسودة", color = DangerRed) }
                }
            }
        }
        if (d != null) {
            items(d.lines.filter { bill == null || filter == null || reviews[it.id]?.status == filter }, key = { it.id }) { row ->
                ReviewLine(row, state, bill, reviews[row.id], {
                    filter = null
                    change(d.copy(lines = d.lines.map { current -> if (current.id == it.id) it else current }))
                }, { filter = null; change(d.copy(lines = d.lines - row)) })
            }
            item {
                Panel {
                    OutlinedButton({ filter = null; change(d.copy(lines = d.lines + PurchaseLine())) }) { Text("إضافة صنف") }
                    if (duplicate != null) TextButton({ previous = duplicate }) {
                        Text("فاتورة مكررة محتملة • افتح الفاتورة السابقة", color = DangerRed)
                    }
                    val message = calculation?.exceptionOrNull()?.message ?: check ?: scan.error
                    if (message.isNotEmpty()) Text(message, color = DangerRed)
                    if (bill != null) Title("${d.lines.size} أصناف  •  ${yer(bill.total * bill.rate)}")
                    if (needsCheck) Tick("راجعت التاجر والعملة والخصومات ومجموع الفاتورة", verified) { verified = it }
                    Button({ bill?.let(vm::commit) }, Modifier.fillMaxWidth().testTag("commit_invoice"),
                        enabled = bill != null && duplicate == null && check == null && filter == null && (!needsCheck || verified)) {
                        Text(if (filter == null) "اعتماد الفاتورة وحفظ التكلفة" else "اعرض الكل قبل الاعتماد")
                    }
                }
            }
        }
    }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false }, title = { Text("تجاهل التغييرات؟") },
        confirmButton = { Button({ vm.scan.value = Scan(s.id); confirm = false }) { Text("تجاهل") } },
        dismissButton = { TextButton({ confirm = false }) { Text("متابعة") } })
    if (archive) Archive(state.bills.filterNot { it.opening }) { archive = false }
    previous?.let { BillDetails(it) { previous = null } }
}

private data class Review(val cost: Cost, val old: Offer?, val status: Movement)

@Composable
private fun Discount(label: String, value: String, percent: Boolean, update: (String, Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Field(label, value, true, Modifier.weight(1f)) { update(it, percent) }
        TextButton({ update(value, !percent) }) { Text(if (percent) "نسبة %" else "مبلغ") }
    }
}

@Composable
private fun Tick(label: String, value: Boolean, update: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(value, update)
        Text(label)
    }
}

private fun delta(old: Double, next: Double): String {
    val diff = next - old
    val percent = if (old == 0.0) "" else " (${num(diff * 100 / old)}%)"
    return "${num(old)} ← ${num(next)}  •  الفرق ${num(diff)}$percent"
}

@Composable
private fun ReviewLine(r: PurchaseLine, state: TaseerahUiState, b: Bill?, review: Review?,
                       update: (PurchaseLine) -> Unit, remove: () -> Unit) {
    val found = remember(r, state.allProducts) { match(r, state.allProducts) }
    val product = state.allProducts.find { it.product.id == found.id }
    var picker by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    Panel {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val source = if (review?.old != null &&
                review.old.bill.draft.currency == b?.draft?.currency &&
                movement(review.old.cost.grossPiece, review.cost.grossPiece) != Movement.SAME) "الشراء" else "الصافي"
            when (review?.status) {
                Movement.UP -> PriceChange(true, "ارتفع $source")
                Movement.DOWN -> PriceChange(false, "انخفض $source")
                else -> Title(review?.status?.label ?: "بيانات الصنف")
            }
            TextButton(remove) { Text("إزالة", color = DangerRed) }
        }
        Field("الاسم مع الحجم والنوع", r.name) { update(r.copy(name = it, link = "")) }
        Field("القسم", r.category) { update(r.copy(category = it, link = "")) }
        Field("الباركود", r.barcode) { update(r.copy(barcode = it, link = "")) }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Field("الوحدة", r.unit, false, Modifier.weight(1f)) { update(r.copy(unit = it, link = "")) }
            Field("حبات الوحدة", r.pieces, true, Modifier.weight(1f)) { update(r.copy(pieces = it, link = "")) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Field("الكمية", r.quantity, true, Modifier.weight(1f)) { update(r.copy(quantity = it)) }
            Field("حبات مجانية", r.freePieces, true, Modifier.weight(1f)) { update(r.copy(freePieces = it)) }
        }
        Field("سعر شراء الوحدة", r.price, true) { update(r.copy(price = it)) }
        Discount("خصم السطر", r.discount, r.percent) { n, percent -> update(r.copy(discount = n, percent = percent)) }
        Tick("يشمله خصم الفاتورة", r.eligible) { update(r.copy(eligible = it)) }
        if (r.uncertain) TextButton({ update(r.copy(uncertain = false)) }) { Text("قراءة غير مؤكدة • تأكيد بعد المراجعة", color = DangerRed) }
        if (found.review) Text("اكتب الحجم مثل 200 مل وتحقق من الباركود ثم اختر المنتج الصحيح", color = DangerRed)
        Text(product?.product?.name?.let { "مرتبط بـ $it" } ?: "منتج جديد")
        TextButton({ picker = true }) { Text("مطابقة مع الكتالوج أو إنشاء صنف مستقل") }
        if (b != null && review != null) {
            val c = review.cost
            val next = c.netPiece * b.rate
            val old = review.old
            Title("تكلفة الحبة ${yer(next)}")
            Text("خُصم من السطر ${num(c.lineDiscount + c.share)} ${b.draft.currency.shortSymbol} • ${num(c.percentOff)}%")
            if (old == null) Text("أول سعر من هذا المورد")
            else {
                if (old.bill.draft.currency == b.draft.currency)
                    Text("الشراء للحبة ${b.draft.currency.shortSymbol}  " + delta(old.cost.grossPiece, c.grossPiece))
                else Text("تغيّرت عملة الشراء، المقارنة باليمني")
                Text("التكلفة ر.ي  " + delta(old.yer, next), color = if (next > old.yer) DangerRed else EmeraldPriceDark)
                if (b.rate != old.bill.rate) Text("الصرف ${num(old.bill.rate)} ← ${num(b.rate)}")
                if (old.cost.percentOff != c.percentOff) Text("الخصم ${num(old.cost.percentOff)}% ← ${num(c.percentOff)}%")
                if (old.cost.row.freePieces != r.freePieces) Text("البونص ${old.cost.row.freePieces} ← ${r.freePieces}")
            }
            if (product != null) product.units.forEach { u ->
                if (product.sizes().size > 1 && r.size() != r.copy(name = "", unit = u.unitName).size())
                    return@forEach
                val sale = u.manualSellingPrice
                val cost = next * u.piecesPerUnit
                if (sale != null && cost >= sale) Text("تنبيه • ${u.unitName} للبيع بـ ${yer(sale)}، الفرق ${yer(sale-cost)}", color = DangerRed)
                else if (sale != null && old != null && next > old.yer)
                    Text("انخفض ربح ${u.unitName} إلى ${yer(sale-cost)}", color = AmberBest)
            }
        }
    }
    if (picker) Sheet("تحديد الصنف", { picker = false }) {
        Field("بحث بالاسم أو الباركود", search) { search = it }
        OutlinedButton({ update(r.copy(link = "+")); picker = false }) { Text("إنشاء صنف مستقل") }
        (found.suggestions + state.allProducts).distinctBy { it.product.id }.filter {
            it.product.name.normalized().contains(search.normalized()) || it.product.barcode.contains(search)
        }.forEach { p ->
            TextButton({ update(r.copy(link = p.product.id)); picker = false }) {
                Text("${p.product.name} • ${p.units.joinToString { it.unitName }} • ${p.product.barcode}")
            }
        }
    }
}
