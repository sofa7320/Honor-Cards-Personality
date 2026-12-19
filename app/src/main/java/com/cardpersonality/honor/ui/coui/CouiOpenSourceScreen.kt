package com.cardpersonality.honor.ui.coui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.cardpersonality.honor.ui.OPEN_SOURCE_ENTRIES
import com.cardpersonality.honor.ui.openExternalUrl
import com.itos.coui.layout.Divider as CouiDivider
import com.itos.coui.layout.Group as CouiGroup

/** COUI-Kit Open-source acknowledgments screen. */
@Composable
fun CouiOpenSourceScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    CouiSubpageScaffold(title = "开源支持", onBack = onBack) {
        item(key = "coui_opensource_list") {
            val isMulti = OPEN_SOURCE_ENTRIES.size > 1
            CouiGroup {
                OPEN_SOURCE_ENTRIES.forEachIndexed { index, entry ->
                    if (index > 0) {
                        CouiDivider()
                    }
                    CouiSettingsArrowRow(
                        title = entry.name,
                        summary = entry.summary,
                        valueText = entry.version,
                        isFirst = index == 0,
                        isLast = index == OPEN_SOURCE_ENTRIES.lastIndex,
                        isMultiItem = isMulti,
                        onClick = { ctx.openExternalUrl(entry.url) },
                    )
                }
            }
        }
    }
}
