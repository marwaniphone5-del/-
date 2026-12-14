package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.example.BuildConfig
import com.example.data.ai.*
import com.example.data.local.*
import com.example.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class AppTab(val label: String) {
    CATALOG("الرئيسية"), SUPPLIERS("التجار"), INVOICE_SCANNER("الفواتير"), SETTINGS("الإعدادات")
}

data class TaseerahUiState(
    val settings: AppSettings = AppSettings(),
    val role: UserRole = UserRole.STAFF,
    val activeTab: AppTab = AppTab.CATALOG,
    val suppliers: List<Supplier> = emptyList(),
    val allProducts: List<ProductWithDetails> = emptyList(),
    val categories: List<String> = emptyList(),
    val bills: List<Bill> = emptyList(),
    val offers: Map<String, List<Offer>> = emptyMap(),
    val sync: SyncState = SyncState(),
    val startupError: String? = null,
    val setup: Boolean = false,
    val ready: Boolean = false
)

data class Scan(val supplierId: String = "", val draft: BillDraft? = null,
    val busy: Boolean = false, val error: String = "")

private data class Catalog(val settings: AppSettings, val vendors: List<Supplier>,
    val products: List<ProductWithDetails>, val bills: List<Bill>)

class TaseerahViewModel(
    application: Application,
    private val invoiceReader: InvoiceReader?
) : AndroidViewModel(application) {
    constructor(application: Application) : this(
        application, if (BuildConfig.DEMO) null else InvoiceReader { files, supplier, settings ->
            InvoiceScannerService().read(files, supplier, settings)
        }
    )
    private val access = ProviderAccess(application)
    private val selection = MutableStateFlow(access.target())
    val aiTarget = selection.asStateFlow()

    suspend fun saveReader(target: AiTarget, input: String, test: Boolean) {
        check(role.value == UserRole.OWNER && (!BuildConfig.DEMO || BuildConfig.AI_PILOT))
        withContext(Dispatchers.IO) {
            val key = input.ifBlank {
                val old = requireNotNull(selection.value)
                check(old.provider == target.provider)
                access.unlock(old)
            }
            require(validSecret(target.provider, key))
            ensureActive()
            check(role.value == UserRole.OWNER)
            if (test) {
                if (!requestJson(target,key,emptyList()).optBoolean("ok"))
                    throw ReaderError("لم يعطِ النموذج رد الاختبار المطلوب.")
            } else {
                access.save(target,key)
                selection.value = target
            }
        }
    }

    suspend fun removeReader() {
        check(role.value == UserRole.OWNER)
        withContext(Dispatchers.IO) {
            access.clear()
            selection.value = null
        }
    }

    private val db = TaseerahDatabase.getInstance(application)
    private val repository = TaseerahRepository(db, SettingsDataStore(application))
    val files = ShopFiles(application)
    val sync = SalesSync(application)
    private val startup = MutableStateFlow(TaseerahUiState())
    private val role = MutableStateFlow(UserRole.STAFF)
    private val tab = MutableStateFlow(AppTab.CATALOG)
    private val changes = Mutex()
    private var reading: Job? = null
    private val events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val messages = events.asSharedFlow()
    val scan = MutableStateFlow(Scan())
    val selectedSupplier = MutableStateFlow<String?>(null)
    val query = MutableStateFlow("")
    val undo = MutableStateFlow<Map<String, Double?>>(emptyMap())

    private val catalog = combine(repository.settings, repository.suppliers, repository.productsWithDetails,
        repository.ledger.bills, ::Catalog).flowOn(Dispatchers.Default)
        .catch { startup.value = TaseerahUiState(startupError = "تعذّر فتح بيانات المحل") }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val uiState = combine(catalog, role, tab, startup, sync.state) { data, mode, page, status, cloud ->
        if (data == null || !status.ready) return@combine status.copy(ready = false)
        val owner = mode == UserRole.OWNER
        val items = when {
            owner -> data.products
            cloud.owner.isNotBlank() -> cloud.prices
            else -> data.products.map { p ->
                ProductWithDetails(p.product.copy(supplierId = "", notes = ""), null,
                    p.units.map { it.copy(purchasePrice = 0.0) })
            }
        }
        val bills = if (owner) data.bills else emptyList()
        TaseerahUiState(if (owner) data.settings.copy(ownerPin = "") else AppSettings(ownerPin = ""),
            mode, if (owner) page else AppTab.CATALOG, if (owner) data.vendors else emptyList(),
            items, items.map { it.product.category }.distinct().sorted(), bills, bills.history(), cloud, setup = data.settings.ownerPin.isEmpty(), ready = true)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, TaseerahUiState())

    init {
        retryInitialization()
        if (sync.state.value.published || sync.state.value.owner.isNotEmpty()) sync.connect()
        viewModelScope.launch {
            combine(catalog.filterNotNull(), sync.state, startup) { data, cloud, status ->
                if (status.ready && cloud.device.isNotBlank() && cloud.published && cloud.owner.isEmpty())
                    data.products else null
            }.distinctUntilChanged().collect { if (it != null) sync.publish(it) }
        }
    }

    fun retryInitialization() {
        viewModelScope.launch {
            try {
                if (BuildConfig.DEMO) repository.ensureSeeded()
                repository.ledger.initialize(repository.settings.first())
                val count = db.dao().getAllProductsWithUnitsOnce().size
                val bills = db.dao().bills().size
                catalog.first { it != null && it.products.size == count && it.bills.size == bills }
                startup.value = TaseerahUiState(ready = true)
            } catch (e: Exception) {
                startup.value = TaseerahUiState(startupError = "تعذّر تهيئة قاعدة البيانات. احتفظ ببيانات التطبيق.")
            }
        }
    }

    fun selectTab(value: AppTab) {
        if (role.value == UserRole.OWNER || value == AppTab.CATALOG) tab.value = value
    }

    private var failures = 0
    private var lockedUntil = 0L

    suspend fun unlockOwnerMode(pin: String): Boolean {
        val saved = catalog.value?.settings?.ownerPin ?: return false
        if (!uiState.value.ready || pin.length !in 4..8 || !pin.all(Char::isDigit) ||
            android.os.SystemClock.elapsedRealtime() < lockedUntil) return false
        if (saved.isNotEmpty() && !withContext(Dispatchers.Default) { OwnerCode.matches(pin, saved) }) {
            if (++failures >= 5) {
                lockedUntil = android.os.SystemClock.elapsedRealtime() + 30000
                failures = 0
            }
            return false
        }
        if (!saved.startsWith("v2:")) {
            val encoded = withContext(Dispatchers.Default) { OwnerCode.encode(pin) }
            repository.updateOwnerPin(encoded)
            catalog.first { it?.settings?.ownerPin == encoded }
        }
        failures = 0
        query.value = ""
        role.value = UserRole.OWNER
        return true
    }

    fun switchToStaffMode() {
        role.value = UserRole.STAFF
        tab.value = AppTab.CATALOG
        selectedSupplier.value = null
        query.value = ""
        reading?.cancel()
        scan.value = Scan()
        undo.value = emptyMap()
    }

    fun filterBySupplier(id: String?) {
        if (role.value != UserRole.OWNER) return
        selectedSupplier.value = id
        query.value = ""
        selectTab(AppTab.CATALOG)
    }

    private fun edit(message: String, onFailure: (String) -> Unit = { events.tryEmit(it) },
                     block: suspend () -> Unit) {
        if (role.value != UserRole.OWNER) return
        viewModelScope.launch {
            changes.withLock {
                if (role.value != UserRole.OWNER) return@withLock
                try {
                    withContext(Dispatchers.IO) {
                        files.auto(db.withTransaction { repository.exportBackupJson(portable = false) })
                        block()
                    }
                    if (role.value == UserRole.OWNER) events.tryEmit(message)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (role.value == UserRole.OWNER) onFailure(e.message?.takeIf {
                        (it.firstOrNull()?.code ?: 0) in 1536..1791
                    } ?: "تعذر الحفظ. راجع البيانات والمساحة المتاحة.")
                }
            }
        }
    }

    fun updateExchangeRates(sar: Double, usd: Double) = edit("تم تحديث تكلفة الاستبدال") {
        require(sar.isFinite() && usd.isFinite() && sar >= 1 && usd >= 1)
        repository.updateRates(sar, usd)
    }
    fun setYerRounding(value: YerRoundingMode) = edit("تم حفظ التقريب") { repository.setYerRounding(value) }
    suspend fun updateOwnerPin(current: String, new: String): Boolean {
        val saved = catalog.value?.settings?.ownerPin ?: return false
        if (role.value != UserRole.OWNER || new.length !in 4..8 || !new.all(Char::isDigit)) return false
        if (!withContext(Dispatchers.Default) { OwnerCode.matches(current, saved) }) return false
        val encoded = withContext(Dispatchers.Default) { OwnerCode.encode(new) }
        repository.updateOwnerPin(encoded)
        catalog.first { it?.settings?.ownerPin == encoded }
        events.tryEmit("تم تغيير رمز المالك")
        return true
    }
    fun saveSupplier(s: Supplier) = edit("تم حفظ التاجر") { repository.saveSupplier(s) }
    fun deleteSupplier(id: String) = edit("تم حذف التاجر") {
        require(catalog.value!!.bills.none { it.supplierId == id } &&
            catalog.value!!.products.none { it.product.supplierId == id }) { "التاجر مرتبط بمنتجات أو فواتير" }
        repository.deleteSupplier(id)
    }

    fun saveProduct(p: Product, units: List<ProductUnit>) = edit("تم حفظ المنتج") {
        val data = requireNotNull(catalog.value)
        val old = data.products.find { it.product.id == p.id }
        require(data.products.none { other -> other.product.id != p.id &&
            (other.product.barcode.codes().any { it in p.barcode.codes() } ||
                (old == null && other.product.name.normalized() == p.name.normalized())) }) {
            "الصنف موجود. افتح المنتج لتعديله أو اربطه بفاتورة تاجر آخر"
        }
        val supplier = data.vendors.single { it.id == p.supplierId }
        val priceChanged = old == null || old.product.supplierId != p.supplierId ||
            old.units.map { it.purchasePrice to it.piecesPerUnit } != units.map { it.purchasePrice to it.piecesPerUnit }
        db.withTransaction {
            repository.saveProduct(p, units)
            if (priceChanged) openingBill(ProductWithDetails(p, supplier, units), data.settings)?.let {
                db.dao().insertBill(it.record())
            }
        }
        undo.value = emptyMap()
    }

    fun deleteProduct(id: String) = edit("تم حذف المنتج") {
        require(catalog.value!!.bills.none { !it.opening && it.costs.any { c -> c.productId == id } }) {
            "لا يمكن حذف منتج مرتبط بفاتورة"
        }
        repository.deleteProduct(id)
        undo.value = emptyMap()
    }

    fun setSales(values: Map<String, Double?>, revert: Boolean = false) = edit("تم تحديث أسعار البيع") {
        val before = catalog.value!!.products.flatMap { it.units }.filter { it.id in values }
            .associate { it.id to it.manualSellingPrice }
        require(before.keys == values.keys)
        repository.ledger.changeSales(values)
        undo.value = if (revert) emptyMap() else before
    }

    fun readInvoice(uris: List<Uri>, supplier: Supplier, approved: AiTarget?) {
        if (approved != selection.value || (approved == null && invoiceReader == null)) return
        if (uris.size > 20) {
            scan.value = Scan(supplier.id, error = "اختر 20 صفحة أو أقل.")
            return
        }
        if (role.value != UserRole.OWNER || scan.value.busy || uris.isEmpty()) return
        scan.value = Scan(supplier.id, busy = true)
        reading = viewModelScope.launch {
            var saved = emptyList<java.io.File>()
            try {
                val draft = withContext(Dispatchers.IO) {
                    saved = files.originals(uris)
                    ensureActive()
                    check(role.value == UserRole.OWNER && approved == selection.value)
                    if (approved == null) requireNotNull(invoiceReader).read(saved, supplier, uiState.value.settings)
                    else {
                        val reply = requestJson(approved, access.unlock(approved), saved)
                        invoiceDraft(reply, saved, supplier, uiState.value.settings)
                    }
                }
                scan.value = Scan(supplier.id, draft)
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                val message = if (saved.isEmpty()) "تعذّر فتح المستند. الحد الإجمالي 12 ميغابايت."
                    else (e as? ReaderError)?.notice ?: "تعذرت القراءة. راجع إعدادات المزوّد أو أدخل البيانات يدوياً مع المرفق."
                scan.value = Scan(supplier.id, if (saved.isEmpty()) null else
                    manual(supplier).copy(files = saved.map { it.name }, warning = message), error = message)
            }
        }
    }

    fun manual(s: Supplier) = BillDraft(currency = s.defaultCurrency,
        rate = PricingEngine.toYer(1.0, s.defaultCurrency, uiState.value.settings).toString(),
        discount = s.invoiceDiscountPercent.toString(),
        date = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date()))

    fun commit(bill: Bill) {
        if (scan.value.busy || scan.value.draft != bill.draft || role.value != UserRole.OWNER) return
        scan.value = scan.value.copy(busy = true)
        edit("حُفظت الفاتورة دون تغيير أسعار البيع", { scan.value = scan.value.copy(busy = false, error = it) }) {
            repository.ledger.commit(bill, catalog.value!!.settings)
            scan.value = Scan()
        }
    }

    suspend fun backup() = withContext(Dispatchers.IO) {
        check(role.value == UserRole.OWNER)
        db.withTransaction { repository.exportBackupJson() }
    }

    fun restore(json: String) = edit("تمت استعادة البيانات") {
        repository.importBackupJson(json).getOrThrow()
        undo.value = emptyMap()
        scan.value = Scan()
    }
    override fun onCleared() { sync.close() }
}
