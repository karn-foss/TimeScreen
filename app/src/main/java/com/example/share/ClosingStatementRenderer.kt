package com.example.share

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.AppThemeMode
import com.example.data.ClosingStatement
import com.example.data.LedgerFilter
import com.example.data.ReceiptFormatters
import com.example.data.ReceiptPreferences
import com.example.ui.components.buildBarcodeBars
import com.example.ui.theme.DynamicPaletteEngine
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Renders a shareable Weekly or Monthly "Closing Statement" receipt PNG summarizing total hours,
 * daily trend bars, top 5 apps, best/heaviest day, and change vs. the previous period.
 */
object ClosingStatementRenderer {

    suspend fun renderAndGetShareUri(
        context: Context,
        statement: ClosingStatement,
        preferences: ReceiptPreferences,
    ): Uri = withContext(Dispatchers.IO) {
        val bitmap = renderStatementBitmap(context, statement, preferences)
        val receiptsDir = File(context.cacheDir, "receipts").apply { mkdirs() }
        receiptsDir.listFiles()?.forEach { old ->
            if (System.currentTimeMillis() - old.lastModified() > 24 * 60 * 60 * 1000L) {
                old.delete()
            }
        }
        val tag = if (statement.filter == LedgerFilter.MONTHLY) "monthly" else "weekly"
        val file = File(receiptsDir, "timecheck_statement_${tag}_${System.currentTimeMillis()}.png")
        try {
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
        } finally {
            bitmap.recycle()
        }
        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
    }

    fun launchShareIntent(context: Context, uri: Uri, filter: LedgerFilter) {
        val periodName = if (filter == LedgerFilter.MONTHLY) "Monthly" else "Weekly"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "TimeCheck $periodName Closing Statement")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, context.getString(R.string.statement_share_chooser))
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    private fun renderStatementBitmap(
        context: Context,
        statement: ClosingStatement,
        preferences: ReceiptPreferences,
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

        val appsSectionHeight = if (statement.topApps.isEmpty()) 90f else statement.topApps.size * 68f + 20f
        val headerHeight = 250f
        val heroAndChartHeight = 400f
        val kpiHeight = 240f
        val stampBarcodeHeight = 290f
        val paperHeight = headerHeight + heroAndChartHeight + kpiHeight + 70f + appsSectionHeight + stampBarcodeHeight + toothH * 2
        val totalHeight = ceil(paperHeight + outerPad * 2).toInt()

        val bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val systemDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val isDark = AppThemeMode.resolveIsDark(preferences.appThemeMode, systemDark)
        val palette = DynamicPaletteEngine.resolveReceiptPalette(context, preferences.receiptThemeStyle, isDark)
        val tableColor = palette.tabletopBottom.toArgb()
        val paperColor = palette.paper.toArgb()
        val inkColor = palette.ink.toArgb()
        val mutedColor = palette.inkMuted.toArgb()
        val faintColor = palette.inkFaint.toArgb()
        val ruleColor = palette.rule.toArgb()
        val sageColor = palette.sage.toArgb()
        val crimsonColor = palette.crimson.toArgb()
        val amberColor = palette.amber.toArgb()
        val subtleBgColor = palette.paperSubtle.toArgb()
        val trackColor = palette.barTrack.toArgb()

        canvas.drawColor(tableColor)

        val paperTop = outerPad
        val paperBottom = paperTop + paperHeight
        val paperPath = buildPerforatedPath(paperLeft, paperTop, paperRight, paperBottom, toothW, toothH)
        canvas.drawPath(
            paperPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = paperColor
                setShadowLayer(24f, 0f, 10f, Color.argb(60, 0, 0, 0))
            },
        )

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(serif, Typeface.BOLD)
            color = inkColor
            textSize = 52f
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.04f
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(mono, Typeface.BOLD)
            color = amberColor
            textSize = 23f
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.14f
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = mono
            color = mutedColor
            textSize = 23f
        }
        val itemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = mono
            color = inkColor
            textSize = 27f
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(mono, Typeface.BOLD)
            color = inkColor
            textSize = 27f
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

        val centerX = width / 2f
        val budgetMs = preferences.dailyBudgetMinutes * 60_000L
        val isOverPeriod = statement.avgPerActiveDayMs > budgetMs
        var y = paperTop + toothH + 74f

        // Header
        canvas.drawText(preferences.headerTitle.uppercase(Locale.US), centerX, y, titlePaint)
        y += 38f
        val subRes = if (statement.filter == LedgerFilter.MONTHLY) {
            R.string.statement_subtitle_monthly
        } else {
            R.string.statement_subtitle_weekly
        }
        canvas.drawText(context.getString(subRes), centerX, y, subtitlePaint)
        y += 32f
        canvas.drawLine(contentLeft, y, contentRight, y, solidRulePaint)
        canvas.drawLine(contentLeft, y + 8f, contentRight, y + 8f, solidRulePaint)
        y += 40f

        metaPaint.color = inkColor
        metaPaint.textAlign = Paint.Align.LEFT
        canvas.drawText(ReceiptFormatters.statementDateRange(statement.startMillis, statement.endMillis), contentLeft, y, metaPaint)
        metaPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("${statement.periodDays}D SUMMARY", contentRight, y, metaPaint)
        y += 32f
        canvas.drawLine(contentLeft, y, contentRight, y, dashedPaint)
        y += 48f

        // Total Hero
        val heroLabelP = Paint(boldPaint).apply {
            textSize = 24f
            color = mutedColor
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.12f
        }
        canvas.drawText(context.getString(R.string.statement_total_hours), centerX, y, heroLabelP)
        y += 66f
        val heroValueP = Paint(boldPaint).apply {
            textSize = 72f
            color = if (isOverPeriod) crimsonColor else inkColor
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            ReceiptFormatters.formatDuration(statement.totalTimeMs, preferences.durationFormat, false),
            centerX,
            y,
            heroValueP,
        )
        y += 48f

        // Change vs previous period pill
        val cmpPct = statement.percentDiffVsPrevious
        val cmpColor = when {
            !statement.hasPreviousBaseline -> mutedColor
            cmpPct != null && cmpPct > 0 -> crimsonColor
            cmpPct != null && cmpPct < 0 -> sageColor
            else -> amberColor
        }
        val cmpText = when {
            !statement.hasPreviousBaseline -> context.getString(R.string.statement_vs_prev_none, statement.periodDays)
            cmpPct != null && cmpPct > 0 -> context.getString(R.string.statement_vs_prev_more, cmpPct, statement.periodDays)
            cmpPct != null && cmpPct < 0 -> context.getString(R.string.statement_vs_prev_less, abs(cmpPct), statement.periodDays)
            else -> context.getString(R.string.statement_vs_prev_same, statement.periodDays)
        }
        canvas.drawRoundRect(
            RectF(contentLeft + 24f, y - 28f, contentRight - 24f, y + 26f),
            12f,
            12f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = subtleBgColor },
        )
        canvas.drawText(
            cmpText,
            centerX,
            y + 8f,
            Paint(boldPaint).apply {
                textSize = 22f
                color = cmpColor
                textAlign = Paint.Align.CENTER
            },
        )
        y += 60f

        // Compact daily bar sparkline across the period
        val chartH = 112f
        val days = statement.days
        if (days.isNotEmpty()) {
            val maxBarMs = maxOf(budgetMs, days.maxOfOrNull { it.totalTimeMs } ?: 0L, 60_000L) * 1.12f
            val gap = if (days.size > 10) 5f else 18f
            val barW = ((contentWidth - gap * (days.size - 1)) / days.size).coerceAtLeast(6f)
            val budgetY = y + chartH - (budgetMs / maxBarMs).coerceIn(0f, 1f) * chartH
            val trackP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = trackColor }
            val sageP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = sageColor }
            val crimsonP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = crimsonColor }
            val rect = RectF()
            for (i in days.indices) {
                val x = contentLeft + i * (barW + gap)
                rect.set(x, y, x + barW, y + chartH)
                canvas.drawRoundRect(rect, 5f, 5f, trackP)
                val d = days[i]
                if (d.totalTimeMs > 0L) {
                    val h = (d.totalTimeMs / maxBarMs).coerceIn(0.04f, 1f) * chartH
                    rect.set(x, y + chartH - h, x + barW, y + chartH)
                    canvas.drawRoundRect(rect, 5f, 5f, if (d.totalTimeMs > budgetMs) crimsonP else sageP)
                }
            }
            canvas.drawLine(
                contentLeft,
                budgetY,
                contentRight,
                budgetY,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = amberColor
                    strokeWidth = 3f
                    style = Paint.Style.STROKE
                    pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
                },
            )
            y += chartH + 28f
            if (days.size <= 7) {
                val tickP = Paint(metaPaint).apply {
                    textSize = 19f
                    textAlign = Paint.Align.CENTER
                    color = faintColor
                }
                for (i in days.indices) {
                    val cx = contentLeft + i * (barW + gap) + barW / 2f
                    canvas.drawText(ReceiptFormatters.shortWeekday(days[i].dateMillis).take(3), cx, y, tickP)
                }
            } else {
                val tickP = Paint(metaPaint).apply { textSize = 19f; color = faintColor }
                tickP.textAlign = Paint.Align.LEFT
                canvas.drawText(ReceiptFormatters.shortMonthDay(days.first().dateMillis).uppercase(Locale.US), contentLeft, y, tickP)
                tickP.textAlign = Paint.Align.RIGHT
                canvas.drawText(ReceiptFormatters.shortMonthDay(days.last().dateMillis).uppercase(Locale.US), contentRight, y, tickP)
            }
        }
        y += 34f
        canvas.drawLine(contentLeft, y, contentRight, y, dashedPaint)
        y += 30f

        // 2x2 KPI Grid
        val cellGap = 16f
        val cellW = (contentWidth - cellGap) / 2f
        val cellH = 88f
        fun drawKpiCell(left: Float, top: Float, label: String, value: String, valueColor: Int = inkColor) {
            val cellRect = RectF(left, top, left + cellW, top + cellH)
            canvas.drawRoundRect(cellRect, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = subtleBgColor })
            val lp = Paint(metaPaint).apply {
                textSize = 18f
                color = faintColor
                textAlign = Paint.Align.LEFT
            }
            val vp = Paint(boldPaint).apply {
                textSize = 26f
                color = valueColor
                textAlign = Paint.Align.LEFT
            }
            canvas.drawText(label, left + 18f, top + 30f, lp)
            val safeVal = ellipsize(value, vp, cellW - 36f)
            canvas.drawText(safeVal, left + 18f, top + 68f, vp)
        }

        drawKpiCell(
            contentLeft,
            y,
            context.getString(R.string.statement_daily_avg),
            ReceiptFormatters.formatDuration(statement.avgPerActiveDayMs, preferences.durationFormat, false),
            if (isOverPeriod) crimsonColor else sageColor,
        )
        drawKpiCell(
            contentLeft + cellW + cellGap,
            y,
            context.getString(R.string.statement_on_budget),
            "${statement.onBudgetDays} / ${statement.activeDays} days",
            inkColor,
        )
        y += cellH + cellGap
        val bestStr = statement.bestDay?.let {
            "${ReceiptFormatters.shortMonthDay(it.dateMillis)} · ${ReceiptFormatters.formatDuration(it.totalTimeMs, preferences.durationFormat, false)}"
        } ?: "—"
        val worstStr = statement.worstDay?.let {
            "${ReceiptFormatters.shortMonthDay(it.dateMillis)} · ${ReceiptFormatters.formatDuration(it.totalTimeMs, preferences.durationFormat, false)}"
        } ?: "—"
        drawKpiCell(contentLeft, y, context.getString(R.string.statement_best_day), bestStr, sageColor)
        drawKpiCell(contentLeft + cellW + cellGap, y, context.getString(R.string.statement_worst_day), worstStr, crimsonColor)
        y += cellH + 34f

        canvas.drawLine(contentLeft, y, contentRight, y, dashedPaint)
        y += 38f

        // Top 5 Apps Section
        boldPaint.textAlign = Paint.Align.LEFT
        boldPaint.textSize = 23f
        boldPaint.color = amberColor
        canvas.drawText(context.getString(R.string.statement_top_apps_title), contentLeft, y, boldPaint)
        boldPaint.textAlign = Paint.Align.RIGHT
        boldPaint.color = mutedColor
        canvas.drawText(
            "${context.getString(R.string.statement_pickups)}: ${statement.totalPickups}",
            contentRight,
            y,
            boldPaint,
        )
        y += 42f

        val barBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(36, Color.red(inkColor), Color.green(inkColor), Color.blue(inkColor))
        }
        val barFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(156, Color.red(inkColor), Color.green(inkColor), Color.blue(inkColor))
        }
        val barRect = RectF()
        val locale = Locale.getDefault()

        if (statement.topApps.isEmpty()) {
            val emptyP = Paint(metaPaint).apply { textAlign = Paint.Align.CENTER; textSize = 23f }
            canvas.drawText(context.getString(R.string.statement_no_app_detail), centerX, y + 20f, emptyP)
            y += 90f
        } else {
            val maxAppMs = statement.topApps.maxOf { it.totalTimeMs }.coerceAtLeast(1L)
            val nameX = contentLeft + 58f
            statement.topApps.forEachIndexed { idx, app ->
                val formatted = ReceiptFormatters.formatDuration(app.totalTimeMs, preferences.durationFormat, false)
                metaPaint.textAlign = Paint.Align.LEFT
                metaPaint.color = faintColor
                canvas.drawText("${idx + 1}.", contentLeft, y, metaPaint)

                itemPaint.textAlign = Paint.Align.LEFT
                itemPaint.color = inkColor
                val safeName = ellipsize(app.appName.uppercase(locale), itemPaint, contentWidth - 240f)
                canvas.drawText(safeName, nameX, y, itemPaint)

                boldPaint.textSize = 27f
                boldPaint.textAlign = Paint.Align.RIGHT
                boldPaint.color = inkColor
                canvas.drawText(formatted, contentRight, y, boldPaint)

                val nameEnd = nameX + itemPaint.measureText(safeName) + 14f
                val valStart = contentRight - boldPaint.measureText(formatted) - 14f
                if (valStart > nameEnd + 16f) {
                    canvas.drawLine(nameEnd, y - 6f, valStart, y - 6f, dotLeaderPaint)
                }

                val frac = (app.totalTimeMs.toFloat() / maxAppMs.toFloat()).coerceIn(0.04f, 1f)
                val barY = y + 14f
                barRect.set(nameX, barY, contentRight, barY + 6f)
                canvas.drawRoundRect(barRect, 3f, 3f, barBgPaint)
                barRect.right = nameX + (contentRight - nameX) * frac
                canvas.drawRoundRect(barRect, 3f, 3f, barFillPaint)

                y += 68f
            }
            y += 20f
        }

        canvas.drawLine(contentLeft, y, contentRight, y, solidRulePaint)
        canvas.drawLine(contentLeft, y + 8f, contentRight, y + 8f, solidRulePaint)
        y += 68f

        // Stamp
        val (stampText, stampColor) = when {
            isOverPeriod -> context.getString(R.string.statement_stamp_over) to crimsonColor
            statement.avgPerActiveDayMs < budgetMs / 3 -> context.getString(R.string.statement_stamp_light) to sageColor
            else -> context.getString(R.string.statement_stamp_under) to sageColor
        }
        canvas.save()
        canvas.translate(centerX, y)
        canvas.rotate(if (isOverPeriod) 5f else -6f)
        val stampP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(mono, Typeface.BOLD)
            textSize = 26f
            color = stampColor
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.14f
        }
        val sw = stampP.measureText(stampText) + 58f
        val rect = RectF(-sw / 2f, -28f, sw / 2f, 28f)
        val borderP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = stampColor
            style = Paint.Style.STROKE
            strokeWidth = 4.5f
        }
        canvas.drawRoundRect(rect, 10f, 10f, borderP)
        canvas.drawRoundRect(
            RectF(rect.left + 6f, rect.top + 6f, rect.right - 6f, rect.bottom - 6f),
            7f,
            7f,
            Paint(borderP).apply { strokeWidth = 2f },
        )
        canvas.drawText(stampText, 0f, 9f, stampP)
        canvas.restore()
        y += 64f

        // Barcode
        val bcWidth = contentWidth * 0.72f
        val bcLeft = centerX - bcWidth / 2f
        val bars = buildBarcodeBars("STMT-${statement.periodDays}-${statement.totalTimeMs / 60000L}-${statement.activeDays}")
        val unit = bcWidth / bars.sum()
        val barP = Paint().apply { color = inkColor }
        var bx = bcLeft
        for (idx in bars.indices) {
            val bw = bars[idx] * unit
            if ((idx and 1) == 0) {
                canvas.drawRect(bx, y, bx + bw.coerceAtLeast(1.5f), y + 68f, barP)
            }
            bx += bw
        }
        y += 104f

        canvas.drawText(
            context.getString(R.string.receipt_footer_thanks),
            centerX,
            y,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(serif, Typeface.ITALIC)
                textSize = 31f
                color = inkColor
                textAlign = Paint.Align.CENTER
            },
        )
        y += 32f
        canvas.drawText(
            context.getString(R.string.receipt_footer_note),
            centerX,
            y,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = mono
                textSize = 18f
                color = faintColor
                textAlign = Paint.Align.CENTER
                letterSpacing = 0.08f
            },
        )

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

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var trimmed = text
        while (trimmed.length > 3 && paint.measureText("$trimmed…") > maxWidth) {
            trimmed = trimmed.dropLast(1)
        }
        return "$trimmed…"
    }
}
