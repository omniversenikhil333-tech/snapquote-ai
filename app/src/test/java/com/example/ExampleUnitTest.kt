package com.example

import com.example.data.model.ItemType
import com.example.data.model.QuoteEntity
import com.example.data.model.QuoteItemEntity
import com.example.data.model.TradeType
import com.example.domain.QuoteCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun testDeterministicMathEngine_CalculatesAccurately() {
        val quote = QuoteEntity(
            title = "Pinhole Copper Leak",
            tradeType = TradeType.PLUMBING.name,
            laborHours = 3.0,
            laborRate = 100.0, // Labor = $300.00
            markupPercent = 25.0,
            taxPercent = 10.0
        )

        val items = listOf(
            QuoteItemEntity(
                quoteId = "1",
                itemType = ItemType.MATERIAL.name,
                name = "Copper Pipe",
                quantity = 2.0,
                unit = "length",
                unitCost = 40.0 // $80.00
            ),
            QuoteItemEntity(
                quoteId = "1",
                itemType = ItemType.MATERIAL.name,
                name = "Couplings",
                quantity = 4.0,
                unit = "ea",
                unitCost = 5.0 // $20.00
            ),
            QuoteItemEntity(
                quoteId = "1",
                itemType = ItemType.EQUIPMENT.name,
                name = "ProPress Tool Rental",
                quantity = 1.0,
                unit = "day",
                unitCost = 50.0 // $50.00
            )
        )

        val breakdown = QuoteCalculator.calculate(quote, items)

        // Materials = 80 + 20 = $100.00
        assertEquals(100.0, breakdown.materialsSubtotal, 0.001)

        // Labor = 3.0 * $100 = $300.00
        assertEquals(300.0, breakdown.laborSubtotal, 0.001)

        // Equipment = $50.00
        assertEquals(50.0, breakdown.equipmentSubtotal, 0.001)

        // Direct Cost = 100 + 300 + 50 = $450.00
        assertEquals(450.0, breakdown.directCostTotal, 0.001)

        // Markup = 450 * 0.25 = $112.50
        assertEquals(112.50, breakdown.markupAmount, 0.001)

        // Subtotal with Markup = 450 + 112.50 = $562.50
        assertEquals(562.50, breakdown.subtotalWithMarkup, 0.001)

        // Tax = 562.50 * 0.10 = $56.25
        assertEquals(56.25, breakdown.taxAmount, 0.001)

        // Grand Total = 562.50 + 56.25 = $618.75
        assertEquals(618.75, breakdown.grandTotal, 0.001)

        assertTrue(breakdown.grossProfitMarginPercent > 0.0)
    }

    @Test
    fun testCurrencyFormatting() {
        val formatted = QuoteCalculator.formatCurrency(1245.50)
        assertTrue(formatted.contains("1,245.50") || formatted.contains("1245.50"))
    }

    @Test
    fun testBrandNewInstallation_ZeroQuotesAndRevenue() {
        val quotes = emptyList<com.example.data.model.QuoteWithItems>()
        var totalRevenue = 0.0
        val quotesThisMonth = quotes.size

        quotes.forEach { item ->
            val breakdown = QuoteCalculator.calculate(item.quote, item.items)
            if (item.quote.status == com.example.data.model.QuoteStatus.ACCEPTED.name) {
                totalRevenue += breakdown.grandTotal
            }
        }

        assertEquals(0, quotesThisMonth)
        assertEquals(0.0, totalRevenue, 0.001)
        assertEquals("$0.00", QuoteCalculator.formatCurrency(totalRevenue))
    }
}
