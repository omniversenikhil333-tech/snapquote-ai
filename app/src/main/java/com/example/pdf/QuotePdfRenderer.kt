package com.example.pdf

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.CoroutineContext

object QuotePdfRenderer {

    const val PAGE_WIDTH = 595
    const val PAGE_HEIGHT = 842
    const val MARGIN = 40f
    const val CONTENT_WIDTH = 515f
    const val FOOTER_Y = 800f

    private val titlePaint = TextPaint().apply {
        isAntiAlias = true
        typeface = Typeface.DEFAULT_BOLD
        textSize = 20f
        color = Color.BLACK
    }

    private val headingPaint = TextPaint().apply {
        isAntiAlias = true
        typeface = Typeface.DEFAULT_BOLD
        textSize = 14f
        color = Color.BLACK
    }

    private val bodyPaint = TextPaint().apply {
        isAntiAlias = true
        typeface = Typeface.DEFAULT
        textSize = 10f
        color = Color.BLACK
    }

    private val bodyBoldPaint = TextPaint().apply {
        isAntiAlias = true
        typeface = Typeface.DEFAULT_BOLD
        textSize = 10f
        color = Color.BLACK
    }

    private val labelPaint = TextPaint().apply {
        isAntiAlias = true
        typeface = Typeface.DEFAULT
        textSize = 10f
        color = Color.rgb(100, 100, 100)
    }

    private val linePaint = Paint().apply {
        isAntiAlias = true
        color = Color.rgb(200, 200, 200)
        strokeWidth = 1f
    }

    // Column boundaries for line items table: 515pt total
    // Description: 255pt, Qty: 60pt, Unit Price: 100pt, Line Total: 100pt
    private const val COL_DESC_WIDTH = 255f
    private const val COL_QTY_WIDTH = 60f
    private const val COL_PRICE_WIDTH = 100f
    private const val COL_TOTAL_WIDTH = 100f

    private const val COL_DESC_X = MARGIN
    private const val COL_QTY_X = MARGIN + COL_DESC_WIDTH
    private const val COL_PRICE_X = COL_QTY_X + COL_QTY_WIDTH
    private const val COL_TOTAL_X = COL_PRICE_X + COL_PRICE_WIDTH
    private const val RIGHT_EDGE = MARGIN + CONTENT_WIDTH

    data class PagePlan(
        val isFirstPage: Boolean,
        val itemRange: IntRange,
        val includesTotals: Boolean
    )

    fun planPages(content: QuotePdfContent): List<PagePlan> {
        val plans = mutableListOf<PagePlan>()

        var currentItemIdx = 0
        val totalItems = content.items.size

        // Calculate first page initial height
        var currentY = calculateFirstPageHeaderHeight(content)
        val firstPageItemsStart = currentItemIdx

        // Check which items fit on page 1
        var page1ItemEnd = currentItemIdx
        while (page1ItemEnd < totalItems) {
            val itemHeight = measureItemRowHeight(content.items[page1ItemEnd])
            if (currentY + itemHeight > FOOTER_Y - 20f) {
                break
            }
            currentY += itemHeight
            page1ItemEnd++
        }

        val totalsHeight = calculateTotalsHeight(content.totals)
        if (page1ItemEnd == totalItems && (currentY + totalsHeight <= FOOTER_Y - 20f)) {
            plans.add(PagePlan(isFirstPage = true, itemRange = firstPageItemsStart until page1ItemEnd, includesTotals = true))
            return plans
        }

        plans.add(PagePlan(isFirstPage = true, itemRange = firstPageItemsStart until page1ItemEnd, includesTotals = false))
        currentItemIdx = page1ItemEnd

        // Subsequent pages
        while (currentItemIdx < totalItems || (plans.isNotEmpty() && !plans.last().includesTotals)) {
            var subPageY = MARGIN + 40f // top margin + repeated table header
            val pageItemStart = currentItemIdx
            var pageItemEnd = currentItemIdx

            while (pageItemEnd < totalItems) {
                val itemHeight = measureItemRowHeight(content.items[pageItemEnd])
                if (subPageY + itemHeight > FOOTER_Y - 20f) {
                    break
                }
                subPageY += itemHeight
                pageItemEnd++
            }

            val fitsTotals = (pageItemEnd == totalItems) && (subPageY + totalsHeight <= FOOTER_Y - 20f)
            plans.add(PagePlan(isFirstPage = false, itemRange = pageItemStart until pageItemEnd, includesTotals = fitsTotals))
            currentItemIdx = pageItemEnd

            if (pageItemEnd == totalItems && !fitsTotals) {
                // Add a final page just for totals
                plans.add(PagePlan(isFirstPage = false, itemRange = totalItems until totalItems, includesTotals = true))
                break
            }
        }

        return plans
    }

    private fun calculateFirstPageHeaderHeight(content: QuotePdfContent): Float {
        var h = MARGIN + 70f // Title & contractor header + rule
        // Client section
        if (content.clientInfo.name != null) h += 16f
        if (content.clientInfo.phone != null) h += 16f
        if (content.clientInfo.address != null) h += 16f
        h += 12f // spacer

        // Scope of work section
        h += 18f // Scope heading
        val scopeLayout = createStaticLayout(content.scopeOfWork, bodyPaint, CONTENT_WIDTH.toInt())
        h += scopeLayout.height + 16f

        // Table header
        h += 24f
        return h
    }

    private fun measureItemRowHeight(item: PdfLineItem): Float {
        val descLayout = createStaticLayout(item.description, bodyPaint, (COL_DESC_WIDTH - 8f).toInt())
        return kotlin.math.max(20f, descLayout.height.toFloat() + 8f)
    }

    private fun calculateTotalsHeight(totals: PdfTotalsBlock): Float {
        var count = 3 // Materials, Labor, Grand Total
        if (totals.markup != null) count++
        if (totals.tax != null) count++
        return 20f + (count * 18f) + 10f
    }

    fun render(
        document: PdfDocument,
        content: QuotePdfContent,
        coroutineContext: CoroutineContext? = null
    ) {
        val plans = planPages(content)
        val totalPages = plans.size

        for ((index, plan) in plans.withIndex()) {
            coroutineContext?.ensureActive()

            val pageNumber = index + 1
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas

            renderPage(canvas, content, plan, pageNumber, totalPages)
            document.finishPage(page)
        }
    }

    private fun renderPage(
        canvas: Canvas,
        content: QuotePdfContent,
        plan: PagePlan,
        pageNumber: Int,
        totalPages: Int
    ) {
        var y = MARGIN

        if (plan.isFirstPage) {
            // Header block
            canvas.drawText(content.title, MARGIN, y + 18f, titlePaint)
            canvas.drawText(content.contractorName, MARGIN, y + 36f, headingPaint)

            // Right-aligned header metadata
            val dateLabel = "Date: ${content.formattedDate}"
            val dateWidth = bodyPaint.measureText(dateLabel)
            canvas.drawText(dateLabel, RIGHT_EDGE - dateWidth, y + 16f, bodyPaint)

            val quoteNumLabel = "Quote #: ${content.quoteNumber.take(8).uppercase()}"
            val quoteNumWidth = bodyPaint.measureText(quoteNumLabel)
            canvas.drawText(quoteNumLabel, RIGHT_EDGE - quoteNumWidth, y + 32f, bodyPaint)

            y += 50f
            canvas.drawLine(MARGIN, y, RIGHT_EDGE, y, linePaint)
            y += 16f

            // Client block
            val client = content.clientInfo
            if (client.name != null || client.phone != null || client.address != null) {
                canvas.drawText("PREPARED FOR:", MARGIN, y + 10f, labelPaint)
                y += 16f
                if (client.name != null) {
                    canvas.drawText(client.name, MARGIN, y + 10f, bodyBoldPaint)
                    y += 16f
                }
                if (client.phone != null) {
                    canvas.drawText(client.phone, MARGIN, y + 10f, bodyPaint)
                    y += 16f
                }
                if (client.address != null) {
                    canvas.drawText(client.address, MARGIN, y + 10f, bodyPaint)
                    y += 16f
                }
                y += 10f
            }

            // Scope of work block
            canvas.drawText("PROJECT SCOPE", MARGIN, y + 12f, headingPaint)
            y += 18f

            val scopeLayout = createStaticLayout(content.scopeOfWork, bodyPaint, CONTENT_WIDTH.toInt())
            canvas.save()
            canvas.translate(MARGIN, y)
            scopeLayout.draw(canvas)
            canvas.restore()
            y += scopeLayout.height + 16f
        }

        // Table Header
        drawTableHeader(canvas, y)
        y += 22f

        // Table Rows
        for (i in plan.itemRange) {
            val item = content.items[i]
            val rowHeight = measureItemRowHeight(item)

            // Description column
            val descLayout = createStaticLayout(item.description, bodyPaint, (COL_DESC_WIDTH - 8f).toInt())
            canvas.save()
            canvas.translate(COL_DESC_X, y + 4f)
            descLayout.draw(canvas)
            canvas.restore()

            // Qty column (right-aligned)
            val qtyWidth = bodyPaint.measureText(item.quantity)
            canvas.drawText(item.quantity, COL_PRICE_X - 10f - qtyWidth, y + 14f, bodyPaint)

            // Unit Price column (right-aligned)
            val priceWidth = bodyPaint.measureText(item.unitPrice)
            canvas.drawText(item.unitPrice, COL_TOTAL_X - 10f - priceWidth, y + 14f, bodyPaint)

            // Line Total column (right-aligned)
            val totalWidth = bodyBoldPaint.measureText(item.lineTotal)
            canvas.drawText(item.lineTotal, RIGHT_EDGE - totalWidth, y + 14f, bodyBoldPaint)

            y += rowHeight
            canvas.drawLine(MARGIN, y, RIGHT_EDGE, y, linePaint)
        }

        // Totals Block
        if (plan.includesTotals) {
            y += 14f
            y = drawTotalsBlock(canvas, content.totals, y)
        }

        // Footer on every page
        drawFooter(canvas, content.footerBrand, pageNumber, totalPages)
    }

    private fun drawTableHeader(canvas: Canvas, y: Float) {
        canvas.drawRect(MARGIN, y, RIGHT_EDGE, y + 20f, Paint().apply { color = Color.rgb(240, 240, 240) })
        canvas.drawText("Description", COL_DESC_X + 4f, y + 14f, bodyBoldPaint)

        val qtyW = bodyBoldPaint.measureText("Qty")
        canvas.drawText("Qty", COL_PRICE_X - 10f - qtyW, y + 14f, bodyBoldPaint)

        val priceW = bodyBoldPaint.measureText("Unit Price")
        canvas.drawText("Unit Price", COL_TOTAL_X - 10f - priceW, y + 14f, bodyBoldPaint)

        val totalW = bodyBoldPaint.measureText("Line Total")
        canvas.drawText("Line Total", RIGHT_EDGE - totalW, y + 14f, bodyBoldPaint)

        canvas.drawLine(MARGIN, y + 20f, RIGHT_EDGE, y + 20f, linePaint)
    }

    private fun drawTotalsBlock(canvas: Canvas, totals: PdfTotalsBlock, startY: Float): Float {
        var y = startY
        val labelX = RIGHT_EDGE - 200f

        fun drawTotalLine(label: String, value: String, isBold: Boolean = false) {
            val paint = if (isBold) bodyBoldPaint else bodyPaint
            val valW = paint.measureText(value)
            canvas.drawText(label, labelX, y + 12f, labelPaint)
            canvas.drawText(value, RIGHT_EDGE - valW, y + 12f, paint)
            y += 18f
        }

        drawTotalLine("Materials Subtotal:", totals.materialsSubtotal)
        drawTotalLine("Labor Subtotal:", totals.laborSubtotal)
        if (totals.markup != null) {
            drawTotalLine("Contractor Markup:", totals.markup)
        }
        if (totals.tax != null) {
            drawTotalLine("Estimated Tax:", totals.tax)
        }

        canvas.drawLine(labelX, y + 2f, RIGHT_EDGE, y + 2f, linePaint)
        y += 6f

        val grandLabelW = headingPaint.measureText("Grand Total:")
        val grandValW = headingPaint.measureText(totals.grandTotal)
        canvas.drawText("Grand Total:", RIGHT_EDGE - grandValW - grandLabelW - 16f, y + 14f, headingPaint)
        canvas.drawText(totals.grandTotal, RIGHT_EDGE - grandValW, y + 14f, headingPaint)
        y += 24f

        return y
    }

    private fun drawFooter(canvas: Canvas, brand: String, page: Int, totalPages: Int) {
        canvas.drawLine(MARGIN, FOOTER_Y, RIGHT_EDGE, FOOTER_Y, linePaint)
        canvas.drawText(brand, MARGIN, FOOTER_Y + 16f, labelPaint)

        val pageText = "Page $page of $totalPages"
        val pageTextW = labelPaint.measureText(pageText)
        canvas.drawText(pageText, RIGHT_EDGE - pageTextW, FOOTER_Y + 16f, labelPaint)
    }

    @Suppress("DEPRECATION")
    private fun createStaticLayout(text: CharSequence, paint: TextPaint, width: Int): StaticLayout {
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.15f)
            .setIncludePad(false)
            .build()
    }
}
