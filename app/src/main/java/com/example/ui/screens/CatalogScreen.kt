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
import com.example.ui.components.*
import com.example.R
import androidx.compose.ui.res.painterResource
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
    Surface(border = BorderStroke(1.dp, DividerSubtle), shape = RoundedCornerShape(18.dp), color = CardSurface, modifier = Modifier.fillMaxWidth()) {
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
    val prefs = remember { context.getSharedPreferences("browse_${state.role}_${state.sync.owner}", 0) }
    var stars by remember { mutableStateOf(prefs.getStringSet("stars", emptySet()).orEmpty().toSet()) }
    var recent by remember { mutableStateOf(prefs.getString("history", "").orEmpty().lines().filter(String::isNotBlank)) }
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
    val group = state.allProducts.filter { p ->
        supplier == null || p.product.supplierId == supplier || state.offers[p.product.id].orEmpty().any { it.bill.supplierId == supplier }
    }
    val list = if (home) emptyList() else group.filter { p ->
        val item = p.product
        val offers = state.offers[item.id].orEmpty().distinctBy { it.bill.supplierId }
        (category == null || item.category == category) &&
            (mode != "المفضلة" || item.id in stars) &&
            (mode != "مقارنة التجار" || offers.size > 1) &&
            (mode != "تنبيهات الأسعار" || state.offers[item.id].orEmpty().let { history ->
                val last = history.firstOrNull()
                val prior = history.drop(1).find { it.bill.supplierId == last?.bill?.supplierId }
                last != null && ((prior != null && movement(prior.yer, last.yer) != Movement.SAME) ||
                    p.units.any { u -> u.manualSellingPrice?.let { it <= last.unitYer(u) } == true })
            }) &&
            (query.isBlank() || item.name.normalized().contains(query.normalized()) ||
                item.barcode.codes().any { it.contains(query.latinDigits().trim()) } ||
                item.category.normalized().contains(query.normalized()))
    }
    val scroll = rememberLazyListState()
    LaunchedEffect(query, category, mode, supplier) { scroll.scrollToItem(0) }
    Column(Modifier.fillMaxSize().background(AppBackground)) {
        Box(Modifier.fillMaxWidth().background(NavyPrimary,
            RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)).padding(horizontal = 16.dp, vertical = 6.dp)) {
            OutlinedTextField(query, { vm.query.value = it },
                Modifier.fillMaxWidth().padding(vertical = 10.dp).testTag("catalog_search_input"),
                leadingIcon = { Icon(painterResource(R.drawable.ic_ts_search), null) },
                placeholder = { Text("اسم المنتج أو الباركود") },
                trailingIcon = {
                    IconButton(onClick = onOpenBarcodeScanner, modifier = Modifier.testTag("barcode_scan_button")) {
                        Icon(painterResource(R.drawable.ic_ts_scan_barcode), "مسح الباركود", tint = EmeraldPriceDark)
                    }
                }, singleLine = true, shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = CardSurface, unfocusedContainerColor = CardSurface,
                    unfocusedBorderColor = Color.Transparent, focusedBorderColor = Color(0xFF46E4BA)),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { record() }))
        }
        LazyColumn(modifier = Modifier.padding(horizontal = 16.dp), state = scroll, verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp)) {
            if (!owner && state.sync.owner.isNotEmpty()) item {
                Text(state.sync.status + if (state.sync.updated > 0) " • آخر تحديث " +
                    java.text.DateFormat.getDateTimeInstance().format(java.util.Date(state.sync.updated)) else "")
            }
            if (home) {
                if (owner) item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        Title("التجار والموردون")
                        TextButton({ vm.selectTab(AppTab.SUPPLIERS) }) { Text("عرض الكل") }
                    }
                    Panel {
                        state.suppliers.forEachIndexed { index, s ->
                            if (index > 0) HorizontalDivider(color = DividerSubtle)
                            Row(Modifier.fillMaxWidth().clickable { vm.filterBySupplier(s.id) }
                                .heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                                MerchantBadge(s.name, index)
                                Text(s.name, Modifier.weight(1f).padding(horizontal = 10.dp),
                                    fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                Icon(painterResource(R.drawable.ic_ts_chevron_left), null, tint = TextMuted)
                            }
                        }
                        if (state.suppliers.isEmpty()) TextButton({ vm.selectTab(AppTab.SUPPLIERS) }) { Text("إضافة تاجر") }
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        Title("الأقسام")
                        TextButton({ mode = "كل المنتجات" }) { Text("كل المنتجات") }
                    }
                }
                items(state.categories.chunked(2)) { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { name ->
                            val (art, bg) = categoryArt(name)
                            Surface(onClick = { category = name }, modifier = Modifier.weight(1f).testTag("category_$name"),
                                color = bg, shape = RoundedCornerShape(18.dp)) {
                                Row(Modifier.heightIn(min = 86.dp).padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Image(painterResource(art), null, Modifier.size(46.dp))
                                    Column(Modifier.weight(1f)) {
                                        Title(name)
                                        Text("${state.allProducts.count { it.product.category == name }} منتج",
                                            color = TextMuted, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val actions = listOf("المفضلة" to R.drawable.ic_ts_star,
                            "مقارنة التجار" to R.drawable.ic_ts_arrow_left_right,
                            "تنبيهات الأسعار" to R.drawable.ic_ts_bell)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            actions.take(if (owner) 3 else 1).forEach { (label, icon) ->
                                Surface(onClick = { mode = label }, modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(16.dp), color = CardSurface,
                                    border = BorderStroke(1.dp, DividerSubtle)) {
                                    Column(Modifier.padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(painterResource(icon), null, tint = EmeraldPriceDark)
                                        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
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
                if (!owner && state.allProducts.isNotEmpty()) item { Title("أسعار البيع") }
            }
            if (!home) {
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
            }
            if (!home || !owner) {
                items(if (home) state.allProducts else list, key = { "product_" + it.product.id }) { p ->
                    val id = p.product.id
                    val history = state.offers[id].orEmpty()
                    val offer = history.firstOrNull { supplier == null || it.bill.supplierId == supplier }
                    Surface(onClick = { record(); details = id }, border = BorderStroke(1.dp, DividerSubtle), color = CardSurface, shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth().testTag("product_card_$id")) {
                        Column(Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ProductThumbnail(p.product.imageUri, p.product.name, Modifier.size(62.dp), p.product.category)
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
                                        color = EmeraldPriceDark, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (owner && mode == "مقارنة التجار") Compare(history, state.settings)
                            if (owner && mode == "تنبيهات الأسعار" && offer != null) {
                                val prior = history.drop(1).find { it.bill.supplierId == offer.bill.supplierId }
                                if (prior != null && prior.yer != offer.yer) PriceChange(offer.yer > prior.yer, "تكلفة الحبة من ${yer(prior.yer)} إلى ${yer(offer.yer)}")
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
