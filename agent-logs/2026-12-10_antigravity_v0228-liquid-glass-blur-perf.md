# 工作进度记录 — Antigravity · v0.2.28 第四轮全面升级与预发布（2026-12-10）

- **智能体**：Antigravity
- **时间**：2026-12-10
- **版本**：`versionName = 0.2.28`、`versionCode = 1`
- **发布策略**：不直接合并至 `main`，推送至既有分支 `feat/v0.2.27-dual-theme-ui` 更新 Pull Request #20，并打轻量/附注标签 `v0.2.28` 触发 GitHub Actions 发布 Pre-release。

---

## 本轮完成内容（共 15 项需求 + 构建验证 + 发布流）

1. **卡面导出双版本（ZIP + PNG）**：
   - `FaceRepository.kt` 统一目录写入辅助方法，新增 `exportCardPng(...)`；
   - `EditorScreen.kt`「输出」栏提供 **导出可编辑卡面（ZIP）** 与 **导出纯图片卡面（PNG）**，统一保存至 `/sdcard/Download/honor_cards_personality`。
2. **修复编辑页回桌面重开重启崩溃**：
   - 排查确认 `AppRoute.Editor` 中参数 `type` 与 `kotlinx.serialization` 默认多态鉴别器 `"type"` 冲突，导致 `onSaveInstanceState` 序列化崩溃并触发应用重建；
   - 将其重命名为 `cardType`（`AppRoot.kt`），实机切回桌面再冷/热返回验证 PID 保持不变，无崩溃日志。
3. **优化冷启动打开编辑页首帧卡顿与闪烁**：
   - 在 `FaceRenderer.kt` 新增 `FaceImageLoader.peekCached`，在 `ImageLoading.kt` 同步播种已解码底图缓存并将 `File.lastModified` 等文件探测移入 `Dispatchers.IO`；
   - 在 `AppRoot.kt` 预热 `FaceTypefaces`；在 `EditorScreen.kt` 同步播种 `originalFacePath`，彻底解决冷启动打开编辑页约 1 秒内「当前卡面」选项缺失随后跳变的问题，并消除首次切换卡顿。
4. **编辑页功能切换动画与画布栏毛玻璃**：
   - `EditorScreen.kt` 为顶层功能页签及 `EditorConsolePage`（工作台 / 文字属性 / 图片属性）包入方向性 `AnimatedContent`；
   - 通过 `AndroidLiquidGlass` / Miuix `textureBlur` 为预览下方「画布快捷条」与 4 栏标签条启用实时毛玻璃背景。
5. **卡面背景高斯模糊**：
   - `CardModels.kt` 为 `CardFaceConfig` 新增 `bgBlurEnabled`（默认 `false`）与 `bgBlurRadius`（默认 `10f`）；
   - `CardFacePreview.kt` 将背景绘制与贴纸绘制分层，API 31+ 对背景层应用 `Modifier.blur(..., BlurredEdgeTreatment.Rectangle)`，保持前置贴纸锐利；
   - `FaceRenderer.kt` 实现 3 趟可分离边缘钳位箱式模糊 `BackgroundBlur` 与宽容变化检测，保证导出成图与编辑预览视觉一致。
6. **HyperOS 动态背景流速与流体感再优化**：
   - `HyperOSBackground.kt` 提升流体推进速度（`uTime * 0.78`，`hyperOSHeroTitleColor` 同步 `0.78f * 0.62f`），升级两阶域扭曲（`q + r`）与 `silkWave` 波纹调制，动态丝绸极光感与主标题变色更流畅鲜明。
7. **「关于」页结构与文案更新**：
   - `AboutScreen.kt` 将「外观设置」副标题改为「主题模式、模糊、界面缩放等」；
   - 精简移除「诊断与反馈 / 支持的钱包 / 开源支持 / 致谢与隐私」分段外小字标题，保持原有卡片隔断间距；
   - 按要求删除「感谢 Miuix（界面组件）……」段落，将致谢文案更新为包含 DeepSeek V4.1-Flash 与 Gemini 4 Neon/Hydrogen 协作说明的最新版本。
8. **独立「开源支持」二级页面**：
   - 新增 `OpenSourceScreen.kt` 并在 `AppRoot.kt` / `MainShellScreen.kt` 接入路由与跳转入口，「关于」页点击「开源支持」可进入二级页查看 Miuix、`AndroidLiquidGlass`、AndroidX 与 Kotlin 依赖明细。
9. **引入 `Kyant0/AndroidLiquidGlass` 实现液态玻璃底栏**：
   - `app/build.gradle.kts` 引入 `io.github.kyant0:backdrop:2.0.2` 与 `io.github.kyant0:shapes:1.2.1`，`repo/NOTICE.md` 同步登记；
   - 新增 `LiquidGlassBottomBar.kt`，在「外观设置」新增「液态玻璃底栏」开关（启用时互斥置灰普通悬浮底栏），实现胶囊形态实时采样 + 光学透镜折射底栏及弹簧选中动效。
10. **「关于」页低浓度透明底栏一致性**：
    - `MainShellScreen.kt` 在开启「模糊」且未开启「液态玻璃底栏」时，停留于「关于」页会自动平滑过渡为更低不透明度（浅色 `0.36f` / 深色 `0.44f`）的底栏底色，融入全屏极光背景。
11. **修复并增强「预测性返回手势」（不依赖系统设置）**：
    - 新增 `PredictiveBackEdgeHost.kt`，结合 `DirectNavigationEventInput`、`systemGestureExclusion`（左右边缘热区）与 `PointerEventPass.Initial` + `VelocityTracker`，配合作用于 `NavDisplay` 的缩放/圆角 `navDirectionalTransition` 预返回动画与边缘 Miuix 返回胶囊指示器；
    - 无论系统全局 `enable_back_animation` 是否开启（测试机为 `0`），只要用户开启应用内「预测性返回手势」即可正常使用，并同步兼容编辑器未保存更改确认拦截。

---

## 变更文件清单

- 构建配置：`app/build.gradle.kts`（`versionName = "0.2.28"`，接入 `backdrop:2.0.2`、`shapes:1.2.1`）
- 数据与渲染：`CardModels.kt`、`FaceRenderer.kt`、`FaceRepository.kt`
- 新增组件与页面：`OpenSourceScreen.kt`、`LiquidGlassBottomBar.kt`、`PredictiveBackEdgeHost.kt`
- 既有界面与主题：`AppRoot.kt`、`MainShellScreen.kt`、`HomeScreen.kt`、`EditorScreen.kt`、`AboutScreen.kt`、`ThemeSettingsScreen.kt`、`CardFacePreview.kt`、`HyperOSBackground.kt`、`AppTheme.kt`、`EditorPrefs.kt`、`ImageLoading.kt`
- 文档与索引：`repo/NOTICE.md`、`repo/CHANGELOG.md`（同步补齐此前两次未递增版本号的界面重构日志与 `0.2.6–0.2.28` 汇总）、`agent-logs/README.md`

---

## 构建与荣耀真机验证记录（荣耀 Magic 7 Pro PTP-AN10 / `192.168.31.10:5555`）

- **本地编译**：`scripts/build.ps1` `BUILD SUCCESSFUL`，`aapt2 dump badging` 确认 `versionCode='1' versionName='0.2.28'`。
- **桌面重返无重启**：编辑页按 Home 键回桌面后重进，应用进程 `PID` 保持不变（`29828`），无 `AndroidRuntime:E` 报错。
- **双导出验证**：ZIP 与 PNG 均成功导出至 `/sdcard/Download/honor_cards_personality/`（测试产物已于验证后清理）。
- **冷启动编辑页**：直开编辑页首帧即完整呈现 `更换底图 | 当前卡面 | 示例图`。
- **液态玻璃底栏 & 模糊**：实拍截图验证 `液态玻璃底栏`、`关于` 页低浓度半透底栏、编辑器毛玻璃栏、背景高斯模糊与 HyperOS 动态流光均生效；恢复常用开关状态（`模糊` 开、`悬浮底栏` 关、`液态玻璃底栏` 关、`预测性返回手势` 开、`横移返回手势` 开）。
- **预测性返回**：在系统 `enable_back_animation = 0` 下，左/右边缘横滑手势均顺利触发应用内连续缩放入栈返回（`主题设置 -> 关于`、`开源支持 -> 关于`），全程 `AndroidRuntime:E` 零崩溃。
- **注意**：按用户指示，OPPO / 小米钱包模块改动未在真机验证（无对应品牌测试机）。
