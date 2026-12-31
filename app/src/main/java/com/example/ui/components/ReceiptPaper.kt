package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalReceiptPalette
import com.example.ui.theme.ReceiptTextStyles
import kotlin.math.ceil

/**
 * Custom serrated sawtooth thermal-paper shape with crisp triangular teeth along
 * both the top and bottom edges, just like a torn restaurant check.
 */
class PerforatedReceiptShape(
    private val toothWidth: Dp = 14.dp,
    private val toothHeight: Dp = 7.dp,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val tw = with(density) { toothWidth.toPx() }.coerceAtLeast(6f)
        val th = with(density) { toothHeight.toPx() }.coerceAtLeast(3f)
        val count = ceil(size.width / tw).toInt().coerceAtLeast(4)
        val step = size.width / count

        val path = Path().apply {
            // Top edge left -> right with upward peaks
            moveTo(0f, th)
            for (i in 0 until count) {
                val xMid = i * step + step * 0.5f
                val xEnd = (i + 1) * step
                lineTo(xMid, 0f)
                lineTo(xEnd, th)
            }
            // Right edge down
            lineTo(size.width, size.height - th)
            // Bottom edge right -> left with downward peaks
            for (i in count - 1 downTo 0) {
                val xMid = i * step + step * 0.5f
                val xStart = i * step
                lineTo(xMid, size.height)
                lineTo(xStart, size.height - th)
            }
            close()
        }
        return Outline.Generic(path)
    }
}

private const val SPECKLE_COUNT = 140
private val TABLETOP_SPECKLES: FloatArray = FloatArray(SPECKLE_COUNT * 3).also { arr ->
    var seed = 1337L
    for (i in 0 until SPECKLE_COUNT) {
        seed = seed * 6364136223846793005L + 1442695040888963407L
        arr[i * 3] = ((seed ushr 16) and 0xFFFF).toFloat() / 65535f
        seed = seed * 6364136223846793005L + 1442695040888963407L
        arr[i * 3 + 1] = ((seed ushr 16) and 0xFFFF).toFloat() / 65535f
        arr[i * 3 + 2] = if (i % 7 == 0) 2.2f else 1.2f
    }
}

private val LightSpeckleColor = Color(0xFF5D5040).copy(alpha = 0.055f)
private val DarkSpeckleColor = Color.White.copy(alpha = 0.025f)
private val LightBandColor = Color(0xFF7D6E59).copy(alpha = 0.03f)
private val DarkBandColor = Color.White.copy(alpha = 0.015f)

/**
 * Warm travertine or dark espresso tabletop canvas with subtle radial lighting and tactile speckles.
 */
@Composable
fun TabletopBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = LocalReceiptPalette.current
    val bgBrush = remember(palette.tabletopTop, palette.tabletopBottom) {
        Brush.verticalGradient(colors = listOf(palette.tabletopTop, palette.tabletopBottom))
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush)
            .drawWithCache {
                val center = Offset(size.width * 0.5f, size.height * 0.14f)
                val radius = size.maxDimension * 0.65f
                val lampBrush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (palette.isPaperDark) 0.05f else 0.22f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = radius,
                )
                val dotColor = if (palette.isPaperDark) DarkSpeckleColor else LightSpeckleColor
                onDrawBehind {
                    drawCircle(brush = lampBrush, radius = radius, center = center)
                    for (i in 0 until SPECKLE_COUNT) {
                        val base = i * 3
                        drawCircle(
                            color = dotColor,
                            radius = TABLETOP_SPECKLES[base + 2],
                            center = Offset(
                                TABLETOP_SPECKLES[base] * size.width,
                                TABLETOP_SPECKLES[base + 1] * size.height,
                            ),
                        )
                    }
                }
            },
        content = content,
    )
}

/**
 * Elevated thermal paper sheet container with serrated edges and faint paper fiber grain.
 */
@Composable
fun ReceiptPaperSheet(
    modifier: Modifier = Modifier,
    elevation: Dp = 10.dp,
    toothWidth: Dp = 13.dp,
    toothHeight: Dp = 7.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = LocalReceiptPalette.current
    val shape = remember(toothWidth, toothHeight) {
        PerforatedReceiptShape(toothWidth = toothWidth, toothHeight = toothHeight)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.28f),
                spotColor = Color.Black.copy(alpha = 0.22f),
            )
            .background(palette.paper, shape)
            .drawWithCache {
                val bandColor = if (palette.isPaperDark) DarkBandColor else LightBandColor
                val step = 18.dp.toPx()
                val foldHeight = 26.dp.toPx()
                val foldBrush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = if (palette.isPaperDark) 0.14f else 0.045f),
                        Color.Transparent,
                    ),
                    startY = 0f,
                    endY = foldHeight,
                )
                onDrawBehind {
                    var y = step
                    while (y < size.height) {
                        drawLine(bandColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                        y += step * 2.5f
                    }
                    drawRect(brush = foldBrush, size = Size(size.width, foldHeight))
                }
            },
        content = content,
    )
}

@Composable
fun ReceiptDashedDivider(
    modifier: Modifier = Modifier,
    color: Color = LocalReceiptPalette.current.rule,
    dashLength: Dp = 5.dp,
    gapLength: Dp = 4.dp,
    strokeWidth: Dp = 1.dp,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(strokeWidth + 2.dp)
            .drawWithCache {
                val sw = strokeWidth.toPx()
                val effect = PathEffect.dashPathEffect(floatArrayOf(dashLength.toPx(), gapLength.toPx()), 0f)
                val y = size.height / 2f
                onDrawBehind {
                    drawLine(color, Offset(0f, y), Offset(size.width, y), strokeWidth = sw, pathEffect = effect)
                }
            }
    )
}

@Composable
fun ReceiptDoubleDivider(
    modifier: Modifier = Modifier,
    color: Color = LocalReceiptPalette.current.ink.copy(alpha = 0.72f),
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
    ) {
        val sw = 1.2.dp.toPx()
        drawLine(
            color = color,
            start = Offset(0f, 1.dp.toPx()),
            end = Offset(size.width, 1.dp.toPx()),
            strokeWidth = sw,
        )
        drawLine(
            color = color,
            start = Offset(0f, size.height - 1.dp.toPx()),
            end = Offset(size.width, size.height - 1.dp.toPx()),
            strokeWidth = sw,
        )
    }
}

/**
 * Vintage angled ink rubber stamp (e.g., WITHIN BUDGET, OVER TAB, NO ORDERS).
 */
@Composable
fun VintageRubberStamp(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    rotationDegrees: Float = -6f,
) {
    val outerShape = RoundedCornerShape(6.dp)
    val innerShape = RoundedCornerShape(4.dp)
    Box(
        modifier = modifier
            .rotate(rotationDegrees)
            .border(width = 2.dp, color = color.copy(alpha = 0.85f), shape = outerShape)
            .padding(2.dp)
            .border(width = 1.dp, color = color.copy(alpha = 0.65f), shape = innerShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = ReceiptTextStyles.Stamp,
            color = color.copy(alpha = 0.92f),
        )
    }
}

/**
 * Compact angled double-bordered streak stamp rendered on the daily receipt.
 */
@Composable
fun StampedStreakBadge(
    streakLabel: String,
    bestLabel: String?,
    color: Color,
    modifier: Modifier = Modifier,
    rotationDegrees: Float = 3f,
    symbol: String = "★",
) {
    val outerShape = RoundedCornerShape(10.dp)
    val innerShape = RoundedCornerShape(8.dp)
    Box(
        modifier = modifier
            .rotate(rotationDegrees)
            .background(color.copy(alpha = 0.08f), outerShape)
            .border(width = 1.5.dp, color = color.copy(alpha = 0.8f), shape = outerShape)
            .padding(2.dp)
            .border(width = 0.8.dp, color = color.copy(alpha = 0.55f), shape = innerShape)
            .padding(horizontal = 12.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.layout.Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "$symbol $streakLabel",
                style = ReceiptTextStyles.CourseHeader,
                color = color.copy(alpha = 0.95f),
            )
            if (bestLabel != null) {
                Text(
                    text = "·  $bestLabel",
                    style = ReceiptTextStyles.FooterFinePrint,
                    color = color.copy(alpha = 0.8f),
                )
            }
        }
    }
}

internal fun buildBarcodeBars(payload: String): FloatArray {
    val totalBars = 6 + payload.length * 6
    val bars = FloatArray(totalBars)
    bars[0] = 2f; bars[1] = 2f; bars[2] = 2f
    var idx = 3
    var hash = 2166136261L
    for (ch in payload) {
        hash = (hash xor ch.code.toLong()) * 16777619L
        val b = (hash and 0xFF).toInt()
        for (bit in 0 until 6) {
            bars[idx++] = if (((b shr bit) and 1) == 1) 2.5f else 1.1f
        }
    }
    bars[idx++] = 2f; bars[idx++] = 2f; bars[idx] = 2f
    return bars
}

/**
 * Deterministic thermal barcode footer generated from date key + check number + total minutes.
 */
@Composable
fun ThermalBarcode(
    payload: String,
    modifier: Modifier = Modifier,
    color: Color = LocalReceiptPalette.current.ink,
    height: Dp = 44.dp,
) {
    val bars = remember(payload) { buildBarcodeBars(payload) }
    val totalUnits = remember(bars) { bars.sum() }
    val barColor = color.copy(alpha = 0.88f)
    Canvas(
        modifier = modifier
            .fillMaxWidth(0.76f)
            .height(height)
    ) {
        val unitWidth = size.width / totalUnits
        var x = 0f
        for (idx in bars.indices) {
            val barW = bars[idx] * unitWidth
            if ((idx and 1) == 0) {
                drawRect(
                    color = barColor,
                    topLeft = Offset(x, 0f),
                    size = Size(barW.coerceAtLeast(1f), size.height),
                )
            }
            x += barW
        }
    }
}
