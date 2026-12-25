package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ReceiptThemeStyle
import com.example.ui.theme.LocalReceiptPalette
import com.example.ui.theme.ReceiptTextStyles
import com.example.ui.theme.paletteForStyle

@Composable
fun ReceiptThemeGrid(
    selectedStyle: ReceiptThemeStyle,
    onSelectStyle: (ReceiptThemeStyle) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rows = ReceiptThemeStyle.entries.chunked(2)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        rows.forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rowItems.forEach { style ->
                    ReceiptThemeSwatchCard(
                        style = style,
                        isSelected = style == selectedStyle,
                        onClick = { onSelectStyle(style) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (rowItems.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ReceiptThemeSwatchCard(
    style: ReceiptThemeStyle,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activePalette = LocalReceiptPalette.current
    val previewPalette = paletteForStyle(style)
    val (titleRes, subRes) = themeLabels(style)
    val cardShape = RoundedCornerShape(12.dp)

    Box(
        modifier = modifier
            .clip(cardShape)
            .background(previewPalette.paper, cardShape)
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) activePalette.ink else previewPalette.rule,
                shape = cardShape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("theme_card_${style.id}"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Mini mock thermal receipt header preview
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(previewPalette.sage)
                    )
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(previewPalette.crimson)
                    )
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(previewPalette.amber)
                    )
                }
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(previewPalette.ink),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = previewPalette.paper,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .height(3.dp)
                    .background(previewPalette.ink.copy(alpha = 0.72f), RoundedCornerShape(2.dp))
            )
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.5f)
                    .height(2.5.dp)
                    .background(previewPalette.rule, RoundedCornerShape(2.dp))
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.titleSmall,
                color = previewPalette.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(subRes),
                style = ReceiptTextStyles.FooterFinePrint,
                color = previewPalette.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun themeLabels(style: ReceiptThemeStyle): Pair<Int, Int> = when (style) {
    ReceiptThemeStyle.CLASSIC -> R.string.theme_classic to R.string.theme_classic_sub
    ReceiptThemeStyle.ESPRESSO -> R.string.theme_espresso to R.string.theme_espresso_sub
    ReceiptThemeStyle.SAKURA -> R.string.theme_sakura to R.string.theme_sakura_sub
    ReceiptThemeStyle.MATCHA -> R.string.theme_matcha to R.string.theme_matcha_sub
    ReceiptThemeStyle.BLUEPRINT -> R.string.theme_blueprint to R.string.theme_blueprint_sub
    ReceiptThemeStyle.GOLDEN -> R.string.theme_golden to R.string.theme_golden_sub
}
