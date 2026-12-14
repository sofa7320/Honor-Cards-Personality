# 工作记录 — Miuix `0.9.5-rc06` 升级、官方 `BgEffect` / `Glass` 集成与 COUI 六项交互修复

## 1. 元信息
- **执行智能体**：Antigravity
- **工作日期**：2026-12-13
- **涉及版本**：`versionName = 0.2.31`（维持不变）、`versionCode = 1`
- **发布策略**：本地构建并在真机实测验证，按要求暂不提交 Pull Request、不合并 `main`、不发布 GitHub Pre-release

## 2. 本轮目标与背景
### MIUIX 优化（4 项）
1. 将所有 Miuix 组件库依赖升级至 `0.9.5-rc06`。
2. 基于 `/miuix-components` 与 `/miuix-guidelines` 技能规范，全面优化 Miuix 界面布局、列表滚动体验与动效（渐进式顶部模糊遮罩、页面/标签切换动效模糊、`VerticalScrollBar` / `overScrollVertical` 等）。
3. 使用 Miuix `0.9.5-rc06` 官方 `BgEffect`（AGSL 运行时着色器）替换此前自制的 `HyperOSBackground.kt`，并在「主题设置」提供 **OS2 / OS3** 两种动态背景变体切换。
4. 集成 `miuix-glass` 最新玻璃效果（`GlassTopAppBar`、`GlassNavigationBar`、`GlassSegmentedTabRow`、`GlassDialog`、`GlassBottomSheet`、`GlassDropdownPreference`、`GlassCard`、`GlassIconButton`），并在「主题设置」提供「玻璃效果」独立开关。

### COUI 修复与优化（6 项）
1. 主页增加下拉刷新交互，并移除顶栏右上角刷新图标。
2. 修复主页标题折叠后切换至「关于」再返回时标题错误重置为大标题的问题（复现自 `videos\SVID_20261213_225540_1.mp4`）。
3. 修复编辑页滑到底部后继续上滑导致编辑页控件溢出到顶栏与卡面预览之间区域的越界绘制问题（复现自 `videos\SVID_20261213_225824_1.mp4`）。
4. 关于页内容向下滚动时，顶部显示 COUI 渐进模糊遮罩。
5. 「主题设置 → 界面缩放」滑块在 4 个关键档位（75% / 85% / 100% / 115%）增加清晰触觉震动反馈。
6. 将 COUI 关于页与设置页中的「外观设置」统一更名为「主题设置」，与 Miuix 命名一致。

## 3. 主要变更清单

| 模块 / 文件 | 变更内容摘要 |
|---|---|
| `app/build.gradle.kts` | 将 6 个已有 `top.yukonga.miuix.kmp:*` 依赖升级至 `0.9.5-rc06`，新增 `miuix-material:0.9.5-rc06` 与 `miuix-glass:0.9.5-rc06` |
| `ui/util/EditorPrefs.kt` / `ui/theme/AppTheme.kt` | 新增 `KEY_MIUIX_GLASS`（默认开启）与 `KEY_MIUIX_BG_EFFECT_VARIANT`（`OS2` / `OS3`，默认 `OS3`），同步至 `AppAppearanceState` 与 `AppAppearanceStore` |
| `ui/util/Haptics.kt` | 抽取共享 `getVibrator()` 辅助方法并新增 `Haptics.click(ctx)`（API 29+ `VibrationEffect.EFFECT_CLICK` / API 28 `24ms` 回退），用于关键档位清晰反馈 |
| `ui/components/effect/*`（7 个新文件） | 删除 `HyperOSBackground.kt`；从 Miuix `v0.9.5-rc06` 上游移植 `DeviceType.kt`、`OS2BgFrag.kt`、`OS3BgFrag.kt`、`BgEffectConfig.kt`、`BgEffectPainter.kt`、`BgEffectModifier.kt`、`BgEffectBackground.kt` |
| `ui/components/MiuixChrome.kt` / `PanelDialog.kt` | 新增 `LocalMiuixOverlayBackdrop`、`MiuixAdaptiveTopAppBar`（支持 `GlassTopAppBar` 与渐进模糊 `TopAppBar` 切换）、`MiuixTopBarActionButton`、`Modifier.miuixTransitionBlur`；`PanelDialog` 在开启「玻璃效果」时接入 `GlassDialog` / `GlassBottomSheet` |
| `MainShellScreen.kt` / `HomeScreen.kt` / `AboutScreen.kt` / `ThemeSettingsScreen.kt` / `OpenSourceScreen.kt` | 接入 `GlassNavigationBar`、`GlassCard`、`GlassDropdownPreference`、`VerticalScrollBar`、`overScrollVertical`、`AnimatedContent` 切换动效模糊、官方 `BgEffectBackground`（含 `logoBlend` 与滚动联动渐变）、顶部状态栏渐进模糊遮罩；上提 `homeScrollBehavior` 并在「主题设置」加入「玻璃效果」与「动态背景变体」选项及滑块关键点震动 |
| `AdaptiveEditorUi.kt` / `EditorScreen.kt` | `EditorScaffold` 外层宿主承载 `MiuixPopupHost`、内层包裹 `layerBackdrop` 供给兄弟 `overlays`（使 `GlassBottomSheet` / `GlassDialog` 正确采样折射背景）；接入 `GlassTopAppBar`、`GlassIconButton`、`GlassSegmentedTabRow`、`EditorConsoleBody` 切换动效模糊与工作台 `.clipToBounds()` 裁剪（修复 COUI #3 越界问题） |
| `ui/coui/CouiShared.kt` / `CouiMainShellScreen.kt` / `CouiHomeScreen.kt` | 实现前置拦截型 `CouiPullToRefreshBox`（抢在 `CouiOverscrollEffect` 之前捕获顶部下拉事件），移除 COUI 主页右上角刷新按钮，并将 `CouiTopAppBarDefaults.exitUntilCollapsedScrollBehavior` 上提至 `CouiMainShellScreen` 保持折叠状态（修复 COUI #1、#2） |
| `ui/coui/CouiAboutScreen.kt` / `CouiThemeSettingsScreen.kt` | COUI 关于页包裹 `couiBackdrop` 并随滚动显示 `TopAppBarSurface` 顶部渐进模糊遮罩（#4）；COUI 界面缩放滑块补充 4 档位 `Haptics.click` 关键点震动（#5）；两页标题统一更名为「主题设置」（#6） |
| `repo/CHANGELOG.md` | 同步补充 Miuix `0.9.5-rc06` 与 COUI 六项完善条目至 `[Unreleased]` 及 `0.3.0` 预发布汇总 |

## 4. 验证情况与结果
- **构建产物验证**：`powershell -ExecutionPolicy Bypass -File scripts/build.ps1` 构建成功（`BUILD SUCCESSFUL in 47s`，`app-debug.apk` 共 `54,063,949` 字节）；`aapt2 dump badging` 核对 `versionCode='1'`、`versionName='0.2.31'`。
- **荣耀 Magic 7 Pro (`192.168.31.10:5555`) 真机实测（无崩溃 `AndroidRuntime:E` 为空）**：
  - **Miuix**：已逐页截图检查主页 `GlassTopAppBar`（静置与上滑渐进模糊）、浮动 `GlassNavigationBar`、关于页官方 **OS2** 与 **OS3** `BgEffectBackground` 动态背景 + `GlassCard` + 顶部模糊遮罩、「主题设置」`GlassDropdownPreference` + `GlassDialog` + 4 个滑块关键档位、`EditorScreen` 的 `GlassTopAppBar` + `GlassSegmentedTabRow` + `GlassBottomSheet`（图层管理）。
  - **COUI**（通过「界面风格 → COUI」实机切换验证）：已截图/录屏交互验证 COUI 主页下拉刷新动画及右上角图标移除、上滑折叠标题切换至「关于」再切回后折叠状态完全保持、「关于」页上滑后顶部渐进模糊遮罩、「主题设置」滑块滑动关键点震动，以及编辑页滑动至底继续上滑时不再溢出至预览与顶栏之间区域；随后恢复 `界面风格 = 自动`（Miuix）与 `动态背景变体 = OS3`。

## 5. 后续待办与交接注意事项
- 本轮按置顶要求保留 `versionName = 0.2.31`，未向 GitHub 推送 PR 或发布 Pre-release；后续若要作为新预发布版或并入 `0.3.0` 正式发版，可直接基于 `repo/CHANGELOG.md` 已有汇总打包提交。
- `CouiOverscrollEffect` 会吞掉向下超界触摸增量，未来若继续在 COUI 滚动容器外层叠下拉手势，应保持通过 `NestedScrollConnection.onPreScroll` 先行消费（参考 `CouiPullToRefreshBox`）。
- 实机调试截图暂存于对话 Artifact 的 `scratch/verify_r9/` 目录，未污染设备 `/sdcard/` 根目录，亦不提交入 Git 仓库。
