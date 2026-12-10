# 工作进度记录：Miuix 升级至最新版（0.9.5-rc05）与 UI/UX 全面优化

- **智能体**：Antigravity
- **工作时间**：2026-12-10 13:15 ~ 13:57（+08:00）
- **当前状态**：已完成（已通过全量编译、真机安装与多页面/深浅色截图验收）

---

## 一、工作目标

1. 阅读工作区内已有智能体的工作成果（`app/src`、`docs/`、`scripts/device/`、`repo/CHANGELOG.md` 等），保持 Hook、存储（`FaceRepository`）、渲染（`FaceRenderer`）、Provider（`FaceProvider`）及跨进程桥接逻辑完全不变。
2. 将电脑构建环境与项目内 Miuix 组件库更新至最新版（Maven Central 最新版 `0.9.5-rc05`），并接入 `miuix-icons-symbol`、`miuix-squircle`、`miuix-blur`、`miuix-nav` 等新规范能力。
3. 严格依据 Miuix 设计规范优化主页（`HomeScreen`）、编辑页（`EditorScreen` / `CardFacePreview`）、关于页（`AboutScreen`）、弹窗/抽屉与导航体验，并在荣耀 Magic 7 Pro（`192.168.31.10:5555`）上实机安装验证。

---

## 二、具体完成内容

### 1. 构建环境与 Miuix 组件库升级（`0.9.0` → `0.9.5-rc05`）
- **Miuix 版本确认**：从 Maven Central 查询确认最新可用版本为 `top.yukonga.miuix.kmp:*:0.9.5-rc05`（已全部缓存至 `D:\env\gradle-home`）。
- **本地环境升级**：
  - 安装 Gradle `9.9.3` 至 `D:\env\gradle-9.9.3`（保留原有 `D:\env\gradle-8.13`；同时曾下载 `D:\env\gradle-8.14.3` 后因 AGP 9.5.3 需要 Gradle 9.x 而切换至 `9.9.3`）。
  - 安装 Android SDK `platforms;android-37.2` 与 `build-tools;37.0.0` 至 `D:\env\android-sdk`。
  - 更新 [scripts/build.ps1](../scripts/build.ps1)：指向 `D:\env\jdk-24.0.1` 与 `D:\env\gradle-9.9.3\bin\gradle.bat`，修复 PowerShell 5.1 下 `$ErrorActionPreference = 'Stop'` 导致 Gradle stderr 警告误中止的问题。
- **构建配置更新**：
  - [build.gradle.kts](../build.gradle.kts)：升级至 AGP `9.5.3`、Kotlin Compose & Serialization `2.5.0`（移除与 AGP 9 内置 Kotlin 冲突的 `org.jetbrains.kotlin.android`）。
  - [app/build.gradle.kts](../app/build.gradle.kts)：配置 `compileSdk 37.2`、`buildToolsVersion = "37.0.0"`、`versionCode = 1`、`versionName = "0.2.26"`、JVM target `21`（匹配 `miuix-nav` / `miuix-ui` `0.9.5-rc05` 内联字节码）；移除 `material3` 与旧版 `miuix-icons`，替换为 `miuix-ui`、`miuix-preference`、`miuix-icons-symbol`、`miuix-squircle`、`miuix-blur`、`miuix-nav` (`0.9.5-rc05`) 及 `kotlinx-serialization-json:1.13.0`。
  - [gradle.properties](../gradle.properties)：移除不再需要的 `android.suppressUnsupportedCompileSdk=37`。
  - [app/src/main/AndroidManifest.xml](../app/src/main/AndroidManifest.xml)：添加 `tools:overrideLibrary="top.yukonga.miuix.kmp.blur"`，保持 `minSdk = 28` 不变。
  - [app/src/main/res/values/colors.xml](../app/src/main/res/values/colors.xml)：将冷启动窗口背景色更新为 `#FFF7F7F7` / `#FF000000`，消除冷启动首帧对比度闪烁。

### 2. 主题系统与可变符号图标（`miuix-icons-symbol`）
- [EditorPrefs.kt](../app/src/main/java/com/cardpersonality/honor/ui/util/EditorPrefs.kt)：新增外观主题偏好持久化（`getThemeModeIndex` / `setThemeModeIndex`，默认 `0` 跟随系统）。
- [AppTheme.kt](../app/src/main/java/com/cardpersonality/honor/ui/theme/AppTheme.kt)：接入 `ThemeController` 支持 6 种主题模式（跟随系统 / 浅色模式 / 深色模式 / 莫奈动态跟随系统 / 莫奈动态浅色 / 莫奈动态深色），通过 `LocalThemeModeState` 提供全局切换，并通过 `WindowCompat.getInsetsController` 动态同步状态栏/导航栏浅深色图标。
- [MiuixSymbolIcon.kt](../app/src/main/java/com/cardpersonality/honor/ui/components/MiuixSymbolIcon.kt)：封装 `Symbol` 组件，强制显式传入 `tint`，规避 `Color.Unspecified` 下单色图标渲染为纯黑的问题。
- [CardTypeUi.kt](../app/src/main/java/com/cardpersonality/honor/ui/CardTypeUi.kt) & [EditorIcons.kt](../app/src/main/java/com/cardpersonality/honor/ui/components/EditorIcons.kt)：全部迁移至 `MiuixIcons.Symbol.*`。

### 3. 连续栈深导航（`miuix-nav`）
- [AppRoot.kt](../app/src/main/java/com/cardpersonality/honor/ui/AppRoot.kt)：移除手写 `AnimatedContent` + `delay(400)` 路由逻辑，改用 `miuix-nav` 的 `NavDisplay` + `rememberNavBackStack<AppRoute>(AppRoute.Home)` + `NavTransitions.MiuixDefault`。
  - 关于页开启 `NavSwipeDirection.LeftToRight` 跟手侧滑返回；
  - 编辑页保持 `NavSwipeDirection.None` 防止与卡面拖动手势和未保存离开弹窗冲突；
  - 保留 `HomeSnapshot`、`homeListState` 以及基于 `LocalNavTransitionScope.current.isRunning` 的转场期静默刷新防闪烁优化。

### 4. 原生窗口级弹窗与底部抽屉
- [PanelDialog.kt](../app/src/main/java/com/cardpersonality/honor/ui/components/PanelDialog.kt)：将原 Compose `Dialog` 升级为 Miuix `WindowDialog`，并新增 `PanelBottomSheet`（基于 `WindowBottomSheet`），全应用统一常驻组合、以 `show` 驱动弹性进出场动画。

### 5. 三大核心界面 UI/UX 优化
- **主页**（[HomeScreen.kt](../app/src/main/java/com/cardpersonality/honor/ui/HomeScreen.kt)）：
  - 可折叠大标题 `TopAppBar` + `MiuixScrollBehavior` + API 33+ `layerBackdrop` / `textureBlur` 顶栏毛玻璃，右侧提供刷新与关于快捷入口；
  - 集成 Miuix `PullToRefresh` 下拉刷新与 `scrollEndHaptic()` 触觉反馈；
  - 状态卡片优化光晕状态点、卡片统计摘要（`已识别 X 张卡片 · Y 张已自定义`）与版本胶囊，完整保留第 37 轮状态灯颜色语义及 OPPO/小米诊断区块；
  - 同类型卡片与「按卡类型设置」合并为分组 `Card` + 缩进 `HorizontalDivider`；卡片缩略图升级为 `squircleClip(10.dp)` + `squircleBorder`，修复长卡名挤压「已自定义」徽章的问题；
  - 底部「其他」分组集成 `WindowDropdownPreference` 实时切换外观主题与 `ArrowPreference` 进入关于页。
- **编辑页**（[EditorScreen.kt](../app/src/main/java/com/cardpersonality/honor/ui/EditorScreen.kt) & [CardFacePreview.kt](../app/src/main/java/com/cardpersonality/honor/ui/components/CardFacePreview.kt)）：
  - 保留全部拖放/手势缓存（`previewCfgState`、`staticScene`、`SelectionOverlay`）、渲染管线与防抖重抓逻辑；
  - 卡面预览升级为 `squircleClip` + `squircleBorder`，移除冗余标题，无底图时展示高对比度深色圆角提示胶囊；新增选中元素状态条 `SelectionStatusBar`（显示当前选中名称并支持一键取消选中）；
  - 将 `TabRowWithContour`（「图片」「元素」「组件」「输出」）固定在预览下方、滚动区上方，无需回滚即可切换栏目；
  - 优化四个栏目分组与 `HorizontalDivider`、滑杆数值胶囊快捷输入入口、翻转按钮高亮、`AnimatedVisibility` 发光/描边与 ≥6x 高倍率导出红色警告卡片、元素列表重命名入口与旋转 ±90° 的 `ChevronForward` 上下调整图标；
  - 字体选择（带实时 `FontFamily` 预览与 `Ok` 勾选）与颜色选择（24 预设色 + 原生 Miuix `ColorPicker` + 全角兼容 HEX 输入）升级为 `WindowBottomSheet`。
- **关于页**（[AboutScreen.kt](../app/src/main/java/com/cardpersonality/honor/ui/AboutScreen.kt)）：
  - 可折叠大标题 `TopAppBar` + 顶栏模糊、`squircleClip(24.dp)` 桌面图标与版本胶囊、主题切换 `WindowDropdownPreference`、分组 `Card`（支持的钱包、反馈、开源支持、诊断与完整致谢文案）。

---

## 三、构建与真机验证结果

- **Gradle 构建**：`powershell -NoProfile -ExecutionPolicy Bypass -File scripts\build.ps1 -Tasks ":app:assembleDebug --offline"` 退出码 `0`（`BUILD SUCCESSFUL in 57s`），产物 `app\build\outputs\apk\debug\app-debug.apk`（44,375,771 bytes）。
- **真机安装与稳定性**：通过 `adb -s 192.168.31.10:5555 install -r -d` 安装成功（未执行任何重启）；冷启动 `MainActivity` 耗时 `843ms`，`logcat -d -b crash` 无任何崩溃或异常。
- **视觉验收截图**（位于 `work\device\shots\`，均已逐张查验无重叠、无裁切、深浅色对比度正常）：
  - 主页浅色顶部 / 折叠顶栏与模糊 / 深色模式 / 主题下拉菜单：`v0226_home_top.png`、`v0226_home_scrolled.png`、`v0226_home_dark.png`、`v0226_theme_menu.png`
  - 关于页顶部 / 滚动：`v0226_about_top.png`、`v0226_about_scrolled.png`
  - 编辑页图片栏 / 图片滑杆 / 元素栏 / 添加文字弹窗 / 选中状态与样式 / 字体抽屉 / 颜色抽屉 / 组件栏 / 输出栏 / 离开确认弹窗：`v0226_editor_image.png`、`v0226_editor_image_scrolled.png`、`v0226_editor_elements_fixed.png`、`v0226_editor_add_text.png`、`v0226_editor_selected_text.png`、`v0226_editor_text_props.png`、`v0226_editor_font_sheet.png`、`v0226_editor_color_sheet.png`、`v0226_editor_components.png`、`v0226_editor_output.png`、`v0226_editor_exit_dialog.png`
- **真机状态清理**：测试临时文字贴纸已选择「不保存并离开」未覆盖用户真实卡面配置；测试深色模式后已切回「跟随系统」。

---

## 四、给后续智能体的交接备注

1. **`miuix-icons-symbol` 图标着色**：`Symbol(...)` 在 `tint = Color.Unspecified` 时单色符号默认渲染为纯黑 `Color.Black`，深色模式下会不可见；请继续统一使用 `MiuixSymbolIcon` 并显式传入语义 `tint`。
2. **JVM Target 21**：Miuix `0.9.5-rc05` 的内联函数（如 `rememberNavBackStack`、`entry`）使用 JVM 21 字节码构建，`app/build.gradle.kts` 需保持 `JavaVersion.VERSION_21` / `JvmTarget.JVM_21`。
3. **`ThemeController` 只读属性**：Miuix `0.9.5-rc05` 的 `ThemeController.colorSchemeMode` 是 `val` 状态，切换模式时需使用 `remember(mode) { ThemeController(colorSchemeMode = mode) }` 重建 controller 实例。
4. **`WindowDialog` / `WindowBottomSheet` 动画生命周期**：不可用 `if (show)` 包裹整个弹窗，否则关闭弹性动画会被直接截断；需常驻组合并以 `show = ...` 控制显隐。
5. **`miuix-blur` 安全守护**：`miuix-blur` 要求 Android 13（API 33+），代码中通过 `isRuntimeShaderSupported()` 判断后启用，低版本自动降级为纯色表面。
