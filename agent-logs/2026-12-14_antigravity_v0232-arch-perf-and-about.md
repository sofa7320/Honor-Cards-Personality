# 2026-12-14 Antigravity 工作记录：v0.2.32 软件架构与后端优化、关于页作者卡片与荣耀钱包 11.0.4.300 同步

## 1. 智能体身份
- **智能体**：Antigravity
- **角色**：软件架构重构与后端性能优化、Miuix/COUI 双主题一致性维护、单测建设、荣耀真机验收与 PR / Pre-release 发布

## 2. 工作时间
- **起止时间**：2026-12-14 23:22 – 23:55（Asia/Shanghai）

## 3. 当前状态
- **已完成**：
  - 任务开始前已同步 `agent-logs`（完整保留 DSH-Lead 小米 r2/r3/r4 适配代码与 26 项单测）；
  - 完成全部架构与后端优化、关于页两项功能改动及 `versionName = 0.2.32`（`versionCode = 1`）；
  - 全量 clean 构建 + **34/34** 单元测试通过（既有 26 项 + 新增 8 项）；
  - 荣耀 Magic 7 Pro 实机双主题验证通过（0 崩溃）；
  - 已同步仓库、更新 `CHANGELOG.md`（含 `0.2.6–0.2.32` 汇总）、提交 Pull Request（不直接合入 `main`）并发布 `v0.2.32` GitHub Pre-release。

## 4. 具体完成内容与改动文件清单

### （1）软件架构与后端深度优化
1. **公共原子文件工具（[AtomicFiles.kt](../app/src/main/java/com/cardpersonality/honor/data/AtomicFiles.kt)）**：
   - 统一 `FaceRepository`、`FaceProvider`、`PanelBridgeServer`、`OpLog`、`CardAssetStore`、`FaceImageLoader` 原本分散在 6 处的 `.tmp + renameTo` 逻辑；
   - 每次写入使用线程 ID + 原子递增序列的独立临时文件，彻底消除并发写入对共享 `.tmp` 文件的互相覆盖风险，失败自动清理临时文件并保留原内容。
2. **跨通道进程心跳单一事实源（[EngineProcessStore.kt](../app/src/main/java/com/cardpersonality/honor/data/EngineProcessStore.kt)）**：
   - 统一 `FaceProvider` 与 `PanelBridgeServer` 对 `oppo_engine_processes.json` / `oppo_engine.json` 的并发读写；
   - 增加基于 `(lastModified, length)` 校验的内存缓存与专用锁，并统一按 `walletKind` / `walletPackage` 归类 `xiaomi` / `oppo` / `hook` 日志来源。
3. **诊断日志 `OpLog` 线程安全与内存环形缓冲（[OpLog.kt](../app/src/main/java/com/cardpersonality/honor/data/OpLog.kt)）**：
   - 将非线程安全的 `SimpleDateFormat` 替换为不可变 `java.time.format.DateTimeFormatter`（API 28+）；
   - 重构为内存 `ArrayDeque`（上限 300 条）环形缓冲 + 150ms 合并防抖后台守护线程落盘，彻底消除每次 `record()` 同步全量读盘 + 原子写盘的 I/O 放大；`read()` / `report()` 直接读取实时内存态并提供 `flushSync()`；`maskUrl` 改为纯 JVM 解析以支持含中文路径 URL。
4. **Loopback 桥接服务并发与生命周期修复（[PanelBridgeServer.kt](../app/src/main/java/com/cardpersonality/honor/data/bridge/PanelBridgeServer.kt)）**：
   - 将单线程 `rxExecutor` 升级为 `newCachedThreadPool` 守护线程池，彻底修复多钱包进程（主进程 / `:nfc` / `:remote`）同时连接时后续连接永久排队饥饿的并发缺陷；
   - 修复 `HELLO` 响应（`pushSnapshotTo` 与 `REQ_CARDS`）错误发往 `clients.lastOrNull()` 的问题，改为精准投递至发送方 `Client`；
   - 将全局 `synchronized(this)` 拆分为每连接独立 `client.writeLock`；
   - 为 `bridge_snapshot.json` 增加内存缓存，并在 `pushFaceDelete` 时同步移除快照中的已删卡面，防止钱包重连时旧卡面复活；
   - 补齐 `ORIGINAL_INVALID` / `original-saved` / `refresh-original` 等日志的 `OpLog.maskKey` 脱敏及原图缓存清理。
5. **`FaceRepository` 领域模块化、细粒度锁与 `report.json` 缓存（[FaceRepository.kt](../app/src/main/java/com/cardpersonality/honor/data/FaceRepository.kt)、[CardAssetStore.kt](../app/src/main/java/com/cardpersonality/honor/data/CardAssetStore.kt)、[CardArchiveManager.kt](../app/src/main/java/com/cardpersonality/honor/data/CardArchiveManager.kt)）**：
   - 将原本 1,417 行的单体 `FaceRepository` 按职责拆分为配置/上报核心（`FaceRepository`）、媒体/字体/原图快照管理（`CardAssetStore`）与 ZIP/PNG 归档导入导出（`CardArchiveManager`），同时 100% 保留原有公开 Facade 签名；
   - 为 `report.json` 新增 `(lastModified, length)` 校验的 `ReportSnapshot` 内存缓存（`cards` / `reportUpdatedAt` / `reportJson` 共享单次解析）；强化 `config.json` 缓存为 mtime+length 双校验；
   - 拆分 `storeLock` 与 `reportLock`，将耗时的 `renderExport` 与 `pushToWalletBridge` 移出 `storeLock`（避免保存高分辨率卡面时阻塞钱包侧 ContentProvider IPC），移除 `pushToWalletBridge` 对 `configJson` 的冗余二次解析与 `refreshOriginalSnapshots` 的 5 次重复广播；
   - 在 `renderExport` / `clearCard` / `FaceProvider.putSaveOriginalFace` 时精准调用 `FaceImageLoader.evict()`。
6. **渲染与图像处理管线并发安全与提速（[FaceRenderer.kt](../app/src/main/java/com/cardpersonality/honor/FaceRenderer.kt)、[ImageProcessing.kt](../app/src/main/java/com/cardpersonality/honor/ImageProcessing.kt)）**：
   - 拆分 `Lanczos3` / `BackgroundBlur` / `ScaledFaceCache` 至独立 `ImageProcessing.kt`；
   - 修复 `FaceTypefaces.cache` 未同步 `HashMap` 竞态（改 `ConcurrentHashMap`）、`drawBackgroundLayer` 共享可变 `bgPaint.shader` 竞态及 `drawImageSticker` 临时缩放 `Bitmap` 未回收泄露；
   - 优化 `adaptiveExportSize` 为仅解码图片头 `inJustDecodeBounds = true`（零整图内存解码）；
   - 优化 `Lanczos3.convolve` 滑动窗口逐行清理为零分配迭代器，优化 `BackgroundBlur` 内层循环为预计算整数除法 LUT（保持位级精确结果同时消除数百万次整数除法）；
   - 升级 `FaceImageLoader` 为按文件 `fileStamp` 校验的新鲜度缓存 + `AtomicFiles` 原子写 WebP 缩略图（API 30+ `WEBP_LOSSY`）。
7. **双主题共享首页数据控制器 & 关于页公共模块（[HomeDataController.kt](../app/src/main/java/com/cardpersonality/honor/ui/HomeDataController.kt)、[AboutShared.kt](../app/src/main/java/com/cardpersonality/honor/ui/AboutShared.kt)、[HomeScreen.kt](../app/src/main/java/com/cardpersonality/honor/ui/HomeScreen.kt)、[CouiHomeScreen.kt](../app/src/main/java/com/cardpersonality/honor/ui/coui/CouiHomeScreen.kt)）**：
   - 抽离 Miuix 与 COUI 首页重复的约 265 行状态管理与 IO 加载逻辑至 `HomeDataController`，合并为单次 `Dispatchers.IO` 加载并在后台预计算 `cardConfigs` / `typeConfigs`（彻底消除主线程 `FaceRepository` 磁盘读取，同时修复按类型默认卡面未传 `walletPackage` 的问题）；
   - 移除 `CardFaceRowThumbnail` / `TypeDefaultThumbnail` 每次刷新时误调 `FaceImageLoader.evict()` 的破坏性清缓存行为，使列表缩略图秒级命中内存/WebP 缓存无闪烁；
   - 修复协程取消时 `runCatching` 吞掉 `CancellationException` 导致偶现「刷新失败：The coroutine was canceled…」提示的问题。
8. **历史日志脱敏收尾（[OppoBridge.kt](../app/src/main/java/com/cardpersonality/honor/hook/oppo/OppoBridge.kt)、[FaceProvider.kt](../app/src/main/java/com/cardpersonality/honor/FaceProvider.kt)）**：
   - 按 DSH-Lead 交接项清理 `OppoBridge.kt` 中 `local-config-miss` / `replace-hit` / `replace-miss` / `put-ok` / `put-fail` / `del-ok` 残留的原始卡 ID 与 URL 前缀，统一走 `maskKeyForLog` / `maskUrlForLog`；`FaceProvider` 同步使用 `OpLog.maskKey`。

### （2）总览与关于页功能改动
1. **荣耀钱包支持版本号更新**：
   - [WalletCatalog.kt](../app/src/main/java/com/cardpersonality/honor/ui/WalletCatalog.kt)：`HONOR_SUPPORTED_VERSION` 由 `"11.0.3.305"` 更新为 `"11.0.4.300"`（Miuix 与 COUI 关于页同步展示）。
2. **关于页新增作者卡片（位于「主题设置」上方）**：
   - 新增 512×512 高清圆角裁剪头像资源 [author_sofa_avatar.jpg](../app/src/main/res/drawable-nodpi/author_sofa_avatar.jpg)；
   - 在 [AboutScreen.kt](../app/src/main/java/com/cardpersonality/honor/ui/AboutScreen.kt)（Miuix `AboutSectionCard` + `ArrowPreference`）与 [CouiAboutScreen.kt](../app/src/main/java/com/cardpersonality/honor/ui/coui/CouiAboutScreen.kt)（COUI `CouiGroup` + `couiButtonFeedback` 行）的「主题设置」上方新增作者卡片：名称 **SOFA沙发**、简介 **Ciallo～(∠・ω< )⌒☆**、点击跳转至 `https://github.com/sofa7320`。
3. **版本号更新**：
   - [app/build.gradle.kts](../app/build.gradle.kts)：`versionName = "0.2.32"`，`versionCode = 1` 保持不变。

### （3）新增纯 JVM 单元测试
- [AtomicFilesTest.kt](../app/src/test/java/com/cardpersonality/honor/data/AtomicFilesTest.kt)（3 项）：嵌套创建与覆写无残留、异常回滚保原值、4 线程并发 40 次原子写完整性。
- [OpLogTest.kt](../app/src/test/java/com/cardpersonality/honor/data/OpLogTest.kt)（3 项）：300 条环形上限与磁盘重水合、8 线程并发写入时间戳与分隔符健壮性、`maskKey` / `maskUrl`（含中文路径）脱敏校验。
- [BackgroundBlurTest.kt](../app/src/test/java/com/cardpersonality/honor/BackgroundBlurTest.kt)（2 项）：纯色图 LUT 三趟箱式模糊位级保真、中心脉冲对称扩散与 Alpha 通道保持。

## 5. 构建与设备验证结果
- **Clean 构建与全量单测**：
  - 命令：`powershell -ExecutionPolicy Bypass -File scripts/build.ps1 -Tasks ":app:clean :app:testDebugUnitTest :app:assembleDebug"`
  - 结果：**BUILD SUCCESSFUL**（`34/34` 单元测试全部通过：既有小米 26 项 + 新增后端 8 项，0 failures / 0 errors / 0 skipped）。
  - 冻结产物：`app/build/outputs/apk/debug/app-debug.apk`（`50,698,640` bytes，SHA-256 `7A0C959777F439E8353D48E2196602528E4734D68BD28DCE52918DFECEBB55DC`），副本保存至 `dist/CardPersonality-v0.2.32.apk` 与 `dist/药做卡面-v0.2.32.apk`。
- **荣耀 Magic 7 Pro 实机验证（`192.168.31.10:5555`）**：
  - 首轮实机截图捕捉到 `HomeDataController` 中 `runCatching` 误吞 `CancellationException` 弹出“刷新失败”提示，修复重编后冷启动首页、进出编辑页、切换 COUI 与 Miuix 关于页全部丝滑无误弹、无白屏、`AndroidRuntime:E` 0 崩溃；
  - Miuix 与 COUI 关于页均确认正确呈现 `版本 0.2.32 (1)`、位于「主题设置」上方的 `SOFA沙发` 头像卡片及 `荣耀钱包 11.0.4.300`。
  - 设备已恢复为默认「自动（Miuix）」风格，`/data/local/tmp` 临时截图已清理，未触碰 `/sdcard` 根目录。

## 6. 关键注意事项与交接备注
- `v0.2.32` 合并了自 `v0.2.31` 以来全部本地改动（COUI-Kit `17.0.1` 双主题、Miuix `0.9.5-rc06` Glass + 官方 `BgEffect` OS2/OS3 & 全屏开关、双主题动效模糊性能优化、DSH-Lead 小米 r2/r3/r4 适配与三侧诊断报告，以及本轮后端架构重构与关于页更新），通过独立分支 `feat/v0.2.32-arch-perf-and-about` 发起 Pull Request（未直接合入 `main`），并发布 `v0.2.32` Pre-release。
- 后续智能体修改配置、上报、进程心跳或日志时，请直接复用 `AtomicFiles`、`EngineProcessStore`、`FaceRepository.reportSnapshot`、`HomeDataController` 与 `AboutShared`，避免回退为各自重复手写文件 I/O。
