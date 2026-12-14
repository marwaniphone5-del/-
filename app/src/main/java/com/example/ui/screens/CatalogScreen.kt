package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.AppSettings
import com.example.domain.PricingEngine
import com.example.domain.ProductWithDetails
import com.example.domain.Supplier
import com.example.domain.UserRole
import com.example.ui.TaseerahUiState
import com.example.ui.components.ProductThumbnail
import com.example.ui.theme.AmberBest
import com.example.ui.theme.AmberBorder
import com.example.ui.theme.AmberSurface
import com.example.ui.theme.AppBackground
import com.example.ui.theme.CardSurface
import com.example.ui.theme.DangerRed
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
import com.example.ui.theme.TextSecondary

@Composable
fun CatalogScreen(
    uiState: TaseerahUiState,
    onSearchQueryChange: (String) -> Unit,
    onOpenBarcodeScanner: () -> Unit,
    onSelectCategory: (String?) -> Unit,
    onClearSupplierFilter: () -> Unit,
    onFilterBySupplier: (String) -> Unit,
    onAddProductClick: () -> Unit,
    onEditProductClick: (ProductWithDetails) -> Unit,
    onDeleteProduct: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var productToDelete by remember { mutableStateOf<ProductWithDetails?>(null) }
    val activeSupplierFilter: Supplier? = remember(uiState.selectedSupplierFilterId, uiState.suppliers) {
        uiState.suppliers.firstOrNull { it.id == uiState.selectedSupplierFilterId }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AppBackground)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Ultra-fast Search + Barcode Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CardSurface)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = {
                        Text(
                            text = "ابحث بالاسم أو الباركود...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "بحث",
                            tint = NavyPrimary
                        )
                    },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier.testTag("clear_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "مسح البحث",
                                    tint = TextMuted
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = SubtleSurface,
                        unfocusedContainerColor = SubtleSurface,
                        focusedBorderColor = NavyPrimary,
                        unfocusedBorderColor = DividerSubtle
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("catalog_search_input")
                )

                Surface(
                    onClick = onOpenBarcodeScanner,
                    shape = RoundedCornerShape(14.dp),
                    color = NavyPrimary,
                    modifier = Modifier
                        .size(54.dp)
                        .testTag("barcode_scan_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.QrCodeScanner,
                            contentDescription = "مسح باركود بالكاميرا",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }

            // Category Filter Chips
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CardSurface)
                    .padding(bottom = 10.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = uiState.selectedCategory == null,
                        onClick = { onSelectCategory(null) },
                        label = {
                            Text(
                                text = "الكل (${uiState.allProducts.size})",
                                fontWeight = FontWeight.Bold
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NavyPrimary,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.testTag("category_chip_all")
                    )
                }
                items(uiState.categories, key = { it }) { category ->
                    val selected = uiState.selectedCategory == category
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectCategory(if (selected) null else category) },
                        label = {
                            Text(
                                text = category,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NavyPrimary,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.testTag("category_chip_$category")
                    )
                }
            }

            HorizontalDivider(color = DividerSubtle, thickness = 1.dp)

            // Owner-only Active Supplier Filter Banner
            AnimatedVisibility(visible = uiState.role == UserRole.OWNER && activeSupplierFilter != null) {
                activeSupplierFilter?.let { supplier ->
                    Surface(
                        color = NavyContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Store,
                                    contentDescription = null,
                                    tint = NavyPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "بضائع التاجر: ${supplier.name}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = NavyPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(
                                onClick = onClearSupplierFilter,
                                modifier = Modifier.testTag("clear_supplier_filter")
                            ) {
                                Text("عرض الكل", color = NavyPrimary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Owner-only Category Comparison Banner when a category is selected
            AnimatedVisibility(
                visible = uiState.role == UserRole.OWNER &&
                    uiState.selectedCategory != null &&
                    uiState.cheapestProductIdsInCategory.isNotEmpty()
            ) {
                Surface(
                    color = AmberSurface,
                    border = BorderStroke(1.dp, AmberBorder),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = "أوفر تكلفة",
                            tint = AmberBest,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "مقارنة تصنيف «${uiState.selectedCategory}»: تم تمييز أوفر تكلفة للقطعة بين الموردين",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Product List
            if (uiState.filteredProducts.isEmpty()) {
                EmptyCatalogState(
                    hasQuery = uiState.searchQuery.isNotBlank() || uiState.selectedCategory != null,
                    isOwner = uiState.role == UserRole.OWNER,
                    onResetFilters = {
                        onSearchQueryChange("")
                        onSelectCategory(null)
                        onClearSupplierFilter()
                    },
                    onAddProduct = onAddProductClick
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = if (uiState.role == UserRole.OWNER) 96.dp else 24.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(uiState.filteredProducts, key = { it.product.id }) { item ->
                        ProductPriceCard(
                            item = item,
                            settings = uiState.settings,
                            role = uiState.role,
                            isBestCostInCategory = uiState.role == UserRole.OWNER &&
                                uiState.cheapestProductIdsInCategory.contains(item.product.id),
                            onSupplierClick = { supplierId ->
                                if (uiState.role == UserRole.OWNER) onFilterBySupplier(supplierId)
                            },
                            onEditClick = { onEditProductClick(item) },
                            onDeleteClick = { productToDelete = item }
                        )
                    }
                }
            }
        }

        // Owner-only Add Product FAB
        if (uiState.role == UserRole.OWNER) {
            FloatingActionButton(
                onClick = onAddProductClick,
                containerColor = EmeraldPrice,
                contentColor = Color.White,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("add_product_fab")
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "إضافة منتج جديد",
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }

    // Delete confirmation dialog (Owner only)
    productToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { productToDelete = null },
            title = { Text("حذف المنتج") },
            text = { Text("هل أنت متأكد من حذف «${target.product.name}» من الكتالوج؟") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteProduct(target.product.id)
                        productToDelete = null
                    }
                ) {
                    Text("حذف", color = DangerRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { productToDelete = null }) {
                    Text("إلغاء")
                }
            }
        )
    }
}

@Composable
private fun ProductPriceCard(
    item: ProductWithDetails,
    settings: AppSettings,
    role: UserRole,
    isBestCostInCategory: Boolean,
    onSupplierClick: (String) -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val units = item.units
    var selectedUnitIndex by remember(item.product.id, units.size) { mutableIntStateOf(0) }
    val safeIndex = selectedUnitIndex.coerceIn(0, (units.size - 1).coerceAtLeast(0))
    val activeUnit = units.getOrNull(safeIndex)

    val computed = remember(activeUnit, item.supplier, settings) {
        activeUnit?.let { PricingEngine.computeUnitPricing(it, item.supplier, settings) }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CardSurface,
        border = BorderStroke(
            width = if (isBestCostInCategory) 1.5.dp else 1.dp,
            color = if (isBestCostInCategory) AmberBest else DividerSubtle
        ),
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("product_card_${item.product.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Owner-only "Best Cost" badge at top
            if (role == UserRole.OWNER && isBestCostInCategory) {
                Surface(
                    color = AmberSurface,
                    border = BorderStroke(1.dp, AmberBorder),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = "أوفر تكلفة",
                            tint = AmberBest,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "أوفر تكلفة في هذا التصنيف",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberBest,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Main Row: Product Photo + Info + BIG Emerald Selling Price
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ProductThumbnail(
                    imageUri = item.product.imageUri,
                    productName = item.product.name,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(14.dp))
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.product.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = NavyContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = item.product.category,
                                style = MaterialTheme.typography.labelSmall,
                                color = NavyPrimary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        if (item.product.barcode.isNotBlank()) {
                            Text(
                                text = item.product.barcode,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Ultra-visible Final Selling Price Box (Emerald)
                if (computed != null) {
                    Surface(
                        color = EmeraldSurface,
                        border = BorderStroke(1.dp, EmeraldBorder),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("selling_price_${item.product.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = PricingEngine.formatMoney(
                                    computed.finalSellingDisplay,
                                    settings.activeCurrency
                                ),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = EmeraldPriceDark
                            )
                            Text(
                                text = activeUnit?.unitName ?: "",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldPrice,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Multi-Unit Quick Switcher Pills (visible to BOTH Staff & Owner for instant unit pricing!)
            if (units.size > 1) {
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(units.indices.toList()) { idx ->
                        val unit = units[idx]
                        val isSelected = idx == safeIndex
                        Surface(
                            onClick = { selectedUnitIndex = idx },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) NavyPrimary else SubtleSurface,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) NavyPrimary else DividerSubtle
                            ),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = unit.unitName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSelected) Color.White else TextSecondary,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            // STRICT ROLE GATE: Owner-only cost, discount, profit, supplier & edit controls
            if (role == UserRole.OWNER && computed != null) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = DividerSubtle)
                Spacer(modifier = Modifier.height(10.dp))

                // Owner Metrics Strip (Purchase, Net Cost, Annual Net, Profit)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SubtleSurface)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    OwnerMetricCell(
                        label = "الشراء",
                        value = PricingEngine.formatMoney(computed.purchasePriceDisplay, settings.activeCurrency)
                    )
                    OwnerMetricCell(
                        label = "صافي التكلفة",
                        value = PricingEngine.formatMoney(computed.netCostDisplay, settings.activeCurrency),
                        valueColor = NavyPrimary
                    )
                    val annualDisc = item.supplier?.annualDiscountPercent ?: 0.0
                    if (annualDisc > 0.0) {
                        OwnerMetricCell(
                            label = "بعد السنوي",
                            value = PricingEngine.formatMoney(
                                computed.netCostAfterAnnualDisplay,
                                settings.activeCurrency
                            ),
                            valueColor = AmberBest
                        )
                    }
                    OwnerMetricCell(
                        label = "الربح (${PricingEngine.formatPercent(computed.actualProfitMarginPercent)})",
                        value = PricingEngine.formatMoney(computed.profitAmountDisplay, settings.activeCurrency),
                        valueColor = EmeraldPriceDark
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Supplier link + Edit / Delete buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val supplier = item.supplier
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = supplier != null) {
                                supplier?.let { onSupplierClick(it.id) }
                            }
                            .padding(vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Store,
                            contentDescription = "التاجر",
                            tint = NavyPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = supplier?.let {
                                "${it.name} (${it.defaultCurrency.name} • خصم ${PricingEngine.formatPercent(it.invoiceDiscountPercent)})"
                            } ?: "بدون تاجر محدد",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = onEditClick,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("edit_product_${item.product.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "تعديل المنتج",
                                tint = NavyPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = onDeleteClick,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("delete_product_${item.product.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "حذف المنتج",
                                tint = DangerRed,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OwnerMetricCell(
    label: String,
    value: String,
    valueColor: Color = TextPrimary
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
            color = valueColor,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun EmptyCatalogState(
    hasQuery: Boolean,
    isOwner: Boolean,
    onResetFilters: () -> Unit,
    onAddProduct: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Outlined.Inventory2,
            contentDescription = null,
            tint = TextMuted.copy(alpha = 0.6f),
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = if (hasQuery) "لا توجد منتجات مطابقة للبحث" else "الكتالوج فارغ حالياً",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (hasQuery) {
                "جرب البحث بكلمة أخرى أو مسح الفلتر الحالي."
            } else {
                "أضف منتجاتك أو امسح فاتورة مورد بالذكاء الاصطناعي."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = TextMuted
        )
        Spacer(modifier = Modifier.height(14.dp))
        if (hasQuery) {
            TextButton(onClick = onResetFilters) {
                Text("إعادة ضبط البحث", fontWeight = FontWeight.Bold, color = NavyPrimary)
            }
        } else if (isOwner) {
            TextButton(onClick = onAddProduct) {
                Text("إضافة أول منتج", fontWeight = FontWeight.Bold, color = EmeraldPrice)
            }
        }
    }
}
