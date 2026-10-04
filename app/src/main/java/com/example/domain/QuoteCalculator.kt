package com.example.domain

import com.example.data.model.ItemType
import com.example.data.model.QuoteEntity
import com.example.data.model.QuoteItemEntity
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.max
import kotlin.math.round

data class QuoteBreakdown(
    val materialsSubtotal: Double,
    val laborSubtotal: Double,
    val equipmentSubtotal: Double,
    val feesSubtotal: Double,
    val customSubtotal: Double = 0.0,
    val directCostTotal: Double,
    val markupPercent: Double,
    val markupAmount: Double,
    val subtotalWithMarkup: Double,
    val discountAmount: Double,
    val taxableSubtotal: Double,
    val taxPercent: Double,
    val taxAmount: Double,
    val grandTotal: Double,
    val estimatedGrossProfit: Double,
    val grossProfitMarginPercent: Double
) {
    val formattedGrandTotal: String get() = QuoteCalculator.formatCurrency(grandTotal)
    val formattedMaterials: String get() = QuoteCalculator.formatCurrency(materialsSubtotal)
    val formattedLabor: String get() = QuoteCalculator.formatCurrency(laborSubtotal)
    val formattedEquipment: String get() = QuoteCalculator.formatCurrency(equipmentSubtotal)
    val formattedCustom: String get() = QuoteCalculator.formatCurrency(customSubtotal)
    val formattedMarkup: String get() = QuoteCalculator.formatCurrency(markupAmount)
    val formattedTax: String get() = QuoteCalculator.formatCurrency(taxAmount)
    val formattedProfit: String get() = QuoteCalculator.formatCurrency(estimatedGrossProfit)
}

object QuoteCalculator {

    private val currencyFormatter: NumberFormat = NumberFormat.getCurrencyInstance(Locale.US)

    fun formatCurrency(amount: Double): String {
        val safe = if (amount.isNaN() || amount.isInfinite()) 0.0 else amount
        return currencyFormatter.format(safe)
    }

    /**
     * Strictly deterministic calculation engine.
     * All totals, markups, taxes, and profits are calculated purely by Android application logic.
     * AI NEVER performs multiplication, addition, subtotal, markup, or tax calculation.
     */
    fun calculate(quote: QuoteEntity, items: List<QuoteItemEntity>): QuoteBreakdown {
        var materials = 0.0
        var equipment = 0.0
        var fees = 0.0
        var additionalLaborItems = 0.0
        var customSubtotal = 0.0

        for (item in items) {
            val safeQty = if (item.quantity.isNaN() || item.quantity.isInfinite() || item.quantity < 0.0) 0.0 else item.quantity
            val safePrice = if (item.unitCost.isNaN() || item.unitCost.isInfinite() || item.unitCost < 0.0) 0.0 else item.unitCost
            val itemTotal = roundToCents(safeQty * safePrice)
            when (item.itemType) {
                ItemType.MATERIAL.name -> materials += itemTotal
                ItemType.EQUIPMENT.name -> equipment += itemTotal
                ItemType.PERMIT_FEE.name -> fees += itemTotal
                ItemType.LABOR.name -> additionalLaborItems += itemTotal
                ItemType.CUSTOM.name -> customSubtotal += itemTotal
                else -> materials += itemTotal
            }
        }

        materials = roundToCents(materials)
        equipment = roundToCents(equipment)
        fees = roundToCents(fees)
        customSubtotal = roundToCents(customSubtotal)

        val safeLaborHours = if (quote.laborHours.isNaN() || quote.laborHours.isInfinite() || quote.laborHours < 0.0) 0.0 else quote.laborHours
        val safeLaborRate = if (quote.laborRate.isNaN() || quote.laborRate.isInfinite() || quote.laborRate < 0.0) 0.0 else quote.laborRate
        val baseLabor = roundToCents(safeLaborHours * safeLaborRate)
        val laborSubtotal = roundToCents(baseLabor + additionalLaborItems)

        val directCostTotal = roundToCents(materials + laborSubtotal + equipment + fees + customSubtotal)

        val safeMarkupPercent = if (quote.markupPercent.isNaN() || quote.markupPercent.isInfinite() || quote.markupPercent < 0.0) 0.0 else quote.markupPercent
        val markupAmount = roundToCents(directCostTotal * (safeMarkupPercent / 100.0))

        val subtotalWithMarkup = roundToCents(directCostTotal + markupAmount)

        val safeDiscount = if (quote.discountAmount.isNaN() || quote.discountAmount.isInfinite() || quote.discountAmount < 0.0) 0.0 else quote.discountAmount
        val taxableSubtotal = max(0.0, roundToCents(subtotalWithMarkup - safeDiscount))

        val safeTaxPercent = if (quote.taxPercent.isNaN() || quote.taxPercent.isInfinite() || quote.taxPercent < 0.0) 0.0 else quote.taxPercent
        val taxAmount = roundToCents(taxableSubtotal * (safeTaxPercent / 100.0))

        val grandTotal = roundToCents(taxableSubtotal + taxAmount)

        // Estimated profit = Markup amount + 75% of contractor labor allocation
        val laborContribution = roundToCents(laborSubtotal * 0.75)
        val estimatedGrossProfit = roundToCents(markupAmount + laborContribution - safeDiscount)
        val profitMargin = if (grandTotal > 0.0) {
            roundToCents((estimatedGrossProfit / grandTotal) * 100.0)
        } else 0.0

        return QuoteBreakdown(
            materialsSubtotal = materials,
            laborSubtotal = laborSubtotal,
            equipmentSubtotal = equipment,
            feesSubtotal = fees,
            customSubtotal = customSubtotal,
            directCostTotal = directCostTotal,
            markupPercent = safeMarkupPercent,
            markupAmount = markupAmount,
            subtotalWithMarkup = subtotalWithMarkup,
            discountAmount = safeDiscount,
            taxableSubtotal = taxableSubtotal,
            taxPercent = safeTaxPercent,
            taxAmount = taxAmount,
            grandTotal = grandTotal,
            estimatedGrossProfit = max(0.0, estimatedGrossProfit),
            grossProfitMarginPercent = profitMargin
        )
    }

    fun roundToCents(value: Double): Double {
        if (value.isNaN() || value.isInfinite()) return 0.0
        return round(value * 100.0) / 100.0
    }
}
