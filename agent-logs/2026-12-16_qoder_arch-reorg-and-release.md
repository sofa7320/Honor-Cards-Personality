# 2026-12-16 · Qoder · 架构重组（hook 三系分离 + UI miuix/coui 对称）+ release 交付

## 1. 智能体身份
- **名称**：Qoder（Qoder Desktop 主智能体）
- **角色**：架构重组 + 适度后端优化 + release 编译交付；前端视觉不改（仅包结构/共享层抽取）

## 2. 工作时间
- 开始：2026-12-16 00:50（Asia/Shanghai，约）
- 结束：2026-12-16 01:10

## 3. 当前状态
**已完成**。versionName `0.2.33` / versionCode `1` 未变；无 PR、无 gh Release。
范围按用户先前选定「重组 + 后端适度优化」+「荣耀实机回归」。OPPO 黑屏修复 r17h3 保留在内。

## 4. 改动清单

### 4.1 hook 三系分离
| 动作 | 文件 |
| --- | --- |
| 荣耀引擎入子包 | `hook/FaceHookEngine.kt` → `hook/honor/FaceHookEngine.kt`（package hook.honor，补共享 import） |
| 荣耀执行器入子包 | `hook/FaceEnforcer.kt` → `hook/honor/FaceEnforcer.kt` |
| 荣耀别名发现抽出 | `HookSupport.kt` 的 `findWalletMethod/findOnClassChain/WALLET_CLASS_ALIASES` → `hook/honor/HonorClassDiscovery.kt`；HookSupport 仅留共享 `hookLogged/safeAfter` |
| 共享留根 | CardIdentity/CardIdentityExtractor/FaceCapture/FaceImageLoader/HLog/ProviderClient/Wallets/api 留在 `hook/`（三系共用） |
| 统一引擎接口 | 新增 `hook/WalletFaceEngine.kt`（install(cl,proc,pkg) 契约） |
| 分发注册表 | `XposedDispatch` 改 `ENGINES: Map<kind, WalletFaceEngine>` 注册表，取代 when 分支；新增钱包=一行注册+一个子包 |

现状：`hook/honor/`、`hook/oppo/`、`hook/xiaomi/` 三系对称，共享在 `hook/` 根。

### 4.2 UI miuix/coui 对称
| 动作 | 文件 |
| --- | --- |
| Miuix 五屏入子包 | `ui/{Home,MainShell,About,OpenSource,ThemeSettings}Screen.kt` → `ui/miuix/`（与 `ui/coui/` 对称） |
| 共享数据抽回根 | `OPEN_SOURCE_ENTRIES/OpenSourceEntry` → `ui/OpenSourceShared.kt`；`isPlaceholderCard/formatTime` → `ui/CardListShared.kt`；`rememberLauncherIconBitmap/CardFaceRowThumbnail/TypeDefaultThumbnail` → `ui/SharedThumbnails.kt`（coui 与 miuix 共用，保持 package ui 使既有 `ui.*` import 不变） |
| 共享留根 | EditorScreen（双风格自适应）、AppRoot、HomeDataController、AboutShared、AppElements、CardTypeUi、WalletCatalog、components/、theme/、util/ |
| 引用更新 | AppRoot/SubpageActivities/HomeDataController 改 import `ui.miuix.*`；清除失效 `ui.<moved>` import |

### 4.3 后端适度优化
- 统一 `WalletFaceEngine` 接口 + 分发注册表（见 4.1），收敛三系分发逻辑。
- 共享 UI 数据/缩略图/composable 抽到共享层，消除 miuix↔coui 隐式耦合（此前 coui 直接 import miuix 文件里的共享符号）。
- 未做高风险后端重写（FaceRepository 等保持行为不变）。

### 4.4 release 构建工具
- 新增 `work/scripts/build_release.ps1`：从 `work/signing/secrets.txt` 读签名凭据（不硬编码）设 `RELEASE_*` env，调 `scripts/build.ps1 -Tasks :app:assembleRelease -NoDaemon`。
- **坑**：Gradle daemon 复用启动时环境，`System.getenv(RELEASE_*)` 读不到客户端新设 env → release 回退 debug 签名；必须 `-NoDaemon`。另 Bash 双引号会吞 `$env:`，故用脚本文件传 env。

## 5. 验证
- `:app:compileDebugKotlin` / `:app:testDebugUnitTest :app:assembleDebug` 成功；**41/41 单测通过**。
- 产物 dex 含 `hook/honor/FaceHookEngine`、`hook/oppo/…`、`hook/xiaomi/…`、`ui/miuix/HomeScreen`、`ui/coui/CouiHomeScreen`、`WalletFaceEngine`、`r17h3`。
- **荣耀实机回归**（192.168.31.10:5555，debug 包）：`install -r -d` Success；强停钱包+模块后重启；LSPosed modules 日志确认模块注入 com.hihonor.wallet（hook 活跃：nh5#c / mapped face URL / element hide）；钱包与模块进程存活；crash 缓冲为空。重组未破坏荣耀链路。
- release：`apksigner verify` 证书 `CN=Card Personality, O=Open Source, C=CN`（sha256 6d98251b…），非 debug；badging versionCode 1 / versionName 0.2.33。

## 6. 交付
- `dist/CardPersonality-v0.2.33-release-arch.apk` 与 `dist/药做卡面-v0.2.33-release-arch.apk`
  （33,661,760 B，release 签名，sha256 `ac3c6ba3dc20e5d830d829b0dab98d932b467a848af2de993136baea99f66d02`）。
- 原产物 `app/build/outputs/apk/release/app-release.apk`；debug 回归包 `app/build/outputs/apk/debug/app-debug.apk`。
- 构建日志：`work/build-logs/qoder-arch-{hook,ui*,full,release*}.log`。

## 7. 交接备注
1. **包结构已变**：其他 Agent 引用荣耀引擎用 `hook.honor.FaceHookEngine`；Miuix 屏幕在 `ui.miuix.*`；共享 UI 数据/缩略图在 `ui.OpenSourceShared/CardListShared/SharedThumbnails`（package ui）。旧 `hook.FaceHookEngine`/`ui.HomeScreen` 路径已不存在。
2. **release 签名 ≠ debug 签名**：设备上已装的是 debug 签名模块；release 包覆盖安装会签名冲突，需先卸载（用户已知悉、自行处理）。迭代调试仍可用 debug（`scripts/build.ps1`）。
3. **OPPO r17h3 门控仍关闭**（ACTIVE_REFRESH / BRIGHTNESS_SYNC / DAO）：黑屏真根因递归已修，但这三个保守门控待 OPPO 实机确认后再逐项恢复；恢复主动刷新前需 version-diff 防抖。
4. 荣耀回归仅 smoke（注入+hook+无崩溃）；编辑页/双主题切换的深度 UI 回归未做（包结构纯移动、行为不变，编译+单测+注入已覆盖）。
5. 架构「深度重写后端」未做（用户选定适度）；FaceRepository/渲染层行为保持原样。
