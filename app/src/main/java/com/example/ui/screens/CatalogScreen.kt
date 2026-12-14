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

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

fun yer(value: Double) = num(value) + " ر.ي"

@Composable
fun Title(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, color = NavyPrimary, fontWeight = FontWeight.Bold)
}

@Composable
fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(18.dp), color = CardSurface, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp), content = content)
    }
}

@Composable
fun Field(label: String, value: String, numeric: Boolean = false, modifier: Modifier = Modifier,
          update: (String) -> Unit) {
    OutlinedTextField(value, { update(if (numeric) it.latinDigits() else it) }, modifier.fillMaxWidth(),
        label = { Text(label) }, singleLine = true, shape = RoundedCornerShape(12.dp),
        keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.Decimal else KeyboardType.Text))
}

@Composable
fun Sheet(title: String, close: () -> Unit, body: @Composable ColumnScope.() -> Unit) {
    Dialog(close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.BottomCenter) {
            Surface(shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp), color = CardSurface) {
                Column(Modifier.fillMaxWidth().fillMaxHeight(.82f).padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { Title(title) }
                        IconButton(onClick = close) { Icon(Icons.Default.Close, "إغلاق") }
                    }
                    Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding(),
                        verticalArrangement = Arrangement.spacedBy(10.dp), content = body)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CatalogScreen(state: TaseerahUiState, vm: TaseerahViewModel, onOpenBarcodeScanner: () -> Unit,
                  onAddProductClick: () -> Unit, onEditProductClick: (ProductWithDetails) -> Unit) {
    val context = LocalContext.current
    val owner = state.role == UserRole.OWNER
    val query by vm.query.collectAsState()
    val supplier by vm.selectedSupplier.collectAsState()
    val vendor = state.suppliers.find { it.id == supplier }
    var category by remember(supplier) { mutableStateOf<String?>(null) }
    var mode by remember(supplier) { mutableStateOf("") }
    var details by remember { mutableStateOf<String?>(null) }
    var archive by remember { mutableStateOf(false) }
    var bulk by remember { mutableStateOf(false) }
    val undo by vm.undo.collectAsState()
    val prefs = remember(state.role, state.sync.owner) { context.getSharedPreferences("browse_${state.role}_${state.sync.owner}", 0) }
    var stars by remember(prefs) { mutableStateOf(prefs.getStringSet("stars", emptySet()).orEmpty().toSet()) }
    var recent by remember(prefs) { mutableStateOf(prefs.getString("history", "").orEmpty().lines().filter(String::isNotBlank)) }
    fun record() {
        if (query.isBlank()) return
        recent = (listOf(query.trim()) + recent).distinct().take(6)
        prefs.edit().putString("history", recent.joinToString("\n")).apply()
    }
    val home = supplier == null && category == null && mode.isEmpty() && query.isBlank()
    fun reset() {
        mode = ""
        vm.query.value = ""
        category = null
        vm.selectedSupplier.value = null
    }
    BackHandler(!home) {
        when {
            query.isNotBlank() -> { record(); vm.query.value = "" }
            category != null -> category = null
            else -> reset()
        }
    }
    val counts = remember(state.allProducts) {
        state.allProducts.groupingBy { it.product.category }.eachCount()
    }
    val group = remember(state.allProducts, state.offers, supplier) {
        if (supplier == null) state.allProducts else state.allProducts.filter { p ->
            p.product.supplierId == supplier || state.offers[p.product.id].orEmpty().any { it.bill.supplierId == supplier }
        }
    }
    val term = query.normalized()
    val barcode = query.latinDigits().trim()
    val list = if (home) emptyList() else group.filter { p ->
        val item = p.product
        val offers = state.offers[item.id].orEmpty()
        (category == null || item.category == category) &&
            (mode != "المفضلة" || item.id in stars) &&
            (mode != "مقارنة التجار" || offers.any { it.bill.supplierId != offers.first().bill.supplierId }) &&
            (mode != "تنبيهات الأسعار" || state.offers[item.id].orEmpty().let { history ->
                val last = history.firstOrNull()
                val prior = history.drop(1).find { it.bill.supplierId == last?.bill?.supplierId }
                last != null && ((prior != null && movement(prior.yer, last.yer) != Movement.SAME) ||
                    p.units.any { u -> u.manualSellingPrice?.let { it <= last.unitYer(u) } == true })
            }) &&
            (query.isBlank() || item.name.normalized().contains(term) ||
                item.barcode.codes().any { it.contains(barcode) } ||
                item.category.normalized().contains(term))
    }
    val scroll = rememberLazyListState()
    LaunchedEffect(query, category, mode, supplier) { scroll.scrollToItem(0) }
    Column(Modifier.fillMaxSize().background(AppBackground).padding(horizontal = 16.dp)) {
        OutlinedTextField(query, { vm.query.value = it },
            Modifier.fillMaxWidth().padding(vertical = 10.dp).testTag("catalog_search_input"),
            leadingIcon = { Icon(Icons.Default.Search, null) },
            placeholder = { Text("اسم المنتج أو الباركود") },
            trailingIcon = {
                IconButton(onClick = onOpenBarcodeScanner, modifier = Modifier.testTag("barcode_scan_button")) {
                    Icon(Icons.Default.QrCodeScanner, "مسح الباركود")
                }
            }, singleLine = true, shape = RoundedCornerShape(16.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { record() }))
        LazyColumn(state = scroll, verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 32.dp)) {
            if (!owner && state.sync.owner.isNotEmpty()) item {
                Text(state.sync.status + if (state.sync.updated > 0) " • آخر تحديث " +
                    java.text.DateFormat.getDateTimeInstance().format(java.util.Date(state.sync.updated)) else "")
            }
            if (home) {
                if (owner) item {
                    Panel {
                        Title("التجار والموردون")
                        state.suppliers.forEach { s ->
                            Row(Modifier.fillMaxWidth().clickable { vm.filterBySupplier(s.id) }.padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Store, null, tint = EmeraldPriceDark)
                                Text(s.name, Modifier.weight(1f).padding(horizontal = 12.dp))
                                Icon(Icons.Default.ChevronLeft, null, tint = TextMuted)
                            }
                        }
                        if (state.suppliers.isEmpty()) TextButton({ vm.selectTab(AppTab.SUPPLIERS) }) { Text("إضافة تاجر") }
                    }
                }
                if (!owner && state.allProducts.isEmpty() && state.sync.owner.isBlank()) item {
                    Text("القائمة فارغة. افتح وضع المالك لإضافة تاجر ومنتجات أو اربط جهاز البائع.", color = TextMuted)
                }
                item { Title("الأقسام") }
                items(state.categories.chunked(2)) { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { name ->
                            Surface(onClick = { category = name }, modifier = Modifier.weight(1f).testTag("category_$name"),
                                color = CardSurface, shape = RoundedCornerShape(16.dp)) {
                                Column(Modifier.padding(16.dp)) {
                                    Title(name)
                                    Text("${counts[name] ?: 0} منتج", color = TextMuted)
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val options = if (owner) listOf("كل المنتجات","المفضلة","مقارنة التجار","تنبيهات الأسعار")
                            else listOf("كل المنتجات","المفضلة")
                        options.forEach { AssistChip(onClick = { mode = it }, label = { Text(it) }) }
                        if (owner) {
                            AssistChip(onClick = onAddProductClick, label = { Text("إضافة منتج") })
                            AssistChip(onClick = { archive = true }, label = { Text("أرشيف الفواتير") })
                        }
                    }
                }
                if (recent.isNotEmpty()) item {
                    Title("آخر عمليات البحث")
                    FlowRow { recent.forEach { term -> TextButton({ vm.query.value = term }) { Text(term) } } }
                }
            } else {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { record(); reset() }) { Text("الرئيسية") }
                        Text(listOfNotNull(vendor?.name, category, mode.takeIf { it.isNotBlank() }).joinToString(" / "),
                            Modifier.weight(1f), fontWeight = FontWeight.Bold)
                        Text("${list.size} منتج")
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (vendor != null) {
                            AssistChip(onClick = { archive = true }, label = { Text("فواتير التاجر") })
                            group.map { it.product.category }.distinct().forEach {
                                FilterChip(category == it, { category = if (category == it) null else it }, { Text(it) })
                            }
                        }
                        if (owner && list.isNotEmpty()) AssistChip({ bulk = true }, { Text("تعديل أسعار البيع") })
                    }
                    if (list.isEmpty()) Text("لا توجد منتجات مطابقة", color = TextMuted)
                }
                items(list, key = { it.product.id }) { p ->
                    val id = p.product.id
                    val history = state.offers[id].orEmpty()
                    val offer = history.firstOrNull { supplier == null || it.bill.supplierId == supplier }
                    Surface(onClick = { record(); details = id }, color = CardSurface, shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth().testTag("product_card_$id")) {
                        Column(Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ProductThumbnail(p.product.imageUri, p.product.name, Modifier.size(52.dp))
                                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                                    Title(p.product.name)
                                    if (owner) Text(offer?.bill?.supplierName ?: p.supplier?.name.orEmpty(), color = TextMuted)
                                }
                                IconButton({
                                    stars = if (id in stars) stars - id else stars + id
                                    prefs.edit().putStringSet("stars", stars).apply()
                                }) { Icon(if (id in stars) Icons.Default.Star else Icons.Default.StarBorder,
                                    "المفضلة", tint = if (id in stars) AmberBest else TextMuted) }
                            }
                            p.units.forEach { u ->
                                Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(u.unitName, Modifier.weight(1f))
                                    val price = if (owner) history.priceFor(u, supplier) else u.manualSellingPrice
                                    Text(price?.let(::yer) ?: if (owner) "تكلفة غير محددة" else "لم يُحدَّد سعر البيع",
                                        color = EmeraldPriceDark, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (owner && mode == "مقارنة التجار") Compare(history, state.settings)
                            if (owner && mode == "تنبيهات الأسعار" && offer != null) {
                                val prior = history.drop(1).find { it.bill.supplierId == offer.bill.supplierId }
                                if (prior != null) Text("تكلفة الحبة من ${yer(prior.yer)} إلى ${yer(offer.yer)}")
                                if (p.units.any { (it.manualSellingPrice ?: Double.MAX_VALUE) <= offer.unitYer(it) })
                                    Text("سعر البيع لا يتجاوز التكلفة", color = DangerRed)
                            }
                        }
                    }
                }
            }
            if (owner && undo.isNotEmpty()) item { OutlinedButton({ vm.setSales(undo, true) }) { Text("تراجع عن آخر تعديل بيع") } }
        }
    }
    if (archive && owner) Archive(state.bills.filter { !it.opening && (supplier == null || it.supplierId == supplier) }) { archive = false }
    if (bulk && owner) BulkPrices(list, state.settings.yerRounding, { bulk = false }) { vm.setSales(it) }
    state.allProducts.find { it.product.id == details }?.let { p ->
        ProductDetails(p, state, supplier, { details = null }, { details = null; onEditProductClick(p) },
            { details = null; vm.deleteProduct(p.product.id) }, { vm.setSales(it); details = null })
    }
}
