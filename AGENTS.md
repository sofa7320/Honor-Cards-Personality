# 药做卡面开发规范

本文件面向在本仓库工作的 AI 编程助手与贡献者，约定构建、架构边界、代码规范、验证与交付流程。
**若本文件与代码 / 构建脚本 / CI 冲突，以代码和 CI 为准，并请同步修正本文件。**

## 1. 项目概览

- **是什么**：单 APK 的 LSPosed 模块 + 应用内 Compose 编辑面板，用于替换手机钱包里的卡片卡面。
- **包名 / 命名空间**：`io.github.ohmynfccard`（hook 入口 `java_init.list`、Provider authority `io.github.ohmynfccard.face`、配置广播 action 等均绑定该包名，改名需同步迁移）。
- **支持的受支持钱包**（`hook/Wallets.kt`、`data/WalletScope.kt`）：
  - 荣耀钱包 `com.hihonor.wallet` —— 走只读 ContentProvider（`FaceProvider` + `ProviderClient`）。
  - OPPO / 一加 / 真我系 `com.finshell.wallet` 及同族候选包 —— 走本机回环 Socket 桥（`PanelBridgeServer`，`127.0.0.1:47131..47135`）。
  - 小米智能卡 `com.miui.tsmclient` —— 同样走回环桥。
- **许可证**：GPL-3.0；第三方组件声明见 `NOTICE.md`，提交贡献即默认以同一许可证发布。

## 2. 构建与测试

工具链以 `build.gradle.kts`、`app/build.gradle.kts`、`.github/workflows/build.yml` 为准：
Gradle 9.9.3、JDK 21、AGP 9.5.3、Kotlin 2.5.0、compileSdk 37.2 / targetSdk 36 / minSdk 28、Build-Tools 37.0.0。

- 构建统一走脚本（仓库**不带 Gradle Wrapper**，需本机安装对应版本 `gradle`，并配置 `JAVA_HOME` / `ANDROID_HOME`）：
  - Linux/macOS：`bash scripts/build.sh`（默认 `:app:assembleDebug`；可传任务串，如 `bash scripts/build.sh "clean :app:assembleDebug"`）
  - Windows：`pwsh -File scripts/build.ps1`（默认同上，`-Tasks ":app:testDebugUnitTest"` 可执行其他任务）
- 常用 Gradle 任务：
  - `gradle :app:assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk`
  - `gradle :app:testDebugUnitTest` → 运行 `app/src/test` 下的纯 JVM 单元测试（改数据层 / 解析 / 策略 / 渲染纯逻辑时必须跑，并为新逻辑补测）
  - `gradle :app:assembleRelease` → `app/build/outputs/apk/release/app-release.apk`
- 没有 instrumentation 测试；涉及 hook / 真机行为的改动按第 6 节做设备验证，无设备时**如实说明未做设备验证**，不要声称已验证。
- Lint 被配置为不阻断构建（`abortOnError = false`），不能以构建通过代替代码审查与单测。

## 3. 目录结构与职责

```
app/src/main/java/io/github/ohmynfccard/
├─ hook/                     # 运行在钱包进程内的 hook（仅 api-102）
│  ├─ api/HookApi.kt         # 基于 libxposed API 102 的内部 hook 封装（HookBridge/HookHelpers 等）
│  ├─ honor/                 # 荣耀引擎：FaceHookEngine、HonorClassDiscovery、FaceEnforcer
│  ├─ oppo/                  # 欧加系引擎：FaceHookEngine（OppoFaceHookEngine 门面）、HookState、ModelObserver、CardRemovalHook、WidgetHook、FaceCaptureHook 等
│  │  └─ bridge/             # 欧加系回环 IPC：Bridge（OppoBridge 门面）、BridgeState、BridgeClient、BridgeCommands、FaceStore、FaceServer
│  ├─ xiaomi/                # 小米引擎：XiaomiFaceHookEngine、XiaomiBridge、DexClassIndex 等
│  ├─ balance/               # 钱包侧余额提取器：WalletBalanceExtractor + WalletBalanceExtractors 注册表
│  ├─ WalletFaceEngine.kt    # 各钱包引擎统一契约
│  ├─ XposedEntry.kt      # 模块入口；XposedDispatch.kt 按包名分发到引擎
│  ├─ BridgeCodec.kt         # 回环桥 Base64（NO_WRAP）编解码（Oppo/Xiaomi/Panel/Provider 共用）
│  ├─ Wallets.kt / CardIdentity.kt / FaceCapture.kt / FaceImageLoader.kt
│  └─ ProviderClient.kt / HLog.kt / HookSupport.kt
├─ OhMyNfcCardApplication.kt # Application 入口：注册 libxposed XposedService 监听（模块激活状态权威来源）
├─ data/                     # 配置模型（JSON）、持久化、Provider 契约、桥接服务
│  ├─ CardModels.kt / CardBalance.kt / WalletScope.kt / FaceRepository.kt（Facade）
│  ├─ CardAssetStore.kt / CardArchiveManager.kt / EngineProcessStore.kt / AtomicFiles.kt
│  ├─ OpLog.kt / BuiltinTransitPresets.kt / StickerPresetStore.kt / bridge/
├─ ui/                       # Compose 编辑面板
│  ├─ miuix/                 # Miuix 风格页面（Home/About/ThemeSettings/OpenSource/InjectionStatus/MainShell）
│  │  └─ MiuixSubpageScaffold.kt # Miuix 双主题子页骨架（顶栏返回/backdrop/滚动条/LazyColumn）
│  ├─ coui/                  # COUI 风格页面（与 miuix 对称）
│  │  ├─ CouiSubpageScaffold.kt  # COUI 子页骨架（LargeTopAppBar/返回/overscroll LazyColumn）
│  │  ├─ CouiControls.kt         # CouiTopBarIconButton、couiItemPadding、开关/菜单/箭头行、CouiTrailingArrow
│  │  ├─ CouiSheets.kt           # CouiMaterialBottomSheet、CouiMaterialDialog
│  │  └─ CouiPullToRefresh.kt    # CouiPullToRefreshBox
│  ├─ balance/               # UI 侧余额展示 adapter（CardBalanceAdapter / balanceDisplayText）
│  ├─ components/            # 共用组件（预览、编辑器 UI、弹窗、预设面板、特效等）
│  │  ├─ Expandable.kt       # 多键折叠状态 rememberExpandSetState 与折叠转场
│  │  └─ MiuixChrome.kt      # MiuixChevron、MiuixSettingsGroup
│  ├─ theme/AppTheme.kt      # 双主题与外观
│  ├─ theme/UiScale.kt       # 缩放档位/吸附/百分比与预设文案（双主题主题设置共用）
│  ├─ util/                  # EditorPrefs、诊断导出、缩略图/图片加载、XposedService 状态观察等
│  ├─ editor/                # 卡面编辑器（包 io.github.ohmynfccard.ui.editor）
│  │  ├─ EditorScreen.kt         # 入口：状态组装 + 预览/工作台/弹层挂载
│  │  ├─ EditorModels.kt         # EditorTarget、ColorPickerRequest、EditorConsolePage
│  │  ├─ EditorLogic.kt          # 颜色编解码、Sticker 列表 update/move、命名/字体摘要（纯函数）
│  │  ├─ EditorState.kt          # EditorSessionState / EditorOverlayState / EditorPresetState
│  │  ├─ EditorActions.kt        # 保存/导入导出/预设 CRUD/底图获取副作用与 picker 注册
│  │  ├─ EditorPreview.kt        # PreviewWithSelection、EditorPreviewHeader
│  │  ├─ EditorWorkbench.kt      # CanvasQuickBar、EditorModeTabStrip、EditorConsoleBody、EditorWorkbenchHost
│  │  ├─ EditorTabs.kt           # 底图/贴纸/组件/输出四个工作台 Tab
│  │  ├─ EditorStickerStudio.kt  # 贴纸编辑面板与变换卡
│  │  ├─ EditorOverlays.kt       # 退出/恢复/预设确认弹窗与字体/颜色/图层/预设弹层宿主
│  │  ├─ EditorBottomSheets.kt   # 字体/颜色/图层/重命名/新增文字等弹层实现
│  │  └─ EditorRows.kt           # StickerRow、缩略图、色板、字体行、LabeledSlider
│  ├─ EditorTargets.kt       # EditorTarget 工厂（卡片/按类型/示例）
│  ├─ ExternalLinks.kt       # Context.openExternalUrl 外链打开
│  ├─ AppRoot.kt / HomeDataController.kt / 共享 UI 文件
│  └─ CardListShared.kt / AboutShared.kt / OpenSourceShared.kt / SharedThumbnails.kt / InjectionStatusShared.kt / LogExportShared.kt
├─ FaceRenderer.kt           # 卡面合成（预览 / 导出 / 钱包共用渲染管线）
├─ ImageProcessing.kt        # Lanczos3、背景模糊、缩放缓存等图像算法
├─ FaceProvider.kt           # 只读 ContentProvider（authority: io.github.ohmynfccard.face）
├─ MainActivity.kt / SubpageActivities.kt
app/src/main/resources/META-INF/xposed/   # API 102 模块元数据（module.prop / java_init.list / scope.list）
app/src/main/assets/transit_logos/        # 交通联合贴纸预设官方标志
app/src/test/                             # JVM 单元测试
```

- 新增钱包适配：在 `hook/<wallet>/` 新建引擎并实现 `WalletFaceEngine` → 在 `Wallets.kt` 注册候选包与 kind → 在 `XposedDispatch.kt` 注册表登记 → 在 `WalletScope.kt` 处理存储键 / 渲染几何归属 → 同步 `AndroidManifest.xml` 的 `<queries>`、`META-INF/xposed/scope.list`、`ui/WalletCatalog.kt`。
- 新增钱包余额支持（统一 adapter 分层，不侵入 UI 与底层）：
  1. 在 `hook/balance/WalletBalanceExtractor.kt` 实现 `WalletBalanceExtractor` 并在 `WalletBalanceExtractors` 注册（按 `Wallets.KIND_*`）；提取器只返回规范化 `CardBalance`，不格式化展示文案。
  2. 在 `ui/balance/CardBalanceAdapter.kt` 的 `CardBalanceAdapters` 登记对应展示 adapter；默认复用 `NormalizedCardBalanceAdapter`（读取 `CardInfo.balance` 并输出「当前余额：X 元」），确有特殊币种 / 文案再单独实现。
  3. 引擎上报时把 `CardBalance.toJson()` 写入 `balance` 字段；`CardInfo.balance: CardBalance?` 经 `FaceRepository.reportCards` 合并（新上报缺失时保留旧值）。
  4. 首页列表（Miuix / COUI）只调用 `CardInfo.balanceDisplayText()`，不直接读 `card.balance`、不自行拼接金额；无余额时回退显示卡片类型，不再显示 `lastSeen` 日期。
- 余额数据契约：`data/CardBalance.kt` 的 `CardBalance(amountCents: Long, currencyCode = "CNY")` 以「分」保存，JSON 结构为 `{"amountCents":1000,"currencyCode":"CNY"}`；**不兼容**旧的纯字符串 `balance`（旧字符串会被 `fromJson` 忽略，金额非正或结构不合法返回 null）。解析钱包侧金额时：`Number` 与无小数点的 `String` 按「分」，带小数点的 `String` 按「元」×100 转分。
- 业务逻辑优先放在 `data/`、`ui/`、`FaceRenderer.kt`、`ImageProcessing.kt`；hook 层只做定位、捕获、替换与上报，不要把业务规则堆进 hook。

## 4. 硬性约束（违反即不可接受）

1. **版本策略**：`versionCode` 由 `app/build.gradle.kts` 自动取 Git 提交数（`git rev-list --count HEAD`）生成；`versionName` 语义化递增，由维护者在发布时更新。
2. **只做显示层替换**：禁止修改钱包 APK、数据目录中的业务数据、数据库、NFC/SE/支付数据或系统分区；OPPO / 小米路径仅允许在钱包自身私有目录下写入模块自己的缓存文件（见现有 `hook/oppo/bridge/` 的 `OppoBridge` / `FaceStore` 与 `XiaomiBridge` 约定）。不得改变支付、刷卡、乘车行为。
3. **Fail-open**：所有 hook、桥接、捕获、上报路径都必须 `try/catch` 兜底；任何异常只允许导致「不换卡面」，绝不能让钱包崩溃、卡死或 ANR。无配置 / 模块停用时必须严格 no-op，保留钱包原生卡面。
4. **线程与 ANR 安全**：禁止在钱包主线程做跨进程 IPC、Socket、磁盘 / 网络 IO 或图片编解码；`ProviderClient` 的缓存读取可在调用线程，强制刷新和 IPC 必须走内部工作线程；after-hook 中不得反射重入被 hook 的 getter（使用 `param.getResult()`、`CardIdentityExtractor(..., includeFaceUrl = false)`、ThreadLocal 重入保护）。渲染、压缩、桥接推送同样不得阻塞主线程。
5. **隐私与安全**：坚持本地处理，不上传任何用户数据；不引入带遥测 / 统计 / 广告的依赖；日志与 `OpLog` 中的卡号 identity、URL、token 必须掩码 / 脱敏；禁止提交真实用户数据、卡号、设备序列号、keystore、`local.properties`、`work/`、构建产物或未脱敏日志。
6. **模块形态**：纯 libxposed API 102 模块（入口 `XposedEntry`，元数据在 `META-INF/xposed/`）。从 Maven Central 解析 `io.github.libxposed:api:102.0.0`（仅 `compileOnly`，**不得打包进 APK**）；不要重新引入 legacy Xposed 依赖或 `assets/xposed_init`。`io.github.libxposed:service:102.0.0`（传递引入 `interface`）作为运行时依赖打包（合并出 `io.github.libxposed.service.XposedProvider`，authority `<applicationId>.XposedService`），用于接收 LSPosed 下发的 `XposedService` binder，**不得移除**。**仓库内不提交任何二进制依赖（禁止 `app/libs` 存 jar/aar）**，新增依赖一律走 Maven 坐标并在 `gradle/libs.versions.toml` 管理。
7. **包可见性**：`AndroidManifest.xml` 中的 `<queries>` 是 targetSdk 36 下检测钱包与 Provider 通信的前提，禁止删除或改为 `QUERY_ALL_PACKAGES`。

## 5. 代码与架构规范

### 通用
- Kotlin；4 空格缩进；遵循 `kotlin.code.style=official`；避免与改动无关的大面积重排。
- 用户可见文案使用中文；新增依赖需说明必要性，优先复用现有 Miuix / COUI / Compose / kotlinx-serialization 能力。
- 不保留死代码、调试日志或临时的 `TODO` 交付物；注释说明「为什么」而非复述代码。

### Hook 层
- 混淆适配必须稳健：优先「类名别名 + 运行期参数 / 返回类型签名校验」，小米侧用纯 JVM `DexClassIndex` 发现类；类或方法缺失时**只记录一次**并跳过，不得让其余 hook 失败。
- 每个引擎保持 `install(classLoader, processName, walletPackage)` 签名，内部自行判断进程适用范围；所有 hook 安装失败都不影响钱包启动。
- `hook/oppo/` 已按职责拆分，新文件名不带 `Oppo` 前缀（对外对象名保留 `OppoFaceHookEngine` / `OppoBridge`）；拆分文件注释使用中文，共享状态集中在 `HookState` / `BridgeState`。
- OPPO 回环 IPC 全部位于 `hook/oppo/bridge/`：`OppoBridge` 回连面板客户端（47131..47135），`FaceServer` 为钱包监听面板的本地服务端（47121..47123），`FaceStore` 负责 faces/originals/config 与 URL 映射，`BridgeClient` / `BridgeCommands` / `BridgeState` 负责传输、下行命令与共享状态。必须保持协议/端口、本地存储目录与文件名、`sendLine` 共享锁、待发队列顺序与日志事件字符串不变；根包 hook 只通过 `OppoBridge` 门面访问，`FaceServer` 直接使用 `BridgeState` 扩展，不反向依赖门面。
- OPPO 卡片全量快照协议：hook 侧 `sendAllDetected()` 在保留逐张 `CARD` 帧兼容旧面板的同时发送 `CARDS_FULL\t<wallet>\t<json>`；面板端 `CARDS_FULL` 走 `FaceRepository.reportCards(..., replaceWallet=)` 按该钱包替换卡片集合，删除本次未出现的旧卡（仅同钱包，`CARDS` / `CARD` 仍为增量合并）。`HookState.cardsSnapshotReady` 未就绪时禁止发送 `CARDS_FULL`，避免新进程空快照误清空面板。
- 钱包端缓存为准的恢复：模块卸载会清掉 `<filesDir>/config.json`、`exports/`、`images/`，但钱包私有目录仍保留 `files/ohmynfccard/config.json` 与 `faces/`。面板在 `HELLO` 时若该钱包尚无自定义配置会下发 `REQ_WALLET_STATE`；钱包回传 `WALLET_CONFIG\t<wallet>\t<json>`、逐张 `WALLET_FACE\t<wallet>\t<fileKey>\t<version>\t<base64>` 与 `WALLET_STATE_END\t<wallet>`。面板收齐后调用 `FaceRepository.restoreFromWalletState` 只恢复该钱包前缀的条目：写入 `exports/<sha256(fileKey)>.jpg`，若原始素材路径已丢失则把恢复卡面写入 `images/restored_<hash>.jpg` 作为平铺底图并清空贴纸/复位变换，再合并进模块 `config.json`，完成后发送 `ACTION_WALLET_RESTORED` 本地广播让首页刷新。仅在模块缺少该钱包自定义配置时生效，不得覆盖模块内已有修改。
- OPPO 卡包移除：钱包“卡包”移除条目只改服务端/前端列表，不删除本地 `NFC_CARD` 缓存行且不再调用模型 getter；`CardRemovalHook.kt` 按参数签名 Hook `QcpBaseRepo` 的 `C(opt, bizId, name)`，仅当 `opt=="DEL"` 时调用 `removeDetectedByIdentity(bizId)` 从 `detected` 剔除并立即重发全量快照；不要用名称猜测卡片身份。
- 不要恢复 OPPO Room DAO 回退 Hook（`DAO_FALLBACK` 已删除；5.53.0 上会触发钱包数据库初始化原生崩溃，卡片上报已由模型 getter 链路覆盖）。
- 替换卡面优先沿用钱包自己的 Glide 加载链路（本地 `file://` 或本地路径 + 现有映射表），避免破坏圆角 / 缩放 / 缓存；直接 `setImageBitmap` 仅作为兜底且按各钱包几何规范烘焙圆角。
- 元素隐藏仅限白名单内的信息类 view id，默认 KEEP；功能性按钮 / 支付码 / 乘车码 / 定位等**永不隐藏**；模块隐藏过的 view 必须可恢复。

### 数据层
- JSON 模型新增字段必须向后兼容（提供默认值）；配置键规则：荣耀沿用 legacy `<type>:<identity>`，其他钱包使用钱包作用域 `<package>|<type>:<identity>`；解析与写回统一走 `WalletScope`。
- 文件写入统一使用 `AtomicFiles`（临时文件 + rename，异常回滚），不要在各处手写 `.tmp` 重命名。
- 共享状态注意并发：必要的锁要分离（配置锁 / 报告锁 / 缩略图缓存），高频诊断写入走 `OpLog`（内存环形缓冲 + 合并落盘）；避免主线程磁盘 IO；`runCatching` 不要吞掉 `CancellationException`。
- 归档（ZIP 导出 / 导入）中的路径保持相对 `filesDir`，并保留路径穿越、条目数、体积上限校验与明确的中文错误提示。

### 渲染与 UI
- **所见即所得**：预览（`CardFacePreview`）、导出（PNG / ZIP / 钱包渲染）、预设缩略图必须共用 `FaceRenderer` 的同一套管线与参数；改动渲染规则时同步检查所有出口。
- 图层语义：贴纸列表 `index 0` 为**最上层**（预览与导出按逆序绘制），命中测试取最靠上的贴纸；图片贴纸特效（底发光 / 描边）基于透明轮廓，与文字特效一样需预览 / 导出 / 缩略图一致。
- 输出几何按钱包区分（`FaceGeometry.specFor(walletPackage)`），不要硬编码单一比例。
- 双主题对等：任何用户可见的页面 / 功能 / 修复都需同时覆盖 `ui/miuix/` 与 `ui/coui/`，共享逻辑抽到共享层（`CardListShared.kt`、`OpenSourceShared.kt`、`SharedThumbnails.kt`、`HomeDataController.kt` 等），避免双份复制。
- 缩略图（`SharedThumbnails.kt` 的 `CardFaceRowThumbnail` / `TypeDefaultThumbnail`）在 `produceState` 初始化时必须从 `ThumbnailBitmapCache` 同步取上次解码结果，避免切换 Tab / 从关于页返回时页面重建导致先闪默认图标再加载；缓存键需包含配置版本、`refreshToken`、`lastSeen`、`faceUrl` 与目标像素，保证编辑或刷新后自然失效。
- UI 使用 Miuix（`0.9.5-rc06` 系列）与 COUI-Kit（`17.0.1`）组件与设计语言；交互改动需兼顾亮 / 暗主题与常见分辨率（如 1280×2800），避免首帧闪白、重组抖动与主线程 IO。

### 共享层复用（优先复用现有实现，不要重复手写）

- **子页 Activity**：主题设置、开源支持、注入状态统一继承 `DualThemeSubpageActivity`（`SubpageActivities.kt`），只需实现 `MiuixContent` / `CouiContent`；窗口背景、edge-to-edge、`SubpageHost` 与预测性返回由基类处理。`EditorActivity` 因需解析 Intent 与脏退出确认保持独立。
- **子页跳转**：`AppRoot.kt` 统一用 `Context.launchSubpage(Class<*>)`（自动 `FLAG_ACTIVITY_SINGLE_TOP`）；编辑器用 `EditorActivity.createIntent(...)`。
- **双主题子页骨架**：Miuix 用 `MiuixSubpageScaffold`（含 `MiuixSubpageState`、自适应顶栏返回、backdrop、滚动条、`LazyColumn` 与 overlay 插槽），COUI 用 `CouiSubpageScaffold`；新子页直接复用，不再自建 Scaffold。
- **COUI 共用控件**：按文件分类放置——`CouiControls.kt` 放行内边距 `couiItemPadding`、顶栏按钮、开关/菜单/箭头行与 `CouiTrailingArrow`；`CouiSheets.kt` 放 `CouiMaterialBottomSheet` / `CouiMaterialDialog`；`CouiPullToRefresh.kt` 放 `CouiPullToRefreshBox`。不要重新引入混合大文件（旧 `CouiShared.kt` 已拆分为上述三个文件）。
- **Miuix 共用控件**：`MiuixChrome.kt` 提供 `MiuixChevron` 与 `MiuixSettingsGroup`；COUI 箭头用 `CouiTrailingArrow`。
- **首页 / 列表共享**：`EditorTarget` 构造统一走 `ui/EditorTargets.kt`（`CardInfo.toEditorTarget` / `typeDefaultEditorTarget` / `sampleEditorTarget`）；分组、空态文案与激活状态判定走 `ui/CardListShared.kt`（`groupCardsForDisplay` / `homeEmptyStateCopy` / `homeActivationState`），两端不各写一份；首页顶部状态卡统一用 `ui/components/HomeStatusCard.kt`（Miuix 卡片样式），COUI 首页复用时需在本地包一层与 `CouiTheme.isDark` 对应的 `MiuixTheme(colors = lightColorScheme()/darkColorScheme())`。
- **注入状态页**：进程摘要/证据行用 `InjectionStatusShared.kt`；折叠状态与转场用 `Expandable.kt`（`rememberExpandSetState`、`collapseEnterTransition` / `collapseExitTransition`）。箭头表现保持现状：Miuix 用 `CollapseList` 并 `scale(1f, -1f)` 上下翻转，COUI 用 `CouiIcons.Filled.Next` 旋转 90°。
- **主题设置缩放**：档位、吸附、百分比/预设文案与选中判断统一用 `ui/theme/UiScale.kt`。
- **外链**：统一用 `Context.openExternalUrl(url)`（`ui/ExternalLinks.kt`）；`AboutShared.openExternalUrl` 仅作委托。
- **诊断导出（导出日志）**：统一用 `ui/LogExportShared.kt` 的 `rememberLogExportController(ctx)` 与 `LogExportDialog(controller)`；点击「导出日志」先弹出 dialog，由用户选择「保存日志」（SAF `CreateDocument`，`DiagnosticExporter.saveToUri`）或「分享日志」（缓存文件 + `FileProvider` + `ACTION_SEND`，`DiagnosticExporter.share`）。分享依赖 `AndroidManifest.xml` 中 `${applicationId}.fileprovider` 与 `res/xml/file_paths.xml`，不要改回直接写 Downloads 或另起导出流程。
- **哈希与编解码**：SHA-256 统一用 `Hashing.sha256Hex`（Bridge / Engine 保留原 `try/catch` 回退 `Integer.toHexString(text.hashCode())` 语义）；回环桥 Base64 统一用 `hook/BridgeCodec.kt`（`encode` / `decode`，`NO_WRAP`）。
- **编辑器（`ui/editor/`）**：`EditorTarget` 与编辑器专属模型放 `EditorModels.kt`，不要搬回 `ui` 根包；纯计算放 `EditorLogic.kt` 并可单测。`EditorScreen` 只负责组装 `EditorSessionState` / `EditorOverlayState` / `EditorPresetState` 并挂载 `EditorPreviewHeader`、`EditorWorkbenchHost`、`EditorOverlaysHost`；状态必须随 `remember(target.key)` 重建。保存、图片/字体导入、ZIP/预设导入导出、底图获取等 IO 一律走 `EditorActions` / `EditorOriginalFaceEffects`，不要塞回 Composable；新增弹层挂到 `EditorOverlaysHost`，并保留 `retained*` 字段保证退出动画期间内容不消失。

### 诊断与日志
- 日志 tag 使用 `OH_MY_NFC_CARD`（`HLog`）；诊断事件通过 `OpLog.record` 写入，保持 `时间|来源|操作|详情` 格式，内容必须脱敏。
- 模块版本上报与 `BuildConfig.VERSION_NAME` 保持一致。
- 模块激活状态统一以 `OhMyNfcCardApplication.xposedService != null` 为准（LSPosed 通过 `XposedProvider` 下发 binder；`onServiceBind` / `onServiceDied` 驱动 UI，Compose 用 `rememberXposedService()` 观察）。不要用本应用 `FaceProvider` 的 `CALL_PING` 判断激活——该 Provider 与本应用同进程，即使模块从未注入钱包也会返回成功；Hook 是否真正上报由报告状态 / 钱包桥接心跳另行判断。

## 6. 验证要求

- 提交前至少：`gradle :app:assembleDebug` 构建成功；涉及数据 / 解析 / 策略 / 纯渲染逻辑时 `gradle :app:testDebugUnitTest` 全部通过（为新增纯逻辑补充单测）。
- 涉及 hook / Provider / 桥接的改动，有设备时至少验证：
  1. 有配置与无配置两种状态均正常，钱包冷启动 ≥ 2 次无 ANR / FATAL；
  2. 保存后目标页面生效，停用模块后与钱包原生卡面一致；
  3. 新装面板后需先打开一次面板（否则 Provider / 桥接未就绪，钱包端只能走本地缓存）。
- 没有对应钱包真机（如 OPPO / 小米）时只能做静态 / 单测验证，必须在交付说明中写明「未做设备验证」及原因。
- 涉及新增卡类型或钱包版本适配时，记录钱包版本号、关键日志与验证证据。

## 7. 提交与发布

- 提交信息遵循 Conventional Commits（`feat:` / `fix:` / `refactor:` / `perf:` / `chore:`），一次提交只做一件事，说明「为什么」。
- 代码通过 **Pull Request** 合并到 `main`，**不要直接推送 `main`**；PR 描述写清改动、动机、测试方式（设备 / 系统 / 钱包版本）与截图或日志证据。
- 不要提交：`build/`、APK、签名文件（`*.keystore` / `*.jks`）、`local.properties`、`work/`、`.idea/`、个人 Agent 配置目录（`.workbuddy/` 等已在 `.gitignore` 忽略，不要强制加入）。
- 每次版本发布时：更新 `CHANGELOG.md`（Keep a Changelog 风格，按「新增 / 修复 / 优化」分类，当前处于 0.3.0 预发布系列时遵守文件头部的汇总约定）→ 更新 `app/build.gradle.kts` 的 `versionName`（`versionCode` 自动跟随 Git 提交数）→ 由维护者打 tag `vX.Y.Z` 触发 CI 生成 **Pre-release**。非维护者不要自行打 tag 或发布。

## 8. 文档地图与已知提示

- `README.md`、`CONTRIBUTING.md` 部分环境 / 版本信息可能滞后，**以构建文件、CI 和本文件为准**；修改它们时顺手保持与现状一致。
- 已知行为提示（不是 bug，改动前先理解）：
  - 荣耀路径的 `FaceProvider` 是 `exported` 只读 Provider，工具类 / 配置版本变更依赖 `?v=<version>` 做缓存失效（`?v=` 参数不要随意去掉）。
  - OPPO / 小米使用 `PanelBridgeServer` 回环桥推送 `CONFIG` / `PUT` / `DEL`，重连时依赖 `bridge_snapshot.json` 重发全量快照；改协议时面板端与钱包端（`hook/oppo/bridge/` 的 `OppoBridge` / `FaceServer` 与 `XiaomiBridge`）必须同步修改并兼容旧端。OPPO 上行全量卡片快照为 `CARDS_FULL\t<wallet>\t<json>`（替换语义，旧面板会忽略该帧；`CARDS` / `CARD` 仍为增量合并）。钱包端缓存恢复依赖面板 `REQ_WALLET_STATE` 与钱包 `WALLET_CONFIG` / `WALLET_FACE` / `WALLET_STATE_END` 帧（OPPO 与小米桥均实现），面板仅在模块缺少该钱包自定义配置时请求，旧钱包端会忽略该请求。钱包侧 `FaceServer` 另走 `URLS` / `PUT` / `DEL` / `CLEAR` / `PING` 请求响应协议（47121..47123），命令字与 `END` / `OK` / `PONG` / `ERR` 响应保持兼容。
  - 钱包原生元素只支持「保持原样 / 隐藏」，不支持移动重排；OPPO EID、桌面小组件等明确排除的界面保持钱包原样。
  - 模块版本上报统一读取 `BuildConfig.VERSION_NAME`（OPPO / 小米 / 荣耀 hook 均无独立硬编码常量），发布时只需更新 `app/build.gradle.kts` 的 `versionName`。
