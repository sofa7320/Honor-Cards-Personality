# Changelog / 更新日志

本文件记录「荣耀卡面工坊」的所有重要变更，格式参考 [Keep a Changelog](https://keepachangelog.com/zh-CN/1.1.0/)，
版本号遵循语义化版本（`versionCode` 固定为 1，不随版本递增）。

## 0.3.0 预发布系列汇总（0.2.6 – 0.2.35，自 0.2.5 以来的变更）

> **0.3.0 正式发布说明草稿**：以下为 `0.2.6`～`0.2.35` 全部预发布版本相对 `0.2.5` 的统一汇总，正式发布 `0.3.0` 时可直接作为「自 0.2.5 以来的变更」发布；下方逐版本条目保留为历史记录。

### 新增与多钱包适配
- **多钱包支持**：从仅支持荣耀钱包扩展为支持 **荣耀钱包**（`com.hihonor.wallet`，最新支持版本 `11.0.4.300`，含混淆类名别名映射）、**OPPO/欧加钱包**（`com.finshell.wallet` `5.52.0` / `5.53.0`，独立进程内 loopback ServerSocket + URL/identity 双表匹配 + 静态移植）、**小米智能卡**（`com.miui.tsmclient` `26.10.09.4.f`，内置纯 JVM 零依赖 `DexClassIndex` 混淆鲁棒类发现、`File` 模型卡面替换、适配器/详情页绑定上下文追踪、`XiaomiFacePolicy` 严格卡面门禁、`XiaomiCardClassifier` 门禁/银行/交通/车钥匙精确分类、`XiaomiCardNaming` 银行卡真实银行名解析与旧数据自动迁移）；按钱包维度隔离配置键与卡面圆角/比例几何。
- **全新纯 Miuix / Liquid Glass 导航体系与「关于 / 主题设置」页**：主页新增底部导航栏，并在「主题设置」整合 **底栏设置** 三选一下拉项（**普通底栏** / **悬浮底栏** / 基于 `Kyant0/AndroidLiquidGlass` 的实时光学折射与可拖动 **液态玻璃底栏**）；启用「液态玻璃底栏」时，底部导航栏与编辑页四栏标签均采用三层架构清透无灰雾 **Glass Slider** 晶莹液滴滑块（点击/拖动中心 1:1 紧跟手指、左右对称拉伸形变、溢框折射、边缘霓虹色散与快速消散点击涟漪）；开启模糊且未启用液态玻璃时「关于」页底栏与「卡面」页底栏半透模糊一致；分离「卡面」编辑与「关于 / 主题设置」页，将「开源支持」迁至独立二级页面，并在关于页「主题设置」上方新增 **作者卡片（SOFA沙发 / GitHub 主页跳转）**；首页放大「药做卡面」大标题并精简顶栏、移除状态卡多余提示块与中文化下拉刷新。
- **编辑页上下文工作台、全国真实官标交通联合贴纸预设、图片轮廓特效、液态玻璃四栏与背景高斯模糊**：预览下方新增画布快捷条（常驻一键「吸附」开关与选中重命名/完成）及顶栏全局「图层管理」抽屉；四栏切换条与 Miuix 编辑页全部导航分段条支持拖动时实时跟随切换页面（同步 COUI 体验，并在液态玻璃模式使用 `SizeTransform(clip = false)` 防止溢框裁切）；未选中态重排为「底图 / 贴纸 / 组件 / 输出」四栏，新增 **全国交通联合与贴纸预设**（内置 55 套基于真实官方透明 PNG 标志的全国及港澳各地交通联合卡纯贴纸版面，统一采用官方白边「交通联合」标、不含底图、支持地区筛选/搜索/交联角位切换，以及自定义预设实时渲染缩略图、保存、重命名、删除与 `.zip` 预设包导入/导出）、**底图高斯模糊** 开关与模糊半径滑杆（`1–30`）、同时提供 **导出可编辑卡面（ZIP）** 与 **导出纯图片卡面（PNG）**（均保存至 `/sdcard/Download/honor_cards_personality`）；选中任意贴纸自动进入无长滚动的专属属性台（文字分「内容 / 排版 / 特效 / 变换」、图片分「尺寸 / 特效 / 变换」，图片同样支持沿透明轮廓渲染的 **底发光** 与 **图片描边** 并在预览/导出/缩略图 1:1 保持一致，修复旋转按钮换行与小按键直角波纹）；颜色选择器改用正圆点，保留 1 排 7 色彩虹预设（红橙黄绿青蓝紫）+ 2 排 14 格持久化「存色盘」。
- **三侧分栏诊断报告 & 脱敏 OpLog**：关于页一键导出按「公共信息 / Root 与 LSPosed / 荣耀侧 / OPPO 侧 / 小米侧 / 共享通道与面板 / 卡片与开关 / 异常摘要」分段的完整诊断报告，并对卡号 identity 与签名 URL 全面掩码脱敏。

### 界面与交互
- **Miuix `0.9.5-rc06` 与 `AndroidLiquidGlass 2.0.2` 集成**：全量升级至 Miuix `0.9.5-rc06`（含 `miuix-ui`、`miuix-preference`、`miuix-icons-symbol`、`miuix-squircle`、`miuix-blur`、`miuix-nav`、`miuix-material`、`miuix-glass`）与 `io.github.kyant0:backdrop:2.0.2` / `shapes:1.2.1`；引入官方 `BgEffect` 动态渐变背景（支持「主题设置」切换 **OS2 / OS3** 变体与「动态背景全屏」常驻开关）、原生 **玻璃效果**（`GlassTopAppBar`、`GlassNavigationBar`、`GlassSegmentedTabRow`、`GlassDialog`、`GlassBottomSheet`、`GlassDropdownPreference`、`GlassCard`、`GlassIconButton`）、首页与编辑页同款方向滑动 + 零重组绘制期缓存动效模糊、普通底栏与关于页顶栏模糊全页统一，以及 `VerticalScrollBar` / `overScrollVertical`。
- **第二套界面风格 COUI-Kit `17.0.1` 双主题适配与平滑风格切换**：新增 `io.github.itoseo:coui:17.0.1` 与 `coui-icons:17.0.1`（ColorOS 17 设计语言，纯 Compose 无 Material 3 依赖），实现主页（下拉刷新、折叠状态跨标签保持、方向滑动 + 动效模糊）、关于（与主页对齐的顶部渐进模糊遮罩）、主题设置（固定锚定右侧的弹出列表、界面缩放关键点震动反馈）、开源支持与卡面编辑页（工作台越界裁剪、顶部渐进模糊遮罩及分段导航栏浮动流光轮廓）完整 UI/UX 适配；基于已安装钱包自动选择默认主题（OPPO/欧加系默认 COUI、荣耀/小米默认 Miuix、Android 12 以下自动回退 Miuix），亦可在「主题设置 → 界面风格」手动切换并附带柔焦缩放淡入淡出过渡动画；「开源支持」页补充致谢 `COUI-Kit`（MPL-2.0）。
- **多 Activity 原生系统级预测性返回**：将「外观设置」「开源支持」「卡面编辑」拆分为独立轻量级 Android Activity（`ThemeSettingsActivity` / `OpenSourceActivity` / `EditorActivity`），配进程级共享 `AppAppearanceStore` 与防白屏窗口底色同步；全面激活 OS 原生 `TYPE_CROSS_ACTIVITY` 与 `TYPE_RETURN_TO_HOME` 预测性返回动画与全边缘系统 `<` 返回指示器，完美适应人类自然斜向弧线与变速手势；`MainActivity` 内置 `!isTaskRoot` 启动守卫防止后台切回重启或覆叠。
- **主页状态指示灯三色重做**：红（未激活或无卡）/ 黄（检测中或卡面不可读）/ 绿（激活且卡片与卡面均正常），并修复加载圆圈尺寸与居中对齐。
- **编辑页零闪烁直达体验**：冷启动直开编辑页时同步播种底图缓存与卡面原图快照（不再延迟闪现/丢失「当前卡面」瓷贴），预热字体资源消除首开卡顿；返回主页保持滚动位置。

### 性能与架构
- **libxposed API 102 全量迁移**：移除旧版 Xposed stub 与 legacy 元数据，全面切换现代模块元数据。
- **多钱包 hook 与双主题 UI 分层重组**：荣耀 / 欧加 / 小米 hook 三系分离为 `hook/honor/`、`hook/oppo/`、`hook/xiaomi/`，通过统一 `WalletFaceEngine` 接口与分发注册表注册；Miuix 五屏迁入 `ui/miuix/` 与 `ui/coui/` 对称，共享数据与缩略图逻辑抽回共享层。
- **模块化数据层、细粒度并发与缓存提速**：拆分解耦 `AtomicFiles`、`EngineProcessStore`、`CardAssetStore`、`CardArchiveManager`、`ImageProcessing`、`HomeDataController` 与 `AboutShared`；重构 `OpLog` 为线程安全 `DateTimeFormatter` + 内存环形缓冲 + 异步合并落盘；修复 `PanelBridgeServer` 多进程连接饥饿、`HELLO` 目标错发与删除卡面重连复活问题；为 `report.json` / `config.json` 引入 `(mtime, size)` 内存缓存并将耗时渲染/桥接推送移出配置锁；消除双主题首页主线程磁盘 IO 与缩略图缓存强清闪烁。
- **Lanczos3 流式低内存重写与分级渲染**：预览/缩略图采用采样解码 + bilinear + `fileStamp` 校验 WebP 缓存，导出启用头解码尺寸探测、流式 Lanczos3（零分配窗口清理）+ LUT + 3 趟除法 LUT 可分离边缘钳位背景模糊，修复并发 Paint/Typeface 竞态与贴纸临时 Bitmap 泄露，3x/10x 保存速度大幅提升且内存峰值显著下降；拖动/旋转/缩放仅在 Draw 阶段读取实时状态，不再每帧触发整页重组。

### 修复与变更
- **欧加钱包 r18–r20 与免 root 日志自采**：修复门禁原生自定义卡面 / 真实名称显示、两轮车误归门禁；移植 DexKit 调用方反优化破除 ART 内联、主进程独占上报防子进程陈旧快照覆盖（参考 `oplus-card-customizer` GPL-3.0 实现，署名见 `NOTICE.md`）；OPPO / 小米桥与荣耀 provider 在钱包进程内自采 logcat 日志入诊断报告「模块自采」小节。
- 修复从编辑页返回桌面再重新打开应用时因 `AppRoute.Editor.type` 与 `kotlinx.serialization` 多态鉴别器冲突导致的崩溃重启；修复主页滚动收起后前往关于页切换界面风格再返回主页时大标题未按预期折叠、以及 Miuix 顶部渐进模糊消失的问题；修复编辑页「贴纸排版预设」弹窗切换「全国交通联合 / 我的预设」时因双弹簧冲突与高度落差导致的奇怪下沉动画（改用双标签统一固定高度 + 水平滑动与动效模糊），补齐「应用方式：替换现有 / 保留叠加」清晰标签，并修复 Miuix 玻璃模式下弹窗分段栏误穿透采样底层卡面的问题（改为映射弹窗自身背景板）；修复协程取消时首页误弹「刷新失败」提示、荣耀钱包 11.0.4.300 混淆类名变更、荣耀门禁卡 `xi#j` 预览/替换与双向保存、文字发光/描边离屏渲染错位及大半径截断、OPPO 占位卡过滤/包可见性/卡片去重、编辑页返回双层动画与主页缩略图刷新等问题；修复 Miuix 浅色模式编辑页预览下方分界线（收窄 `CardFacePreview` 阴影并提升预览层 `zIndex` 与底边距，消除与下方工作台 `layerBackdrop` 交界处的水平截断线）。
- 软件正式更名为 **「药做卡面」**（包名不变）；开源协议由 Apache-2.0 更换为 **GPL-3.0**；关于页精简分段冗余小标题、新增作者卡片、调整致谢说明并将完整「开源支持」迁入独立二级页。

---

## [0.2.35] - 2026-12-17

> 版本号更新至 `0.2.35`（`versionCode = 1`），通过 Pull Request（`feat/v0.2.35-release-sync`）提交至 `main`（不直接合并），以 **release 签名**构建并发布 **Pre-release**。本版本将 `v0.2.34` 发布后保留在工作区的全部改动同步至仓库；按用户裁决采用本地工作区源码、构建配置、`NOTICE.md`、`CHANGELOG.md` 与 `agent-logs`，仓库 `scripts/build.ps1` 保留 GitHub 通用版。

### 新增与优化
- **欧加钱包门禁卡 / 两轮车适配修复（r18）**（`hook/oppo/OppoFaceHookEngine.kt`、`hook/oppo/OppoBridge.kt`、`hook/xiaomi/XiaomiBridge.kt`、`data/CardModels.kt`）：OPPO 桥行上限 `512KB → 2MB` 并采用 `shrink()` 快照，解决门禁原生自定义卡面 / 真实名称因行截断与联接缺失无法显示的问题；`EntranceCard` 按 `aid` 联接 `cardName` 与 `localImgPath`；按 `cardType` / `sceneType` 归类两轮车并去重；`CardTypes.EBIKE` 显示名更新为「两轮车钥匙」。
- **OPPO 引擎 r19：DexKit 调用方反优化 + 主进程独占上报**（`hook/oppo/OppoFaceHookEngine.kt`、`hook/api/HookApi.kt`、`app/build.gradle.kts`、`NOTICE.md`）：新增 `deoptimizeHookCallers()`（DexKit 2.3.0、数据层 → CNIV → 容器优先级、异步 worker、上限 400），破除 ART 内联导致的一行式 getter hook 不回调；`recordCard` / `sendAllDetected` 限定主进程独占，避免 `:temp` / `:plugin` 陈旧快照覆盖权威卡面与名称；APK 打包限制 `arm64-v8a`。按用户授权参考 GPL-3.0 `oplus-card-customizer`，并在 `NOTICE.md` 增补 DexKit 与参考实现署名。
- **r20：LSPosed / 模块日志免 root 自采入诊断**（`hook/LspLogCollector.kt`、`data/bridge/LspLogStore.kt`、`FaceProvider.kt`、`PanelBridgeServer.kt`、`ProviderClient.kt`、OPPO / 小米桥与引擎、`ui/util/DiagnosticExporter.kt`）：OPPO / 小米桥新增 `LSPLOG` 帧，荣耀 provider 每 60 秒回推，按进程快照存入应用私有目录；诊断报告 §2 新增「模块自采」小节（无需 root 即可查看本进程 LSPosed / 模块相关日志）。
- **贴纸排版预设弹窗打磨**（`ui/components/StickerPresetSheet.kt`、`ui/components/AdaptiveEditorUi.kt`、`ui/components/MiuixChrome.kt`）：修复「全国交通联合 ↔ 我的预设」切页双弹簧导致的下沉动画（统一固定内容高度 + 方向滑动与动效模糊）；补充「应用方式」与「替换现有 / 保留叠加」标签；为 `miuixTransitionBlur` 增加 `clipToBounds`，并新增 `backdropOverride` 与弹窗自身 `sheetTabBackdrop` 背景板，修复浅色玻璃弹窗分段栏透视底层卡面与模糊溢色。
- **版本号与诊断信息同步**：`app/build.gradle.kts` 的 `versionName` 更新为 `0.2.35`、`versionCode` 保持 `1`；首页 / 关于页 / 诊断导出读取 `BuildConfig.VERSION_NAME`；OPPO / 小米 hook 上报的 `MODULE_VERSION` 同步为 `0.2.35`。

### 验证与交付
- `:app:assembleRelease` 构建成功；`apksigner verify` 确认 V2 签名有效，证书为发布证书 `CN=Card Personality, O=Open Source, C=CN`（SHA-256 `6d98251bf02f2c175f6b78adfc4f3b98e29b0aef119e64addf9964d9d3c84a5e`），并非 Android Debug 证书。
- `:app:testDebugUnitTest` 全部 45/45 通过（0 failures / 0 errors / 0 skipped）。

---

## [0.2.34] - 2026-12-16

> 版本号更新至 `0.2.34`（`versionCode = 1`），通过 Pull Request（`feat/v0.2.34-release-sync`）提交至 `main`（不直接合并），以 **release 签名**构建并发布 **Pre-release**。本版本将 `0.2.33` 之后保留在工作区的全部改动同步至仓库。

### 新增与优化
- **多钱包 hook 三系分离与统一引擎契约**（`hook/honor/`、`hook/oppo/`、`hook/xiaomi/`、`hook/WalletFaceEngine.kt`、`hook/XposedDispatch.kt`）：荣耀引擎与混淆别名发现迁入 `hook.honor`，三系通过 `WalletFaceEngine` 接口与分发注册表注册；共享的卡种识别、日志、Provider 客户端等保留在 `hook/` 根。
- **双主题 UI 对称与共享层抽取**（`ui/miuix/`、`ui/coui/`、`ui/CardListShared.kt`、`ui/OpenSourceShared.kt`、`ui/SharedThumbnails.kt`）：Miuix 五屏迁入 `ui.miuix` 与 COUI 对称；开源支持条目、卡片列表辅助函数与缩略图 composable 抽回共享层，消除双主题间的隐式耦合。
- **欧加钱包 5.53.0 卡面适配（引擎 r17h3）**（`hook/oppo/OppoFaceHookEngine.kt` 等）：适配模型类 / DAO 迁移、混淆形状与 `loadBitmapSync` 签名变化；优先读取 `localImgPath` 原生自定义卡面，并以字段读取避免 after-hook 重入递归导致整页黑屏。
- **贴纸排版预设与图片贴纸轮廓特效精修**（`data/BuiltinTransitPresets.kt`、`data/StickerPresetModels.kt`、`data/StickerPresetStore.kt`、`ui/components/StickerPresetSheet.kt`、`ui/components/PanelDialog.kt`、`ui/components/AdaptiveEditorUi.kt`、`ui/EditorScreen.kt`、`FaceRenderer.kt`、`ui/components/CardFacePreview.kt`）：
  - 55 套内置交通联合预设统一采用白边官方交联标，移除冗余的无边 / 白边切换；
  - 精简预设入口、搜索框与保存弹窗文案；Miuix 开启玻璃效果时弹窗顶部分段栏同步为 `GlassSegmentedTabRow`，双标签切换加入方向滑动、动效模糊与弹簧高度过渡；修复 COUI 浅 / 深色预设卡片与空态底色；
  - 「我的预设」改用 `FaceRenderer.renderStickersThumbnail` 异步渲染真实 1:1 缩略图（内存 `LruCache`）；
  - 图片贴纸新增「特效」栏：基于透明通道轮廓的 2 层柔光**底发光**（`1–30`）与双环无断缝**图片描边**（`0.5–12`），实时预览、PNG / ZIP 导出、钱包渲染与缩略图共享同一管线。
- **版本号与诊断信息同步**：`app/build.gradle.kts` 的 `versionName` 更新为 `0.2.34`、`versionCode` 保持 `1`；软件内首页、关于页及诊断导出继续读取 `BuildConfig.VERSION_NAME`，OPPO / 小米 hook 上报的模块版本常量同步为 `0.2.34`。

### 验证与交付
- `:app:assembleRelease` 构建成功；`apksigner verify` 确认 V2 签名有效，证书为发布证书 `CN=Card Personality, O=Open Source, C=CN`（SHA-256 `6d98251bf02f2c175f6b78adfc4f3b98e29b0aef119e64addf9964d9d3c84a5e`），并非 Android Debug 证书。
- `:app:testDebugUnitTest` 全部 41/41 通过。

#### `0.2.34` 后续工作区补充打磨（2026-12-17，不升版）
- **修复「贴纸排版预设」弹窗切换标签奇怪下沉动画（Miuix & COUI）**（`ui/components/StickerPresetSheet.kt`）：移除与 `AnimatedContent` 冲突的外层 `animateContentSize` 与动态高度 `SizeTransform`，为「全国交通联合 / 我的预设」固定统一内容高度，切换时弹窗标题与顶部分段栏纹丝不动、内部平滑横向滑动 + 淡入淡出 + 动效模糊。
- **澄清「应用方式」按钮语义**（`ui/components/StickerPresetSheet.kt`）：在「全国交通联合」与「我的预设」统一补充 `应用方式` 前缀与自解释标签 `替换现有` / `保留叠加`。
- **修复 Miuix 玻璃弹窗顶部分段栏透视底层卡面**（`ui/components/StickerPresetSheet.kt`、`ui/components/AdaptiveEditorUi.kt`）：为 `EditorInlineSegmented` 新增 `backdropOverride`，在 `StickerPresetBottomSheet` 内单独录制弹窗自身 `MiuixTheme.colorScheme.surface` 背景板（`sheetTabBackdrop`），使 `GlassSegmentedTabRow` 仅映射弹窗背景板而非穿透至后方卡面底图。

---

## [0.2.33] - 2026-12-15

> 版本号更新至 `0.2.33`（`versionCode = 1`），通过 Pull Request（`feat/v0.2.33-transit-presets-and-polish`）提交至 `main`（不直接合并）并以 **Pre-release** 发布。

### 新增与优化
- **编辑页图片贴纸新增「特效」（底发光与图片描边）**（`EditorScreen.kt`、`FaceRenderer.kt`、`CardFacePreview.kt`）：
  - 图片贴纸属性台由「尺寸 / 变换」扩展为「尺寸 / 特效 / 变换」，在「特效」栏提供 **底发光**（开关、颜色调色盘与 `1–30` 发光半径）和 **图片描边**（开关、颜色调色盘与 `0.5–12` 描边宽度）；
  - `FaceRenderer.renderImageStickerEffects` 实现基于透明通道轮廓的 2 层柔光底发光与双环无断缝描边，并在实时预览（缓存离屏位图，拖动零卡顿）、高清导出（PNG/ZIP/钱包渲染）与自定义预设缩略图中共享同一套渲染管线。
- **编辑页「贴纸预设」—— 全国真实官方交通联合卡版式 + 自定义预设导入/导出与弹窗打磨**（`assets/transit_logos/*.png`、`BuiltinTransitPresets.kt`、`StickerPresetModels.kt`、`StickerPresetStore.kt`、`StickerPresetSheet.kt`、`PanelDialog.kt`、`AdaptiveEditorUi.kt`、`EditorScreen.kt`）：
  - 采集并逐一核验 **52 枚真实官方透明 PNG 标志**（统一采用带白边的官方「交通联合」标 `t_union_bordered.png`，并覆盖通用、直辖市、华南、华东、华中、东北、西南、西北与港澳的真实地方「xx通」与市民卡官标，共 **55 套**纯贴纸排版预设，完全不触碰卡面底图）；
  - 精简编辑页预设入口与保存弹窗文案（「交联卡预设与自定义贴纸预设」、「保存当前贴纸的排版与样式」、搜索框仅保留「搜索省份、城市或卡名」、保存备注仅保留「备注（可选）」、移除弹窗内多余提示行）；
  - Miuix 玻璃效果开启时，通过 `PanelDialog` 透传 `LocalMiuixOverlayBackdrop` 使弹窗顶部「全国交通联合 / 我的预设」分段导航栏同步呈现 Miuix `GlassSegmentedTabRow` 玻璃样式；
  - 为「全国交通联合 ↔ 我的预设」切换补齐方向滑动 + 动效模糊与平滑弹簧高度过渡动画，消除弹窗陡降/陡升；
  - 修复 COUI 浅色/深色模式下预设列表与空态卡片因 `secondaryContainer.copy(alpha = ...)` 覆写透明度导致的黑/白错色问题；
  - 「我的预设」缩略图改由 `FaceRenderer.renderStickersThumbnail` 异步渲染真实贴纸排版（带内存 `LruCache`），彻底替换原有的示意矩形块；
  - 支持保存当前贴纸、重命名、删除、导出便携 `.zip` 至 `Download/honor_cards_personality/` 与带路径/体积守卫的 `.zip` 导入。
- **主题设置界面风格切换过渡动画**（`AppTheme.kt`）：在 `CardPersonalityTheme` 根节点对 `resolvedUiStyle`（Miuix ↔ COUI）加入平滑 `AnimatedContent` 淡入淡出、微缩放、底色渐变与瞬时柔焦过渡动效，消除切换风格时的瞬间割裂感，并守护系统栏对比度同步。
- **Miuix 编辑页导航条拖动实时切换页面**（`LiquidGlassBottomBar.kt`、`AdaptiveEditorUi.kt`）：同步 COUI 同款跟手体验，为 Miuix 液态玻璃四栏（`LiquidGlassEditorTabs`）、原生玻璃分段条（`GlassSegmentedTabRow`）与标准分段条（`TabRowWithContour`）统一接入拖动跨项即时切页与触觉反馈。

### 修复
- **修复切换界面风格后返回主页大标题未折叠及 Miuix 顶部模糊消失**（`AppRoot.kt`、`HomeScreen.kt`、`CouiHomeScreen.kt`）：
  - 将 Miuix 与 COUI 的首页/关于页 `LazyListState` 拆分为独立实例并在切换风格时单次同步滚动位置，避免切换过渡动画期间同一状态被双侧同时挂载；
  - 在 Miuix `HomeScreen` 与 COUI `CouiHomeScreen` 补充滚动恢复同步逻辑，确保从已下滑的主页前往关于页切换主题风格再返回后，大标题稳定保持收起状态且 Miuix 顶部渐进模糊完整保留。

---

## [0.2.32] - 2026-12-14

> 版本号更新至 `0.2.32`（`versionCode = 1`），通过 Pull Request（`feat/v0.2.32-arch-perf-and-about`）提交至 `main`（不直接合并）并以 **Pre-release** 发布；完整整合自 `v0.2.31` 以来全部双主题 UI 升级、小米智能卡深度适配（r2–r4）、软件架构与后端性能优化及关于页更新。

### 软件架构与后端性能优化
- **公共原子文件与进程心跳单一事实源**（`AtomicFiles.kt`、`EngineProcessStore.kt`、`FaceProvider.kt`、`PanelBridgeServer.kt`）：
  - 统一原本分散在 6 处的 `.tmp + renameTo` 写入逻辑，使用独立临时文件名防止并发覆盖，异常自动回滚；
  - 统一 `FaceProvider` 与 `PanelBridgeServer` 对 `oppo_engine_processes.json` / `oppo_engine.json` 的缓存、锁与分侧来源归类（`xiaomi` / `oppo` / `hook`）。
- **`OpLog` 线程安全与内存环形缓冲**（`OpLog.kt`）：
  - 以不可变 `DateTimeFormatter` 替换非线程安全的 `SimpleDateFormat`；
  - 引入 300 条内存 `ArrayDeque` 环形缓冲与 150ms 合并防抖守护线程异步落盘，消除高频写盘阻塞；`maskUrl` 改为纯 JVM 解析以稳定处理含中文路径 URL。
- **`PanelBridgeServer` 多进程并发与快照修复**（`PanelBridgeServer.kt`）：
  - 将单线程 `rxExecutor` 升级为 `newCachedThreadPool` 守护线程池，修复多钱包进程并发连接时后续连接饥饿阻塞的问题；
  - 修复 `HELLO` 响应与 `REQ_CARDS` 精准发往对应发送方连接，拆分每连接独立写锁；
  - 为 `bridge_snapshot.json` 增加内存缓存并在 `pushFaceDelete` 时同步移除已删卡面，防止钱包重连后旧卡面复活。
- **`FaceRepository` 模块拆分、细粒度锁与 `report.json` 缓存**（`FaceRepository.kt`、`CardAssetStore.kt`、`CardArchiveManager.kt`）：
  - 按领域拆分媒体/字体/原图快照管理（`CardAssetStore`）与 ZIP/PNG 归档导入导出（`CardArchiveManager`），保持原有 `FaceRepository` 公开 Facade 100% 兼容；
  - 为 `report.json` 增加 `(lastModified, length)` 校验的 `ReportSnapshot` 内存缓存，并分离 `storeLock` / `reportLock`，将耗时的渲染与桥接推送移出配置锁，同时在导出/清除后精准失效对应缩略图缓存。
- **渲染与图像处理并发安全与提速**（`FaceRenderer.kt`、`ImageProcessing.kt`）：
  - 拆分 `Lanczos3` / `BackgroundBlur` / `ScaledFaceCache` 至独立 `ImageProcessing.kt`；修复 `FaceTypefaces.cache`（`ConcurrentHashMap`）与 `bgPaint` 并发竞态、回收贴纸临时缩放 Bitmap；
  - `adaptiveExportSize` 改为 `inJustDecodeBounds` 仅读尺寸头；优化 `Lanczos3` 零分配窗口清理与 `BackgroundBlur` 除法 LUT 加速；`FaceImageLoader` 升级为 `fileStamp` 校验缓存与原子 WebP 缩略图写入。
- **双主题共享控制器与主线程零磁盘 IO**（`HomeDataController.kt`、`AboutShared.kt`、`HomeScreen.kt`、`CouiHomeScreen.kt`）：
  - 合并 Miuix/COUI 首页重复的 260+ 行数据加载与状态管理逻辑，在单次后台 IO 中预计算所有卡片与卡类型配置（消除主线程读盘并修复按类型默认卡面作用域）；
  - 移除缩略图组件每次刷新强清缓存的逻辑，修复 `runCatching` 捕获 `CancellationException` 误弹「刷新失败」提示的问题；
  - 完成 `OppoBridge.kt` 与 `FaceProvider.kt` 残留敏感日志的统一脱敏，并新增 8 项纯 JVM 后端单元测试（全套 34/34 通过）。

### 关于页与功能更新
- **关于页新增作者卡片**（`AboutScreen.kt`、`CouiAboutScreen.kt`、`AboutShared.kt`、`author_sofa_avatar.jpg`）：在 Miuix 与 COUI 双主题「关于」页的「主题设置」上方新增作者卡片，展示用户头像、名称 **SOFA沙发**、简介 **Ciallo～(∠・ω< )⌒☆**，点击跳转至 `https://github.com/sofa7320`。
- **更新荣耀钱包支持版本号**（`WalletCatalog.kt`）：荣耀钱包支持版本由 `11.0.3.305` 更新为 **`11.0.4.300`**。

### 小米智能卡适配与三侧诊断报告重构（整合 DSH-Lead r2–r4）
- **混淆鲁棒卡面替换引擎（`com.miui.tsmclient` `26.10.09.4.f`）**：新增零依赖 `DexClassIndex` 按 DEX 源文件名自动发现 `CustomGlideUrl`（`util.o0`）、`RequestManager` 与适配器/详情页绑定器（`CleanCardListAdapter` / `ChildCardListAdapter` / `SlideView`）；以类型安全的 `java.io.File` 替换 Glide 模型；引入 `XiaomiFacePolicy` 严格正面证据门禁、`XiaomiCardClassifier` 精准区分门禁/银行/交通/车钥匙、`XiaomiArtworkIndex` 多卡共享 URL 隔离、`XiaomiCardNaming` 按钱包官方 `resolveCardName` 逻辑优先显示真实银行名（`mBankName`），以及 `XiaomiReportReconciler` 自动迁移 r2 误标配置；移除双主题首页状态卡多余的小米检测提示块（保留空态引导）。
- **分侧诊断报告与桥接脱敏**：`DiagnosticExporter` 重构为「荣耀侧 / OPPO 侧 / 小米侧」三侧独立结论与现场证据，并修复外部命令超时阻塞；`PanelBridgeServer` 按钱包类型打标心跳并对非 OPPO 钱包跳过无效端口回推；全链路 26 项小米单测通过。

### 双主题 UI/UX 升级（Miuix `0.9.5-rc06` & COUI-Kit `17.0.1`）
- **修复 Miuix 浅色模式编辑页预览下方明显分界线**（`CardFacePreview.kt` / `EditorScreen.kt`）：收窄预览卡片阴影范围并柔化投影透明度，同时为上方预览区增加 `zIndex` 与底部留白，彻底消除预览下方工作台 `layerBackdrop` 边缘截断线。
- **接入 COUI-Kit `17.0.1` 作为第二套界面风格**（`app/build.gradle.kts`、`AndroidManifest.xml`、`AppTheme.kt`、`EditorPrefs.kt`、`ui/coui/*`、`AdaptiveEditorUi.kt`、`PanelDialog.kt`、`EditorScreen.kt`、`OpenSourceScreen.kt`、`ThemeSettingsScreen.kt`、`AppRoot.kt`、`SubpageActivities.kt`）：
  - 基于已安装钱包自动识别默认界面风格（OPPO/欧加系默认 COUI，荣耀/小米默认 Miuix，Android 12 以下自动回退 Miuix），并在「主题设置 → 界面风格」提供手动切换（固定灰字提示「可切换Miuix或COUI风格」）与 COUI「流光轮廓」开关；
  - 完整实现 COUI 主页（下拉刷新圆环防裁切、标题折叠跨标签保持、方向滑动 + 动效模糊）、关于页（同步高度顶部渐进模糊遮罩）、主题设置页（弹出列表固定右侧锚定、界面缩放 4 关键点震动反馈）、开源支持页（致谢 `COUI-Kit` MPL-2.0）与卡面编辑页（工作台裁剪、顶部渐进模糊遮罩及 API 34+ 浮动流光导航栏）。
- **Miuix `0.9.5-rc06` 全面升级与动效模糊性能调优**（`app/build.gradle.kts`、`ui/components/effect/*`、`MiuixChrome.kt`、`MainShellScreen.kt`、`HomeScreen.kt`、`AboutScreen.kt`、`ThemeSettingsScreen.kt`、`OpenSourceScreen.kt`、`EditorScreen.kt`）：
  - 全量升级 `top.yukonga.miuix.kmp:*` 至 `0.9.5-rc06` 并接入 `miuix-material`、`miuix-glass`（`GlassTopAppBar`、`GlassNavigationBar`、`GlassSegmentedTabRow`、`GlassDialog`、`GlassBottomSheet`、`GlassDropdownPreference`、`GlassCard`、`GlassIconButton`）；
  - 移植 Miuix `0.9.5-rc06` 官方 `BgEffect` 着色器，新增「动态背景变体（OS2 / OS3）」与「动态背景全屏」常驻开关；
  - 首页标签切换升级为与编辑页同款方向滑动 + 绘制期零重组/2px 量化缓存 `miuixTransitionBlur` 动效模糊，同步普通底栏与关于页顶栏渐进模糊。

## [0.2.31] - 2026-12-11

> 版本号更新至 `0.2.31`（`versionCode = 1`），合并原未单独发版的 `0.2.30` 液态玻璃晶莹滑块重做及本轮全部交互与架构修复；通过 Pull Request 提交至 `main`（不直接合并），以 **Pre-release** 发布。

### 修复与交互重构
- **「液态玻璃」Glass Slider 清透重做、1:1 手指中心跟手与快速点击涟漪**：
  - 完整对齐 Kyant0 官方三层 `LiquidBottomTabs` 架构（底层磨砂胶囊 + 隐藏 `alpha(0f)` `tabsBackdrop` 放大着色层 + 顶层透明液滴折射滑块，开启 `chromaticAberration` 色散与轻盈内外高光阴影、默认关闭浑浊灰雾），并在 `EditorScreen` 四栏切换条加入 `SizeTransform(clip = false)` 防止液滴溢框裁切；
  - 修复点击未选中项时过渡动效被首帧 `snapToValue` 抢断的问题，并将左右拖动速度拉伸因子统一为 `abs(velocity)`，彻底消除左/右拖动形变不对称；
  - 将点击与拖动手势从平移液滴本体移至静止全栏覆盖层，拖动时直接按手指坐标 1:1 对齐液滴中心，手指滑到哪液滴中心即紧跟到哪；
  - 将点击切换后的底部发光调整为 `~250ms` 干脆涟漪（`75ms` 亮起、`175ms` 消散），点击一会后自然退去、不再长时间残留辉光。
- **多 Activity 原生系统级「预测性返回手势」（保留系统 `<` 指示器 + 真手指丝滑缩放）**：
  - 将 **外观设置**（`ThemeSettingsActivity`）、**开源支持**（`OpenSourceActivity`）与 **卡面编辑**（`EditorActivity`）拆分为独立轻量级 Android Activity 并注册 `android:enableOnBackInvokedCallback="true"`，由系统原生接管跨 Activity（`TYPE_CROSS_ACTIVITY`）与主页返回桌面（`TYPE_RETURN_TO_HOME`）预测性返回；
  - 彻底移除会隐藏系统 `<` 指示器的边缘拦截补丁，全屏幕左右边缘均可稳定弹出系统原生 `<` 返回指示器，并在人类自然斜向弧线、停顿或变速拖动下丝滑跟随圆角缩放退场；
  - 新增进程级共享状态 `AppAppearanceStore` 与窗口初始背景色同步，确保设置页修改主题或底栏样式后主页实时生效且动画全程不闪白；在 `MainActivity` 加入 `!isTaskRoot` 启动守卫，从编辑页返回桌面再重开图标时直接保留原编辑进度、不重叠或重启界面。

## [0.2.29] - 2026-12-10

> 版本号更新至 `0.2.29`（`versionCode = 1`）；此前两次未递增版本号的界面重构与打磨已并入下方 `0.2.28` 及顶部 `0.2.6–0.2.29` 汇总日志中。

### 新增与优化
- **「液态玻璃」底栏接入可拖动 Glass Slider**：按 [Backdrop Glass Slider 规范](https://kyant.gitbook.io/backdrop/tutorials/glass-slider) 在 `LiquidGlassBottomBar.kt` 实现共用 `LiquidGlassTabSlider`，通过 `rememberCombinedBackdrop(barExportedBackdrop, tabsContentBackdrop)` 将底层模糊玻璃与文字/图标捕获合并渲染，支持手指按压放大、跨项丝滑拖动、色散畸变、速度拉伸、边缘橡皮筋回弹与触觉过格反馈。
- **编辑页四栏同步液态玻璃与 Glass Slider**：当在外观设置启用「液态玻璃底栏」且设备支持时，编辑页「底图 / 贴纸 / 组件 / 输出」四栏切换条自动同步为胶囊液态玻璃 + 可拖动 Glass Slider，滚动面板从四栏下方穿过并实时折射（快速画布栏与贴纸属性栏保持模糊/底色清晰可读）；切回「普通底栏」或「悬浮底栏」时自动还原标准 Miuix 样式。
- **外观设置整合「底栏设置」三选一**：将原有的「悬浮底栏」与「液态玻璃底栏」两个独立开关合并为 **「底栏设置」** 下拉选项（提供 **普通底栏** / **悬浮底栏** / **液态玻璃底栏**），同时兼容迁移旧版偏好配置。

### 修复与重构
- **依据 Google 官方规范重构「预测性返回」**：
  - 移除会遮挡部分边缘热区且绘制自定义指示器的应用内手势宿主，恢复 Android 原生 `OnBackInvokedDispatcher` + 系统返回指示器，彻底解决部分高度区域偶尔无法触发的问题，全边缘高度均可稳定呼出系统指示器与连续返回预览；
  - 遵循 [Google 官方 Predictive Back 动效指南](https://developer.android.google.cn/guide/navigation/custom-back/predictive-back-gesture?hl=zh-cn) 重写 `navGraphicsTransition`：采用标准减速插值、`90%` 缩放、对侧保留 `8dp` 边距的水平/垂直位移、`28dp` 圆角与立体阴影，并在松手提交退场时保持 `100%` 不透明横向滑出，彻底消除此前 `fade + scale` 导致的半透明残影透字问题。

## [0.2.28] - 2026-12-10

> 版本号更新至 `0.2.28`（`versionCode = 1`），汇总自上次 GitHub `v0.2.27` 发布以来连续两轮本地界面重构（纯 Miuix 大规模重构、视频校准打磨）及本轮全部 15 项新增与修复。

### 新增与优化（0.2.28）
- **卡面双格式导出**：编辑页「输出」保留 **导出可编辑卡面（ZIP）** 并新增 **导出纯图片卡面（PNG）**，两者统一保存至 `/sdcard/Download/honor_cards_personality`。
- **卡面背景高斯模糊**：编辑页「底图」新增「背景高斯模糊」开关与平滑展开的模糊半径滑杆（`1–30`，默认 `10`），预览（API 31+ 原生 `Modifier.blur` 仅模糊底图层、保持贴纸清晰）与导出（`FaceRenderer` 3 趟可分离边缘钳位箱式模糊）完全一致。
- **AndroidLiquidGlass 液态玻璃底栏**：引入 `Kyant0/AndroidLiquidGlass`（`io.github.kyant0:backdrop:2.0.2` & `shapes:1.2.1`），在「外观设置」新增 **液态玻璃底栏** 开关，开启后主页底栏切换为胶囊形态实时采样 + 光学透镜折射底栏，并在启用时互斥禁用普通「悬浮底栏」。
- **关于页升级与「开源支持」二级页**：
  - 将「开源支持」（含 `AndroidLiquidGlass`、`Miuix` 等依赖说明）独立拆分至二级页面，在关于页保留入口卡片跳转；
  - 进一步优化 HyperOS 动态背景流体速率与两阶域扭曲算法，丝绸极光波动与主标题动态变色更明显流畅；
  - 移除「关于」页各区块外部分段小字标题（保持卡片隔断间距不变），将「外观设置」副标题修改为「主题模式、模糊、界面缩放等」，并按新文案更新「致谢与隐私」说明。
- **底栏与编辑页毛玻璃联动**：
  - 在「关于」页处于开启「模糊」且关闭「液态玻璃底栏」状态时，底栏背景自动降至更通透的低浓度色彩以保持整页一体感；
  - 为编辑页预览下方「画布快捷条」与「底图 / 贴纸 / 组件 / 输出」标签栏接入 Miuix 实时 `textureBlur` 毛玻璃层，并为子页面与属性台切换加入平滑方向动效。
- **外观设置说明补充**：新增项同步纳入关于页与「开源支持」说明。

### 修复（0.2.28）
- **修复从编辑页回桌面再打开重新启动崩溃**：将序列化路由 `AppRoute.Editor` 的 `type` 参数重命名为 `cardType`，消除与 `kotlinx.serialization` 默认多态类鉴别器 `"type"` 的键冲突，彻底解决 `onSaveInstanceState` 异常导致的进程重建问题。
- **修复冷启动直开编辑页卡顿与首屏闪烁**：将磁盘卡面原图快照与 `FaceImageLoader` 已解码缓存改为同步初始化播种，并把 `File.lastModified` / `FaceTypefaces` 预热移至 IO 线程，冷启动点开编辑页首帧即完整显示「更换底图 / 当前卡面 / 示例图」且消除首次切换卡顿。
- **修复「预测性返回手势」在系统未开启时不可用的问题**：新增应用内 `PredictiveBackEdgeHost`，通过 `DirectNavigationEventInput` 与 `systemGestureExclusion` 在左右边缘接管滑动手势并驱动 Miuix `navDirectionalTransition` 连续缩放退场与边缘返回指示胶囊；无论系统设置中是否打开「预测式返回」，只要在应用「外观设置」中开启该选项即可稳定使用。

### 同步汇总：此前两次未递增版本号的界面重构要点（自首版 `v0.2.27` 以来）
- **纯 Miuix 全面重构（首次未递增迭代）**：移除 Material 3 与双设计语言切换负担，全面统一至 Miuix 规范；新增主页底栏（卡面 / 关于）与「关于 / 外观设置 / 致谢与隐私」结构；依据参考实录重构 HyperOS 流光极光渐变背景；重做编辑页上下文属性工作台（全局图层管理、画布快捷条、选中即切属性台与 1 排彩虹预设 + 2 排 14 格存色盘）；保留诊断报告导出与卡面 ZIP 导入导出。
- **多轮实机细节打磨（第二次未递增迭代）**：依据 3 段实录优化 HyperOS 背景流向并加大关于页 Hero 留白与卡片通透度，关闭模糊时动态背景同步关闭为纯白；增加编辑页状态栏留白、修复小按键按下直角水波纹及旋转快捷键（`-90° / 0° / +90° / 居中重置`）异常换行；放大首页「药做卡面」大标题并中文化下拉刷新，移除副标题与右上角刷新图标。

## [0.2.27] - 2026-12-10

> 版本号维持 `0.2.27`（`versionCode = 1`），回归纯粹 Miuix 设计语言；本次未另行向 GitHub 发布 Pre-release。

### 新增与重构
- **纯 Miuix 界面统一与清爽化**：彻底移除 Material 3 依赖与双主题切换负担，全应用统一遵循 Miuix `0.9.5-rc05` 设计与动效规范；精简主页分组冗余标题并放大卡面缩略图；修复未开启模糊时停靠底栏半透明文字透出问题。
- **主页底栏与独立「关于」页**：新增主页底部导航栏（支持停靠式底栏与类 Apple 悬浮底栏），分离「卡面」编辑与「关于 / 外观设置」，并在「关于」页突出「导出诊断报告」与「发送错误报告」入口。
- **视频校准 HyperOS 流光动态渐变背景**：依据参考实录重写「关于」页动态背景（AGSL `RuntimeShader` 两阶流体扭曲 + 樱花粉/天蓝/兰花紫三色非对称条带扫掠与亮白呼吸区，后台自动暂停；低版本降级为多径向渐变），应用标题色彩与背景极光流向平滑联动。
- **编辑页上下文工作台重构**：
  - 顶栏新增全局「图层管理」抽屉入口；预览下方新增「画布快捷条」（一键切换「吸附」开关，选中元素时显示「重命名」与「完成」）；
  - 未选中态重排为「底图（三选快捷瓷贴 + 适应/居中重置 + 变换）」「贴纸」「组件」「输出（导出倍率 1x–10x + 卡面 ZIP 导出/导入 + 重置原图）」；
  - 选中文字/图片贴纸时自动切入零长滚动的专属属性工作台（文字分「内容 / 排版 / 特效 / 变换」、图片分「尺寸 / 变换」，自带显隐/上下移层/删除快捷操作）。
- **Miuix 外观设置与去莫奈化**：Miuix 主题设置提供主题（仅跟随系统 / 浅色 / 深色，无莫奈）、模糊、悬浮底栏、预测性返回手势、横移返回手势与 4 关键点全局界面缩放滑杆。

### 优化与保护
- **编辑页调色盘重做**：快速预设改为 1 排 7 个正圆点（红、橙、黄、绿、青、蓝、紫），下方 2 排共 14 格升级为持久化「存色盘」（点击空位存入、长按清除）。
- **核心功能完整保护**：诊断报告导出、卡面 ZIP 导入/导出、第 37 轮状态灯逻辑及钱包侧 Hook 管线保持完整无损。
### 细节打磨（第三轮）
- **关于页大留白展示与模糊联动**：依据 3 段参考实录微调 HyperOS 流体渐变节奏与亮白高光扫掠；加大关于页图标与标题展示留白区、提高动态背景下的卡片通透度；关闭「模糊」时同步关闭动态背景并切回纯色表面。
- **编辑页空间与按键修正**：增加编辑页顶栏顶部状态栏留白；修复所有小按键/徽章按下时出现直角水波纹的问题；修复文字与图片贴纸旋转快捷按钮（`-90° / 0° / +90° / 居中重置`）文字换行问题。
- **首页清爽化与下拉中文化**：放大「药做卡面」大标题字号并保持顶部留白，移除副标题与右上角刷新按钮，将下拉刷新提示文案全面中文化。
- **更新日志整理**：`CHANGELOG.md` 同步整理好 `0.2.6–0.2.27` 自 `0.2.5` 以来的汇总更新说明，供 `0.3.0` 正式发布时统一使用。

## [0.2.26] - 2026-12-10

### 优化
- **Miuix 组件库全面升级至 `0.9.5-rc05`**：构建工具链升级至 AGP `9.5.3` / Gradle `9.9.3` / Kotlin `2.5.0` / `compileSdk 37.2`；全量迁移至 `miuix-icons-symbol` 可变符号图标、`miuix-squircle` 超椭圆裁剪、`miuix-blur` 实时毛玻璃与 `miuix-nav` 连续栈深导航。
- **全页面 UI/UX 重构**：主页升级可折叠大标题、下拉刷新与分组卡片；编辑页固定 4 栏标签、新增选中状态栏并升级窗口级弹窗（`WindowDialog`）与底部抽屉（`WindowBottomSheet`）；关于页优化应用图标与分组展示。

## [0.2.25] - 2026-12-02

### 适配
- **荣耀钱包 11.0.4.300 适配**：新版钱包重命名了大量混淆类（H3 卡面替换主路径 `mv1#a` 等），原 hook 目标全部失配。新增 `WALLET_CLASS_ALIASES` 旧→新类名映射（mv1→kv1、hv1→gv1、z79→b99、la8→rb8、ia8→ob8、to6→op6、pi3→jj3、nn0→dn0、nh5→pi5、v8a/ml1/hp1→x9a/il1/ep1、ff0/rc3→ld3/ye0），`findWalletMethod` 旧名失败时按别名链查找、方法仍由运行期签名 predicate 选择，命中记 `hook alias mapped`。
  设备验证（11.0.4.300）：新钱包进程 **0 条 hook target not found**，交通卡/车钥匙/门禁卡自定义卡面在卡包列表与详情页均生效。

### 修复
- **加载动画尺寸恢复**：Miuix `CircularProgressIndicator` 使用组件 `size` 参数——Home 状态卡 30dp（stroke 2.5dp）、右上角刷新 26dp（2dp）、关于页导出诊断 30dp（2.5dp），恢复旧版视觉大小同时保持居中不偏移、无裁剪。

## [0.2.24] - 2026-11-21

### 修复
- **主页「模块通信检测」加载动画（圆圈）错位**：Miuix `CircularProgressIndicator` 使用独立 `size` 参数（默认 36dp），此前只传 `Modifier.size(18/20dp)` 导致按 36dp 绘制、看起来溢出/错位。现已统一改用组件 `size` 参数（Home 状态卡 18dp、右上角刷新 20dp、关于页导出诊断 20dp）并配 `strokeWidth = 2dp`，与文字垂直居中、无溢出裁剪。
- **关于页「致谢」重复**：删除上一轮新增的独立致谢分区，DeepSeek V4.1-Flash 制作说明并入页面末尾现有「致谢」卡片，不新增 section。

## [0.2.23] - 2026-11-21

### 优化
- **主页模块状态指示灯颜色逻辑重做**（文字不变）：
  - 红色：LSP 模块未激活，或无法读取到卡片（无论是否激活）；
  - 黄色：正在检测模块状态；或模块已激活且能读取卡片、但无法读取到卡面；
  - 绿色：模块已激活，且卡片与卡面信息均正常读取。
  卡面可读性由「每张卡 `faceUrl` 非空或本地原图存在」在 IO 线程预计算。
- **修复主页「模块通信检测」加载动画（圆圈）错位**：状态卡与右上角刷新 spinner 均放入固定尺寸居中容器。
- **编辑页·输出**：导出画质 ≥6x 时显示红字提示「当前导出画质倍率过高，可能会导致卡面加载过慢、性能下降。」，低于 6x 隐藏。

### 文档
- **关于·致谢**新增：本软件使用 DeepSeek V4.1-Flash 制作，可能存在部分问题；遇问题请导出诊断报告并通过「发送错误报告」反馈。

## [0.2.22] - 2026-11-18

### 修复
- **文字元素开启发光/描边后错位、发光半径为 1 时文字被截断、发光半径调节不生效**：
  - 离屏发光渲染的 baseline 改为与正常绘制一致（bitmap 内第一行 `padY - ascent`，多行累加 lineHeight），开/关发光与描边时文字全局位置完全一致，不再上移/错位；
  - 水平/垂直 padding 分开计算（发光半径、描边宽度、斜体外扩分别计入），半径 1/8/40、单行/多行、斜体/下划线均不再截断；
  - 发光/描边相关字段全部进入缓存键，半径每步变化都会重建离屏图层，预览光晕随滑块即时变化。

### 修复（补充）
- **发光半径调大后发光消失**：预览与导出的发光改为显式 `BlurMaskFilter` 光晕 pass（不再依赖大半径不可靠的 `setShadowLayer`），离屏 padding 取 `radius*3 + strokeWidth + 8`，大半径不再被裁剪；离屏渲染失败时降级直接绘制文字（不会整段消失）。
- **移除「已获取到卡面」Toast**：钱包原图自动替换底图时保持静默，仅保留进度文案。

## [0.2.21] - 2026-11-18

### 修复
- **文字元素的发光与描边效果失效**：文字缓存键补齐 `color/alpha/stroke/strokeWidth/strokeColor/glow/glowColor/glowRadius/visible`，样式变化立即重建；预览改为把文字+发光/描边离屏渲染到软件 Bitmap（不再依赖硬件 Canvas 的 `setShadowLayer`），拖动帧复用；导出仍走软件 Canvas，光晕/描边可见。
- **门禁卡偶现「钱包尚未渲染该卡」**：无原图时不再阻断编辑——生成中性占位底图（按卡类型/卡名渐变）可直接选图/加元素/保存；打开编辑器自动请求钱包重抓（`RECAPTURE_ORIGINAL`），每 1.5s 重试共 15s + 从钱包返回时再试，原图到达后自动替换底图。模块侧补充 ACCESS 原图来源：wallet view 抓取、内置资源（`faceId`）、钱包私有缓存文件，均上报 source（view/resource/file/url）。

## [0.2.18] - 2026-11-18

### 修复
- **编辑页返回主页出现双层滑动动画**：`AnimatedContent` 的 targetState 改为稳定 screen key（`editor:<fileKey>` / `__about__` / `__home__`），转场方向只依赖 key；Home 快照/数据更新不再触发转场，返回只播放一次「编辑页→主页」滑动。

### 性能
- 预览拖动不再触发重组：composition 只读父级配置，手势 live state 仅在 **draw 阶段**读取（Canvas 绘制 + 选择框 live 重算），松手一次性提交。
- 10x 保存内存进一步下降：`renderToFile` 结束后清理 `ScaledFaceCache`，图片缓存 LRU 64→**32MB**，避免解码/缩放/输出三份大 bitmap 长期共存。

## [0.2.17] - 2026-11-18

### 修复
- **从编辑页返回主页闪烁**：返回时不再重建整页/显示 loading；用 `HomeSnapshot` + `LazyListState` 直接渲染并后台静默刷新（数据相等不重组、滚动位置保留），仅内容变化的卡片行重新解码缩略图。
- **编辑页栏目切换动画**：图片 / 元素 / 组件 / 输出 改为即时切换（移除淡入/位移/尺寸动画），保留各栏独立滚动位置。

### 性能
- 预览手势继续走本地 live state（松手一次提交，不每帧重组编辑器）+ 文字测量缓存（measureKey）。
- 10x 保存内存优化：背景 decodeCap 降为 `min(输出长边, 3072)`、元素 cap 3072、图片缓存 LRU 96MB→**64MB**，减少 10x 保存中间 Bitmap 驻留。

## [0.2.16] - 2026-11-18

### 性能
- **Lanczos3 重写为流式低内存实现**：不再对整图分配 `FloatArray(sw*sh*4)`（此前 4K 图约 192MB、逐像素 pow）；改为逐行处理 + sRGB/线性 256/4096 项 LUT + 两级降采样（先整数 box 预缩到目标 2× 内再卷积）；异常自动降级 bilinear。
- **按用途分级**：预览/缩略图不再使用 Lanczos（采样解码 + bilinear）；Lanczos 仅用于最终导出；新增 `ScaledFaceCache`（源文件 stamp + 目标尺寸，LRU 48MB）；解码按输出尺寸 cap、图片缓存改为 96MB 按字节预算。
- **编辑器预览交互优化**：拖动/缩放/旋转只更新预览自有的 live state（不再每帧重组整个编辑器），松手一次性提交；避免每帧文字测量；预览纹理上限 1280/1024。
- 实测（4K 背景 + 元素贴纸）：3x 保存 render 1,649/489ms → **296/228ms**，10x 保存从失败 → **2,162ms 成功**；编辑器 PSS 224,902KB → **~178,000KB**；预览拖动帧率 +50%，p50 21–25ms → **9–10ms**。

### 修复
- 高分辨率背景下保存偶发「背景丢失」：渲染解码失败重试；输出做纯色/空白抽样校验，失败拒绝写坏卡面并提示。
- 导入背景图后预览偶尔不刷新：状态键加入文件 stamp，解码失败重试/降级。

## [0.2.15] - 2026-11-17

### 修复
- **导入背景图片偶尔不显示**：预览状态键加入图片文件戳（mtime+size），覆盖导入即时刷新；解码失败增加重试与降级路径，不再静默。
- **高分辨率背景 + 元素图片**：元素图按最终输出像素解码（清晰度恢复正常）；渲染耗时优化（背景按输出尺寸解码、Lanczos 仅必要层各一次、缓存复用、毫秒级 `render|timing` 日志）；渲染失败会重试并在输出纯色/空白校验失败时拒绝写坏卡面（提示保存失败）；高分辨率背景内存受控。
- **OPPO 卡片重复**：同一张卡（wallet+type+faceUrl 相同）不再出现两条记录，优先保留 AID identity（`A0000…`），丢弃数字卡号/URL 回退 identity。
- **OPPO 面板列表缩略图空白**：report 卡有 `faceUrl` 且无本地原图时，首页缩略图异步下载该 URL 并缓存；钱包侧新增 Fin* 自绘容器/根视图抓取（反射 Bitmap 字段或 `view.draw`）作为兜底。

### 变更
- **导出画质滑块不再显示关键点灰点**；保留倍率数值、预计输出尺寸与重置。
- 版本 0.2.15，`versionCode` 固定 1。

## [0.2.14] - 2026-11-17

### 新增
- **编辑页「输出」栏**：集中「重置为钱包原始卡面」与 **导出画质 1x–10x** 滑块（显示当前倍率与预计输出尺寸，按卡持久化）。
- **页面切换滑动转场**：页面之间采用 Miuix 风格的横向滑动动画（前进/后退方向相反）。

### 修复
- **OPPO 银行卡在部分机型不显示**：占位卡过滤不再误伤 identity 回退为 -1 的真实银行卡；对无法取到卡号的卡用可用字段派生稳定 identity 并正常上报。
- **OPPO 原生/第三方自定义卡面无法预览**：钱包渲染卡面时抓取当前显示图并上报 ORIGINAL，编辑器可显示钱包当前卡面（含钱包原生自定义、oplus-card-customizer 自定义）。

### 变更
- **首页缩略图降采样**（低分辨率解码，降低内存占用），不影响编辑与导出画质。
- **移除首页 1.5s 轮询刷新**：改为 App 打开、编辑返回首页时各刷新一次，保留手动刷新按钮。
- **卡面图像缩放改用 Lanczos3**（高质量重采样），用于渲染、导出与缩略图。
- 版本 0.2.14；`versionCode` 固定 1。

## [0.2.13] - 2026-11-17


### 新增
- **小米智能卡适配**（`com.miui.tsmclient`）：新增小米钱包引擎；Glide 加载入口 hook + dex 扫描定位卡面工厂与 CardInfo 方法；复用 loopback bridge 推送渲染图，钱包侧写入自身私有目录并以 `file://` 替换（无需 root）；卡面几何 320:202 → 960×606。参考 [卡面工坊](https://github.com/MiamBao/cardface-miuix)。

### 修复
- **荣耀门禁卡卡面（预览丢失/无法替换）**：门禁卡走独立入口 `xi#j`，按 `AccessCard.faceId`（≥1000 / ≤-1000 为原生自定义）与 `cardPicUrl` 决定卡面；ACCESS 的 faceUrl 不再恒为 null，并上报 `nativeFaceKey`；`xi#j` 改为 before hook，按模型字段确定性抓取/替换（不再依赖 ImageView.drawable，避免抓到旧图/占位图）；新增跨进程重抓通道（`RECAPTURE_ORIGINAL`），钱包原生自定义或模块重置后预览可正确刷新。
- **OPPO 保存链路重构**：由「面板广播、钱包单向接收」改为参考实现的**钱包进程内 ServerSocket**（127.0.0.1:47121–47123，`PING/URLS/PUT/DEL/CLEAR` 请求/响应）+ 面板 `WalletFaceClient`（重试）；按 URL hash 落盘并提供 `resolveFaceByUrl`；新增 `oppo|server-up/put-ok/put-fail/replace-hit/miss` 诊断。

### 变更
- **软件更名为「药做卡面」**（包名不变）。
- **README 精简重写**。
- **开源协议由 Apache-2.0 更换为 GPL-3.0**（LICENSE / NOTICE / CONTRIBUTING 同步）。

## [0.2.12] - 2026-11-17


### 修复
- **OPPO 卡面保存不生效（第二轮）**：钱包渲染时使用的卡片 identity 可能与面板保存时不一致，导致替换始终未命中。新增**原始卡面 URL 精确匹配兜底**：bridge `PUT` 增加 `faceUrl`（Base64 第 5 段），钱包维护 URL→本地卡面映射（去 query/scheme/basename 别名），identity 未命中时按 URL 命中替换为 `file://`；新增 `oppo|put-ok/config-ok/replace-hit/replace-miss` 诊断日志。
- **荣耀门禁卡「双向保存」预览**：进入编辑器或从钱包返回面板时，对未自定义卡面的卡去抖重新抓取钱包当前卡面（包含钱包原生自定义的门禁卡卡面）；重置后恢复钱包原生卡面且不覆盖钱包自身文件。`FaceCapture` 增加失效/重抓/全量失效（2s 去抖）。

## [0.2.11] - 2026-11-17


### 变更
- **API 全量迁移到 libxposed API 102**：删除 legacy 入口（`assets/xposed_init`、manifest legacy meta-data）与 `xposed-stub`/`de.robv.android.xposed` 包；hook 兼容层改为内部 `com.cardpersonality.honor.hook.api` 包（内部使用 libxposed API 102）；仅保留 `META-INF/xposed/{module.prop,java_init.list,scope.list}` 现代元数据。

### 修复
- **OPPO 卡面保存不生效**：面板保存时 wallet 作用域误用荣耀钱包（诊断日志 `wallet=com.hihonor.wallet`）；现按卡片所属钱包（`com.finshell.wallet`）保存，并通过 bridge `CONFIG/PUT/DEL` 推送，钱包侧本地配置命中后以 `file://` 本地卡面替换。
- **OPPO 占位卡**：「添加卡/添加交通卡/添加门禁卡」等占位项不再作为真实卡片上报/显示。
- **荣耀自定义/重置后预览丢失**：钱包原生自定义卡面或模块「重置卡面」后，原图快照失效并重新抓取（新增 `refreshOriginal`），预览不再空白。
- **编辑器**：元素旋转时虚线选择框跟随旋转；自动吸附与拖动冲突导致的「一拽一拽」已修复（拖动中不牵引、松手吸附/滞回）。

## [0.2.10] - 2026-11-16

> OPPO 系改动为静态移植实现，无需实机验证（维护者无 OPPO 设备）。

### 新增
- **OPPO 卡面能力移植**（参考朋友模块 `oplus-card-customizer` / com.crrashh.opcardcustomizer）：
  - `CircleNetworkImageView` 14 个卡面入口方法全部覆盖（setImageUrl/setImageBitmap/e1/g1/j1/k1/d1/f1/h1/i1/a1/b1/setImageUrlByTemp/A0）。
  - 覆盖 `FinBigCardFaceView`、`FinCustomCardView`、`FinSmallCardFaceView`、`FinUINfcCardFaceView` 容器方法；"是卡面"判定含 View 向上 8 层 parent 匹配容器。
  - 11 个卡数据模型 getter 只读观测，记录 url→(aid/appCode/cardType/cardNo/name/balance)，按 getCardType() 与 appCode/aid 规则判定卡类型并上报（面板卡片显示名称/类型）。
  - 替换采用朋友已验证的 `file://` 钱包私有目录方案：按长边≤1600、JPEG q88 递减≤700KB 落盘到钱包 `filesDir/oppo_faces/`，将参数替换为 file:// 路径交钱包 Glide 加载（保留圆角/缩放/缓存）；维护钱包侧 `cardpersonality_oppo_map.json` 缓存，provider 不可用时仍可替换。
  - 诊断增加 widgetHits / fileReplacements / recordedModels；配置变更后通过 WeakReference 视图注册表重新加载。
- **关于页「开源支持」**新增 `oplus-card-customizer` 行（白字标题 + 灰字说明，点击打开仓库）。

## [0.2.9] - 2026-11-16

> OPPO 系改动为静态实现，**无需实机验证**（维护者无 OPPO 设备）。

### 新增
- **关于页「开源支持」**：Miuix（https://github.com/compose-miuix-ui/miuix）与 LSPosed（https://github.com/LSPosed/LSPosed）两行，白字标题 + 灰字说明，可点击跳转。
- OPPO 引擎诊断新增 `pairCount` / `captureCount` / `faceSource`（url/file/bitmap/none），OpLog 增加配对/抓图/本地读文件/预热记录。

### 修复（OPPO/欧加钱包 5.52.0 读取链路）
- 补上 OPPO 侧「抓原图」：无自定义卡面时 `FaceCapture.schedule(view, identity)`，面板可获取钱包原生卡面（此前 OPPO 引擎从不抓图，面板只能下载 URL，导致「读不到卡面」）。
- 新增 L0 配对 hook：`QuickCardNfcCardView#h/setNfcCardData`、`cardframe.e#bindData`（`mCardImage`）、`DragonflyConsumeCardsFrameController#T/N`、`b0.a#d`、`FinUINfcCardFaceView#showCardImg`（`mThemeImg`）→ `viewToIdentity` 映射并立即 `recordCard` 上报，无需 URL 反查。
- 进程内读取本地卡面：`file://` / 绝对路径归一化后由钱包进程（uid）直接 `File.readBytes()` 回传，解决面板无权限读取钱包私有目录的问题。
- 卡类型映射修正：按 `NfcCard.getCardType()`（5/6/10/9/15/1/2/8/12/14/21/7/99/33）映射到 6 类，未知类型不上报（此前默认 transit）。
- 替换卡面改为「URL → 钱包 cacheDir 本地 JPEG 路径」交给钱包 Glide 重新加载，保留原生圆角/缩放/缓存（此前直接 `setImageBitmap` 导致非首页卡片直角）。
- 修正 `CircleNetworkImageView` hook 参数个数（g1=4/h1=2/j1=2，补 setSvgUrl/r1）、配置后台预热、URL 归一化 + 双表身份映射。

### 界面
- 关于页「链接」小标题更名为「反馈」。
- 关于页软件图标放大，同步提高合成位图分辨率（与桌面图标一致）。

## [0.2.8] - 2026-11-16


### 新增
- **OPPO 引擎诊断**：provider `engine_state` / `getReport.engine` / `files/oppo_engine.json`（walletPackage、installedCount、attemptedCount、observedUrls、cardCount、replaceCount、missed[]），OpLog 记录 OPPO 初始化/hook 安装/URL 观察（脱敏）。
- **OPPO 卡面入口修正**：按名字反射 hook `CircleNetworkImageView#A0(String)`、`#y0(String,boolean)`、`#x0(String)`、`#setSvgUrl(String)`、`#F0(String)`；URL-only 入口用本地缓存 JPEG 文件路径作为参数（不跳过原调用，Glide 可直接加载本地文件），有 View 的入口保持跳过+自解码 Bitmap。
- **卡片上报健壮性**：扫描 15 个卡数据类 + 多候选 getter/字段，identity 优先级 aid→appCode→cardNo→cardId/id/uid，兜底 `url:<sha24>`，确保面板能看到 OPPO 卡片。
- 亮度 hook 补充 `CardCoverSettingUtil#fetchBrightnessUnderTextView*`。

### 修复
- 关于页：系统侧滑/返回键与顶部箭头均返回软件主页（不再回到桌面）；图标改为真实 launcher 图标；「GitHub 仓库」「发送错误报告」去掉灰色说明小字。
- 关于页「支持的钱包」：只保留荣耀钱包、欧加钱包两项，仅显示支持版本与包名（不显示本机安装版本），删除「检测到未适配钱包」区块。
- 首页状态行去掉「识别钱包包名：」前缀，仅显示包名。

## [0.2.7] - 2026-11-16


### 新增
- **关于页「导出诊断报告」**：一键收集设备信息、root 环境（su 路径/`su -c id`/getprop/SELinux）、LSPosed 与模块状态（lspctl）、钱包与开关状态（已安装钱包/激活钱包/卡片配置摘要，卡号仅保留后 4 位）、模块操作记录（最近 300 条）、异常摘要，写入 `/sdcard/Download/honor_cards_personality/logs/diagnostic_yyyyMMdd-HHmmss.txt`；无 root 时明确标注且不崩溃。
- **OpLog 操作日志**：面板与钱包进程关键操作（保存/应用/ZIP 导入导出/字体导入/刷新/钱包检测/hook 失败等）环形记录，供诊断报告读取。
- **`scan_wallets`**：枚举 label 含「钱包/Wallet」的已安装应用，用于展示「检测到但未适配的钱包」（不自动 hook）。

### 修复
- **OPPO/欧加设备上「未检测到已安装的受支持钱包」**：补齐 Android 11+ 包可见性声明 —— manifest `<queries>` 声明荣耀 + 5 个欧加/OPPO 候选包（com.finshell.wallet / com.coloros.wallet / com.oplus.wallet / com.oneplus.wallet / com.nearme.wallet）；钱包候选注册表与 provider `wallets` 同步扩展；面板状态行/关于页/空态提示更新。

## [0.2.6] - 2026-11-16

> 本轮按要求**不发布 GitHub Release**（仅源码/构建）。

### 新增
- **多钱包支持**：荣耀钱包（`com.hihonor.wallet`）+ OPPO/欧加钱包（`com.finshell.wallet` 5.52.0）。配置 key 增加钱包维度（`<包名>|<类型>:<身份>`，旧配置按荣耀兼容）；provider 新增 `wallets` 钱包检测接口。
- **OPPO 卡面适配（静态逆向，无实机验证）**：`CircleNetworkImageView` 的 6 个 String 加载方法为主替换点，`Fin*` 卡面控件作为离线补图/刷新辅助，`CardCoverSettingUtil#loadBitmapSync` 保证文字黑白色按自定义卡面计算；overlay 默认 KEEP，功能控件永不隐藏；EID/桌面小组件不覆盖（fail-open）。
- **按钱包区分卡面几何**：荣耀 336:208/圆角 12dp；OPPO 328:202/圆角 14dp（预览/导出/说明文字自动切换）。
- **关于页**：Miuix 关于页（图标/名称/版本、支持钱包与版本行、GitHub 仓库、发送错误报告、致谢/隐私）。
- **首页「识别钱包包名：com.xxx」**：替换原「卡片上报…」行。

### 修复
- 首页右上角刷新按钮真正生效（loading 态 + 重拉上报/缩略图，失败 Toast）。
- 门禁卡更换卡面后首页缩略图不更新：config version watcher + 缩略图缓存键 + 位图缓存 evict，返回首页即更新，无需重启。
- 组件 tab 按钱包包名显示对应元素开关（荣耀设备不再出现无关钱包组件）。

## [0.2.5] - 2026-11-16

### 新增
- **数值精准输入**：点击滑杆右侧数值弹出 Miuix 输入弹窗，显示允许范围；支持合法值、越界夹取、非法输入提示；覆盖字号/粗细/尺寸/旋转/透明度/发光/描边宽度等全部滑杆。
- **自适应渲染分辨率**：按底图原始像素选择导出尺寸 —— 照片最高 2016×1248（6x），钱包原生 672×416 卡面按 672×416（2x）渲染，避免双重重采样造成的模糊；预览下方显示实际导出尺寸。
- **以当前卡面为底图无损抓取**：按原生分辨率保存（小图 PNG、大图 JPEG q100），不缩放、不二次压缩。

### 变更
- 旋转范围由 ±360° 调整为 **-270° ~ +270°**（滑杆/手势/导出/吸附一致）。
- 滑杆磁吸减弱（普通 0.018、旋转 0.007），保留吸附感但可精准控制。

### 修复
- **双击电源键冷启动显示原始卡面**：钱包进程内配置/卡面磁盘缓存 + Provider 失败回退 + pending 根延迟重试（300/800/1500/2500ms）+ 配置到达即时重应用。
- 图片贴纸解码长边 768→1536，200% 放大更清晰。

## [0.2.4] - 2026-11-15

### 修复
- **长图/大图自由摆放**：彻底移除贴纸拖动的 `cx/cy` 硬性范围限制（旧版仅允许画布 -0.5~1.5），
  无论图片多长、放大到多少，都可以把任意部分拖到卡面任意位置；预览、保存、钱包导出的位置完全一致。

### 新增
- **字体语言标注**：字体选择弹窗在每个字体名后标注「（西文）」或「（中文）」；
  默认项显示「Sans Serif（西文，默认）」，导入字体显示「文件名（自定义）」。

## [0.2.3] - 2026-11-14

### 新增
- **旋转**：范围 -360° ~ +360°，吸附 0/90/180/270/360（±11°，松手在 ±15° 内精确补齐），
  双指旋转累计 >9° 才解锁（防误触），解锁与吸附均提供震动反馈。
- **尺寸滑杆**：图片贴纸「宽度」更名为「尺寸」，默认 50%，范围 5%~200%，
  双指缩放与滑杆共用同一上限。
- **滑杆手感**：关键点磁吸停顿；关键点震动只在到达时触发一次；滑到两端各提示一次震动。
- **字体名称**：字体选择显示原族名（Sans Serif / Serif / Monospace / Cursive / Honor Sans CN / Noto Sans CJK 等）。
- **新元素置顶**：新增文字/图片贴纸插入层级最上层。

### 修复
- **仅重命名元素后无法保存**：比较逻辑补齐 `name` 等字段，重命名后保存按钮立即可用。
- **描边出现在字形内部**：改为「先描边、后填充」，描边只保留在字形外轮廓。
- **组件隐藏不生效**：钱包原生元素（如「已出站」标签）隐藏失败 —— 修复 hook 查找范围（窗口根/祖先/延迟重应用/配置变更重应用），并支持取消隐藏即时恢复。
- **选中延迟**：选中高亮/参考线移至独立 Overlay Canvas，选中不再触发卡片内容重绘；文字测量缓存扩大。
- 预览中选中文字描边出现偏移重影：预览改用与导出相同的 Paint 渲染管线（先描边后填充）。

## [0.2.2] - 2026-11-13

### 新增
- **卡面 ZIP 导入**：从本模块导出的 ZIP 恢复卡面配置、源图、贴纸与自定义字体。
- **自动底图**：预览处于「钱包当前卡面」占位状态时，添加元素会自动把当前卡面落为底图。
- **滑杆点击定位**：点击轨道即可跳到对应数值（保留拖动）。
- **真实震动**：Honor 系统忽略第三方 HapticFeedback 常量，改用系统 Vibrator（EFFECT_TICK）。

### 修复
- 移除编辑器右上角多余的导出图标（导出入口保留在图片页）。
- 吸附力度更轻：阈值 1.2%、拖动牵引约 20%、松手 0.5% 内精确落位。
- 层级方向修正：列表靠上 = 渲染最上层，重叠点击优先选中顶层。
- 字体弹窗改为可滚动列表，高度约屏高 48.7%。
- 描边保留填充并支持彩色轮廓。
- 页面/标签切换改为纯淡入，窗口背景主题化，消除闪白。
- 选中态隔离，切换元素不再整页重组。

## [0.2.1] - 2026-11-10

### 修复
- 自定义字体导入上限提升至 32 MiB，并给出明确失败原因。
- HEX 颜色输入支持全角字符归一化。

## [0.2.0] - 2026-11-08

### 新增
- 文字样式：粗细（100–900）、斜体、下划线、发光、描边、字体选择。
- 元素吸附（可开关）、图片水平/垂直翻转。
- 页面与标签切换动画。
- 文字/图片贴纸透明度、旋转。

## [0.1.0] - 2026-11-05

### 新增
- 首个可用版本：荣耀钱包卡面替换（显示层 hook）、图片导入、文字/图片贴纸、Miuix 编辑面板、
  卡面预览与实时保存。

[Unreleased]: https://github.com/sofa7320/Honor-Cards-Personality/compare/v0.2.27...HEAD
[0.2.27]: https://github.com/sofa7320/Honor-Cards-Personality/compare/v0.2.25...v0.2.27
[0.2.25]: https://github.com/sofa7320/Honor-Cards-Personality/compare/v0.2.24...v0.2.25
[0.2.24]: https://github.com/sofa7320/Honor-Cards-Personality/compare/v0.2.23...v0.2.24
[0.2.23]: https://github.com/sofa7320/Honor-Cards-Personality/compare/v0.2.22...v0.2.23
[0.2.22]: https://github.com/sofa7320/Honor-Cards-Personality/compare/v0.2.21...v0.2.22
[0.2.21]: https://github.com/sofa7320/Honor-Cards-Personality/compare/v0.2.18...v0.2.21
[0.2.18]: https://github.com/sofa7320/Honor-Cards-Personality/compare/v0.2.17...v0.2.18
[0.2.17]: https://github.com/sofa7320/Honor-Cards-Personality/compare/v0.2.16...v0.2.17
[0.2.16]: https://github.com/sofa7320/Honor-Cards-Personality/compare/v0.2.15...v0.2.16
[0.2.15]: https://github.com/sofa7320/Honor-Cards-Personality/compare/v0.2.14...v0.2.15
[0.2.14]: https://github.com/sofa7320/Honor-Cards-Personality/compare/v0.2.13...v0.2.14
[0.2.13]: https://github.com/sofa7320/Honor-Cards-Personality/compare/v0.2.12...v0.2.13
[0.2.12]: https://github.com/sofa7320/Honor-Cards-Personality/compare/v0.2.11...v0.2.12
[0.2.11]: https://github.com/sofa7320/Honor-Cards-Personality/compare/v0.2.10...v0.2.11
[0.2.10]: https://github.com/sofa7320/Honor-Cards-Personality/compare/v0.2.9...v0.2.10
[0.2.9]: https://github.com/sofa7320/Honor-Cards-Personality/compare/v0.2.8...v0.2.9
[0.2.8]: https://github.com/sofa7320/Honor-Cards-Personality/compare/v0.2.7...v0.2.8
[0.2.7]: https://github.com/sofa7320/Honor-Cards-Personality/compare/v0.2.6...v0.2.7
[0.2.6]: https://github.com/sofa7320/Honor-Cards-Personality/compare/v0.2.5...v0.2.6
[0.2.5]: https://github.com/sofa7320/Honor-Cards-Personality/compare/v0.2.4...v0.2.5
[0.2.4]: https://github.com/sofa7320/Honor-Cards-Personality/compare/v0.2.3...v0.2.4
[0.2.3]: https://github.com/sofa7320/Honor-Cards-Personality/compare/v0.2.2...v0.2.3
[0.2.2]: https://github.com/sofa7320/Honor-Cards-Personality/compare/v0.2.1...v0.2.2
[0.2.1]: https://github.com/sofa7320/Honor-Cards-Personality/compare/v0.2.0...v0.2.1
[0.2.0]: https://github.com/sofa7320/Honor-Cards-Personality/compare/v0.1.0...v0.2.0
