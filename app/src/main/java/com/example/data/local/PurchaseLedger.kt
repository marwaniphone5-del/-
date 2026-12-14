package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.withTransaction
import com.example.domain.*
import com.google.gson.Gson
import kotlinx.coroutines.flow.map

private val gson = Gson()

@Entity(tableName = "bills")
data class BillRecord(@PrimaryKey val id: String, val saved: Long, val payload: String) {
    fun decode(): Bill = gson.fromJson(payload, Bill::class.java)
}

fun Bill.record() = BillRecord(draft.id, saved, gson.toJson(this))

class PurchaseLedger(private val db: TaseerahDatabase) {
    private val dao = db.dao()
    val bills = dao.observeBills().map { records -> records.map { it.decode() } }

    private suspend fun products(): List<ProductWithDetails> {
        val suppliers = dao.getAllSuppliersOnce().associate { it.id to it.toDomain() }
        return dao.getAllProductsWithUnitsOnce().map { it.toDomain(suppliers) }
    }

    // The v1 editor stored manual sales in supplier currency. Freeze once, never on a rate change.
    suspend fun initialize(settings: AppSettings) = db.withTransaction {
        if (dao.converted()) return@withTransaction
        convertLegacy(settings)
    }

    suspend fun convertLegacy(settings: AppSettings) {
        products().forEach { p ->
            p.units.filter { it.manualSellingPrice != null }.forEach {
                dao.setSale(it.id, PricingEngine.toYer(it.manualSellingPrice!!, p.supplier?.defaultCurrency ?: CurrencyCode.YER, settings))
            }
            if (p.units.isNotEmpty() && p.units.all { it.purchasePrice > 0 }) {
                openingBill(p, settings)?.let { dao.insertBill(it.record()) }
            }
        }
        markConverted()
    }

    suspend fun markConverted() = dao.insertBill(BillRecord(VERSION, 0, ""))

    suspend fun commit(expected: Bill, activeSettings: AppSettings) = db.withTransaction {
        val products = products()
        val supplier = dao.getAllSuppliersOnce().single { it.id == expected.supplierId }.toDomain()
        val bill = calculate(expected.draft, supplier, products)
        bill.validate(products)
        require(bill.costs == expected.costs) { "تغيرت مطابقة الأصناف، راجع الفاتورة" }
        require(dao.bills().none { bill.duplicateOf(it.decode()) }) { "هذه الفاتورة مسجلة مسبقاً" }
        dao.insertBill(bill.record())
        for (cost in bill.costs) {
            val row = cost.row
            val old = products.find { it.product.id == cost.productId }
            val base = old?.product ?: Product(id = cost.productId, storeId = supplier.storeId,
                name = row.name.trim(), category = row.category.trim().ifBlank { "عام" }, supplierId = supplier.id)
            val codes = (base.barcode.codes() + row.barcode.codes()).distinct().joinToString(" ")
            val product = base.copy(barcode = codes, updatedAt = bill.saved)
            val units = old?.units.orEmpty().toMutableList()
            fun addUnit(size: Int, name: String) {
                if (units.none { it.piecesPerUnit == size && (size == 1 || it.unitName == name || (row.size() != null && row.size() == row.copy(name = "", unit = it.unitName).size())) }) {
                    // Keep the catalog editor's base prices in the primary supplier currency.
                    val price = old?.units?.firstOrNull()?.let { it.purchasePrice / it.piecesPerUnit }
                        ?: (cost.grossPiece * bill.rate / PricingEngine.toYer(1.0, supplier.defaultCurrency, activeSettings))
                    units += ProductUnit(productId = product.id, storeId = product.storeId,
                        unitName = name, piecesPerUnit = size, purchasePrice = price * size, sortOrder = units.size)
                }
            }
            if (cost.pieces != 1) addUnit(1, "حبة")
            addUnit(cost.pieces, row.unit)
            dao.saveProductWithUnits(product.toEntity(), units.map { it.toEntity() })
        }
    }

    suspend fun changeSales(changes: Map<String, Double?>) = db.withTransaction {
        changes.forEach { (id, price) ->
            require(price == null || price.isFinite() && price > 0)
            dao.setSale(id, price)
        }
    }

    companion object { const val VERSION = "__yer_v2" }
}
