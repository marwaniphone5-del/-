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

import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

@Composable
fun Compare(history: List<Offer>, settings: AppSettings) {
    val size = history.firstOrNull()?.cost?.row?.size()
    val sellers = history.filter { it.cost.row.size() == size }
        .distinctBy { it.bill.supplierId }.sortedBy { it.current(settings) }
    if (sellers.size < 2) return
    Title("مقارنة الحبة بصرف اليوم " + size.orEmpty())
    sellers.forEachIndexed { i, it ->
        val price = it.current(settings)
        Text("${it.bill.supplierName}  •  ${yer(price)}  ${it.bill.draft.date}",
            color = if (i == 0) EmeraldPriceDark else TextSecondary)
    }
    Text("التوفير مقارنة بأعلى سعر  " + yer(sellers.last().current(settings) - sellers.first().current(settings)))
}

@Composable
fun ProductDetails(p: ProductWithDetails, state: TaseerahUiState, supplier: String?, close: () -> Unit,
                   edit: () -> Unit, delete: () -> Unit, save: (Map<String, Double?>) -> Unit) {
    val history = state.offers[p.product.id].orEmpty()
    val offer = history.find { supplier == null || it.bill.supplierId == supplier }
    var bill by remember { mutableStateOf<Bill?>(null) }
    var confirm by remember { mutableStateOf(false) }
    Sheet(p.product.name, close) {
        Text(p.product.category + "   " + p.product.barcode)
        if (state.role != UserRole.OWNER) {
            p.units.firstOrNull()?.let { u ->
                AmountCard("سعر البيع", u.manualSellingPrice?.let(::yer) ?: "لم يُحدَّد سعر البيع", u.unitName)
            }
            p.units.drop(1).forEach { u ->
                Panel {
                    Title(u.unitName)
                    Text(u.manualSellingPrice?.let(::yer) ?: "لم يُحدَّد سعر البيع", color = EmeraldPriceDark,
                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
            }
            return@Sheet
        }
        if (offer != null) {
            val b = offer.bill
            val c = offer.cost
            val symbol = b.draft.currency.shortSymbol
            Title(b.supplierName)
            AmountCard("التكلفة النهائية للحبة", yer(offer.yer), "${num(c.netPiece)} $symbol")
            Text("شراء ${c.row.unit}  •  ${c.row.price} $symbol  ×  ${c.row.quantity}")
            Text("خصم السطر ${num(c.lineDiscount)} $symbol  •  نصيبه من خصم الفاتورة ${num(c.share)} $symbol")
            if (b.draft.pricesAreNet) Text("السعر الوارد صافٍ، لم نخصم منه مجدداً. خصم الفاتورة المسجل " +
                b.draft.discount + if (b.draft.percent) "%" else " $symbol")
            else if (c.percentOff > 0) {
                Text("خُصم ${num(c.percentOff)}%، ما يعادل ${num((c.lineDiscount+c.share)/c.row.quantity.toInt())} $symbol لكل وحدة مدفوعة",
                    color = EmeraldPriceDark)
            } else Text("لم يطبق خصم على هذا المنتج")
            Text("البونص ${c.row.freePieces} حبة  •  الصرف ${num(b.rate)}")
            Text("تكلفة الاستبدال اليوم ${yer(offer.current(state.settings))}")
            if (!b.opening) OutlinedButton({ bill = b }) { Text("فتح الفاتورة ${b.draft.number}") }
            Compare(history, state.settings)
        }
        HorizontalDivider()
        Title("أسعار البيع المعتمدة")
        val prices = remember(p.units) { mutableStateListOf(*p.units.map { it.manualSellingPrice?.toString().orEmpty() }.toTypedArray()) }
        p.units.forEachIndexed { i, u ->
            Field("${u.unitName} باليمني", prices[i], true) { prices[i] = it }
            val price = prices[i].amount()
            if (offer != null && price > 0) {
                val profit = price - (history.priceFor(u, supplier) ?: return@forEachIndexed)
                Text("ربح الوحدة ${yer(profit)}", color = if (profit < 0) DangerRed else EmeraldPriceDark)
            }
        }
        Button({ save(p.units.mapIndexed { i, u -> u.id to prices[i].amount().takeIf { it > 0 } }.toMap()) },
            enabled = prices.all { it.isBlank() || it.amount() > 0 }) { Text("اعتماد أسعار البيع") }
        Title("سجل التكلفة للحبة")
        history.forEach {
            val b = it.bill
            val label = if (b.opening) "إدخال يدوي • ${b.draft.date}" else "${b.draft.date}  •  ${b.draft.number}"
            Text("$label  •  ${b.supplierName}  •  ${it.cost.row.size().orEmpty()}  ${yer(it.yer)}",
                Modifier.clickable(enabled = !b.opening) { bill = b }.padding(vertical = 6.dp))
        }
        Row {
            TextButton(edit) { Text("تعديل المنتج") }
            TextButton({ confirm = true }) { Text("حذف المنتج", color = DangerRed) }
        }
    }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false }, title = { Text("حذف المنتج؟") },
        confirmButton = { Button(delete) { Text("حذف") } }, dismissButton = { TextButton({ confirm = false }) { Text("إلغاء") } })
    bill?.let { BillDetails(it) { bill = null } }
}

@Composable
fun Archive(bills: List<Bill>, close: () -> Unit) {
    var selected by remember { mutableStateOf<Bill?>(null) }
    Sheet("أرشيف الفواتير", close) {
        if (bills.isEmpty()) Text("لا توجد فواتير محفوظة")
        bills.forEach { b ->
            Surface(onClick = { selected = b }, modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, DividerSubtle), color = CardSurface) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Title(b.supplierName)
                    Text("فاتورة ${b.draft.number} • ${b.draft.date}", color = TextMuted)
                    HorizontalDivider(color = DividerSubtle)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${num(b.total)} ${b.draft.currency.shortSymbol}")
                        Text(yer(b.total * b.rate), color = EmeraldPriceDark, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
    selected?.let { BillDetails(it) { selected = null } }
}

@Composable
fun BillDetails(bill: Bill, close: () -> Unit) {
    val context = LocalContext.current
    var error by remember { mutableStateOf(false) }
    val d = bill.draft
    Sheet("فاتورة ${d.number}  •  ${d.date}", close) {
        Title(bill.supplierName)
        AmountCard("صافي الفاتورة", yer(bill.total * bill.rate), "${num(bill.total)} ${d.currency.shortSymbol} • الصرف ${d.rate}")
        Text("خصم الفاتورة الموزع ${num(bill.discount)} • خصومات البنود ${num(bill.costs.sumOf { it.lineDiscount })}")
        if (d.pricesAreNet) Text("أسعار صافية. الخصم المدون ${d.discount} ${if (d.percent) "%" else d.currency.shortSymbol}")
        d.files.forEachIndexed { i, name ->
            OutlinedButton({
                error = runCatching {
                    val file = File(context.filesDir, "invoices/$name")
                    require(file.exists())
                    val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
                    context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,
                        if (name.endsWith(".pdf")) "application/pdf" else "image/*")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                }.isFailure
            }) { Text("عرض الأصل ${i+1}") }
        }
        if (error) Text("تعذر فتح المرفق", color = DangerRed)
        bill.costs.forEach { c ->
            HorizontalDivider()
            Title(c.row.name)
            Text("${c.row.quantity} × ${c.row.price} ${d.currency.shortSymbol} • ${c.row.unit} • بونص ${c.row.freePieces}")
            Text("الخصم ${num(c.lineDiscount + c.share)} • صافي السطر ${num(c.net)} • الحبة ${yer(c.netPiece * bill.rate)}")
        }
    }
}

@Composable
fun BulkPrices(list: List<ProductWithDetails>, initial: YerRoundingMode, close: () -> Unit,
               save: (Map<String, Double?>) -> Unit) {
    var percent by remember { mutableStateOf("") }
    var reduce by remember { mutableStateOf(false) }
    var rounding by remember { mutableStateOf(initial) }
    Sheet("تعديل أسعار البيع", close) {
        Text("يشمل الوحدات المسعّرة فقط ضمن النتائج الحالية")
        Row {
            FilterChip(!reduce, { reduce = false }, { Text("زيادة") })
            FilterChip(reduce, { reduce = true }, { Text("خفض") })
        }
        Field("النسبة %", percent, true) { percent = it }
        Row {
            YerRoundingMode.entries.forEach { m ->
                FilterChip(rounding == m, { rounding = m }, { Text(if (m.step == 0) "بلا تقريب" else "أقرب ${m.step}") })
            }
        }
        val changes = mutableMapOf<String, Double?>()
        if (percent.amount() in 0.0..10000.0) list.forEach { p ->
            for (u in p.units) {
                val price = u.manualSellingPrice ?: continue
                val raw = price * (1 + percent.amount() / (if (reduce) -100 else 100))
                val next = if (rounding.step == 0) kotlin.math.round(raw * 100) / 100 else
                    PricingEngine.applyYerRounding(raw, rounding)
                if (next != price && next > 0) {
                    changes[u.id] = next
                    Text("${p.product.name} • ${u.unitName}\n${yer(price)}  إلى  ${yer(next)}")
                }
            }
        }
        Button({ save(changes); close() }, enabled = changes.isNotEmpty()) { Text("اعتماد ${changes.size} تعديلات") }
    }
}
