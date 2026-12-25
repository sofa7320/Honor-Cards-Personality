package io.github.ohmynfccard.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ohmynfccard.ui.HomeActivationState
import io.github.ohmynfccard.ui.homeActivationState
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Error1
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun HomeStatusCard(
    moduleActivated: Boolean,
    reportUpdatedAt: Long,
    cardCount: Int,
    hostName: String,
    hostVersion: String?,
    loading: Boolean = false,
) {
    val isDynamic = MiuixTheme.isDynamicColor
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    when (homeActivationState(moduleActivated, reportUpdatedAt, cardCount, loading)) {
        // 首次读取上报尚未完成：先不渲染，避免把初始的 reportUpdatedAt=0 误判为异常
        HomeActivationState.LOADING -> Unit

        // 未连接 LSPosed 的 XposedService
        HomeActivationState.INACTIVE -> {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                cornerRadius = 16.dp,
            ) {
                BasicComponent(
                    title = "模块未激活",
                    summary = "请在 LSPosed 中启用模块并勾选作用域",
                    startAction = {
                        MiuixSymbolIcon(
                            symbol = MiuixIcons.Symbol.Error1,
                            contentDescription = "未激活",
                            tint = MiuixTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(end = 10.dp).size(24.dp),
                        )
                    },
                )
            }
        }

        // 配置服务可连通，但尚未收到 Hook 上报
        HomeActivationState.COMMUNICATION_ERROR -> {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                cornerRadius = 16.dp,
                colors = if (isDynamic) {
                    CardDefaults.defaultColors(
                        color = MiuixTheme.colorScheme.errorContainer,
                        contentColor = MiuixTheme.colorScheme.onErrorContainer,
                    )
                } else {
                    CardDefaults.defaultColors()
                },
            ) {
                BasicComponent(
                    title = "模块通信异常",
                    titleColor = if (isDynamic) BasicComponentDefaults.titleColor(MiuixTheme.colorScheme.onErrorContainer)
                    else BasicComponentDefaults.titleColor(),
                    summary = "已连接 LSPosed 服务但尚未收到 Hook 上报，请打开钱包卡包页后下拉刷新",
                    summaryColor = if (isDynamic) BasicComponentDefaults.summaryColor(MiuixTheme.colorScheme.onErrorContainer)
                    else BasicComponentDefaults.summaryColor(),
                    startAction = {
                        MiuixSymbolIcon(
                            symbol = MiuixIcons.Symbol.Error1,
                            contentDescription = "模块通信异常",
                            tint = if (isDynamic) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(end = 10.dp).size(24.dp),
                        )
                    },
                )
            }
        }

        // 模块正常激活
        HomeActivationState.NO_CARDS, HomeActivationState.READY -> {
            val colorScheme = MiuixTheme.colorScheme
            val contentColor = if (isDynamic) {
                colorScheme.onSecondaryContainerVariant
            } else {
                colorScheme.onSurfaceContainer
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .height(IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.defaultColors(
                        color = when {
                            isDynamic -> colorScheme.secondaryContainerVariant
                            isDark -> Color(0xFF1A3825)
                            else -> Color(0xFFDFFAE4)
                        },
                        contentColor = contentColor,
                    ),
                ) {
                    Box {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .offset(27.dp, 31.dp),
                            contentAlignment = Alignment.BottomEnd,
                        ) {
                            StatusCheckBadge(
                                tint = if (isDynamic) colorScheme.primary.copy(alpha = 0.8f)
                                else Color(0xFF36D167),
                                modifier = Modifier.size(110.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp, 10.dp),
                            contentAlignment = Alignment.BottomStart,
                        ) {
                            Text(
                                text = if (cardCount > 0) "识别到 $cardCount 张卡片" else "尚未识别到卡片",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp, 14.dp),
                            contentAlignment = Alignment.TopStart,
                        ) {
                            Column {
                                Text(
                                    text = "已激活",
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(Modifier.height(1.dp))
                                Text(
                                    text = if (hostVersion.isNullOrBlank()) hostName else "$hostName $hostVersion",
                                    fontSize = 15.sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusCheckBadge(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.08f
        val radius = (size.minDimension - stroke) / 2f
        drawCircle(
            color = tint,
            radius = radius,
            center = center,
            style = Stroke(width = stroke),
        )
        val w = size.width
        val h = size.height
        val check = Path().apply {
            moveTo(w * 0.29f, h * 0.51f)
            lineTo(w * 0.43f, h * 0.655f)
            lineTo(w * 0.72f, h * 0.355f)
        }
        drawPath(
            path = check,
            color = tint,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}
