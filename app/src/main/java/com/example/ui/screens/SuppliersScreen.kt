package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.CurrencyCode
import com.example.domain.PricingEngine
import com.example.domain.Supplier
import com.example.ui.TaseerahUiState
import com.example.domain.latinDigits
import com.example.ui.theme.AmberBest
import com.example.ui.theme.AmberSurface
import com.example.ui.theme.AppBackground
import com.example.ui.theme.CardSurface
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DividerSubtle
import com.example.ui.theme.EmeraldPrice
import com.example.ui.theme.EmeraldPriceDark
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.NavyContainer
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.SubtleSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.UUID

@Composable
fun SuppliersScreen(
    uiState: TaseerahUiState,
    onSaveSupplier: (Supplier) -> Unit,
    onDeleteSupplier: (String) -> Unit,
    onViewSupplierProducts: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var editingSupplier by remember { mutableStateOf<Supplier?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var supplierToDelete by remember { mutableStateOf<Supplier?>(null) }

    val productCountsBySupplier = remember(uiState.allProducts, uiState.offers) {
        uiState.allProducts.flatMap { p ->
            (uiState.offers[p.product.id].orEmpty().map { it.bill.supplierId } + p.product.supplierId).distinct()
        }.groupingBy { it }.eachCount()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AppBackground)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(modifier = Modifier.padding(bottom = 4.dp)) {
                    Text(
                        text = "التجار ومنهجيات التسعير",
                        style = MaterialTheme.typography.headlineSmall,
                        color = NavyPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "الخصم السنوي متوقع ولا يُخصم من تكلفة الفاتورة. يحدد المالك سعر البيع لكل وحدة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
            }

            items(uiState.suppliers, key = { it.id }) { supplier ->
                val count = productCountsBySupplier[supplier.id] ?: 0
                SupplierProfileCard(
                    supplier = supplier,
                    productCount = count,
                    onViewProducts = { onViewSupplierProducts(supplier.id) },
                    onEdit = { editingSupplier = supplier },
                    onDelete = { supplierToDelete = supplier }
                )
            }
        }

        FloatingActionButton(
            onClick = { showCreateDialog = true },
            containerColor = NavyPrimary,
            contentColor = Color.White,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_supplier_fab")
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = "إضافة تاجر جديد",
                modifier = Modifier.size(28.dp)
            )
        }
    }

    if (showCreateDialog) {
        SupplierEditorDialog(
            initial = null,
            storeId = uiState.settings.storeId,
            onDismiss = { showCreateDialog = false },
            onSave = {
                onSaveSupplier(it)
                showCreateDialog = false
            }
        )
    }

    editingSupplier?.let { sup ->
        SupplierEditorDialog(
            initial = sup,
            storeId = uiState.settings.storeId,
            onDismiss = { editingSupplier = null },
            onSave = {
                onSaveSupplier(it)
                editingSupplier = null
            }
        )
    }

    supplierToDelete?.let { sup ->
        AlertDialog(
            onDismissRequest = { supplierToDelete = null },
            title = { Text("حذف التاجر") },
            text = { Text("هل تريد حذف «${sup.name}» من قائمة الموردين؟") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteSupplier(sup.id)
                        supplierToDelete = null
                    }
                ) {
                    Text("حذف", color = DangerRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { supplierToDelete = null }) {
                    Text("إلغاء")
                }
            }
        )
    }
}

@Composable
private fun SupplierProfileCard(
    supplier: Supplier,
    productCount: Int,
    onViewProducts: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, DividerSubtle),
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("supplier_card_${supplier.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = NavyContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Store,
                                contentDescription = null,
                                tint = NavyPrimary
                            )
                        }
                    }
                    Column {
                        Text(
                            text = supplier.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        if (supplier.phone.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Phone,
                                    contentDescription = null,
                                    tint = TextMuted,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = supplier.phone,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted
                                )
                            }
                        }
                    }
                }

                Surface(
                    color = NavyPrimary,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = supplier.defaultCurrency.badgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (supplier.notes.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = supplier.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Pricing Profile Pillars
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ProfileMetricBadge(
                    label = "خصم الفاتورة",
                    value = PricingEngine.formatPercent(supplier.invoiceDiscountPercent),
                    bgColor = SubtleSurface,
                    valueColor = NavyPrimary,
                    modifier = Modifier.weight(1f)
                )
                ProfileMetricBadge(
                    label = "خصم سنوي",
                    value = PricingEngine.formatPercent(supplier.annualDiscountPercent),
                    bgColor = AmberSurface,
                    valueColor = AmberBest,
                    modifier = Modifier.weight(1f)
                )
                ProfileMetricBadge(
                    label = "هامش الربح",
                    value = PricingEngine.formatPercent(supplier.defaultProfitMarginPercent),
                    bgColor = EmeraldSurface,
                    valueColor = EmeraldPriceDark,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = DividerSubtle)
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                OutlinedButton(
                    onClick = onViewProducts,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("view_supplier_products_${supplier.id}")
                ) {
                    Text(
                        text = "عرض البضائع ($productCount)",
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = NavyPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Row {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("edit_supplier_${supplier.id}")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = "تعديل التاجر", tint = NavyPrimary)
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("delete_supplier_${supplier.id}")
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = "حذف التاجر", tint = DangerRed)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileMetricBadge(
    label: String,
    value: String,
    bgColor: Color,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = valueColor,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun SupplierEditorDialog(
    initial: Supplier?,
    storeId: String,
    onDismiss: () -> Unit,
    onSave: (Supplier) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var currency by remember { mutableStateOf(initial?.defaultCurrency ?: CurrencyCode.YER) }
    var invoiceDiscount by remember { mutableStateOf((initial?.invoiceDiscountPercent ?: 0.0).toString()) }
    var annualDiscount by remember { mutableStateOf((initial?.annualDiscountPercent ?: 0.0).toString()) }
    var profitMargin by remember { mutableStateOf((initial?.defaultProfitMarginPercent ?: 20.0).toString()) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        title = {
            Text(
                text = if (initial == null) "إضافة تاجر جديد" else "تعديل بيانات التاجر",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        error = null
                    },
                    label = { Text("اسم التاجر / المورد *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("supplier_name_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("رقم التواصل") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "عملة الشراء الافتراضية:",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CurrencyCode.entries.forEach { code ->
                        FilterChip(
                            selected = currency == code,
                            onClick = { currency = code },
                            label = { Text(code.shortSymbol) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NavyPrimary,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = invoiceDiscount,
                        onValueChange = { invoiceDiscount = it.latinDigits() },
                        label = { Text("خصم الفاتورة %") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = annualDiscount,
                        onValueChange = { annualDiscount = it.latinDigits() },
                        label = { Text("خصم سنوي %") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = profitMargin,
                    onValueChange = { profitMargin = it.latinDigits() },
                    label = { Text("هامش الربح الافتراضي %") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )

                // Formula preview
                val samplePurchase = 100.0
                val invD = (invoiceDiscount.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 99.0)
                val profM = (profitMargin.toDoubleOrNull() ?: 20.0).coerceAtLeast(0.0)
                val net = samplePurchase * (1.0 - invD / 100.0)
                val sell = net * (1.0 + profM / 100.0)
                Surface(
                    color = EmeraldSurface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "مثال لكل 100 ${currency.shortSymbol} شراء ← صافي التكلفة ${PricingEngine.formatNumber(net, true)} ← البيع المقترح ${PricingEngine.formatNumber(sell, true)} ${currency.shortSymbol}",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldPriceDark,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                if (error != null) {
                    Text(text = error!!, color = DangerRed, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = name.trim()
                    if (cleanName.isEmpty()) {
                        error = "يرجى إدخال اسم التاجر"
                        return@Button
                    }
                    if (listOf(invoiceDiscount, annualDiscount).any {
                            (it.toDoubleOrNull() ?: -1.0) !in 0.0..99.0
                        } || (profitMargin.toDoubleOrNull() ?: -1.0) !in 0.0..10000.0) {
                        error = "أدخل خصومات من 0 إلى 99 وهامش ربح صحيحاً"
                        return@Button
                    }
                    onSave(
                        Supplier(
                            id = initial?.id ?: UUID.randomUUID().toString(),
                            storeId = initial?.storeId ?: storeId,
                            name = cleanName,
                            phone = phone.trim(),
                            notes = notes.trim(),
                            defaultCurrency = currency,
                            invoiceDiscountPercent = (invoiceDiscount.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 99.0),
                            annualDiscountPercent = (annualDiscount.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 99.0),
                            defaultProfitMarginPercent = (profitMargin.toDoubleOrNull() ?: 20.0).coerceAtLeast(0.0)
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrice),
                modifier = Modifier.testTag("save_supplier_button")
            ) {
                Text("حفظ", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}
