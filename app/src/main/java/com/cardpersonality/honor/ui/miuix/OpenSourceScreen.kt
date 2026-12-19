package com.cardpersonality.honor.ui.miuix

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cardpersonality.honor.ui.OPEN_SOURCE_ENTRIES
import com.cardpersonality.honor.ui.openExternalUrl
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun OpenSourceScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    MiuixSubpageScaffold(title = "开源支持", onBack = onBack) {
        item(key = "opensource_list") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                cornerRadius = 16.dp,
                insideMargin = PaddingValues(0.dp),
            ) {
                OPEN_SOURCE_ENTRIES.forEach { entry ->
                    ArrowPreference(
                        title = entry.name,
                        summary = entry.summary,
                        endActions = {
                            entry.version?.let { version ->
                                Text(
                                    text = version,
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        },
                        onClick = { ctx.openExternalUrl(entry.url) },
                    )
                }
            }
        }
    }
}
