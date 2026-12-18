# 2026-12-17 · DSH_for_GitHub · v0.2.35 冲突核对、工作区同步与 release 签名交付

## 1. 智能体身份
- **名称**：DSH_for_GitHub（DeepSeek Harness 操作助手）
- **角色**：工作区 ↔ GitHub 仓库同步、版本号更新、本地 release 签名构建交付、Pull Request 与 GitHub Release 发布

## 2. 工作时间
- 开始：2026-12-17 16:57（Asia/Shanghai，约）
- 结束：2026-12-17 17:24（Asia/Shanghai）

## 3. 当前状态
**已完成**。`versionName = 0.2.35`、`versionCode = 1`；本地交付 APK 与 GitHub Release 最终远端资产均经 `apksigner` 验证为 release 签名（发布证书 `CN=Card Personality, O=Open Source, C=CN`，非 `Android Debug`）。已创建 PR #26（状态 **OPEN**，未合并到 `main`），已发布 GitHub **Pre-release** `v0.2.35`；PR 与 tag 触发的 CI 全部成功。本轮未做真机安装回归。

## 4. 工作前进度同步（agent-logs 与 GitHub）
- 已阅读 `agent-logs/README.md` 以及 `v0.2.34` 之后其他 Agent 留下的工作日志：
  - `2026-12-16_qoder_oppo-r18-door-face-name-ebike.md`（OPPO 门禁卡面 / 真实名称 / 两轮车归类三缺陷修复 r18）
  - `2026-12-16_qoder_oppo-r19-deopt-and-main-only.md`（DexKit 调用方反优化破 ART 内联 + 主进程独占上报 r19；GPL-3.0 `oplus-card-customizer` 参考实现署名）
  - `2026-12-16_qoder_lsp-log-self-collect.md`（r20 钱包进程 logcat 自采入诊断）
  - `2026-12-17_antigravity_v0234-preset-sheet-glass-and-motion.md`（贴纸预设弹窗统一固定高度 / 应用方式标签 / Miuix 玻璃背景板修复）
- 开始前已写入本日志的进行中版本，并更新根目录 `agent-logs/README.md` 当前版本为 `0.2.35` 与索引行。
- GitHub 远端同步：`origin/main` 为 `4e370b9eae8e0540a8e7450f5978ca9747a248b2`（`Merge pull request #25`，上一轮 `v0.2.34` 分支已由维护者合并）；本地 `repo` 原停在旧分支 `feat/v0.2.34-release-sync`（`d998bca`，树内容与 `origin/main` 一致）。
- 身份与代理：所有 GitHub 网络操作显式使用本机 Clash 混合代理 `http://127.0.0.1:7897`（`curl -x` 探测 API 返回 200；Git 使用 `-c http.proxy=... -c https.proxy=...` 与 `HTTPS_PROXY/HTTP_PROXY`；`gh` 设置 `HTTPS_PROXY/HTTP_PROXY`）。`gh auth status` 为 `sofa7320` 已登录，scopes 含 `repo`、`workflow`，本轮无需重新认证；未记录任何 token、密码或签名私钥。

## 5. 推送前的差异核对与用户裁决

### 5.1 告知用户的本地与 GitHub main 不一致内容
- `app/src`：相对 GitHub main **14 个修改文件**（`PanelBridgeServer.kt`、`CardModels.kt`、`FaceProvider.kt`、`HookApi.kt`、`OppoBridge.kt`、`OppoFaceHookEngine.kt`、`ProviderClient.kt`、`XiaomiBridge.kt`、`XiaomiFaceHookEngine.kt`、`DiagnosticExporter.kt`、`OppoWallet553TargetsTest.kt`、`AdaptiveEditorUi.kt`、`MiuixChrome.kt`、`StickerPresetSheet.kt`）与 **3 个本地新增文件**（`data/bridge/LspLogStore.kt`、`hook/LspLogCollector.kt`、`test/.../LspLogCollectorTest.kt`）。
- `app/build.gradle.kts`：本地比 GitHub main 多 DexKit `org.luckypray:dexkit:2.3.0` 依赖与 `abiFilters += "arm64-v8a"`。
- `NOTICE.md`：本地新增 DexKit 与 `oplus-card-customizer` 参考实现署名（+7 行）。
- `repo/CHANGELOG.md`：本地工作副本比 GitHub main 多 `0.2.34` 后续工作区打磨记录。
- `agent-logs`：本地 `README.md` 较新，并多 4 个新工作日志（Qoder r18 / r19 / lsp r20、Antigravity 2026-12-17）。
- `scripts/build.ps1`：本地为工作区专用脚本（硬编码 `D:\env` 路径）；GitHub main 为通用版（支持 `-GradleCmd`、自动探测环境）。

### 5.2 用户明确裁决
| 项目 | 用户选择 | 执行结果 |
| --- | --- | --- |
| 源码与构建配置（18 个文件） | **采用本地工作区内容** | `repo/app/src` 184 个文件与根 `app/src` 逐文件 SHA-256 `DIFF=0`；`repo/app/build.gradle.kts` 同步本地内容 |
| NOTICE.md / CHANGELOG.md | **采用本地内容** | `repo/NOTICE.md` 与根 `NOTICE.md` 一致；保留 `repo/CHANGELOG.md` 本地后续打磨记录并新增 `[0.2.35]` |
| agent-logs | **采用本地内容** | 根 `agent-logs` 30 个文件同步至 `repo/agent-logs`，SHA-256 `DIFF=0` |
| scripts/build.ps1 | **保留 GitHub 通用版** | 未修改该脚本；`repo/scripts/build.ps1` 对象仍为 `22eacf36510777fd958141da3fd58a0390d7c33e`，与 `origin/main:scripts/build.ps1` 一致 |

## 6. 本轮源码与版本改动

### 6.1 版本号与软件内显示
| 文件 | 改动 |
| --- | --- |
| `app/build.gradle.kts`（根与 repo 镜像） | `versionName` `0.2.34` → `0.2.35`；`versionCode` 保持 `1`；同步本地 DexKit 2.3.0 依赖与 `abiFilters += "arm64-v8a"` |
| `hook/oppo/OppoFaceHookEngine.kt` | 诊断上报 `MODULE_VERSION` 同步为 `0.2.35` |
| `hook/xiaomi/XiaomiFaceHookEngine.kt` | 诊断上报 `MODULE_VERSION` 同步为 `0.2.35` |
- 软件内显示：Miuix 首页 `ui/miuix/HomeScreen.kt`、关于页 `ui/miuix/AboutScreen.kt`，COUI 首页 `ui/coui/CouiHomeScreen.kt`、关于页 `ui/coui/CouiAboutScreen.kt`，以及诊断导出 `ui/util/DiagnosticExporter.kt` 均读取 `BuildConfig.VERSION_NAME` / `BuildConfig.VERSION_CODE`，无另行硬编码的 UI 版本。
- Release 生成 `BuildConfig.java`：`BUILD_TYPE = "release"`、`VERSION_CODE = 1`、`VERSION_NAME = "0.2.35"`。

### 6.2 随工作区同步进入 v0.2.35 的内容
- **OPPO 引擎 r18**：OPPO 桥行上限 `512KB → 2MB` + `shrink()` 快照、`EntranceCard` 按 `aid` 联接 `cardName`/`localImgPath`、两轮车归类与去重、`CardTypes.EBIKE` 显示名改「两轮车钥匙」；同步 `XiaomiBridge.kt` 行上限。
- **OPPO 引擎 r19**：`deoptimizeHookCallers()`（DexKit 2.3.0、异步 worker、上限 400）破除 ART 内联；`recordCard` / `sendAllDetected` 主进程独占；`HookBridge.hookedExecutables` 记录；`arm64-v8a` 打包过滤；`NOTICE.md` 增补 DexKit 与 GPL-3.0 `oplus-card-customizer` 署名。
- **r20 日志自采**：`hook/LspLogCollector.kt`、`data/bridge/LspLogStore.kt`、`LspLogCollectorTest.kt`；OPPO / 小米桥 `LSPLOG` 帧、荣耀 `ProviderClient`/`FaceProvider` 回推、`PanelBridgeServer` 落盘、诊断报告 §2「模块自采」小节。
- **贴纸预设弹窗打磨**：`StickerPresetSheet.kt`、`AdaptiveEditorUi.kt`、`MiuixChrome.kt`；统一固定内容高度消除切页下沉、方向滑动与动效模糊 + `clipToBounds`、`应用方式` / `替换现有` / `保留叠加` 文案、`backdropOverride` 与 `sheetTabBackdrop` 背景板。
- **文档**：`repo/NOTICE.md` 增补署名；`repo/CHANGELOG.md` 保留 2026-12-17 `0.2.34` 后续打磨条目，新增 `[0.2.35] - 2026-12-17` 条目与验证记录，`0.3.0` 预发布汇总范围更新为 `0.2.6 – 0.2.35` 并补充 r18–r20 日志自采说明。

## 7. 构建、签名与测试验证

### 7.1 本地 Release 构建与交付
- 命令：`pwsh -NoProfile -File work/scripts/build_release.ps1`（读取本地 `work/signing` 凭据；`:app:assembleRelease` + `--no-daemon`）。
- 结果：`BUILD SUCCESSFUL in 45s`，45 actionable tasks（14 executed, 31 up-to-date）；日志 `work/build-logs/dsh-github-v0235-release.log`、Gradle 日志 `work/build-logs/gradle-20261217-170814.log`。
- 原生产物：`app/build/outputs/apk/release/app-release.apk`，`34,832,891` bytes，SHA-256 `e86123384df3fa4f0ae69adc44a4d86a8af3ca6b76da9a6415382cb5039d6927`。
- `apksigner verify --verbose --print-certs`：`Verifies`；V2 签名 `true`；证书 DN `CN=Card Personality, O=Open Source, C=CN`；证书 SHA-256 `6d98251bf02f2c175f6b78adfc4f3b98e29b0aef119e64addf9964d9d3c84a5e`（与上一版 release / Qoder 记录的发布证书一致，不是 Android Debug 证书）。
- `aapt dump badging`：`package: name='com.cardpersonality.honor' versionCode='1' versionName='0.2.35'`；`application-label:'药做卡面'`。
- Release DEX 校验：3 个 DEX 中 `0.2.35` 出现 4 次、`0.2.34` 出现 0 次；包含 DexKit；native 库仅 `arm64-v8a`。
- 本地交付文件：`dist/CardPersonality-v0.2.35.apk`、`dist/药做卡面-v0.2.35.apk`（同字节副本）、`dist/CardPersonality-v0.2.35.apk.sha256`。

### 7.2 单元测试
- 命令：`pwsh -NoProfile -File scripts/build.ps1 -Tasks ':app:testDebugUnitTest' -NoDaemon`。
- 结果：`BUILD SUCCESSFUL in 45s`；JUnit XML 汇总 `12` 个测试类、`45` 个测试，`0 failures / 0 errors / 0 skipped`。日志 `work/build-logs/dsh-github-v0235-unittests.log`。
- **验证边界**：本轮完成本地 release 构建、签名/版本/DEX 静态校验、单元测试与 GitHub CI（含 tag 触发 CI release 构建）；未做真机安装回归。

## 8. GitHub 分支、Pull Request 与 Release

### 8.1 分支与 Pull Request
- 从 `origin/main` 新建分支 `feat/v0.2.35-release-sync`（未在 `main` 直接提交）。
- 代码与初始日志提交：`dc51be287d443e7a7c4043a47f7620c17920b727` — `feat: v0.2.35 sync workspace OPPO r18-r20, DexKit deopt, LSP log self-collect and preset sheet polish`（26 files changed, 981 insertions(+), 108 deletions(-)）。提交后已通过显式代理推送远端分支。
- 创建 **PR #26**：<https://github.com/sofa7320/Honor-Cards-Personality/pull/26> — 标题 `feat: v0.2.35 同步工作区 OPPO r18-r20、日志自采与贴纸预设弹窗打磨`。
- PR 状态：**OPEN / MERGEABLE / mergedAt=null**，未合并到 `main`；PR 正文包含差异核对与用户裁决表和官方 powered-by-dsh badge。PR CI（run `50018092140`）成功；tag CI 检查亦成功。
- 本日志最终版本与 `README.md` 将随后续 docs 提交推送至同一 PR 分支，不改变 tag `v0.2.35` 指向的 `dc51be2` 代码提交。

### 8.2 GitHub Pre-release v0.2.35
- 发布地址：<https://github.com/sofa7320/Honor-Cards-Personality/releases/tag/v0.2.35>。
- `gh release view v0.2.35`：`isDraft=false`、`isPrerelease=true`、`name=v0.2.35`、`tagName=v0.2.35`、`targetCommitish=feat/v0.2.35-release-sync`、发布正文首行 `## 本次更新 · v0.2.35`。
- 首先通过 `gh release create` 上传本地验证过的 release 签名 APK、`.sha256` 与 `NOTICE.md`，该操作创建 tag `v0.2.35` 并触发仓库 `.github/workflows/build.yml`。tag CI（run `50018715388`，event `push`，headBranch `v0.2.35`，headSha `dc51be287d443e7a7c4043a47f7620c17920b727`）结论 **success**：`Assemble debug APK` 成功；`Build signed APK & publish Release` 成功。CI 重新构建并覆盖 Release 资产（debug job 会话时间 09:16:43Z–09:19:13Z；release job 09:19:15Z–09:22:43Z，即北京时间约 17:16–17:22），Release 正文由 `CHANGELOG.md` 的 `[0.2.35]` 章节生成（无占位符）。
- **最终远端资产（CI 覆盖后）**：
  - `CardPersonality-v0.2.35.apk`：`34,832,891` bytes，SHA-256 `52268e090f50eed723369d121fbce1a352734bdeb02412cc98af66bb82d238f3`；
  - `CardPersonality-v0.2.35.apk.sha256`：内容 `52268e090f50eed723369d121fbce1a352734bdeb02412cc98af66bb82d238f3  CardPersonality-v0.2.35.apk`，与远端 APK 实际摘要一致；
  - `NOTICE.md`（3,626 bytes，含 DexKit 与 `oplus-card-customizer` 参考实现署名）。
- 已将最终远端 APK 下载到 `work/tmp/dsh-v0235-remote-check/CardPersonality-v0.2.35.apk` 做独立复核：`apksigner verify` 通过，V2 发布证书同样为 `CN=Card Personality, O=Open Source, C=CN` / `6d98251bf02f2c175f6b78adfc4f3b98e29b0aef119e64addf9964d9d3c84a5e`；`aapt` 为 `versionCode='1' versionName='0.2.35'`；DEX 含 `0.2.35` 4 次、`0.2.34` 0 次，包含 DexKit，native 仅 `arm64-v8a`。**远端发布资产为 release 签名，不是 debug 签名**。
- 说明：本地交付 APK 摘要 `e8612338…d6927` 与 GitHub 最终资产摘要 `52268e09…38f3` 不同，原因是 tag 触发的 CI 重新编译覆盖；两者同为 `34,832,891` bytes、同一发布证书、同源代码提交 `dc51be2` 的 release 构建。本地交付以 `dist` 文件摘要为准，下载 GitHub 资产以 Release 页 `.sha256` 为准。

## 9. 交接备注
1. **PR #26 仍待维护者合并**；合并前 `origin/main` 仍为 `4e370b9`。未获指示不要直接 push `main`。
2. 当前版本 `0.2.35`、`versionCode=1`；后续仅按用户明确指示修改 VersionName，VersionCode 固定为 1。升版时同步 `app/build.gradle.kts` 与 `OppoFaceHookEngine.kt`、`XiaomiFaceHookEngine.kt` 的 `MODULE_VERSION`。
3. 推送前按用户要求先 fetch 并与 GitHub `main` 对比：若本地与远端存在差异/冲突，须告知用户冲突文件并由用户裁决采用哪一方。本轮用户选择：源码/构建配置/NOTICE/CHANGELOG/agent-logs 采用本地，仓库 `scripts/build.ps1` 保留 GitHub 通用版。
4. 本地构建使用根工作区 `work/scripts/build_release.ps1`（`:app:assembleRelease` + `--no-daemon`；`-NoDaemon` 必须保留，避免复用 daemon 缓存不到 `RELEASE_*` 环境变量而回退 debug 签名）。构建后用 `apksigner --print-certs` 验证发布证书，不只看文件名。
5. 推送 `v*` tag 会触发 `.github/workflows/build.yml` 的 release job 重建并覆盖 Release 资产；仓库 secrets 正常时 CI 产物为同一发布证书的 release 签名。发布后仍应下载最终远端资产复核签名与版本。
6. 本轮本地交付位于 `dist/`；`work/tmp/dsh-v0235-remote-check/` 为远端复核副本，不属于交付物。`dist`、`work`、`*.apk`、keystore 按 `.gitignore` 不入库；未提交任何签名凭据。
7. 本轮未做真机安装回归；r18–r20 与贴纸弹窗改动仅有源码同步、本地 release 构建、JUnit 与 CI 验证。
