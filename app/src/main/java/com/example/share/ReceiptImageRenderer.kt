package com.example.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.DailyReceipt
import com.example.data.ReceiptFormatters
import com.example.data.ReceiptPreferences
import com.example.data.UsageCourse
import com.example.data.WeekOverWeekComparison
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Renders a crisp, shareable PNG image of a DailyReceipt onto an offscreen Android Canvas
 * using the app's bundled thermal/editorial typefaces and serrated sawtooth paper edges.
 */
object ReceiptImageRenderer {

    suspend fun renderAndGetShareUri(
        context: Context,
        receipt: DailyReceipt,
        preferences: ReceiptPreferences,
        comparison: WeekOverWeekComparison? = null,
    ): Uri = withContext(Dispatchers.IO) {
        val bitmap = renderReceiptBitmap(context, receipt, preferences, comparison)
        val receiptsDir = File(context.cacheDir, "receipts").apply { mkdirs() }
        // Clean older cached receipts so cache stays tiny
        receiptsDir.listFiles()?.forEach { old ->
            if (System.currentTimeMillis() - old.lastModified() > 24 * 60 * 60 * 1000L) {
                old.delete()
            }
        }
        val file = File(receiptsDir, "timecheck_${receipt.dateKey}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bitmap.recycle()
        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
    }

    fun launchShareIntent(context: Context, uri: Uri, checkNumber: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "TimeCheck Receipt $checkNumber")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, context.getString(R.string.receipt_share_chooser))
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    private fun renderReceiptBitmap(
        context: Context,
        receipt: DailyReceipt,
        preferences: ReceiptPreferences,
        comparison: WeekOverWeekComparison?,
    ): Bitmap {
        val mono = ResourcesCompat.getFont(context, R.font.space_mono) ?: Typeface.MONOSPACE
        val serif = ResourcesCompat.getFont(context, R.font.playfair_display) ?: Typeface.SERIF

        val width = 1080
        val outerPad = 56f
        val paperLeft = outerPad
        val paperRight = width - outerPad
        val contentLeft = paperLeft + 62f
        val contentRight = paperRight - 62f
        val contentWidth = contentRight - contentLeft
        val toothW = 30f
        val toothH = 16f

        val (mainItems, quickPeeks) = receipt.filteredItems(preferences.bundleQuickPeeks)
        val rowHeight = 64f
        val courseHeaderHeight = 46f

        var dynamicRowsHeight = 0f
        if (mainItems.isEmpty() && quickPeeks.isEmpty()) {
            dynamicRowsHeight = 100f
        } else if (preferences.groupByCourse) {
            val grouped = mainItems.groupBy { it.course }.entries.sortedBy { it.key.sortOrder }
            grouped.forEach { (_, list) ->
                dynamicRowsHeight += courseHeaderHeight + list.size * rowHeight + 14f
            }
        } else {
            dynamicRowsHeight += mainItems.size * rowHeight
        }
        if (quickPeeks.isNotEmpty()) dynamicRowsHeight += 54f

        val headerHeight = 290f
        val totalsHeight = 310f + if (comparison != null) 78f else 0f
        val stampAndBarcodeHeight = 290f
        val paperHeight = headerHeight + dynamicRowsHeight + totalsHeight + stampAndBarcodeHeight + toothH * 2
        val totalHeight = ceil(paperHeight + outerPad * 2).toInt()

        val bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Match colors to active themed receipt style
        val palette = com.example.ui.theme.paletteForStyle(preferences.receiptThemeStyle)
        fun androidx.compose.ui.graphics.Color.toAndroidColor(): Int = Color.argb(
            (alpha * 255).toInt(),
            (red * 255).toInt(),
            (green * 255).toInt(),
            (blue * 255).toInt(),
        )
        val tableColor = palette.tabletopBottom.toAndroidColor()
        val paperColor = palette.paper.toAndroidColor()
        val inkColor = palette.ink.toAndroidColor()
        val mutedColor = palette.inkMuted.toAndroidColor()
        val faintColor = palette.inkFaint.toAndroidColor()
        val ruleColor = palette.rule.toAndroidColor()
        val sageColor = palette.sage.toAndroidColor()
        val crimsonColor = palette.crimson.toAndroidColor()
        val amberColor = palette.amber.toAndroidColor()
        val subtleBgColor = palette.paperSubtle.toAndroidColor()

        canvas.drawColor(tableColor)

        // Draw serrated thermal paper shape + soft shadow
        val paperTop = outerPad
        val paperBottom = paperTop + paperHeight
        val paperPath = buildPerforatedPath(paperLeft, paperTop, paperRight, paperBottom, toothW, toothH)

        val paperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = paperColor
            setShadowLayer(24f, 0f, 10f, Color.argb(60, 0, 0, 0))
        }
        canvas.drawPath(paperPath, paperPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(serif, Typeface.BOLD)
            color = inkColor
            textSize = 54f
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.05f
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = mono
            color = mutedColor
            textSize = 24f
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.12f
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = mono
            color = mutedColor
            textSize = 24f
        }
        val itemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = mono
            color = inkColor
            textSize = 28f
        }
        val itemBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(mono, Typeface.BOLD)
            color = inkColor
            textSize = 28f
        }
        val coursePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(mono, Typeface.BOLD)
            color = amberColor
            textSize = 22f
            letterSpacing = 0.08f
        }
        val dashedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ruleColor
            strokeWidth = 2.5f
            style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(12f, 9f), 0f)
        }
        val dotLeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ruleColor
            strokeWidth = 2.5f
            style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(4f, 10f), 0f)
        }
        val solidRulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            strokeWidth = 3f
        }
        val barBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(36, Color.red(inkColor), Color.green(inkColor), Color.blue(inkColor))
        }
        val barFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(148, Color.red(inkColor), Color.green(inkColor), Color.blue(inkColor))
        }

        val centerX = width / 2f
        var y = paperTop + toothH + 74f

        // Header
        canvas.drawText(preferences.headerTitle.uppercase(Locale.US), centerX, y, titlePaint)
        y += 38f
        canvas.drawText(context.getString(R.string.receipt_subtitle), centerX, y, subtitlePaint)
        y += 34f
        drawDoubleRule(canvas, contentLeft, contentRight, y, solidRulePaint)
        y += 38f

        metaPaint.color = inkColor
        metaPaint.textAlign = Paint.Align.LEFT
        canvas.drawText("CHK ${receipt.checkNumber}", contentLeft, y, metaPaint)
        metaPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(ReceiptFormatters.receiptDate(receipt.dateMillis), contentRight, y, metaPaint)
        y += 34f

        metaPaint.color = mutedColor
        metaPaint.textAlign = Paint.Align.LEFT
        canvas.drawText("DEVICE: ${receipt.deviceLabel}", contentLeft, y, metaPaint)
        metaPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("PICKUPS: ${receipt.pickupCount}", contentRight, y, metaPaint)
        y += 28f
        canvas.drawLine(contentLeft, y, contentRight, y, dashedPaint)
        y += 34f

        // Column header
        val qtyX = contentLeft
        val nameX = contentLeft + 84f
        val colPaint = Paint(metaPaint).apply {
            typeface = Typeface.create(mono, Typeface.BOLD)
            color = mutedColor
            textSize = 23f
        }
        colPaint.textAlign = Paint.Align.LEFT
        canvas.drawText("QTY", qtyX, y, colPaint)
        canvas.drawText("ITEM", nameX, y, colPaint)
        colPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("TIME", contentRight, y, colPaint)
        y += 18f
        canvas.drawLine(contentLeft, y, contentRight, y, dashedPaint)
        y += 42f

        val maxItemMs = mainItems.maxOfOrNull { it.totalTimeMs }?.coerceAtLeast(1L) ?: 1L

        fun drawLineItem(qty: Int, label: String, timeMs: Long, muted: Boolean = false) {
            val formattedTime = ReceiptFormatters.formatDuration(timeMs, preferences.durationFormat)
            val lp = if (muted) metaPaint else itemPaint
            val tp = if (muted) metaPaint else itemBoldPaint
            lp.textAlign = Paint.Align.LEFT
            lp.color = if (muted) mutedColor else inkColor
            canvas.drawText("${qty}x", qtyX, y, Paint(metaPaint).apply {
                color = mutedColor
                textAlign = Paint.Align.LEFT
            })
            val safeLabel = ellipsize(label.uppercase(Locale.getDefault()), lp, contentWidth - 260f)
            canvas.drawText(safeLabel, nameX, y, lp)
            tp.textAlign = Paint.Align.RIGHT
            tp.color = if (muted) mutedColor else inkColor
            canvas.drawText(formattedTime, contentRight, y, tp)

            val nameEnd = nameX + lp.measureText(safeLabel) + 16f
            val timeStart = contentRight - tp.measureText(formattedTime) - 16f
            if (timeStart > nameEnd + 16f) {
                canvas.drawLine(nameEnd, y - 6f, timeStart, y - 6f, dotLeaderPaint)
            }

            if (preferences.showProportionalBars && !muted) {
                val frac = (timeMs.toFloat() / maxItemMs.toFloat()).coerceIn(0.03f, 1f)
                val barY = y + 14f
                val barTotalW = contentRight - nameX
                canvas.drawRoundRect(
                    RectF(nameX, barY, contentRight, barY + 6f),
                    3f, 3f, barBgPaint
                )
                canvas.drawRoundRect(
                    RectF(nameX, barY, nameX + barTotalW * frac, barY + 6f),
                    3f, 3f, barFillPaint
                )
            }
            y += rowHeight
        }

        if (mainItems.isEmpty() && quickPeeks.isEmpty()) {
            val emptyP = Paint(subtitlePaint).apply { textSize = 26f }
            canvas.drawText("NO ORDERS LOGGED TODAY", centerX, y + 20f, emptyP)
            y += 100f
        } else if (preferences.groupByCourse) {
            val grouped = mainItems.groupBy { it.course }.entries.sortedBy { it.key.sortOrder }
            grouped.forEach { (course, list) ->
                val title = when (course) {
                    UsageCourse.APPETIZERS -> context.getString(R.string.course_appetizers)
                    UsageCourse.MAINS -> context.getString(R.string.course_mains)
                    UsageCourse.SIDES -> context.getString(R.string.course_sides)
                    UsageCourse.HOUSE -> context.getString(R.string.course_house)
                }
                coursePaint.textAlign = Paint.Align.LEFT
                canvas.drawText(title, contentLeft, y, coursePaint)
                coursePaint.textAlign = Paint.Align.RIGHT
                canvas.drawText(
                    ReceiptFormatters.formatDuration(list.sumOf { it.totalTimeMs }, preferences.durationFormat),
                    contentRight,
                    y,
                    coursePaint,
                )
                y += courseHeaderHeight
                list.forEach { drawLineItem(it.openCount, it.appName, it.totalTimeMs) }
                y += 14f
            }
        } else {
            mainItems.forEach { drawLineItem(it.openCount, it.appName, it.totalTimeMs) }
        }

        if (quickPeeks.isNotEmpty()) {
            drawLineItem(
                qty = quickPeeks.sumOf { it.openCount },
                label = "QUICK PEEKS (${quickPeeks.size})",
                timeMs = quickPeeks.sumOf { it.totalTimeMs },
                muted = true,
            )
        }

        y -= 10f
        canvas.drawLine(contentLeft, y, contentRight, y, dashedPaint)
        y += 44f

        // Totals
        val budgetMs = preferences.dailyBudgetMinutes * 60_000L
        val diffMs = budgetMs - receipt.totalTimeMs
        val isOver = diffMs < 0L

        fun drawSummary(label: String, value: String, color: Int) {
            metaPaint.textAlign = Paint.Align.LEFT
            metaPaint.color = mutedColor
            canvas.drawText(label, contentLeft, y, metaPaint)
            itemBoldPaint.textAlign = Paint.Align.RIGHT
            itemBoldPaint.color = color
            canvas.drawText(value, contentRight, y, itemBoldPaint)
            y += 38f
        }

        drawSummary(
            context.getString(R.string.receipt_subtotal),
            ReceiptFormatters.formatDuration(receipt.totalTimeMs, preferences.durationFormat, false),
            inkColor,
        )
        drawSummary(
            context.getString(R.string.receipt_daily_budget),
            ReceiptFormatters.formatDuration(budgetMs, preferences.durationFormat, false),
            mutedColor,
        )
        drawSummary(
            context.getString(if (isOver) R.string.receipt_over_budget else R.string.receipt_remaining),
            (if (isOver) "+" else "-") + ReceiptFormatters.formatDuration(abs(diffMs), preferences.durationFormat, false),
            if (isOver) crimsonColor else sageColor,
        )

        y += 4f
        drawDoubleRule(canvas, contentLeft, contentRight, y, solidRulePaint)
        y += 62f

        // Total Due Hero
        val totalLabelP = Paint(itemBoldPaint).apply {
            textSize = 34f
            textAlign = Paint.Align.LEFT
            color = inkColor
        }
        val totalValueP = Paint(itemBoldPaint).apply {
            textSize = 54f
            textAlign = Paint.Align.RIGHT
            color = if (isOver) crimsonColor else inkColor
        }
        canvas.drawText(context.getString(R.string.receipt_total_due), contentLeft, y, totalLabelP)
        canvas.drawText(
            ReceiptFormatters.formatDuration(receipt.totalTimeMs, preferences.durationFormat, false),
            contentRight,
            y,
            totalValueP,
        )
        y += if (comparison != null) 44f else 72f

        if (comparison != null) {
            val pct = comparison.percentDiff
            val cmpColor = when {
                !comparison.hasBaseline -> mutedColor
                pct != null && pct > 0 -> crimsonColor
                pct != null && pct < 0 -> sageColor
                else -> amberColor
            }
            val cmpText = when {
                !comparison.hasBaseline -> context.getString(R.string.comparison_no_data)
                pct != null && pct > 0 -> context.getString(R.string.comparison_more, pct)
                pct != null && pct < 0 -> context.getString(R.string.comparison_less, abs(pct))
                else -> context.getString(R.string.comparison_same)
            }
            val cmpBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = subtleBgColor }
            canvas.drawRoundRect(RectF(contentLeft, y - 24f, contentRight, y + 32f), 12f, 12f, cmpBg)
            val cmpPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(mono, Typeface.BOLD)
                textSize = 22f
                color = cmpColor
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(cmpText, centerX, y + 12f, cmpPaint)
            y += 66f
        }

        // Stamp
        val (stampText, stampColor) = when {
            receipt.items.isEmpty() -> context.getString(R.string.receipt_stamp_empty) to amberColor
            isOver -> context.getString(R.string.receipt_stamp_over) to crimsonColor
            receipt.totalTimeMs < budgetMs / 3 -> context.getString(R.string.receipt_stamp_light) to sageColor
            else -> context.getString(R.string.receipt_stamp_under) to sageColor
        }
        canvas.save()
        canvas.translate(centerX, y + 26f)
        canvas.rotate(if (isOver) 5f else -6f)
        val stampTextP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(mono, Typeface.BOLD)
            textSize = 26f
            color = stampColor
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.14f
        }
        val sw = stampTextP.measureText(stampText) + 56f
        val rect = RectF(-sw / 2f, -28f, sw / 2f, 28f)
        val borderP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = stampColor
            style = Paint.Style.STROKE
            strokeWidth = 4.5f
        }
        canvas.drawRoundRect(rect, 10f, 10f, borderP)
        canvas.drawRoundRect(RectF(rect.left + 6f, rect.top + 6f, rect.right - 6f, rect.bottom - 6f), 7f, 7f, Paint(borderP).apply { strokeWidth = 2f })
        canvas.drawText(stampText, 0f, 9f, stampTextP)
        canvas.restore()
        y += 92f

        // Barcode
        val bcWidth = contentWidth * 0.72f
        val bcLeft = centerX - bcWidth / 2f
        drawBarcode(canvas, bcLeft, y, bcWidth, 74f, "${receipt.dateKey}-${receipt.checkNumber}-${receipt.totalTimeMs / 60000L}", inkColor)
        y += 108f

        val footerFlourish = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(serif, Typeface.ITALIC)
            textSize = 32f
            color = inkColor
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(context.getString(R.string.receipt_footer_thanks), centerX, y, footerFlourish)
        y += 32f
        val finePrint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = mono
            textSize = 18f
            color = faintColor
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.08f
        }
        canvas.drawText(context.getString(R.string.receipt_footer_note), centerX, y, finePrint)

        return bitmap
    }

    private fun buildPerforatedPath(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        toothW: Float,
        toothH: Float,
    ): Path {
        val width = right - left
        val count = ceil(width / toothW).toInt().coerceAtLeast(6)
        val step = width / count
        return Path().apply {
            moveTo(left, top + toothH)
            for (i in 0 until count) {
                lineTo(left + i * step + step * 0.5f, top)
                lineTo(left + (i + 1) * step, top + toothH)
            }
            lineTo(right, bottom - toothH)
            for (i in count - 1 downTo 0) {
                lineTo(left + i * step + step * 0.5f, bottom)
                lineTo(left + i * step, bottom - toothH)
            }
            close()
        }
    }

    private fun drawDoubleRule(canvas: Canvas, left: Float, right: Float, y: Float, paint: Paint) {
        canvas.drawLine(left, y, right, y, paint)
        canvas.drawLine(left, y + 8f, right, y + 8f, paint)
    }

    private fun drawBarcode(
        canvas: Canvas,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        payload: String,
        color: Int,
    ) {
        val bars = mutableListOf(2f, 2f, 2f)
        var hash = 2166136261L
        for (ch in payload) {
            hash = (hash xor ch.code.toLong()) * 16777619L
            val b = (hash and 0xFF).toInt()
            for (bit in 0 until 6) {
                bars.add(if (((b shr bit) and 1) == 1) 2.5f else 1.1f)
            }
        }
        bars.addAll(listOf(2f, 2f, 2f))
        val unit = width / bars.sum()
        val p = Paint().apply { this.color = color }
        var x = left
        bars.forEachIndexed { idx, w ->
            val bw = w * unit
            if (idx % 2 == 0) {
                canvas.drawRect(x, top, x + bw.coerceAtLeast(1.5f), top + height, p)
            }
            x += bw
        }
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var trimmed = text
        while (trimmed.length > 3 && paint.measureText("$trimmed…") > maxWidth) {
            trimmed = trimmed.dropLast(1)
        }
        return "$trimmed…"
    }
}
