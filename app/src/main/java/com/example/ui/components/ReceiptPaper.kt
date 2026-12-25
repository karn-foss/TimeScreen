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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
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

/**
 * Warm travertine or dark espresso tabletop canvas with subtle radial lighting and tactile speckles.
 */
@Composable
fun TabletopBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = LocalReceiptPalette.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.tabletopTop, palette.tabletopBottom)
                )
            )
            .drawBehind {
                // Soft overhead cafe lamp spotlight
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (palette.isPaperDark) 0.05f else 0.22f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.14f),
                        radius = size.maxDimension * 0.65f,
                    ),
                    radius = size.maxDimension * 0.65f,
                    center = Offset(size.width * 0.5f, size.height * 0.14f),
                )
                // Subtle stone/linen grain speckles (deterministic coordinates)
                val dotColor = if (palette.isPaperDark) {
                    Color.White.copy(alpha = 0.025f)
                } else {
                    Color(0xFF5D5040).copy(alpha = 0.055f)
                }
                var seed = 1337L
                val count = 140
                for (i in 0 until count) {
                    seed = (seed * 6364136223846793005L + 1442695040888963407L)
                    val rx = ((seed ushr 16) and 0xFFFF).toFloat() / 65535f
                    seed = (seed * 6364136223846793005L + 1442695040888963407L)
                    val ry = ((seed ushr 16) and 0xFFFF).toFloat() / 65535f
                    val radius = if (i % 7 == 0) 2.2f else 1.2f
                    drawCircle(
                        color = dotColor,
                        radius = radius,
                        center = Offset(rx * size.width, ry * size.height),
                    )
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
    val shape = PerforatedReceiptShape(toothWidth = toothWidth, toothHeight = toothHeight)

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
            .drawBehind {
                // Very faint horizontal thermal paper roll banding
                val bandColor = if (palette.isPaperDark) {
                    Color.White.copy(alpha = 0.015f)
                } else {
                    Color(0xFF7D6E59).copy(alpha = 0.03f)
                }
                val step = 18.dp.toPx()
                var y = step
                while (y < size.height) {
                    drawLine(
                        color = bandColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1f,
                    )
                    y += step * 2.5f
                }
                // Faint top fold shadow right under upper teeth
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = if (palette.isPaperDark) 0.14f else 0.045f),
                            Color.Transparent,
                        ),
                        startY = 0f,
                        endY = 26.dp.toPx(),
                    ),
                    size = Size(size.width, 26.dp.toPx()),
                )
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
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(strokeWidth + 2.dp)
    ) {
        val y = size.height / 2f
        drawLine(
            color = color,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = strokeWidth.toPx(),
            pathEffect = PathEffect.dashPathEffect(
                floatArrayOf(dashLength.toPx(), gapLength.toPx()),
                0f
            ),
        )
    }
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
 * Deterministic thermal barcode footer generated from date key + check number + total minutes.
 */
@Composable
fun ThermalBarcode(
    payload: String,
    modifier: Modifier = Modifier,
    color: Color = LocalReceiptPalette.current.ink,
    height: Dp = 44.dp,
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth(0.76f)
            .height(height)
    ) {
        val bars = mutableListOf<Float>()
        // Guard start bars
        bars.addAll(listOf(2f, 2f, 2f))
        var hash = 2166136261L
        for (ch in payload) {
            hash = (hash xor ch.code.toLong()) * 16777619L
            val b = (hash and 0xFF).toInt()
            for (bit in 0 until 6) {
                val widthFactor = if (((b shr bit) and 1) == 1) 2.5f else 1.1f
                bars.add(widthFactor)
            }
        }
        // Guard end bars
        bars.addAll(listOf(2f, 2f, 2f))

        val totalUnits = bars.sum()
        val unitWidth = size.width / totalUnits
        var x = 0f
        bars.forEachIndexed { idx, w ->
            val barW = w * unitWidth
            if (idx % 2 == 0) {
                drawRect(
                    color = color.copy(alpha = 0.88f),
                    topLeft = Offset(x, 0f),
                    size = Size(barW.coerceAtLeast(1f), size.height),
                )
            }
            x += barW
        }
    }
}
