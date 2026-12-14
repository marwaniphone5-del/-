package com.example

import com.example.domain.*
import org.junit.Assert.assertEquals
import org.junit.Test

class RetailExampleTest {
    @Test fun costPerPieceIncludesFreePiecesAndDiscount() {
        val supplier = Supplier(name = "Demo", defaultCurrency = CurrencyCode.SAR)
        val row = PurchaseLine(name = "Test", unit = "Carton", quantity = "2",
            pieces = "10", freePieces = "2", price = "55")
        val draft = BillDraft(currency = CurrencyCode.SAR, rate = "140",
            lines = listOf(row), discount = "10", percent = true)
        val invoice = calculate(draft, supplier, emptyList())
        assertEquals(99.0, invoice.total, 0.0)
        assertEquals(4.5, invoice.costs.single().netPiece, 0.0)
        assertEquals(630.0, invoice.costs.single().netPiece * invoice.rate, 0.0)
    }
}
