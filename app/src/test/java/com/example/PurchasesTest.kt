package com.example

import com.example.domain.*
import com.example.data.local.*
import org.junit.Assert.*
import org.junit.Test

class PurchasesTest {
    private val vendor = Supplier(name = "التاجر")
    private val row = PurchaseLine(name = "شامبو 400 مل", price = "20", barcode = "123")
    private val draft = BillDraft(number = "107", date = "2026-12-12", currency = CurrencyCode.SAR,
        rate = "140", lines = listOf(row))
    private val item = ProductWithDetails(Product(name = row.name, category = "شامبو", supplierId = vendor.id,
        barcode = "456، 123", notes = "secret"), vendor, listOf(ProductUnit(unitName = "حبة", purchasePrice = 20.0)))
    private fun bill(d: BillDraft) = calculate(d, vendor, listOf(item))

    @Test fun bonusAndInvoiceDiscount() {
        val result = bill(draft.copy(currency = CurrencyCode.YER, rate = "1", discount = "10",
            lines = listOf(row.copy(quantity = "12", freePieces = "2", price = "1000"))))
        assertEquals(10800.0, result.total, 0.001)
        assertEquals(771.42857, result.costs.single().netPiece, 0.0001)
        assertEquals(1200.0, result.discount, 0.001)
    }

    @Test fun preventDoubleDiscountAndCheckTotal() {
        val net = bill(draft.copy(pricesAreNet = true, discount = "10", total = "20",
            lines = listOf(row.copy(discount = "15"))))
        net.validate(listOf(item))
        assertEquals(20.0, net.total, 0.001)
        val wrong = bill(draft.copy(total = "18"))
        assertThrows(IllegalArgumentException::class.java) { wrong.validate(listOf(item)) }
    }

    @Test fun allocationConservesCentsAndExcludesNonEligibleItems() {
        val many = (1..5).map { PurchaseLine(name = "صنف $it", price = "10", eligible = it != 5) }
        val result = bill(draft.copy(lines = many, discount = "1.01", percent = false))
        assertEquals(1.01, result.discount, 0.0001)
        assertEquals(48.99, result.total, 0.0001)
        assertEquals(0.0, result.costs.last().share, 0.0001)
    }

    @Test fun movementsAndRateChanges() {
        assertEquals(Movement.UP, movement(20.0, 23.0))
        assertEquals(Movement.DOWN, movement(20.0, 18.0))
        assertEquals(Movement.SAME, movement(20.0, 20.0))
        val result = bill(draft)
        val offer = Offer(result, result.costs.single())
        assertEquals(2800.0, offer.yer, 0.0001)
        assertEquals(3000.0, offer.current(AppSettings(sarToYerRate = 150.0)), 0.0001)
        assertEquals(2800.0, offer.yer, 0.0001)
    }

    @Test fun identityAndPackageConflicts() {
        val exact = match(row, listOf(item))
        assertFalse(exact.review)
        assertEquals(item.product.id, exact.id)
        assertTrue(match(row.copy(name = "شامبو 200 مل"), listOf(item)).review)
        assertTrue(match(row.copy(barcode = "789"), listOf(item)).review)
        assertTrue(match(row.copy(pieces = "12"), listOf(item)).review)
        assertTrue(match(row.copy(link = "+"), listOf(item)).review)
        assertEquals(listOf("456", "123"), "٤٥٦، ۱۲۳".codes())
    }

    @Test fun duplicateAcrossImageAndPdfAndRoundTrip() {
        val first = bill(draft.copy(files = listOf("image")))
        val next = bill(draft.copy(id = "next", number = "١٠٧", files = listOf("pdf")))
        assertTrue(first.duplicateOf(next))
        assertEquals(first, first.record().decode())
        assertFalse(first.duplicateOf(next.copy(supplierId = "different")))
    }

    @Test fun noSupplierCostOrSuggestedPricesInPublishedDocument() {
        val document = salesRow(item)
        assertEquals(setOf("name", "category", "barcode", "units"), document.keys)
        assertFalse(document.toString().contains("secret"))
        assertFalse(document.toString().contains(vendor.id))
        val unit = (document["units"] as List<*>).first() as Map<*, *>
        assertEquals(setOf("name", "sale"), unit.keys)
        assertNull(unit["sale"])
    }

    @Test fun differentBottleSizesKeepIndependentCosts() {
        val small = ProductUnit(unitName = "حبة 100مل", purchasePrice = 10.0)
        val large = ProductUnit(unitName = "حبة 200مل", purchasePrice = 19.0)
        val multi = item.copy(product = item.product.copy(name = "شامبو"), units = listOf(small, large))
        val unsized = row.copy(name = "شامبو")
        assertTrue(match(unsized, listOf(multi)).review)
        val initial = openingBill(multi, AppSettings())!!
        val new = calculate(draft.copy(currency = CurrencyCode.YER, rate = "1",
            lines = listOf(unsized.copy(unit = "حبة 200مل", price = "22"))), vendor, listOf(multi))
        new.validate(listOf(multi))
        val offers = listOf(new, initial).history().getValue(multi.product.id)
        assertEquals(10.0, offers.priceFor(small)!!, 0.0001)
        assertEquals(22.0, offers.priceFor(large)!!, 0.0001)
    }
}
