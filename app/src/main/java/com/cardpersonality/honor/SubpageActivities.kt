package com.cardpersonality.honor
import com.cardpersonality.honor.ui.miuix.OpenSourceScreen
import com.cardpersonality.honor.ui.miuix.InjectionStatusScreen
import com.cardpersonality.honor.ui.miuix.ThemeSettingsScreen

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.cardpersonality.honor.data.CardKey
import com.cardpersonality.honor.ui.EditorScreen
import com.cardpersonality.honor.ui.EditorTarget
import com.cardpersonality.honor.ui.coui.CouiOpenSourceScreen
import com.cardpersonality.honor.ui.coui.CouiInjectionStatusScreen
import com.cardpersonality.honor.ui.coui.CouiThemeSettingsScreen
import com.cardpersonality.honor.ui.theme.CardPersonalityTheme
import com.cardpersonality.honor.ui.theme.LocalAppAppearanceState
import com.cardpersonality.honor.ui.theme.LocalResolvedUiStyle
import com.cardpersonality.honor.ui.theme.ResolvedUiStyle
import com.cardpersonality.honor.ui.theme.applyInitialWindowBackground
import com.itos.coui.layout.CouiPageDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs

/**
 * Theme & appearance settings hosted as a dedicated Activity so system back triggers native
 * `TYPE_CROSS_ACTIVITY` predictive-back animations with the OS edge indicator.
 */
class ThemeSettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyInitialWindowBackground(this)
        enableEdgeToEdge()
        setContent {
            SubpageHost(onFinish = { finish() }) {
                if (LocalResolvedUiStyle.current == ResolvedUiStyle.COUI) {
                    CouiThemeSettingsScreen(onBack = { finish() })
                } else {
                    ThemeSettingsScreen(onBack = { finish() })
                }
            }
        }
    }
}

/**
 * Open-source acknowledgments hosted as a dedicated Activity for native `TYPE_CROSS_ACTIVITY`
 * predictive-back transitions.
 */
class OpenSourceActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyInitialWindowBackground(this)
        enableEdgeToEdge()
        setContent {
            SubpageHost(onFinish = { finish() }) {
                if (LocalResolvedUiStyle.current == ResolvedUiStyle.COUI) {
                    CouiOpenSourceScreen(onBack = { finish() })
                } else {
                    OpenSourceScreen(onBack = { finish() })
                }
            }
        }
    }
}

/**
 * Injection / hook status diagnostics hosted as a dedicated Activity for native
 * `TYPE_CROSS_ACTIVITY` predictive-back transitions.
 */
class InjectionStatusActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyInitialWindowBackground(this)
        enableEdgeToEdge()
        setContent {
            SubpageHost(onFinish = { finish() }) {
                if (LocalResolvedUiStyle.current == ResolvedUiStyle.COUI) {
                    CouiInjectionStatusScreen(onBack = { finish() })
                } else {
                    InjectionStatusScreen(onBack = { finish() })
                }
            }
        }
    }
}

/**
 * Card-face editor hosted as a dedicated Activity so clean exits use native
 * `TYPE_CROSS_ACTIVITY` predictive-back while dirty exits still prompt the discard dialog.
 */
class EditorActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val target = parseTarget(intent)
        if (target == null) {
            finish()
            return
        }
        applyInitialWindowBackground(this)
        enableEdgeToEdge()
        setContent {
            CardPersonalityTheme {
                val bg = if (LocalResolvedUiStyle.current == ResolvedUiStyle.COUI) {
                    CouiPageDefaults.themeColors().background
                } else {
                    MiuixTheme.colorScheme.surface
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(bg),
                ) {
                    EditorScreen(
                        ctx = this@EditorActivity,
                        target = target,
                        onDone = { finish() },
                    )
                }
            }
        }
    }

    companion object {
        private const val EXTRA_CARD_TYPE = "card_type"
        private const val EXTRA_CARD_ID = "card_id"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_SUBTITLE = "subtitle"
        private const val EXTRA_APP_ELEMENT_IDS = "app_element_ids"
        private const val EXTRA_WALLET_PACKAGE = "wallet_package"
        private const val EXTRA_FACE_URL = "face_url"

        fun createIntent(ctx: Context, target: EditorTarget): Intent {
            return Intent(ctx, EditorActivity::class.java).apply {
                putExtra(EXTRA_CARD_TYPE, target.key.type)
                putExtra(EXTRA_CARD_ID, target.key.id)
                putExtra(EXTRA_TITLE, target.title)
                putExtra(EXTRA_SUBTITLE, target.subtitle)
                putStringArrayListExtra(EXTRA_APP_ELEMENT_IDS, ArrayList(target.appElementIds))
                putExtra(EXTRA_WALLET_PACKAGE, target.walletPackage)
                putExtra(EXTRA_FACE_URL, target.faceUrl)
            }
        }

        fun parseTarget(intent: Intent?): EditorTarget? {
            if (intent == null) return null
            val cardType = intent.getStringExtra(EXTRA_CARD_TYPE)?.takeIf { it.isNotBlank() } ?: return null
            val cardId = intent.getStringExtra(EXTRA_CARD_ID)?.takeIf { it.isNotBlank() } ?: return null
            val title = intent.getStringExtra(EXTRA_TITLE) ?: cardId
            val subtitle = intent.getStringExtra(EXTRA_SUBTITLE) ?: ""
            val appElementIds = intent.getStringArrayListExtra(EXTRA_APP_ELEMENT_IDS) ?: emptyList()
            val walletPackage = intent.getStringExtra(EXTRA_WALLET_PACKAGE)
            val faceUrl = intent.getStringExtra(EXTRA_FACE_URL)
            return EditorTarget(
                key = CardKey(cardType, cardId),
                title = title,
                subtitle = subtitle,
                appElementIds = appElementIds,
                walletPackage = walletPackage,
                faceUrl = faceUrl,
            )
        }
    }
}

@Composable
private fun SubpageHost(
    onFinish: () -> Unit,
    content: @Composable () -> Unit,
) {
    CardPersonalityTheme {
        val appearance = LocalAppAppearanceState.current
        val bg = if (LocalResolvedUiStyle.current == ResolvedUiStyle.COUI) {
            CouiPageDefaults.themeColors().background
        } else {
            MiuixTheme.colorScheme.surface
        }
        if (!appearance.predictiveBackEnabled) {
            BackHandler(enabled = true) { onFinish() }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bg)
                .innerSwipeBack(enabled = appearance.swipeBackEnabled, onBack = onFinish),
        ) {
            content()
        }
    }
}

/**
 * Interior left-to-right swipe-back helper for settings/info subpages.
 * Leaves screen edges (`< 56.dp` and `> width - 56.dp`) completely untouched so Android's
 * system edge gesture and indicator work without interference, and ignores the bottom region
 * (`y > height * 0.65f`) where sliders reside.
 */
private fun Modifier.innerSwipeBack(
    enabled: Boolean,
    onBack: () -> Unit,
): Modifier {
    if (!enabled) return this
    return pointerInput(enabled) {
        val edgeGuardPx = 56.dp.toPx()
        val triggerDistancePx = 120.dp.toPx()
        val touchSlop = viewConfiguration.touchSlop
        awaitPointerEventScope {
            while (true) {
                val downEvent = awaitPointerEvent(PointerEventPass.Initial)
                val down = downEvent.changes.firstOrNull { it.pressed && !it.previousPressed }
                    ?: continue
                val w = size.width.toFloat()
                val h = size.height.toFloat()
                if (w <= 0f || h <= 0f) continue
                val startX = down.position.x
                val startY = down.position.y
                if (startX < edgeGuardPx || startX > (w - edgeGuardPx) || startX > w * 0.48f) {
                    continue
                }
                if (startY > h * 0.65f) {
                    continue
                }

                val pointerId = down.id
                var horizontalLocked = false
                var triggered = false

                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                    if (!change.pressed) {
                        if (horizontalLocked && !triggered) {
                            val totalDx = change.position.x - startX
                            val totalDy = change.position.y - startY
                            if (totalDx > triggerDistancePx && totalDx > abs(totalDy) * 2.5f) {
                                triggered = true
                            }
                        }
                        break
                    }
                    val dx = change.position.x - startX
                    val dy = change.position.y - startY
                    if (!horizontalLocked) {
                        if (abs(dy) > touchSlop * 2f && dx < touchSlop * 2f) {
                            break
                        }
                        if (dx > touchSlop * 2.5f && dx > abs(dy) * 2.5f) {
                            horizontalLocked = true
                            change.consume()
                        }
                    } else {
                        change.consume()
                        if (dx > triggerDistancePx && dx > abs(dy) * 2.5f) {
                            triggered = true
                            break
                        }
                    }
                }

                if (triggered) {
                    onBack()
                }
            }
        }
    }
}
