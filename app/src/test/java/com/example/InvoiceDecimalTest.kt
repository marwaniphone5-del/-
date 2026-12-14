package com.example

import com.example.domain.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class InvoiceDecimalTest {
    private val supplier = Supplier(name = "Demo")
    private val row = PurchaseLine(name = "Sample", price = "١٫٠٠٤٩٩٩٩٩٩٩٩٩٩٩٩٩")
    private val draft = BillDraft(
        number = "1", date = "2026-01-01", currency = CurrencyCode.SAR,
        rate = "١٤٠٫٥", lines = listOf(row)
    )
    private fun price(input: BillDraft) = calculate(input, supplier, emptyList())

    @Test fun roundsOnlyAfterParsingTheExactInputAndUsesArabicRate() {
        val bill = price(draft.copy(total = "١٫٠٠"))
        bill.validate(emptyList())
        assertEquals(1.0, bill.total, 0.0)
        assertEquals(140.5, Offer(bill, bill.costs.single()).yer, 0.0)
        assertEquals(1.01, price(draft.copy(lines = listOf(row.copy(price = "1.005")))).total, 0.0)
    }

    @Test fun decimalSumAndHalfCentReconciliationUseTheSameRoundingRule() {
        val lines = listOf(row.copy(price = "0.10"), PurchaseLine(name = "Second", price = "0.20"))
        val bill = price(draft.copy(lines = lines, total = "0.295"))
        assertEquals(0.30, bill.total, 0.0)
        bill.validate(emptyList())
        assertThrows(IllegalArgumentException::class.java) {
            price(draft.copy(lines = lines, total = "0.305")).validate(emptyList())
        }
    }

    @Test fun rejectsUnboundedValuesAndLossyStorage() {
        for (input in listOf(
            draft.copy(discount = "100.0000000000000001"),
            draft.copy(rate = "1e-999999999"),
            draft.copy(lines = listOf(row.copy(price = "999999999999.99999999", quantity = "1000000")))
        )) {
            assertThrows(IllegalArgumentException::class.java) { price(input) }
        }
    }
}
