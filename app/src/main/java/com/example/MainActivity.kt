package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Store
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ai.configureAppCheck
import com.example.domain.ProductWithDetails
import com.example.domain.UserRole
import com.example.ui.AppTab
import com.example.ui.TaseerahViewModel
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.OwnerPinDialog
import com.example.ui.components.TopCurrencyHeader
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.InvoiceScannerScreen
import com.example.ui.screens.ProductEditorDialog
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SuppliersScreen
import com.example.ui.theme.CardSurface
import com.example.ui.theme.NavyContainer
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.TaseerahTheme
import com.example.ui.theme.TextMuted
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE UI or ViewModels
        configureAppCheck(this, intent)

        // STEP 2: Enable Edge-to-Edge layout
        enableEdgeToEdge()

        setContent {
            TaseerahTheme {
                TaseerahApp()
            }
        }
    }
}

@Composable
private fun TaseerahApp(
    viewModel: TaseerahViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showPinDialog by remember { mutableStateOf(false) }
    var showBarcodeSearchDialog by remember { mutableStateOf(false) }
    var showAddProductDialog by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<ProductWithDetails?>(null) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Navigate back to Catalog tab when pressing system Back on any sub-tab
    BackHandler(enabled = uiState.activeTab != AppTab.CATALOG) {
        viewModel.selectTab(AppTab.CATALOG)
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopCurrencyHeader(
                settings = uiState.settings,
                role = uiState.role,
                onSelectCurrency = viewModel::setActiveCurrency,
                onRoleToggleClick = {
                    if (uiState.role == UserRole.OWNER) {
                        viewModel.switchToStaffMode()
                    } else {
                        showPinDialog = true
                    }
                }
            )
        },
        bottomBar = {
            // Staff Mode stays ultra-focused on Catalog with zero access to Owner tabs.
            if (uiState.role == UserRole.OWNER) {
                NavigationBar(
                    containerColor = CardSurface,
                    tonalElevation = 4.dp
                ) {
                    val tabs = listOf(
                        Triple(AppTab.CATALOG, Icons.Filled.Inventory2, Icons.Outlined.Inventory2),
                        Triple(AppTab.SUPPLIERS, Icons.Filled.Store, Icons.Outlined.Store),
                        Triple(AppTab.INVOICE_SCANNER, Icons.Filled.DocumentScanner, Icons.Outlined.DocumentScanner),
                        Triple(AppTab.SETTINGS, Icons.Filled.Settings, Icons.Outlined.Settings)
                    )
                    tabs.forEach { (tab, filledIcon, outlinedIcon) ->
                        val selected = uiState.activeTab == tab
                        NavigationBarItem(
                            selected = selected,
                            onClick = { viewModel.selectTab(tab) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) filledIcon else outlinedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = NavyPrimary,
                                selectedTextColor = NavyPrimary,
                                indicatorColor = NavyContainer,
                                unselectedIconColor = TextMuted,
                                unselectedTextColor = TextMuted
                            ),
                            modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        val contentModifier = if (uiState.role == UserRole.STAFF) {
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
        } else {
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
        }
        Box(modifier = contentModifier) {
            if (uiState.startupError != null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "حدث خطأ أثناء تشغيل التطبيق",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = uiState.startupError!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = viewModel::retryInitialization) {
                        Text("إعادة المحاولة")
                    }
                }
            } else {
                when (uiState.activeTab) {
                AppTab.CATALOG -> {
                    CatalogScreen(
                        uiState = uiState,
                        onSearchQueryChange = viewModel::updateSearchQuery,
                        onOpenBarcodeScanner = { showBarcodeSearchDialog = true },
                        onSelectCategory = viewModel::selectCategory,
                        onClearSupplierFilter = { viewModel.filterBySupplier(null) },
                        onFilterBySupplier = viewModel::filterBySupplier,
                        onAddProductClick = { showAddProductDialog = true },
                        onEditProductClick = { editingProduct = it },
                        onDeleteProduct = viewModel::deleteProduct
                    )
                }

                AppTab.SUPPLIERS -> {
                    SuppliersScreen(
                        uiState = uiState,
                        onSaveSupplier = viewModel::saveSupplier,
                        onDeleteSupplier = viewModel::deleteSupplier,
                        onViewSupplierProducts = viewModel::filterBySupplier
                    )
                }

                AppTab.INVOICE_SCANNER -> {
                    InvoiceScannerScreen(
                        uiState = uiState,
                        onSelectSupplier = viewModel::selectInvoiceSupplier,
                        onScanBitmap = viewModel::scanInvoiceBitmap,
                        onUpdateScannedItem = viewModel::updateScannedItem,
                        onRemoveScannedItem = viewModel::removeScannedItem,
                        onAddManualRow = viewModel::addManualScannedRow,
                        onCommitItems = viewModel::commitScannedItemsToCatalog,
                        onResetScanner = viewModel::resetInvoiceScanner
                    )
                }

                AppTab.SETTINGS -> {
                    SettingsScreen(
                        uiState = uiState,
                        onUpdateRates = viewModel::updateExchangeRates,
                        onSetYerRounding = viewModel::setYerRounding,
                        onUpdatePin = viewModel::updateOwnerPin,
                        onUpdateStoreId = viewModel::updateStoreId,
                        onExportBackupJson = viewModel::generateBackupJson,
                        onImportBackupJson = viewModel::importBackupJson,
                        onExportPriceListCsv = viewModel::generatePriceListCsv,
                        onNotify = { msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                    )
                }
            }
            }
        }
    }

    if (showPinDialog) {
        OwnerPinDialog(
            onDismiss = { showPinDialog = false },
            onVerifyPin = viewModel::unlockOwnerMode
        )
    }

    if (showBarcodeSearchDialog) {
        BarcodeScannerDialog(
            onDismiss = { showBarcodeSearchDialog = false },
            onBarcodeDetected = { code ->
                viewModel.updateSearchQuery(code)
                showBarcodeSearchDialog = false
            }
        )
    }

    if (uiState.role == UserRole.OWNER && showAddProductDialog) {
        ProductEditorDialog(
            initialProduct = null,
            suppliers = uiState.suppliers,
            existingCategories = uiState.categories,
            settings = uiState.settings,
            onDismiss = { showAddProductDialog = false },
            onSave = viewModel::saveProduct
        )
    }

    if (uiState.role == UserRole.OWNER && editingProduct != null) {
        ProductEditorDialog(
            initialProduct = editingProduct,
            suppliers = uiState.suppliers,
            existingCategories = uiState.categories,
            settings = uiState.settings,
            onDismiss = { editingProduct = null },
            onSave = viewModel::saveProduct
        )
    }
}
