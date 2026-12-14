package com.example.data.local

import com.example.domain.AppSettings
import com.example.domain.CurrencyCode
import com.example.domain.PricingEngine
import com.example.domain.Product
import com.example.domain.ProductUnit
import com.example.domain.ProductWithDetails
import com.example.domain.Supplier
import com.example.domain.YerRoundingMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import androidx.room.withTransaction

private fun JSONObject.money(key: String, fallback: Double): Double =
    if (has(key)) getDouble(key).also { require(it.isFinite() && it >= 0.0) } else fallback

private fun JSONObject.currency(key: String): CurrencyCode {
    if (!has(key)) return CurrencyCode.YER // legacy backup
    return CurrencyCode.entries.single { it.name.equals(getString(key), ignoreCase = true) }
}

private val builtInImages = setOf(SeedData.IMG_CARE, SeedData.IMG_CREAM, SeedData.IMG_PERFUME, SeedData.IMG_SHAMPOO)

class TaseerahRepository(
    private val db: TaseerahDatabase,
    private val settingsStore: SettingsDataStore
) {
    private val dao = db.dao()
    val ledger = PurchaseLedger(db)
    val settings: Flow<AppSettings> = settingsStore.settingsFlow

    val suppliers: Flow<List<Supplier>> = dao.observeSuppliers().map { list ->
        list.map { it.toDomain() }
    }

    val productsWithDetails: Flow<List<ProductWithDetails>> = combine(
        dao.observeProductsWithUnits(),
        suppliers
    ) { relations, supplierList ->
        val supplierMap = supplierList.associateBy { it.id }
        relations.map { it.toDomain(supplierMap) }
    }

    suspend fun ensureSeeded() {
        if (!settingsStore.isSeeded() && dao.getSupplierCount() == 0 && dao.getAllProductsWithUnitsOnce().isEmpty()) {
            val seedSuppliers = SeedData.createSuppliers().map { it.toEntity() }
            val seedProductsWithUnits = SeedData.createProductsAndUnits()
            val productEntities = seedProductsWithUnits.map { it.first.toEntity() }
            val unitEntities = seedProductsWithUnits.flatMap { (product, units) ->
                units.map { it.toEntity(product.id) }
            }
            dao.replaceAllData(seedSuppliers, productEntities, unitEntities)
            settingsStore.markSeeded()
        }
    }

    suspend fun setActiveCurrency(currency: CurrencyCode) = settingsStore.setActiveCurrency(currency)
    suspend fun updateRates(sarToYer: Double, usdToYer: Double) = settingsStore.updateRates(sarToYer, usdToYer)
    suspend fun setYerRounding(mode: YerRoundingMode) = settingsStore.setYerRounding(mode)
    suspend fun updateOwnerPin(pin: String) = settingsStore.updateOwnerPin(pin)
    suspend fun updateStoreId(storeId: String) = settingsStore.updateStoreId(storeId)

    suspend fun saveSupplier(supplier: Supplier) {
        val currentStoreId = settingsStore.getSettingsOnce().storeId
        dao.upsertSupplier(
            supplier.copy(
                storeId = supplier.storeId.ifBlank { currentStoreId },
                updatedAt = System.currentTimeMillis()
            ).toEntity()
        )
    }

    suspend fun deleteSupplier(supplierId: String) {
        dao.deleteSupplier(supplierId)
    }

    suspend fun saveProduct(product: Product, units: List<ProductUnit>) {
        val currentStoreId = settingsStore.getSettingsOnce().storeId
        val cleanProduct = product.copy(
            storeId = product.storeId.ifBlank { currentStoreId },
            updatedAt = System.currentTimeMillis()
        )
        val cleanUnits = units.mapIndexed { index, unit ->
            unit.copy(
                productId = cleanProduct.id,
                storeId = cleanProduct.storeId,
                sortOrder = index
            ).toEntity(cleanProduct.id)
        }
        dao.saveProductWithUnits(cleanProduct.toEntity(), cleanUnits)
    }

    suspend fun deleteProduct(productId: String) {
        dao.deleteProduct(productId)
    }

    suspend fun exportBackupJson(portable: Boolean = true): String {
        val currentSettings = settingsStore.getSettingsOnce()
        val supplierList = dao.getAllSuppliersOnce().map { it.toDomain() }
        val productRelations = dao.getAllProductsWithUnitsOnce()

        val root = JSONObject().apply {
            put("version", 2)
            put("bills", JSONArray().apply {
                dao.bills().forEach { put(JSONObject(it.payload)) }
            })
            put("exported_at", System.currentTimeMillis())
            put("store_id", currentSettings.storeId)
            put("settings", JSONObject().apply {
                put("store_id", currentSettings.storeId)
                put("active_currency", currentSettings.activeCurrency.name)
                put("sar_to_yer_rate", currentSettings.sarToYerRate)
                put("usd_to_yer_rate", currentSettings.usdToYerRate)
                put("yer_rounding", currentSettings.yerRounding.name)

            })
            put("suppliers", JSONArray().apply {
                supplierList.forEach { s ->
                    put(JSONObject().apply {
                        put("id", s.id)
                        put("store_id", s.storeId)
                        put("name", s.name)
                        put("phone", s.phone)
                        put("notes", s.notes)
                        put("default_currency", s.defaultCurrency.name)
                        put("invoice_discount_percent", s.invoiceDiscountPercent)
                        put("annual_discount_percent", s.annualDiscountPercent)
                        put("default_profit_margin_percent", s.defaultProfitMarginPercent)
                        put("updated_at", s.updatedAt)
                    })
                }
            })
            put("products", JSONArray().apply {
                productRelations.forEach { rel ->
                    val p = rel.product
                    put(JSONObject().apply {
                        put("id", p.id)
                        put("store_id", p.storeId)
                        put("name", p.name)
                        put("category", p.category)
                        put("supplier_id", p.supplierId)
                        put("barcode", p.barcode)
                        put("image_uri", p.imageUri.takeIf { !portable || it in builtInImages }.orEmpty())
                        put("notes", p.notes)
                        put("updated_at", p.updatedAt)
                        put("units", JSONArray().apply {
                            rel.units.sortedBy { it.sortOrder }.forEach { u ->
                                put(JSONObject().apply {
                                    put("id", u.id)
                                    put("unit_name", u.unitName)
                                    put("pieces_per_unit", u.piecesPerUnit)
                                    put("purchase_price", u.purchasePrice)
                                    if (u.manualSellingPrice != null) {
                                        put("manual_selling_price", u.manualSellingPrice)
                                    } else {
                                        put("manual_selling_price", JSONObject.NULL)
                                    }
                                    put("sort_order", u.sortOrder)
                                })
                            }
                        })
                    })
                }
            })
        }
        return root.toString(2)
    }

    suspend fun importBackupJson(jsonText: String): Result<Int> {
        return runCatching {
            val root = JSONObject(jsonText)
            val version = root.getInt("version")
            require(version in 1..2)
            val oldSettings = settingsStore.getSettingsOnce()
            val fallbackStoreId = root.optString("store_id", AppSettings.DEFAULT_STORE_ID)

            val importedSettings = root.getJSONObject("settings").let { sObj ->
                AppSettings(
                    storeId = sObj.optString("store_id", fallbackStoreId),
                    activeCurrency = sObj.currency("active_currency"),
                    sarToYerRate = sObj.money("sar_to_yer_rate", 430.0).also { require(it > 0.0) },
                    usdToYerRate = sObj.money("usd_to_yer_rate", 1620.0).also { require(it > 0.0) },
                    yerRounding = YerRoundingMode.fromString(sObj.optString("yer_rounding", "NEAREST_50")),
                    ownerPin = oldSettings.ownerPin
                )

            }

            val suppliersArray = root.getJSONArray("suppliers")
            val supplierEntities = buildList {
                for (i in 0 until suppliersArray.length()) {
                    val obj = suppliersArray.getJSONObject(i)
                    add(
                        SupplierEntity(
                            id = obj.getString("id"),
                            storeId = obj.optString("store_id", fallbackStoreId),
                            name = obj.getString("name"),
                            phone = obj.optString("phone", ""),
                            notes = obj.optString("notes", ""),
                            defaultCurrency = obj.currency("default_currency").name,
                            invoiceDiscountPercent = obj.money("invoice_discount_percent", 0.0),
                            annualDiscountPercent = obj.money("annual_discount_percent", 0.0),
                            defaultProfitMarginPercent = obj.money("default_profit_margin_percent", 20.0),
                            updatedAt = obj.optLong("updated_at", System.currentTimeMillis())
                        )
                    )
                }
            }

            val productsArray = root.getJSONArray("products")
            // A portable backup cannot grant access to a new local file or remote URL.
            val knownImages = dao.getAllProductsWithUnitsOnce().associate { it.product.id to it.product.imageUri }
            val productEntities = mutableListOf<ProductEntity>()
            val unitEntities = mutableListOf<ProductUnitEntity>()

            for (i in 0 until productsArray.length()) {
                val obj = productsArray.getJSONObject(i)
                val productId = obj.getString("id")
                val storeId = obj.optString("store_id", fallbackStoreId)
                productEntities.add(
                    ProductEntity(
                        id = productId,
                        storeId = storeId,
                        name = obj.getString("name"),
                        category = obj.optString("category", "عام"),
                        supplierId = obj.optString("supplier_id", ""),
                        barcode = obj.optString("barcode", ""),
                        imageUri = obj.optString("image_uri", "").takeIf {
                            it in builtInImages || it == knownImages[productId]
                        }.orEmpty(),
                        notes = obj.optString("notes", ""),
                        updatedAt = obj.optLong("updated_at", System.currentTimeMillis())
                    )
                )
                val unitsArray = obj.getJSONArray("units")
                for (j in 0 until unitsArray.length()) {
                    val uObj = unitsArray.getJSONObject(j)
                    val manualPrice = if (uObj.isNull("manual_selling_price")) {
                        null
                    } else {
                        uObj.money("manual_selling_price", 0.0).takeIf { it > 0.0 }
                    }
                    unitEntities.add(
                        ProductUnitEntity(
                            id = uObj.getString("id"),
                            productId = productId,
                            storeId = storeId,
                            unitName = uObj.getString("unit_name"),
                            piecesPerUnit = if (uObj.has("pieces_per_unit")) {
                                val pieces = uObj.getDouble("pieces_per_unit")
                                require(pieces > 0 && pieces == pieces.toInt().toDouble())
                                pieces.toInt()
                            } else 1,
                            purchasePrice = uObj.money("purchase_price", 0.0),
                            manualSellingPrice = manualPrice,
                            sortOrder = uObj.optInt("sort_order", j)
                        )
                    )
                }
            }

            require(supplierEntities.all {
                it.id.isNotBlank() && it.invoiceDiscountPercent <= 100 && it.annualDiscountPercent <= 100
            })
            require(productEntities.all { it.id.isNotBlank() })
            require(unitEntities.all { it.id.isNotBlank() })
            require(productEntities.distinctBy { it.id }.size == productEntities.size)
            require(unitEntities.distinctBy { it.id }.size == unitEntities.size)
            require(supplierEntities.distinctBy { it.id }.size == supplierEntities.size)
            val bills = if (version == 2) root.getJSONArray("bills") else JSONArray()
            db.withTransaction {
                dao.clearBills()
                dao.replaceAllData(supplierEntities, productEntities, unitEntities)
                if (version == 1) ledger.convertLegacy(importedSettings) else {
                    ledger.markConverted()
                    val seen = mutableSetOf(PurchaseLedger.VERSION)
                    for (i in 0 until bills.length()) {
                        val b = BillRecord("", 0, bills.getJSONObject(i).toString()).decode()
                        require(b.draft.id.isNotBlank() && seen.add(b.draft.id))
                        require(b.manualUnits.orEmpty().values.all { it.isFinite() && it >= 0 })
                        require(b.rate.isFinite() && b.rate > 0 && b.costs.isNotEmpty())
                        require(b.draft.currency in CurrencyCode.entries)
                        require(b.draft.currency != CurrencyCode.YER || b.rate == 1.0)
                        require(b.draft.lines.size == b.costs.size && b.supplierId.isNotBlank())
                        require(b.total.isFinite() && b.discount.isFinite())
                        require(b.draft.files.all { it.matches(Regex("[a-f0-9]{64}[.](jpg|pdf|img)")) })
                        require(b.costs.all {
                            it.pieces > 0 && it.row.quantity.toInt() > 0 && it.row.freePieces.toInt() >= 0 &&
                                it.row.name.isNotBlank() && it.productId.isNotBlank() && listOf(it.net, it.gross, it.share, it.lineDiscount)
                                    .all { value -> value.isFinite() && value >= 0 }
                        })
                        dao.insertBill(b.record())
                    }
                }
            }
            settingsStore.replaceSettings(importedSettings)
            settingsStore.markSeeded()
            productEntities.size
        }
    }

}
