package com.example

import com.example.domain.AppSettings
import com.example.domain.CurrencyCode
import com.example.domain.PricingEngine
import com.example.domain.Product
import com.example.domain.ProductUnit
import com.example.domain.ProductWithDetails
import com.example.domain.Supplier
import com.example.domain.YerRoundingMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PricingEngineTest {

    private val defaultSettings = AppSettings(
        activeCurrency = CurrencyCode.YER,
        sarToYerRate = 430.0,
        usdToYerRate = 1620.0,
        yerRounding = YerRoundingMode.NEAREST_50
    )

    @Test
    fun calculatesSupplierDiscountsMarginAndYerRoundingAccurately() {
        val sarSupplier = Supplier(
            id = "s1",
            name = "مورد سعودي",
            defaultCurrency = CurrencyCode.SAR,
            invoiceDiscountPercent = 10.0,
            annualDiscountPercent = 5.0,
            defaultProfitMarginPercent = 25.0
        )
        val unit = ProductUnit(
            id = "u1",
            unitName = "حبة",
            piecesPerUnit = 1,
            purchasePrice = 10.0 // 10 SAR
        )

        // In SAR: netCost = 10 * 0.90 = 9.0 SAR; after annual = 9.0 * 0.95 = 8.55 SAR; suggested = 9.0 * 1.25 = 11.25 SAR
        val sarPricing = PricingEngine.computeUnitPricing(unit, sarSupplier, defaultSettings, CurrencyCode.SAR)
        assertEquals(10.0, sarPricing.purchasePriceDisplay, 0.001)
        assertEquals(9.0, sarPricing.netCostDisplay, 0.001)
        assertEquals(8.55, sarPricing.netCostAfterAnnualDisplay, 0.001)
        assertEquals(11.25, sarPricing.finalSellingDisplay, 0.001)

        // In YER (rate 430): raw selling = 11.25 * 430 = 4837.5 -> rounded to nearest 50 = 4850.0
        val yerPricing = PricingEngine.computeUnitPricing(unit, sarSupplier, defaultSettings, CurrencyCode.YER)
        assertEquals(3870.0, yerPricing.netCostDisplay, 0.001)
        assertEquals(4850.0, yerPricing.finalSellingDisplay, 0.001)

        // With NEAREST_100: 4837.5 -> 4800.0
        val yer100 = PricingEngine.computeUnitPricing(
            unit,
            sarSupplier,
            defaultSettings.copy(yerRounding = YerRoundingMode.NEAREST_100),
            CurrencyCode.YER
        )
        assertEquals(4800.0, yer100.finalSellingDisplay, 0.001)
    }

    @Test
    fun identifiesCheapestSupplierPerPieceAcrossCurrencies() {
        val yerSupplier = Supplier(
            id = "s_yer",
            name = "تاجر يمني",
            defaultCurrency = CurrencyCode.YER,
            invoiceDiscountPercent = 5.0,
            defaultProfitMarginPercent = 20.0
        )
        val sarSupplier = Supplier(
            id = "s_sar",
            name = "تاجر سعودي",
            defaultCurrency = CurrencyCode.SAR,
            invoiceDiscountPercent = 10.0,
            defaultProfitMarginPercent = 20.0
        )

        // Product A (YER): 2400 * 0.95 = 2280 YER per piece
        val prodA = ProductWithDetails(
            product = Product(id = "pA", name = "شامبو أ", category = "شامبو", supplierId = "s_yer"),
            supplier = yerSupplier,
            units = listOf(ProductUnit(id = "uA", unitName = "حبة", piecesPerUnit = 1, purchasePrice = 2400.0))
        )
        // Product B (SAR): 5.0 SAR * 0.90 = 4.5 SAR * 430 = 1935 YER per piece (CHEAPER!)
        val prodB = ProductWithDetails(
            product = Product(id = "pB", name = "شامبو ب", category = "شامبو", supplierId = "s_sar"),
            supplier = sarSupplier,
            units = listOf(ProductUnit(id = "uB", unitName = "حبة", piecesPerUnit = 1, purchasePrice = 5.0))
        )

        val cheapest = PricingEngine.findCheapestProductIdsInCategory(listOf(prodA, prodB), defaultSettings)
        assertTrue(cheapest.contains("pB"))
        assertEquals(1, cheapest.size)
    }
}
