package com.cardpersonality.honor.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.VariableSymbol

/**
 * Wrapper around Miuix's [Symbol] so monochrome icons always receive an explicit [tint]
 * (in miuix-icons-symbol, Color.Unspecified renders monochrome symbols as solid black).
 */
@Composable
fun MiuixSymbolIcon(
    symbol: VariableSymbol,
    contentDescription: String?,
    tint: Color,
    modifier: Modifier = Modifier.size(22.dp),
    weight: Float = SymbolWeights.Regular,
) {
    Symbol(
        symbol = symbol,
        contentDescription = contentDescription,
        modifier = modifier,
        weight = weight,
        tint = tint,
    )
}
