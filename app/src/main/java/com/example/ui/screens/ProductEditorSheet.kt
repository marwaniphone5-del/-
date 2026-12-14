package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.SeedData
import com.example.domain.AppSettings
import com.example.domain.PricingEngine
import com.example.domain.Product
import com.example.domain.latinDigits
import com.example.domain.ProductUnit
import com.example.domain.ProductWithDetails
import com.example.domain.Supplier
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.ProductThumbnail
import com.example.ui.theme.AppBackground
import com.example.ui.theme.CardSurface
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DividerSubtle
import com.example.ui.theme.EmeraldPrice
import com.example.ui.theme.EmeraldPriceDark
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.SubtleSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import java.util.UUID

private data class EditableUnitRow(
    val id: String = UUID.randomUUID().toString(),
    val unitName: String = "حبة",
    val piecesPerUnit: String = "1",
    val purchasePrice: String = "",
    val manualSellingPrice: String = ""
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductEditorDialog(
    initialProduct: ProductWithDetails?,
    suppliers: List<Supplier>,
    existingCategories: List<String>,
    settings: AppSettings,
    onDismiss: () -> Unit,
    onSave: (Product, List<ProductUnit>) -> Unit
) {
    val isEditing = initialProduct != null
    var name by remember { mutableStateOf(initialProduct?.product?.name ?: "") }
    var category by remember { mutableStateOf(initialProduct?.product?.category ?: "شامبو") }
    var selectedSupplierId by remember {
        mutableStateOf(
            initialProduct?.product?.supplierId?.takeIf { id -> suppliers.any { it.id == id } }
                ?: suppliers.firstOrNull()?.id
                ?: ""
        )
    }
    var barcode by remember { mutableStateOf(initialProduct?.product?.barcode ?: "") }
    var imageUri by remember { mutableStateOf(initialProduct?.product?.imageUri ?: SeedData.IMG_SHAMPOO) }
    var notes by remember { mutableStateOf(initialProduct?.product?.notes ?: "") }
    var supplierMenuExpanded by remember { mutableStateOf(false) }
    var showBarcodeScanner by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val unitRows = remember {
        mutableStateListOf<EditableUnitRow>().apply {
            val initialUnits = initialProduct?.units.orEmpty()
            if (initialUnits.isEmpty()) {
                add(EditableUnitRow(unitName = "حبة", piecesPerUnit = "1"))
            } else {
                initialUnits.forEach { u ->
                    add(
                        EditableUnitRow(
                            id = u.id,
                            unitName = u.unitName,
                            piecesPerUnit = u.piecesPerUnit.toString(),
                            purchasePrice = u.purchasePrice.toString(),
                            manualSellingPrice = u.manualSellingPrice?.let {
                                it.toString()
                            } ?: ""
                        )
                    )
                }
            }
        }
    }

    val selectedSupplier = suppliers.firstOrNull { it.id == selectedSupplierId }
    val presetCategories = remember(existingCategories) {
        (listOf("شامبو", "عطور", "كريمات", "عناية") + existingCategories).distinct()
    }

    // Zero-permission Android Photo Picker (Google Play policy compliant!)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            imageUri = uri.toString()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 24.dp),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = AppBackground
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(NavyPrimary)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isEditing) "تعديل بيانات المنتج" else "إضافة منتج جديد",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "إغلاق",
                            tint = Color.White
                        )
                    }
                }

                // Form body
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Product Basic Info Card
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CardSurface,
                        border = BorderStroke(1.dp, DividerSubtle)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = name,
                                onValueChange = {
                                    name = it
                                    validationError = null
                                },
                                label = { Text("اسم المنتج *") },
                                placeholder = { Text("مثال: شامبو بانتين انسيابي") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("product_name_input")
                            )

                            // Category chips + input
                            Text(
                                text = "التصنيف:",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(presetCategories) { cat ->
                                    FilterChip(
                                        selected = category == cat,
                                        onClick = { category = cat },
                                        label = { Text(cat) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = NavyPrimary,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = category,
                                onValueChange = { category = it },
                                label = { Text("أو اكتب تصنيفاً مخصصاً") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            // Supplier Dropdown
                            ExposedDropdownMenuBox(
                                expanded = supplierMenuExpanded,
                                onExpandedChange = { supplierMenuExpanded = !supplierMenuExpanded }
                            ) {
                                OutlinedTextField(
                                    value = selectedSupplier?.let {
                                        "${it.name} (${it.defaultCurrency.shortSymbol} • خصم ${PricingEngine.formatPercent(it.invoiceDiscountPercent)} • ربح ${PricingEngine.formatPercent(it.defaultProfitMarginPercent)})"
                                    } ?: "اختر التاجر",
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("التاجر / المورد *") },
                                    trailingIcon = {
                                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = supplierMenuExpanded)
                                    },
                                    modifier = Modifier
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                        .fillMaxWidth()
                                )
                                ExposedDropdownMenu(
                                    expanded = supplierMenuExpanded,
                                    onDismissRequest = { supplierMenuExpanded = false }
                                ) {
                                    suppliers.forEach { sup ->
                                        DropdownMenuItem(
                                            text = {
                                                Text("${sup.name} (${sup.defaultCurrency.badgeLabel})")
                                            },
                                            onClick = {
                                                selectedSupplierId = sup.id
                                                supplierMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            // Barcode field with camera scanner
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = barcode,
                                    onValueChange = { barcode = it },
                                    label = { Text("الباركودات بفاصلة أو مسافة") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    onClick = { showBarcodeScanner = true },
                                    shape = RoundedCornerShape(12.dp),
                                    color = NavyPrimary,
                                    modifier = Modifier.size(54.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.QrCodeScanner,
                                            contentDescription = "مسح باركود المنتج",
                                            tint = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Photo Picker & URL Card
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CardSurface,
                        border = BorderStroke(1.dp, DividerSubtle)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "صورة المنتج",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ProductThumbnail(
                                    imageUri = imageUri,
                                    productName = name.ifBlank { "معاينة الصورة" },
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                                OutlinedButton(
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PhotoLibrary,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("اختيار صورة من الجهاز")
                                }
                            }
                            OutlinedTextField(
                                value = if (imageUri.startsWith("drawable:")) "" else imageUri,
                                onValueChange = { imageUri = it },
                                label = { Text("أو أدخل رابط صورة (URL)") },
                                placeholder = { Text("https://...") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    // Multi-Units & Pricing Card
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CardSurface,
                        border = BorderStroke(1.dp, DividerSubtle)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = "الوحدات والأحجام والأسعار",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "أدخل سعر الشراء بعملة التاجر (${selectedSupplier?.defaultCurrency?.badgeLabel ?: "YER"})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        unitRows.add(EditableUnitRow(unitName = "كرتون (24 حبة)", piecesPerUnit = "24"))
                                    },
                                    modifier = Modifier.testTag("add_unit_row_button")
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("وحدة")
                                }
                            }

                            unitRows.forEachIndexed { index, row ->
                                val parsedPurchase = row.purchasePrice.toDoubleOrNull() ?: 0.0
                                val parsedPieces = row.piecesPerUnit.toIntOrNull()?.coerceAtLeast(1) ?: 1
                                val parsedManual = row.manualSellingPrice.toDoubleOrNull()?.takeIf { it > 0.0 }

                                val previewPricing = if (parsedPurchase > 0.0) {
                                    PricingEngine.computeUnitPricing(
                                        unit = ProductUnit(
                                            id = row.id,
                                            unitName = row.unitName,
                                            piecesPerUnit = parsedPieces,
                                            purchasePrice = parsedPurchase,
                                            manualSellingPrice = parsedManual
                                        ),
                                        supplier = selectedSupplier,
                                        settings = settings
                                    )
                                } else null

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = SubtleSurface,
                                    border = BorderStroke(1.dp, DividerSubtle)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "وحدة #${index + 1}",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = NavyPrimary,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (unitRows.size > 1) {
                                                IconButton(
                                                    onClick = { unitRows.removeAt(index) },
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Delete,
                                                        contentDescription = "حذف الوحدة",
                                                        tint = DangerRed,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }

                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedTextField(
                                                value = row.unitName,
                                                onValueChange = { unitRows[index] = row.copy(unitName = it) },
                                                label = { Text("الوحدة / الحجم") },
                                                placeholder = { Text("حبة / درزن / كرتون") },
                                                singleLine = true,
                                                modifier = Modifier.weight(1.4f)
                                            )
                                            OutlinedTextField(
                                                value = row.piecesPerUnit,
                                                onValueChange = { valClean ->
                                                    if (valClean.all { it.isDigit() }) {
                                                        unitRows[index] = row.copy(piecesPerUnit = valClean)
                                                    }
                                                },
                                                label = { Text("الحبات") },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                modifier = Modifier.weight(0.7f)
                                            )
                                        }

                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedTextField(
                                                value = row.purchasePrice,
                                                onValueChange = {
                                                    unitRows[index] = row.copy(purchasePrice = it.latinDigits())
                                                    validationError = null
                                                },
                                                label = {
                                                    Text("سعر الشراء (${selectedSupplier?.defaultCurrency?.shortSymbol ?: "ر.ي"})")
                                                },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("unit_purchase_input_$index")
                                            )
                                            OutlinedTextField(
                                                value = row.manualSellingPrice,
                                                onValueChange = { unitRows[index] = row.copy(manualSellingPrice = it.latinDigits()) },
                                                label = { Text("بيع (ر.ي)") },
                                                placeholder = { Text("غير محدد") },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                modifier = Modifier.weight(1f)
                                            )
                                        }

                                        // Auto-calculate single piece unit from bulk carton/dozen!
                                        if (parsedPieces > 1 && parsedPurchase > 0.0) {
                                            val piecePrice = parsedPurchase / parsedPieces.toDouble()
                                            OutlinedButton(
                                                onClick = {
                                                    val formattedPiece = PricingEngine.formatNumber(piecePrice, true).replace(",", "")
                                                    val existingPieceIdx = unitRows.indexOfFirst {
                                                        (it.piecesPerUnit.toIntOrNull() ?: 1) == 1
                                                    }
                                                    if (existingPieceIdx >= 0) {
                                                        unitRows[existingPieceIdx] = unitRows[existingPieceIdx].copy(
                                                            purchasePrice = formattedPiece
                                                        )
                                                    } else {
                                                        unitRows.add(
                                                            0,
                                                            EditableUnitRow(
                                                                unitName = "حبة (مفرد)",
                                                                piecesPerUnit = "1",
                                                                purchasePrice = formattedPiece
                                                            )
                                                        )
                                                    }
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Calculate,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "حساب سعر الحبة تلقائياً (${PricingEngine.formatNumber(piecePrice, true)} ${selectedSupplier?.defaultCurrency?.shortSymbol ?: ""})",
                                                    style = MaterialTheme.typography.labelMedium
                                                )
                                            }
                                        }

                                        // Live Calculation Preview
                                        if (previewPricing != null) {
                                            Surface(
                                                color = EmeraldSurface,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = "صافي التكلفة: ${PricingEngine.formatMoney(previewPricing.netCostDisplay, settings.activeCurrency)}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = NavyPrimary
                                                    )
                                                    Text(
                                                        text = if (parsedManual == null) "لم يُحدّد سعر البيع" else "سعر البيع ${PricingEngine.formatMoney(parsedManual, settings.activeCurrency)}",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = EmeraldPriceDark,
                                                        fontWeight = FontWeight.ExtraBold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (validationError != null) {
                        Text(
                            text = validationError!!,
                            color = DangerRed,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Bottom Save Bar
                HorizontalDivider(color = DividerSubtle)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CardSurface)
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(0.4f)
                            .height(50.dp)
                    ) {
                        Text("إلغاء")
                    }
                    Button(
                        onClick = {
                            val cleanName = name.trim()
                            if (cleanName.isEmpty()) {
                                validationError = "يرجى إدخال اسم المنتج"
                                return@Button
                            }
                            if (selectedSupplierId.isBlank()) {
                                validationError = "يرجى اختيار التاجر أولاً"
                                return@Button
                            }
                            if (unitRows.any { row ->
                                val price = row.purchasePrice.toDoubleOrNull()
                                val sale = row.manualSellingPrice.toDoubleOrNull()
                                price == null || !price.isFinite() || price <= 0 ||
                                    (row.piecesPerUnit.toIntOrNull() ?: 0) !in 1..1000000 ||
                                    (row.manualSellingPrice.isNotBlank() && (sale == null || !sale.isFinite() || sale <= 0))
                            }) {
                                validationError = "راجع عدد الحبات وأسعار الوحدات، واترك البيع فارغاً إن لم تحدده"
                                return@Button
                            }
                            val builtUnits = unitRows.mapIndexedNotNull { idx, r ->
                                val price = r.purchasePrice.toDoubleOrNull()
                                if (price != null && price > 0.0) {
                                    ProductUnit(
                                        id = r.id,
                                        productId = initialProduct?.product?.id ?: "",
                                        storeId = settings.storeId,
                                        unitName = r.unitName.trim().ifEmpty { "حبة" },
                                        piecesPerUnit = r.piecesPerUnit.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                                        purchasePrice = price,
                                        manualSellingPrice = r.manualSellingPrice.toDoubleOrNull()?.takeIf { it > 0.0 },
                                        sortOrder = idx
                                    )
                                } else null
                            }
                            if (builtUnits.isEmpty()) {
                                validationError = "يرجى إدخال سعر شراء صحيح لوحدة واحدة على الأقل"
                                return@Button
                            }

                            val productId = initialProduct?.product?.id ?: UUID.randomUUID().toString()
                            val product = Product(
                                id = productId,
                                storeId = settings.storeId,
                                name = cleanName,
                                category = category.trim().ifEmpty { "عام" },
                                supplierId = selectedSupplierId,
                                barcode = barcode.trim(),
                                imageUri = imageUri.trim(),
                                notes = notes.trim()
                            )
                            onSave(product, builtUnits.map { it.copy(productId = productId) })
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrice),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(0.6f)
                            .height(50.dp)
                            .testTag("save_product_button")
                    ) {
                        Text(
                            text = if (isEditing) "حفظ التعديلات" else "إضافة للكتالوج",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    if (showBarcodeScanner) {
        BarcodeScannerDialog(
            onDismiss = { showBarcodeScanner = false },
            onBarcodeDetected = { scanned ->
                barcode = (barcode + " " + scanned).trim()
                showBarcodeScanner = false
            }
        )
    }
}
