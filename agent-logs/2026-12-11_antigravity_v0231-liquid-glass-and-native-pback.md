# 2026-12-11 Antigravity 工作记录：v0.2.31 液态玻璃 1:1 跟手/涟漪与原生多 Activity 预测性返回

## 1. 智能体身份
- **智能体**：Antigravity
- **角色**：UI/UX 架构重构、Android/Compose 交互与动效工程化、实机调优与版本发布

## 2. 工作时间
- **起止时间**：2026-12-11 01:10 – 02:00（CST）

## 3. 当前状态
- **已完成**（荣耀 Magic 7 Pro 实机验证及用户真手指实测通过，已清理构建、同步文档并推送至 GitHub PR 与 `v0.2.31` Pre-release）

## 4. 具体完成内容与改动文件清单

### （1）液态玻璃 Glass Slider 1:1 跟手拖动、对称形变与干脆涟漪
- **文件**：[LiquidGlassBottomBar.kt](../app/src/main/java/com/cardpersonality/honor/ui/components/LiquidGlassBottomBar.kt)、[EditorScreen.kt](../app/src/main/java/com/cardpersonality/honor/ui/EditorScreen.kt)
- **三层官方架构重构与晶莹透亮折射**：
  - 参照 Kyant0 官方 `LiquidBottomTabs` 实现三层结构：`Layer 1` 透明磨砂底条 + `Layer 2` 隐藏 `alpha(0f)` 的 `tabsBackdrop` 放大着色层（`LocalLiquidBottomTabScale` + `drawBackdrop` 后 `ColorFilter.tint(accentColor)`）+ `Layer 3` 折射液滴滑块（`translationX` 置于 `drawBackdrop` 之前、`rememberCombinedBackdrop(backdrop, tabsBackdrop)`、默认 `depthEffect = false` + `chromaticAberration = true`、`Highlight`/`Shadow`/`InnerShadow`）。
  - 为 `EditorScreen` 中 4 栏标签的 `AnimatedContent` 补充 `SizeTransform(clip = false)`，确保交互膨胀与拖动时的晶莹液滴在上下溢出框边时不被裁切。
- **对称形变与点击跳切修复**：
  - 将速度形变计算由带符号 `velocity` 修正为 `abs(velocity)`，彻底消除向左与向右拖动时的非对称拉伸/压扁差异；
  - 移除 `LaunchedEffect(clampedSelected)` 中会与点击跳切竞争的抢断分支，点击未选中项直接同步触发滑动弹簧与膨胀脉冲。
- **1:1 手指中心紧跟拖动**：
  - 将统一点击/拖动手势 `pointerInput` 从随滑块平移的 `Layer 3 Box` 迁移至静止全栏覆盖叠层 `Box(Modifier.matchParentSize())`，在 `awaitEachGesture` 内直接根据手指在胶囊内的坐标计算目标归一化位置 `(x - innerLeft) / tabWidth - 0.5f`，通过 `snapDragTo` 以屏幕高刷帧率实时对齐液滴中心与手指，彻底消除平移坐标系滞后导致的半拍掉队问题。
- **点击快速涟漪辉光**：
  - 将 `InteractiveHighlight.pulse()` 中的慢速回弹弹簧与固定延时替换为干脆的 `~250ms` 双段脉冲（`tween(75ms)` 亮至 `0.78f` 随后 `tween(175ms)` 退至 `0f`，松手收尾 `tween(150ms)`），符合手指轻触涟漪的即现即散节奏。

### （2）原生多 Activity 预测性返回架构与系统 `<` 指示器回归
- **问题根因定位**：
  - 通过对比实机抓包日志与用户提供的 Shizuku 录屏（`SettingsActivity -> MainActivity`）：荣耀 MagicOS 11（`enable_back_animation = 0`）下 `ShellBackPreview` 不会在真手指拖动期间向单 Activity 内的 `TYPE_CALLBACK (backType=4)` 下发 `onBackProgressed` 进度帧；而原生跨 Activity（`TYPE_CROSS_ACTIVITY / backType=2`）与返回桌面（`TYPE_RETURN_TO_HOME / backType=1`）完全由 `system_server` 与荣耀 SystemUI 驱动，可同时保留全边缘系统原生 `<` 指示器并流畅响应各种弧度与速度的真手指缩放退场。
- **具体重构**：
  - 新增 [SubpageActivities.kt](../app/src/main/java/com/cardpersonality/honor/SubpageActivities.kt) 并在 [AndroidManifest.xml](../app/src/main/AndroidManifest.xml) 注册三个轻量级子页面 Activity：`ThemeSettingsActivity`（外观设置）、`OpenSourceActivity`（开源支持）与 `EditorActivity`（卡面编辑），均显式启用 `android:enableOnBackInvokedCallback="true"`；
  - 为外观设置与开源支持页保留避开系统边缘手势区（`56.dp` 之外、底部滑条区之上）的 `innerSwipeBack`；`EditorScreen` 仅在有未保存更改或用户关闭「预测性返回手势」时注册 `BackHandler`，其余场景放手交由系统原生 `TYPE_CROSS_ACTIVITY`；
  - 在 [AppTheme.kt](../app/src/main/java/com/cardpersonality/honor/ui/theme/AppTheme.kt) 引入进程级共享单例 `AppAppearanceStore` 与 `applyInitialWindowBackground()`，保证子页面修改主题模式、底栏样式或缩放比例时主页立即同步响应，且打开/预测性返回缩放全程无白屏闪烁；
  - 在 [MainActivity.kt](../app/src/main/java/com/cardpersonality/honor/MainActivity.kt) 增加 `!isTaskRoot && ACTION_MAIN && CATEGORY_LAUNCHER` 根页面守卫，确保编辑页或设置页返回桌面后从桌面图标重开直接恢复原页面而不叠加或重启 `MainActivity`；
  - 精简 [AppRoot.kt](../app/src/main/java/com/cardpersonality/honor/ui/AppRoot.kt) 改为标准 `startActivity` 跳转，移除此前针对 `NavDisplay` 的边缘接管补丁 `PredictiveBackEdgeHost.kt` 与 [EditorScreen.kt](../app/src/main/java/com/cardpersonality/honor/ui/EditorScreen.kt) 内残留的 `LocalNavTransitionScope`。

### （3）版本号更新
- **文件**：[build.gradle.kts](../app/build.gradle.kts)
- 将 `versionName` 递增至 `"0.2.31"`，`versionCode` 按规范保持 `1` 不变。

## 5. 构建与设备验证结果
- **构建结果**：通过 `scripts/build.ps1` 构建成功，`aapt2 dump badging` 确认 `versionCode='1'`、`versionName='0.2.31'`。
- **实机验证（荣耀 Magic 7 Pro `PTP-AN10`, Android 17 / MagicOS 11.0.0.117, `192.168.31.10:5555`）**：
  - **液态玻璃**：底栏与编辑页 4 栏均实测拖动 1:1 紧跟手指中心、左右形变对称且点击涟漪在 `450ms` 内完全消散；
  - **原生预测性返回**：`ThemeSettingsActivity`（左/右斜滑）、`EditorActivity`（右斜滑）、`OpenSourceActivity`（右斜滑）日志均确认触发 `backType=TYPE_CROSS_ACTIVITY (2)`，截屏同步呈现荣耀原生 `<` 返回指示器与圆角窗口缩放透出底页；`MainActivity` 边缘返回触发 `backType=TYPE_RETURN_TO_HOME (1)`；
  - **状态保留与稳定性**：从 `EditorActivity` 按 `HOME` 后由 Launcher Intent 重开，`topResumedActivity` 稳定保持为同一个 `EditorActivity` 实例；全流程 `AndroidRuntime:E` 0 崩溃，且已由用户使用真手指现场体验确认通过。

## 6. 关键注意事项与交接备注
- 仓库 `origin` 对应的原 PR `#20` 已合并入 `main`，因此本轮遵循「变动通过 PR、不直接合入 main」约束，基于 `origin/main` 创建分支 `feat/v0.2.31-liquid-glass-and-native-pback` 提交后续 PR 并发布 `v0.2.31` Pre-release。
- `v0.2.30` 未公开发布，其相关视觉与交互改进已全部整合保留在 `v0.2.31` 发布内容与 `CHANGELOG.md` 中。
