package com.example.pdf

import com.example.data.model.QuoteEntity
import com.example.data.model.QuoteItemEntity
import com.example.domain.QuoteBreakdown
import com.example.domain.QuoteCalculator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class PdfClientInfo(
    val name: String?,
    val phone: String?,
    val address: String?
)

data class PdfLineItem(
    val description: String,
    val quantity: String,
    val unitPrice: String,
    val lineTotal: String
)

data class PdfTotalsBlock(
    val materialsSubtotal: String,
    val laborSubtotal: String,
    val markup: String?,
    val tax: String?,
    val grandTotal: String
)

data class QuotePdfContent(
    val title: String,
    val quoteNumber: String,
    val formattedDate: String,
    val contractorName: String,
    val clientInfo: PdfClientInfo,
    val scopeOfWork: String,
    val items: List<PdfLineItem>,
    val totals: PdfTotalsBlock,
    val footerBrand: String = "Thank you for your business - SnapQuote"
)

fun formatQuantity(qty: Double): String {
    val safe = if (qty.isNaN() || qty.isInfinite() || qty < 0.0) 0.0 else qty
    return if (safe % 1.0 == 0.0) {
        safe.toLong().toString()
    } else {
        String.format(Locale.US, "%.2f", safe).trimEnd('0').trimEnd('.')
    }
}

fun buildQuotePdfContent(
    quote: QuoteEntity,
    items: List<QuoteItemEntity>,
    breakdown: QuoteBreakdown,
    dateFormatter: SimpleDateFormat? = null
): QuotePdfContent {
    val sdf = dateFormatter ?: SimpleDateFormat("MMM dd, yyyy", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    val formattedDate = sdf.format(Date(quote.createdAt))

    val clientName = quote.clientName.trim().ifEmpty { null }
    val clientPhone = quote.clientPhone.trim().ifEmpty { null }
    val clientAddress = quote.clientAddress.trim().ifEmpty { null }

    val pdfItems = items.map { item ->
        val safeQty = if (item.quantity.isNaN() || item.quantity.isInfinite() || item.quantity < 0.0) 0.0 else item.quantity
        val safePrice = if (item.unitCost.isNaN() || item.unitCost.isInfinite() || item.unitCost < 0.0) 0.0 else item.unitCost
        val lineTotalVal = QuoteCalculator.roundToCents(safeQty * safePrice)
        PdfLineItem(
            description = item.name,
            quantity = formatQuantity(safeQty),
            unitPrice = QuoteCalculator.formatCurrency(safePrice),
            lineTotal = QuoteCalculator.formatCurrency(lineTotalVal)
        )
    }

    val markupStr = if (quote.markupPercent > 0.0) {
        QuoteCalculator.formatCurrency(breakdown.markupAmount)
    } else null

    val taxStr = if (quote.taxPercent > 0.0) {
        QuoteCalculator.formatCurrency(breakdown.taxAmount)
    } else null

    val totalsBlock = PdfTotalsBlock(
        materialsSubtotal = QuoteCalculator.formatCurrency(breakdown.materialsSubtotal),
        laborSubtotal = QuoteCalculator.formatCurrency(breakdown.laborSubtotal),
        markup = markupStr,
        tax = taxStr,
        grandTotal = QuoteCalculator.formatCurrency(breakdown.grandTotal)
    )

    val scopeText = quote.issueDescription.ifBlank {
        quote.scopeOfWork.ifBlank { "Not provided" }
    }

    return QuotePdfContent(
        title = "ESTIMATE",
        quoteNumber = quote.id,
        formattedDate = formattedDate,
        contractorName = "SnapQuote Contractor",
        clientInfo = PdfClientInfo(name = clientName, phone = clientPhone, address = clientAddress),
        scopeOfWork = scopeText,
        items = pdfItems,
        totals = totalsBlock
    )
}
