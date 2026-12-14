# 2026-12-13 Antigravity 工作记录：Miuix 浅色编辑页分界线修复与 COUI-Kit 17.0.1 第二套主题适配

## 1. 智能体身份
- **智能体**：Antigravity
- **角色**：UI/UX 架构设计与多主题适配、组件库集成、缺陷定位与实机验证

## 2. 工作时间
- **日期**：2026-12-13（CST）

## 3. 当前状态
- **已完成**（本地构建与荣耀 Magic 7 Pro 实机验证均已通过，用户确认无问题；按置顶要求本轮维持 `versionName = "0.2.31"`、`versionCode = 1` 不变，暂不向 GitHub 提交 Pull Request、不合并至 `main`、不发布 Pre-release）

## 4. 具体完成内容与改动文件清单

### （1）修复 Miuix 浅色模式编辑页预览下方明显分界线
- **根因定位**：[CardFacePreview.kt](../app/src/main/java/com/cardpersonality/honor/ui/components/CardFacePreview.kt) 原先使用了较大的 `.shadow(elevation = 16.dp, ...)`，在浅色模式（`#F7F7F7`）下会在卡片四周投射约 `24.dp` 范围的 `#EEEEEE` 灰晕，但超出预览容器底边距（`4.dp`）的部分被下方 [EditorScreen.kt](../app/src/main/java/com/cardpersonality/honor/ui/EditorScreen.kt) 中不透明 `#F7F7F7` 的工作台 `Box(Modifier.weight(1f))`（`layerBackdrop` / `captureLiquidGlassBackdrop`）在横向直线处硬截断，形成明显水平分界线。
- **修复方案**：
  - 在 [CardFacePreview.kt](../app/src/main/java/com/cardpersonality/honor/ui/components/CardFacePreview.kt) 将默认 `shadowElevation` 收窄为 `6.dp`，并采用更柔和的 `ambientColor = Color.Black.copy(alpha = 0.14f)` 与 `spotColor = Color.Black.copy(alpha = 0.20f)`；同时为边框色、阴影高度与选中框强调色增加参数化支持，移除对 `MiuixTheme` 的直接耦合。
  - 在 [EditorScreen.kt](../app/src/main/java/com/cardpersonality/honor/ui/EditorScreen.kt) 为顶部固定预览 `Column` 添加 `Modifier.zIndex(1f)`，并将卡片下方留白调整为 `bottom = 8.dp`。

### （2）引入 COUI-Kit `17.0.1` 作为第二套完整界面风格（并支持按钱包自动切换）
- **依赖与清单适配**：
  - [build.gradle.kts](../app/build.gradle.kts)：新增 `io.github.itoseo:coui:17.0.1` 与 `io.github.itoseo:coui-icons:17.0.1`（纯 Compose 实现，零 Material 3 依赖），保持 `minSdk = 28`、`versionCode = 1`、`versionName = "0.2.31"` 不变。
  - [AndroidManifest.xml](../app/src/main/AndroidManifest.xml)：在 `<uses-sdk tools:overrideLibrary="..." />` 中加入 `com.itos.coui,com.itos.coui.icons`。
- **双主题管理与钱包自动识别**：
  - [EditorPrefs.kt](../app/src/main/java/com/cardpersonality/honor/ui/util/EditorPrefs.kt)：新增 `KEY_UI_STYLE`（`0 = 自动`，`1 = Miuix`，`2 = COUI`）与 `KEY_COUI_CONTOUR_GLOW`（流光轮廓开关，默认开启）。
  - [AppTheme.kt](../app/src/main/java/com/cardpersonality/honor/ui/theme/AppTheme.kt)：新增 `AppUiStyle`、`ResolvedUiStyle`、`LocalResolvedUiStyle` 与 `detectDefaultUiStyle(context)`：
    - Android 12（API 31）以下设备自动回退 Miuix；
    - 通过检测已安装钱包（`WalletScope.OPPO_PACKAGES` 与荣耀/小米钱包包名）自动决策默认风格：仅安装 OPPO/欧加系钱包时默认启用 **COUI**；仅安装荣耀/小米钱包时默认 **Miuix**；多钱包共存时优先参考 `WalletProbe.query(context)?.activeWalletPackage`；
    - 更新 `CardPersonalityTheme` 与 `applyInitialWindowBackground()`，在 COUI 模式下完整接入 `CouiTheme(darkTheme = isDark)`、`LocalCouiDarkTheme`、`LocalCouiContourGlowEnabled`、`ProvideCouiMenuBackdrop` 与 `SyncSystemBarContrast`。
- **COUI 独立页面与通用辅助封装**：
  - 新建 [CouiShared.kt](../app/src/main/java/com/cardpersonality/honor/ui/coui/CouiShared.kt)：封装 COUI 顶栏图标按钮（API 34+ `TopAppBarButton` 与 API 31–33 回退）、全行可点触感开关行 `CouiSettingsSwitchRow`、`CouiSettingsMenuRow`（`couiMenuAnchor` + `hoverLocked`）、`CouiSettingsArrowRow`、`CouiMaterialBottomSheet`、`CouiMaterialDialog`（API 33+ 窗口模糊与 `actionRows` 约束）及多按钮 `2.dp` 间距辅助。
  - 新建 [CouiMainShellScreen.kt](../app/src/main/java/com/cardpersonality/honor/ui/coui/CouiMainShellScreen.kt)：COUI 底部导航壳（API 34+ 原生悬浮胶囊 `NavigationBar` + 3 参数 `CouiFloatingRenderer()`，API 31–33 降级为 `CouiDockedBottomBar`）。
  - 新建 [CouiHomeScreen.kt](../app/src/main/java/com/cardpersonality/honor/ui/coui/CouiHomeScreen.kt)：`LargeTopAppBar` + `exitUntilCollapsedScrollBehavior`、`LazyColumn` + `rememberCouiOverscrollEffect()`、`Group` + `Divider` 与保留 `104×64dp` 比例的 `couiButtonFeedback` 卡片列表、OPPO 自诊/小米提示/空态引导及各卡类默认入口。
  - 新建 [CouiAboutScreen.kt](../app/src/main/java/com/cardpersonality/honor/ui/coui/CouiAboutScreen.kt)：Hero 展示区 + `Group` 卡片（外观设置、诊断报告/反馈/GitHub、支持钱包、开源支持、致谢与隐私文案完整对齐）。
  - 新建 [CouiThemeSettingsScreen.kt](../app/src/main/java/com/cardpersonality/honor/ui/coui/CouiThemeSettingsScreen.kt)：支持「界面风格」下拉选择（「自动（按钱包识别）」/「Miuix」/「COUI」）、主题模式、`流光轮廓` 开关、预测性返回手势、横移返回手势及 `界面缩放`（滑杆 + `SingleChoiceDialog`）。
  - 新建 [CouiOpenSourceScreen.kt](../app/src/main/java/com/cardpersonality/honor/ui/coui/CouiOpenSourceScreen.kt)：COUI 风格开源致谢列表页。
- **双主题路由、设置入口、开源致谢与编辑页全面自适应**：
  - 新建 [AdaptiveEditorUi.kt](../app/src/main/java/com/cardpersonality/honor/ui/components/AdaptiveEditorUi.kt) 并更新 [PanelDialog.kt](../app/src/main/java/com/cardpersonality/honor/ui/components/PanelDialog.kt) 与 [EditorScreen.kt](../app/src/main/java/com/cardpersonality/honor/ui/EditorScreen.kt)：将编辑页顶栏、预览工作台（`couiVerticalScroll` / Miuix `overScrollVertical`）、4 栏切换（COUI 实心填充 `SegmentedControl`）、按钮、滑杆、输入框、图层/字体/调色盘底抽屉（含 COUI 原生渐变 HSVA 滑杆与 7 色彩虹/14 格存色盘）与确认弹窗全面抽象为双主题自适应，确保 COUI 路径不直接依赖 `MiuixTheme`。
  - 更新 [ThemeSettingsScreen.kt](../app/src/main/java/com/cardpersonality/honor/ui/ThemeSettingsScreen.kt)（顶部新增「界面风格」下拉菜单）、[OpenSourceScreen.kt](../app/src/main/java/com/cardpersonality/honor/ui/OpenSourceScreen.kt)（新增 **COUI-Kit** 开源条目标注 `MPL-2.0` 与项目地址）、[HomeScreen.kt](../app/src/main/java/com/cardpersonality/honor/ui/HomeScreen.kt) / [AboutScreen.kt](../app/src/main/java/com/cardpersonality/honor/ui/AboutScreen.kt)（抽取跨主题共享缩略图与图标辅助）、[AppRoot.kt](../app/src/main/java/com/cardpersonality/honor/ui/AppRoot.kt) 与 [SubpageActivities.kt](../app/src/main/java/com/cardpersonality/honor/SubpageActivities.kt)（按 `LocalResolvedUiStyle.current` 路由至对应风格界面）。

## 5. 构建与设备验证结果
- **构建结果**：通过 `scripts/build.ps1` 构建成功（`BUILD SUCCESSFUL in 45s`，`app-debug.apk` `52,911,394` 字节）；`aapt2 dump badging` 确认 `versionCode='1'`、`versionName='0.2.31'`。
- **实机验证（荣耀 Magic 7 Pro `PTP-AN10`, Android 17 / MagicOS 11.0.0.117, `192.168.31.10:5555`）**：
  - **默认识别**：首次启动按当前设备钱包状态自动识别并保持 **Miuix**。
  - **Miuix 分界线修复**：实机浅色编辑页截屏及 `y = 400..1300` 像素扫描确认预览卡片下方过渡自然、全区均匀 `#F7F7F7`，水平截断线彻底消失。
  - **COUI-Kit 主题功能与视觉核验**：手动切换为 COUI 后依次截屏核验了「外观设置」（含界面缩放模糊弹窗）、「关于」页与底部悬浮胶囊 `NavigationBar」、「开源支持」页（含 `COUI-Kit` 条目）、主页 `LargeTopAppBar`、编辑页「底图 / 贴纸 / 组件 / 输出」四栏、图层抽屉及深色模式，功能完整且视觉正常；全程 `adb logcat -d -s AndroidRuntime:E` 零崩溃。
  - **停止测试指令**：用户查验后反馈 `"好了好了，没看到有啥问题，可以不用继续测试了"`，随即结束设备测试。按要求未进行 OPPO/小米真机测试，未向 `/sdcard` 根目录写临时文件，未重启设备。

## 6. 关键注意事项与交接备注
- **版本号与 Git 状态**：本轮按置顶要求保留 `versionName = "0.2.31"`、`versionCode = 1`，**未**向 GitHub 推送 PR、**未**合入 `main`、**未**发布 Pre-release；仅同步更新了 [CHANGELOG.md](../repo/CHANGELOG.md) 中的 `0.3.0` 预发布汇总与 `[Unreleased]` 段落。
- **COUI-Kit `17.0.1` 集成经验备忘（供后续智能体参考）**：
  - `Coui` / `CouiIcons` 要求 `minSdk = 31`，本工程通过 `tools:overrideLibrary` 维持 `minSdk = 28`，并在 `detectDefaultUiStyle` 对 `Build.VERSION.SDK_INT < Build.VERSION_CODES.S` 自动强制回退 Miuix；
  - `com.itos.coui.topappbar.TopAppBarButton` 与 `com.itos.coui.navigation.NavigationBar` 为 API 34+ 组件（`NavigationBar` 需传入 3 参数 `CouiFloatingRenderer()`），[CouiShared.kt](../app/src/main/java/com/cardpersonality/honor/ui/coui/CouiShared.kt) 与 [CouiMainShellScreen.kt](../app/src/main/java/com/cardpersonality/honor/ui/coui/CouiMainShellScreen.kt) 已为 API 31–33 提供降级实现；
  - `com.itos.coui.segmentbutton.SegmentedControl` 实心填充模式（`backdrop = null`）可在 API 31+ 直接使用；
  - COUI `LargeTopAppBar` 会驱动 `LocalCouiTextStyle.current` 缩放动画，其 `title` 插槽需使用 `BasicText(..., style = LocalCouiTextStyle.current)`；
  - COUI `Item(iconSize = ...)` 会将图标盒裁为正方形，非方形（如 `104×64dp` 卡面缩略图）行项需用 `Row` + `couiButtonFeedback` 自定义渲染；
  - COUI `Dialog` 强制要求 `1..4` 行非空 `actionRows`，COUI `BottomSheet` 在 `scrollableContent = true` 时会自动包一层 `couiVerticalScroll`（内置 `LazyColumn` 的抽屉必须传 `scrollableContent = false`）。
