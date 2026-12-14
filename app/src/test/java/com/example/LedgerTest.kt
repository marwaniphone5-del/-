package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.*
import com.example.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LedgerTest {
    @Test fun preservesLegacySaleAndHistoryAcrossTwoSuppliers() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, TaseerahDatabase::class.java).build()
        try {
            runBlocking {
                val dao = db.dao()
                val ledger = PurchaseLedger(db)
                val s1 = Supplier(name = "الأول", defaultCurrency = CurrencyCode.SAR)
                val s2 = Supplier(name = "الثاني")
                val settings = AppSettings(sarToYerRate = 140.0)
                val p = Product(name = "كريم", category = "عناية", barcode = "890", supplierId = s1.id)
                val u = ProductUnit(productId = p.id, unitName = "حبة", purchasePrice = 20.0, manualSellingPrice = 25.0)
                dao.upsertSuppliers(listOf(s1.toEntity(), s2.toEntity()))
                dao.saveProductWithUnits(p.toEntity(), listOf(u.toEntity()))
                ledger.initialize(settings)
                ledger.initialize(settings.copy(sarToYerRate = 120.0))
                val line = PurchaseLine(name = p.name, barcode = p.barcode, price = "23")
                val d = BillDraft(number = "1", date = "2026-12-12", currency = CurrencyCode.SAR, rate = "140", lines = listOf(line))
                val products = listOf(ProductWithDetails(p, s1, listOf(u)))
                val bill = calculate(d, s1, products)
                ledger.commit(bill, settings)
                assertTrue(runCatching { ledger.commit(bill, settings) }.isFailure)
                ledger.commit(calculate(d.copy(id = "2", currency = CurrencyCode.YER, rate = "1",
                    lines = listOf(line.copy(price = "3100"))), s2, products), settings)
                val only = dao.getAllProductsWithUnitsOnce().single()
                assertEquals(3500.0, only.units.single().manualSellingPrice!!, 0.0001)
                val history = dao.bills().map { it.decode() }.history().getValue(p.id)
                assertEquals(3, history.size)
                assertEquals(3100.0, history.first { it.bill.supplierId == s2.id }.yer, 0.0001)
                assertEquals(3220.0, history.first { it.bill.supplierId == s1.id }.yer, 0.0001)

                val repo = TaseerahRepository(db, SettingsDataStore(context))
                val json = repo.exportBackupJson()
                assertFalse(JSONObject(json).getJSONObject("settings").has("owner_pin"))
                val bytes = ByteArrayOutputStream()
                val files = ShopFiles(context)
                files.backup(bytes, json)
                dao.clearBills()
                val text = files.restore(bytes.toByteArray().inputStream())
                assertEquals(1, repo.importBackupJson(text).getOrThrow())
                assertEquals(3, dao.bills().size)
                assertEquals(3500.0, dao.getAllProductsWithUnitsOnce().single().units.single().manualSellingPrice!!, 0.0001)
                assertTrue(repo.importBackupJson("{}").isFailure)
                assertEquals(3, dao.bills().size)
            }
        } finally { db.close() }
    }

    @Test fun spreadsheetContainsOnlyApprovedYerSale() {
        val p = Product(name = "كريم", category = "عناية", supplierId = "private")
        val u = ProductUnit(productId = p.id, unitName = "حبة", purchasePrice = 123.45, manualSellingPrice = 3500.0)
        val bytes = ByteArrayOutputStream()
        priceExcel(bytes, listOf(ProductWithDetails(p, null, listOf(u))))
        var xml = ""
        ZipInputStream(bytes.toByteArray().inputStream()).use { zip ->
            while (true) {
                val file = zip.nextEntry ?: break
                if (file.name.endsWith("sheet1.xml")) xml = zip.readBytes().decodeToString()
            }
        }
        assertTrue(xml.contains("3500"))
        assertFalse(xml.contains("123.45"))
    }
}
