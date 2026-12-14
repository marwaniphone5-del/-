package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.domain.AppSettings
import com.example.domain.PricingEngine
import com.example.domain.ProductUnit
import com.example.domain.ScannedInvoiceItem
import com.example.domain.Supplier
import com.example.ui.InvoiceScanState
import com.example.ui.TaseerahUiState
import com.example.ui.theme.AppBackground
import com.example.ui.theme.CardSurface
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerSurface
import com.example.ui.theme.DividerSubtle
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldPrice
import com.example.ui.theme.EmeraldPriceDark
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.NavyContainer
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.SubtleSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceScannerScreen(
    uiState: TaseerahUiState,
    onSelectSupplier: (String) -> Unit,
    onScanBitmap: (Bitmap) -> Unit,
    onUpdateScannedItem: (ScannedInvoiceItem) -> Unit,
    onRemoveScannedItem: (String) -> Unit,
    onAddManualRow: () -> Unit,
    onCommitItems: () -> Unit,
    onResetScanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var supplierMenuExpanded by remember { mutableStateOf(false) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var decodeError by remember { mutableStateOf<String?>(null) }

    val selectedSupplier = uiState.suppliers.firstOrNull {
        it.id == uiState.selectedInvoiceSupplierId
    } ?: uiState.suppliers.firstOrNull()

    fun processImageUri(uri: Uri) {
        decodeError = null
        scope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                decodeBitmapFromUri(context, uri)
            }
            if (bitmap != null) {
                previewBitmap = bitmap
                onScanBitmap(bitmap)
            } else {
                decodeError = "تعذر قراءة الصورة المختارة، يرجى المحاولة بصورة أخرى."
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            processImageUri(uri)
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            processImageUri(uri)
        }
    }

    fun launchCameraCapture() {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, "invoice_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        pendingCameraUri = uri
        takePictureLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            decodeError = "تم رفض إذن الكاميرا. يمكنك اختيار صورة الفاتورة من الاستوديو بدلاً من ذلك."
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(AppBackground),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Intro
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = NavyContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = NavyPrimary,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = "الذكاء الاصطناعي",
                                tint = EmeraldPrice,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "قارئ الفواتير بالذكاء الاصطناعي",
                            style = MaterialTheme.typography.titleMedium,
                            color = NavyPrimary,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "اختر التاجر ثم صوّر أو ارفع فاتورة المورد لاستخراج الأصناف وحساب أسعار البيع تلقائياً.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                    }
                }
            }
        }

        // Step 1: Select Supplier
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CardSurface,
                border = BorderStroke(1.dp, DividerSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "1. اختر التاجر / المورد",
                        style = MaterialTheme.typography.titleSmall,
                        color = NavyPrimary,
                        fontWeight = FontWeight.Bold
                    )

                    ExposedDropdownMenuBox(
                        expanded = supplierMenuExpanded,
                        onExpandedChange = { supplierMenuExpanded = !supplierMenuExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedSupplier?.let {
                                "${it.name} (${it.defaultCurrency.badgeLabel})"
                            } ?: "لا يوجد تجار — أضف تاجراً أولاً",
                            onValueChange = {},
                            readOnly = true,
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = supplierMenuExpanded)
                            },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .testTag("invoice_supplier_selector")
                        )
                        ExposedDropdownMenu(
                            expanded = supplierMenuExpanded,
                            onDismissRequest = { supplierMenuExpanded = false }
                        ) {
                            uiState.suppliers.forEach { sup ->
                                DropdownMenuItem(
                                    text = {
                                        Text("${sup.name} • ${sup.defaultCurrency.shortSymbol} • خصم ${PricingEngine.formatPercent(sup.invoiceDiscountPercent)}")
                                    },
                                    onClick = {
                                        onSelectSupplier(sup.id)
                                        supplierMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    selectedSupplier?.let { sup ->
                        Surface(
                            color = SubtleSurface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "سيتم تطبيق منهجية التاجر تلقائياً: عملة ${sup.defaultCurrency.badgeLabel} • خصم فاتورة ${PricingEngine.formatPercent(sup.invoiceDiscountPercent)} • هامش ربح ${PricingEngine.formatPercent(sup.defaultProfitMarginPercent)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        }

        // Step 2: Capture or Upload Invoice Photo
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CardSurface,
                border = BorderStroke(1.dp, DividerSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "2. التقاط أو رفع صورة الفاتورة",
                        style = MaterialTheme.typography.titleSmall,
                        color = NavyPrimary,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    launchCameraCapture()
                                } else {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            enabled = selectedSupplier != null && uiState.invoiceScanState !is InvoiceScanState.Scanning,
                            colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("capture_invoice_camera_button")
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("تصوير الفاتورة", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = selectedSupplier != null && uiState.invoiceScanState !is InvoiceScanState.Scanning,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("pick_invoice_gallery_button")
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("من الاستوديو", fontWeight = FontWeight.Bold)
                        }
                    }

                    previewBitmap?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "معاينة صورة الفاتورة",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                    }

                    decodeError?.let { msg ->
                        Text(
                            text = msg,
                            color = DangerRed,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Step 3: Scanning / Error / Review Table
        when (val scanState = uiState.invoiceScanState) {
            is InvoiceScanState.Idle -> {
                // Clean hint card
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SubtleSurface,
                        border = BorderStroke(1.dp, DividerSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "بعد رفع الصورة، سيقوم الذكاء الاصطناعي باستخراج قائمة الأصناف والأسعار في جدول قابل للتعديل والمراجعة قبل إضافتها إلى الكتالوج.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }

            is InvoiceScanState.Scanning -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = CardSurface,
                        border = BorderStroke(1.dp, DividerSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = EmeraldPrice)
                            Text(
                                text = "جاري تحليل الفاتورة واستخراج الأصناف...",
                                style = MaterialTheme.typography.titleMedium,
                                color = NavyPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "يتم تطبيق عملة التاجر والخصومات وحساب أسعار البيع تلقائياً",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            is InvoiceScanState.Error -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = DangerSurface,
                        border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ErrorOutline,
                                contentDescription = "خطأ",
                                tint = DangerRed,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = scanState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = DangerRed,
                                textAlign = TextAlign.Center,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                previewBitmap?.let { bmp ->
                                    Button(
                                        onClick = { onScanBitmap(bmp) },
                                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("إعادة المحاولة")
                                    }
                                }
                                OutlinedButton(onClick = onResetScanner) {
                                    Text("إغلاق")
                                }
                            }
                        }
                    }
                }
            }

            is InvoiceScanState.Review -> {
                val activeSup = uiState.suppliers.firstOrNull { it.id == scanState.supplierId } ?: selectedSupplier

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "3. جدول مراجعة الأصناف (${scanState.items.count { it.selected }} محدد)",
                            style = MaterialTheme.typography.titleMedium,
                            color = NavyPrimary,
                            fontWeight = FontWeight.ExtraBold
                        )
                        OutlinedButton(
                            onClick = onAddManualRow,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("سطر جديد")
                        }
                    }
                }

                items(scanState.items, key = { it.id }) { item ->
                    ScannedItemReviewCard(
                        item = item,
                        supplier = activeSup,
                        settings = uiState.settings,
                        onUpdate = onUpdateScannedItem,
                        onDelete = { onRemoveScannedItem(item.id) }
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                previewBitmap = null
                                onResetScanner()
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(0.35f)
                                .height(54.dp)
                        ) {
                            Text("إلغاء")
                        }
                        Button(
                            onClick = onCommitItems,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrice),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(0.65f)
                                .height(54.dp)
                                .testTag("commit_invoice_items_button")
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "اعتماد وإضافة للكتالوج",
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun ScannedItemReviewCard(
    item: ScannedInvoiceItem,
    supplier: Supplier?,
    settings: AppSettings,
    onUpdate: (ScannedInvoiceItem) -> Unit,
    onDelete: () -> Unit
) {
    val computed = remember(item.purchasePrice, item.piecesPerUnit, item.manualSellingPrice, supplier, settings) {
        PricingEngine.computeUnitPricing(
            unit = ProductUnit(
                id = item.id,
                unitName = item.unitName,
                piecesPerUnit = item.piecesPerUnit,
                purchasePrice = item.purchasePrice,
                manualSellingPrice = item.manualSellingPrice
            ),
            supplier = supplier,
            settings = settings
        )
    }

    var priceText by remember(item.id, item.purchasePrice) {
        mutableStateOf(
            if (item.purchasePrice > 0.0) {
                PricingEngine.formatNumber(item.purchasePrice, true).replace(",", "")
            } else ""
        )
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CardSurface,
        border = BorderStroke(
            1.dp,
            if (item.selected) EmeraldBorder else DividerSubtle
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = item.selected,
                        onCheckedChange = { checked -> onUpdate(item.copy(selected = checked)) },
                        colors = CheckboxDefaults.colors(checkedColor = EmeraldPrice)
                    )
                    Text(
                        text = if (item.selected) "سيتم إضافته للكتالوج" else "مستبعد",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (item.selected) EmeraldPriceDark else TextMuted,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "حذف السطر", tint = DangerRed)
                }
            }

            OutlinedTextField(
                value = item.name,
                onValueChange = { onUpdate(item.copy(name = it)) },
                label = { Text("اسم الصنف") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = item.unitName,
                    onValueChange = { onUpdate(item.copy(unitName = it)) },
                    label = { Text("الحجم / الوحدة") },
                    singleLine = true,
                    modifier = Modifier.weight(1.2f)
                )
                OutlinedTextField(
                    value = item.category,
                    onValueChange = { onUpdate(item.copy(category = it)) },
                    label = { Text("التصنيف") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { raw ->
                        priceText = raw
                        val parsed = raw.toDoubleOrNull()
                        if (parsed != null && parsed >= 0.0) {
                            onUpdate(item.copy(purchasePrice = parsed))
                        }
                    },
                    label = { Text("الشراء (${supplier?.defaultCurrency?.shortSymbol ?: "ر.ي"})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1.2f)
                )
                OutlinedTextField(
                    value = item.quantity.toString(),
                    onValueChange = { raw ->
                        val q = raw.toIntOrNull()?.coerceAtLeast(1) ?: 1
                        onUpdate(item.copy(quantity = q))
                    },
                    label = { Text("العدد") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(0.7f)
                )
                OutlinedTextField(
                    value = item.piecesPerUnit.toString(),
                    onValueChange = { raw ->
                        val p = raw.toIntOrNull()?.coerceAtLeast(1) ?: 1
                        onUpdate(item.copy(piecesPerUnit = p))
                    },
                    label = { Text("حبات/وحدة") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(0.8f)
                )
            }

            HorizontalDivider(color = DividerSubtle)

            Surface(
                color = EmeraldSurface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "صافي التكلفة بعد الخصم",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                        Text(
                            text = PricingEngine.formatMoney(computed.netCostDisplay, settings.activeCurrency),
                            style = MaterialTheme.typography.labelLarge,
                            color = NavyPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "سعر البيع المقترح",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldPrice
                        )
                        Text(
                            text = PricingEngine.formatMoney(computed.finalSellingDisplay, settings.activeCurrency),
                            style = MaterialTheme.typography.titleMedium,
                            color = EmeraldPriceDark,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

private fun decodeBitmapFromUri(context: Context, uri: Uri): Bitmap? {
    return try {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        }
    } catch (_: Exception) {
        null
    }
}
