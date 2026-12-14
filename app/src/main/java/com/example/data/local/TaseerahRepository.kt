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

class TaseerahRepository(
    private val dao: TaseerahDao,
    private val settingsStore: SettingsDataStore
) {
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
        if (!settingsStore.isSeeded() && dao.getSupplierCount() == 0) {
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

    suspend fun exportBackupJson(): String {
        val currentSettings = settingsStore.getSettingsOnce()
        val supplierList = dao.getAllSuppliersOnce().map { it.toDomain() }
        val productRelations = dao.getAllProductsWithUnitsOnce()

        val root = JSONObject().apply {
            put("version", 1)
            put("exported_at", System.currentTimeMillis())
            put("store_id", currentSettings.storeId)
            put("settings", JSONObject().apply {
                put("store_id", currentSettings.storeId)
                put("active_currency", currentSettings.activeCurrency.name)
                put("sar_to_yer_rate", currentSettings.sarToYerRate)
                put("usd_to_yer_rate", currentSettings.usdToYerRate)
                put("yer_rounding", currentSettings.yerRounding.name)
                put("owner_pin", currentSettings.ownerPin)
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
                        put("image_uri", p.imageUri)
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
            val fallbackStoreId = root.optString("store_id", AppSettings.DEFAULT_STORE_ID)

            root.optJSONObject("settings")?.let { sObj ->
                val importedSettings = AppSettings(
                    storeId = sObj.optString("store_id", fallbackStoreId),
                    activeCurrency = CurrencyCode.fromString(sObj.optString("active_currency", "YER")),
                    sarToYerRate = sObj.optDouble("sar_to_yer_rate", 430.0).coerceAtLeast(1.0),
                    usdToYerRate = sObj.optDouble("usd_to_yer_rate", 1620.0).coerceAtLeast(1.0),
                    yerRounding = YerRoundingMode.fromString(sObj.optString("yer_rounding", "NEAREST_50")),
                    ownerPin = sObj.optString("owner_pin", "1234").ifBlank { "1234" }
                )
                settingsStore.replaceSettings(importedSettings)
            }

            val suppliersArray = root.optJSONArray("suppliers") ?: JSONArray()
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
                            defaultCurrency = CurrencyCode.fromString(obj.optString("default_currency")).name,
                            invoiceDiscountPercent = obj.optDouble("invoice_discount_percent", 0.0),
                            annualDiscountPercent = obj.optDouble("annual_discount_percent", 0.0),
                            defaultProfitMarginPercent = obj.optDouble("default_profit_margin_percent", 20.0),
                            updatedAt = obj.optLong("updated_at", System.currentTimeMillis())
                        )
                    )
                }
            }

            val productsArray = root.optJSONArray("products") ?: JSONArray()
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
                        imageUri = obj.optString("image_uri", ""),
                        notes = obj.optString("notes", ""),
                        updatedAt = obj.optLong("updated_at", System.currentTimeMillis())
                    )
                )
                val unitsArray = obj.optJSONArray("units") ?: JSONArray()
                for (j in 0 until unitsArray.length()) {
                    val uObj = unitsArray.getJSONObject(j)
                    val manualPrice = if (uObj.isNull("manual_selling_price")) {
                        null
                    } else {
                        uObj.optDouble("manual_selling_price").takeIf { !it.isNaN() && it > 0.0 }
                    }
                    unitEntities.add(
                        ProductUnitEntity(
                            id = uObj.getString("id"),
                            productId = productId,
                            storeId = storeId,
                            unitName = uObj.getString("unit_name"),
                            piecesPerUnit = uObj.optInt("pieces_per_unit", 1).coerceAtLeast(1),
                            purchasePrice = uObj.optDouble("purchase_price", 0.0),
                            manualSellingPrice = manualPrice,
                            sortOrder = uObj.optInt("sort_order", j)
                        )
                    )
                }
            }

            dao.replaceAllData(supplierEntities, productEntities, unitEntities)
            settingsStore.markSeeded()
            productEntities.size
        }
    }

    suspend fun exportPriceListCsv(): String {
        val currentSettings = settingsStore.getSettingsOnce()
        val supplierMap = dao.getAllSuppliersOnce().associate { it.id to it.toDomain() }
        val products = dao.getAllProductsWithUnitsOnce().map { it.toDomain(supplierMap) }

        val sb = StringBuilder()
        // UTF-8 BOM so Microsoft Excel / Google Sheets render Arabic headers properly
        sb.append('\uFEFF')
        sb.appendLine("المنتج,التصنيف,الوحدة/الحجم,الباركود,سعر البيع (يمني YER),سعر البيع (سعودي SAR),سعر البيع (دولار USD)")

        fun escapeCsv(value: String): String {
            val escaped = value.replace("\"", "\"\"")
            return "\"$escaped\""
        }

        products.forEach { item ->
            item.units.forEach { unit ->
                val priceYer = PricingEngine.computeUnitPricing(unit, item.supplier, currentSettings, CurrencyCode.YER).finalSellingDisplay
                val priceSar = PricingEngine.computeUnitPricing(unit, item.supplier, currentSettings, CurrencyCode.SAR).finalSellingDisplay
                val priceUsd = PricingEngine.computeUnitPricing(unit, item.supplier, currentSettings, CurrencyCode.USD).finalSellingDisplay
                sb.appendLine(
                    listOf(
                        escapeCsv(item.product.name),
                        escapeCsv(item.product.category),
                        escapeCsv(unit.unitName),
                        escapeCsv(item.product.barcode),
                        PricingEngine.formatNumber(priceYer, decimals = false),
                        PricingEngine.formatNumber(priceSar, decimals = true),
                        PricingEngine.formatNumber(priceUsd, decimals = true)
                    ).joinToString(",")
                )
            }
        }
        return sb.toString()
    }
}
