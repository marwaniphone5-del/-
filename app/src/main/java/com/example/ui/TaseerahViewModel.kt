package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.InvoiceScannerService
import com.example.data.local.SeedData
import com.example.data.local.SettingsDataStore
import com.example.data.local.TaseerahDatabase
import com.example.data.local.TaseerahRepository
import com.example.domain.AppSettings
import com.example.domain.CurrencyCode
import com.example.domain.PricingEngine
import com.example.domain.Product
import com.example.domain.ProductUnit
import com.example.domain.ProductWithDetails
import com.example.domain.ScannedInvoiceItem
import com.example.domain.Supplier
import com.example.domain.UserRole
import com.example.domain.YerRoundingMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "TaseerahViewModel"

enum class AppTab(val label: String) {
    CATALOG("الأسعار"),
    SUPPLIERS("التجار"),
    INVOICE_SCANNER("مسح فاتورة"),
    SETTINGS("الإعدادات")
}

sealed interface InvoiceScanState {
    data object Idle : InvoiceScanState
    data object Scanning : InvoiceScanState
    data class Review(
        val supplierId: String,
        val items: List<ScannedInvoiceItem>
    ) : InvoiceScanState
    data class Error(val message: String) : InvoiceScanState
}

data class TaseerahUiState(
    val settings: AppSettings = AppSettings(),
    val role: UserRole = UserRole.STAFF,
    val activeTab: AppTab = AppTab.CATALOG,
    val suppliers: List<Supplier> = emptyList(),
    val allProducts: List<ProductWithDetails> = emptyList(),
    val filteredProducts: List<ProductWithDetails> = emptyList(),
    val categories: List<String> = emptyList(),
    val searchQuery: String = "",
    val selectedCategory: String? = null,
    val selectedSupplierFilterId: String? = null,
    val cheapestProductIdsInCategory: Set<String> = emptySet(),
    val invoiceScanState: InvoiceScanState = InvoiceScanState.Idle,
    val selectedInvoiceSupplierId: String? = null,
    val startupError: String? = null
)

class TaseerahViewModel(application: Application) : AndroidViewModel(application) {

    private val database by lazy { TaseerahDatabase.getInstance(application) }
    private val settingsStore by lazy { SettingsDataStore(application) }
    private val repository by lazy { TaseerahRepository(database.dao(), settingsStore) }
    private val invoiceScanner by lazy { InvoiceScannerService() }

    private val _startupError = MutableStateFlow<String?>(null)
    private val _role = MutableStateFlow(UserRole.STAFF)
    private val _activeTab = MutableStateFlow(AppTab.CATALOG)
    private val _searchQuery = MutableStateFlow("")
    private val _selectedCategory = MutableStateFlow<String?>(null)
    private val _selectedSupplierFilterId = MutableStateFlow<String?>(null)
    private val _invoiceScanState = MutableStateFlow<InvoiceScanState>(InvoiceScanState.Idle)
    private val _selectedInvoiceSupplierId = MutableStateFlow<String?>(null)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private data class FilterState(
        val role: UserRole,
        val activeTab: AppTab,
        val searchQuery: String,
        val selectedCategory: String?,
        val selectedSupplierFilterId: String?
    )

    private val filterFlow = combine(
        _role,
        _activeTab,
        _searchQuery,
        _selectedCategory,
        _selectedSupplierFilterId
    ) { role, tab, query, category, supplierId ->
        FilterState(role, tab, query, category, supplierId)
    }

    private val scannerFlow = combine(
        _invoiceScanState,
        _selectedInvoiceSupplierId,
        _startupError
    ) { scanState, supplierId, startupError ->
        Triple(scanState, supplierId, startupError)
    }

    val uiState: StateFlow<TaseerahUiState> = combine(
        repository.settings,
        repository.suppliers,
        repository.productsWithDetails,
        filterFlow,
        scannerFlow
    ) { settings, suppliers, products, filters, (scanState, invoiceSupplierId, startupError) ->
        val categories = products
            .map { it.product.category.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()

        val effectiveSupplierFilter = if (filters.role == UserRole.OWNER) {
            filters.selectedSupplierFilterId
        } else {
            null
        }

        val normalizedQuery = filters.searchQuery.trim().lowercase()
        val filtered = products.filter { item ->
            val matchesCategory = filters.selectedCategory == null ||
                item.product.category.equals(filters.selectedCategory, ignoreCase = true)
            val matchesSupplier = effectiveSupplierFilter == null ||
                item.product.supplierId == effectiveSupplierFilter
            val matchesSearch = normalizedQuery.isEmpty() ||
                item.product.name.lowercase().contains(normalizedQuery) ||
                item.product.barcode.lowercase().contains(normalizedQuery) ||
                item.product.category.lowercase().contains(normalizedQuery) ||
                item.units.any { it.unitName.lowercase().contains(normalizedQuery) }
            matchesCategory && matchesSupplier && matchesSearch
        }

        val cheapestIds = if (filters.role == UserRole.OWNER && filters.selectedCategory != null) {
            PricingEngine.findCheapestProductIdsInCategory(filtered, settings)
        } else {
            emptySet()
        }

        val safeTab = if (filters.role == UserRole.STAFF) AppTab.CATALOG else filters.activeTab
        val resolvedInvoiceSupplier = invoiceSupplierId
            ?.takeIf { id -> suppliers.any { it.id == id } }
            ?: suppliers.firstOrNull()?.id

        TaseerahUiState(
            settings = settings,
            role = filters.role,
            activeTab = safeTab,
            suppliers = suppliers,
            allProducts = products,
            filteredProducts = filtered,
            categories = categories,
            searchQuery = filters.searchQuery,
            selectedCategory = filters.selectedCategory,
            selectedSupplierFilterId = effectiveSupplierFilter,
            cheapestProductIdsInCategory = cheapestIds,
            invoiceScanState = scanState,
            selectedInvoiceSupplierId = resolvedInvoiceSupplier,
            startupError = startupError
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = TaseerahUiState()
    )

    init {
        retryInitialization()
    }

    fun retryInitialization() {
        viewModelScope.launch {
            _startupError.value = null
            try {
                repository.ensureSeeded()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize local database", e)
                _startupError.value = e.localizedMessage ?: "تعذر تهيئة قاعدة البيانات المحلية"
            }
        }
    }

    fun selectTab(tab: AppTab) {
        if (_role.value == UserRole.STAFF && tab != AppTab.CATALOG) return
        _activeTab.value = tab
    }

    fun setActiveCurrency(currency: CurrencyCode) {
        viewModelScope.launch {
            repository.setActiveCurrency(currency)
        }
    }

    fun unlockOwnerMode(enteredPin: String): Boolean {
        val currentPin = uiState.value.settings.ownerPin
        return if (enteredPin.trim() == currentPin) {
            _role.value = UserRole.OWNER
            _messages.tryEmit("تم تفعيل وضع المالك بنجاح")
            true
        } else {
            false
        }
    }

    fun switchToStaffMode() {
        _role.value = UserRole.STAFF
        _activeTab.value = AppTab.CATALOG
        _selectedSupplierFilterId.value = null
        _messages.tryEmit("تم التبديل إلى وضع البائع الآمن")
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectCategory(category: String?) {
        _selectedCategory.value = category
    }

    fun filterBySupplier(supplierId: String?) {
        if (_role.value != UserRole.OWNER) return
        _selectedSupplierFilterId.value = supplierId
        if (supplierId != null) {
            _selectedCategory.value = null
            _searchQuery.value = ""
            _activeTab.value = AppTab.CATALOG
        }
    }

    fun updateExchangeRates(sarToYer: Double, usdToYer: Double) {
        viewModelScope.launch {
            repository.updateRates(sarToYer, usdToYer)
            _messages.tryEmit("تم تحديث أسعار الصرف وإعادة تسعير جميع المنتجات فوراً")
        }
    }

    fun setYerRounding(mode: YerRoundingMode) {
        viewModelScope.launch {
            repository.setYerRounding(mode)
            _messages.tryEmit("تم تحديث التقريب التلقائي: ${mode.arabicLabel}")
        }
    }

    fun updateOwnerPin(currentPin: String, newPin: String): Boolean {
        val savedPin = uiState.value.settings.ownerPin
        if (currentPin.trim() != savedPin || newPin.trim().length < 4) {
            return false
        }
        viewModelScope.launch {
            repository.updateOwnerPin(newPin.trim())
            _messages.tryEmit("تم تغيير رمز الدخول السري بنجاح")
        }
        return true
    }

    fun updateStoreId(storeId: String) {
        viewModelScope.launch {
            repository.updateStoreId(storeId)
            _messages.tryEmit("تم تحديث معرف المتجر (store_id)")
        }
    }

    fun saveSupplier(supplier: Supplier) {
        viewModelScope.launch {
            repository.saveSupplier(supplier)
            _messages.tryEmit("تم حفظ بيانات التاجر: ${supplier.name}")
        }
    }

    fun deleteSupplier(supplierId: String) {
        viewModelScope.launch {
            if (_selectedSupplierFilterId.value == supplierId) {
                _selectedSupplierFilterId.value = null
            }
            repository.deleteSupplier(supplierId)
            _messages.tryEmit("تم حذف التاجر")
        }
    }

    fun saveProduct(product: Product, units: List<ProductUnit>) {
        viewModelScope.launch {
            repository.saveProduct(product, units)
            _messages.tryEmit("تم حفظ المنتج: ${product.name}")
        }
    }

    fun deleteProduct(productId: String) {
        viewModelScope.launch {
            repository.deleteProduct(productId)
            _messages.tryEmit("تم حذف المنتج")
        }
    }

    // --- AI Invoice Scanner (Gemini via Firebase AI Logic) ---

    fun selectInvoiceSupplier(supplierId: String) {
        _selectedInvoiceSupplierId.value = supplierId
        val current = _invoiceScanState.value
        if (current is InvoiceScanState.Review) {
            _invoiceScanState.value = current.copy(supplierId = supplierId)
        }
    }

    fun scanInvoiceBitmap(bitmap: Bitmap) {
        val state = uiState.value
        val supplierId = state.selectedInvoiceSupplierId ?: state.suppliers.firstOrNull()?.id
        val supplier = state.suppliers.firstOrNull { it.id == supplierId }
        if (supplier == null) {
            _invoiceScanState.value = InvoiceScanState.Error("يرجى إضافة تاجر أولاً قبل مسح الفاتورة.")
            return
        }

        viewModelScope.launch {
            _invoiceScanState.value = InvoiceScanState.Scanning
            try {
                val extracted = invoiceScanner.extractInvoiceItems(bitmap, supplier)
                if (extracted.isEmpty()) {
                    _invoiceScanState.value = InvoiceScanState.Error(
                        "لم يتمكن الذكاء الاصطناعي من قراءة أصناف واضحة في الصورة. جرب تصوير الفاتورة بإضاءة أوضح."
                    )
                } else {
                    _invoiceScanState.value = InvoiceScanState.Review(
                        supplierId = supplier.id,
                        items = extracted
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Invoice scanning timed out", e)
                _invoiceScanState.value = InvoiceScanState.Error(
                    "انتهت مهلة قراءة الفاتورة. تأكد من الاتصال بالإنترنت وحاول مرة أخرى."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Invoice scanning failed", e)
                _invoiceScanState.value = InvoiceScanState.Error(
                    e.localizedMessage ?: "حدث خطأ أثناء قراءة الفاتورة بالذكاء الاصطناعي."
                )
            }
        }
    }

    fun updateScannedItem(updated: ScannedInvoiceItem) {
        _invoiceScanState.update { current ->
            if (current is InvoiceScanState.Review) {
                current.copy(items = current.items.map { if (it.id == updated.id) updated else it })
            } else {
                current
            }
        }
    }

    fun removeScannedItem(itemId: String) {
        _invoiceScanState.update { current ->
            if (current is InvoiceScanState.Review) {
                current.copy(items = current.items.filterNot { it.id == itemId })
            } else {
                current
            }
        }
    }

    fun addManualScannedRow() {
        _invoiceScanState.update { current ->
            if (current is InvoiceScanState.Review) {
                current.copy(
                    items = current.items + ScannedInvoiceItem(
                        name = "",
                        category = "عام",
                        unitName = "حبة",
                        quantity = 1,
                        piecesPerUnit = 1,
                        purchasePrice = 0.0,
                        selected = true
                    )
                )
            } else {
                current
            }
        }
    }

    fun resetInvoiceScanner() {
        _invoiceScanState.value = InvoiceScanState.Idle
    }

    fun commitScannedItemsToCatalog() {
        val current = _invoiceScanState.value
        if (current !is InvoiceScanState.Review) return
        val selectedItems = current.items.filter { it.selected && it.name.isNotBlank() && it.purchasePrice > 0.0 }
        if (selectedItems.isEmpty()) {
            _messages.tryEmit("يرجى التأكد من تحديد صنف واحد على الأقل باسم وسعر صحيح")
            return
        }

        val storeId = uiState.value.settings.storeId
        viewModelScope.launch {
            selectedItems.forEach { item ->
                val productId = UUID.randomUUID().toString()
                val defaultImage = when {
                    item.category.contains("شامبو") -> SeedData.IMG_SHAMPOO
                    item.category.contains("عطر") || item.category.contains("عطور") -> SeedData.IMG_PERFUME
                    item.category.contains("كريم") -> SeedData.IMG_CREAM
                    else -> SeedData.IMG_CARE
                }
                val product = Product(
                    id = productId,
                    storeId = storeId,
                    name = item.name.trim(),
                    category = item.category.trim().ifEmpty { "عام" },
                    supplierId = current.supplierId,
                    barcode = "",
                    imageUri = defaultImage,
                    notes = "مضاف من فاتورة مورد (الكمية: ${item.quantity})"
                )
                val units = mutableListOf(
                    ProductUnit(
                        id = UUID.randomUUID().toString(),
                        productId = productId,
                        storeId = storeId,
                        unitName = item.unitName.trim().ifEmpty { "حبة" },
                        piecesPerUnit = item.piecesPerUnit.coerceAtLeast(1),
                        purchasePrice = item.purchasePrice,
                        manualSellingPrice = item.manualSellingPrice,
                        sortOrder = 0
                    )
                )
                // If scanned unit is a bulk unit (dozen/carton), automatically add a calculated piece unit too!
                if (item.piecesPerUnit > 1) {
                    val piecePurchase = item.purchasePrice / item.piecesPerUnit.toDouble()
                    units.add(
                        0,
                        ProductUnit(
                            id = UUID.randomUUID().toString(),
                            productId = productId,
                            storeId = storeId,
                            unitName = "حبة (مفرد)",
                            piecesPerUnit = 1,
                            purchasePrice = piecePurchase,
                            manualSellingPrice = null,
                            sortOrder = 0
                        )
                    )
                }
                repository.saveProduct(product, units)
            }
            _invoiceScanState.value = InvoiceScanState.Idle
            _activeTab.value = AppTab.CATALOG
            _messages.tryEmit("تم اعتماد وإضافة ${selectedItems.size} صنف إلى الكتالوج بنجاح")
        }
    }

    // --- Backup & Export ---

    suspend fun generateBackupJson(): String = repository.exportBackupJson()

    suspend fun generatePriceListCsv(): String = repository.exportPriceListCsv()

    fun importBackupJson(jsonText: String) {
        viewModelScope.launch {
            val result = repository.importBackupJson(jsonText)
            result.onSuccess { count ->
                _messages.tryEmit("تم استعادة النسخة الاحتياطية بنجاح ($count منتج)")
            }.onFailure { err ->
                Log.e(TAG, "Backup import failed", err)
                _messages.tryEmit("فشل استيراد الملف: تأكد أنه نسخة احتياطية صالحة من تطبيق تسعيرة")
            }
        }
    }
}
