package com.cardpersonality.honor.ui.components

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/** Shared enter/exit transitions for vertically collapsible detail sections. */
internal val collapseEnterTransition: EnterTransition = expandVertically() + fadeIn()
internal val collapseExitTransition: ExitTransition = shrinkVertically() + fadeOut()

/** Multi-key expansion state so each collapsible panel toggles independently. */
@Stable
internal class ExpandSetState(initial: Set<String> = emptySet()) {
    var expandedKeys by mutableStateOf(initial)
        private set

    fun isExpanded(key: String): Boolean = key in expandedKeys

    fun toggle(key: String) {
        expandedKeys = if (key in expandedKeys) expandedKeys - key else expandedKeys + key
    }
}

@Composable
internal fun rememberExpandSetState(initial: Set<String> = emptySet()): ExpandSetState =
    remember { ExpandSetState(initial) }
