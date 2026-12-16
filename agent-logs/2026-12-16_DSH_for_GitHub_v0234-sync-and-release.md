# 2026-12-16 · DSH_for_GitHub · v0.2.34 工作区同步、Release 签名构建与 GitHub Pre-release

## 1. 智能体身份
- **名称**：DSH_for_GitHub（DeepSeek Harness 操作助手）
- **角色**：工作区 → GitHub 仓库同步、版本号更新、本地 release 签名构建交付、Pull Request 与 GitHub Release 发布

## 2. 工作时间
- 开始：2026-12-16 13:19（Asia/Shanghai，约）
- 结束：2026-12-16 13:38（Asia/Shanghai）

## 3. 当前状态
**已完成**。`versionName = 0.2.34`、`versionCode = 1`；本地与 GitHub Release 资产均经 `apksigner` 验证为 release 签名（发布证书 `CN=Card Personality, O=Open Source, C=CN`，非 `Android Debug`）。已创建 PR #25（状态 **OPEN**，未合并到 `main`），并发布 GitHub **Pre-release** `v0.2.34`。

## 4. 工作前同步与完成内容

### 4.1 开始前同步
- 已阅读 `agent-logs/README.md`、`2026-12-16_qoder_arch-reorg-and-release.md`、`2026-12-15_antigravity_v0233-preset-sheet-polish-and-image-fx.md` 等日志，确认 `main` 当时停留在 `v0.2.33`（`caea551`），工作区 `app/src` 有 `v0.2.33` 发布后保留的未同步改动。

### 4.2 版本号与模块诊断版本
| 文件 | 改动 |
| --- | --- |
| `app/build.gradle.kts` | `versionName` `0.2.33` → `0.2.34`；`versionCode` 保持 `1` |
| `app/src/main/java/com/cardpersonality/honor/hook/oppo/OppoFaceHookEngine.kt` | 诊断上报 `MODULE_VERSION` 同步为 `0.2.34` |
| `app/src/main/java/com/cardpersonality/honor/hook/xiaomi/XiaomiFaceHookEngine.kt` | 滞后的诊断上报 `MODULE_VERSION`（原 `0.2.31`）同步为 `0.2.34` |
- 软件内显示：Miuix / COUI 首页、关于页及诊断导出均读取 `BuildConfig.VERSION_NAME`，无额外硬编码 UI 版本；Release 生成的 `BuildConfig.VERSION_NAME = "0.2.34"`、`VERSION_CODE = 1`、`BUILD_TYPE = "release"`。
- 源码中已无 `0.2.33` 版本常量；其余 `0.2.xx` 仅出现在历史代码注释中。

### 4.3 工作区源码全量同步至仓库
- 将工作区 `app/src`（181 个文件）镜像同步至 `repo/app/src`，逐文件 SHA-256 校验 `DIFFERENCES=0`；`repo/app/build.gradle.kts` 同步版本改动。
- 同步内容涵盖 `v0.2.33` 发布后的全部停留改动：
  - **Hook 三系分离**：`hook/honor/FaceHookEngine.kt`、`FaceEnforcer.kt`、`HonorClassDiscovery.kt` 新建；新增 `hook/WalletFaceEngine.kt`；`XposedDispatch.kt` 改为引擎注册表分发；共享符号留在 `hook/` 根。
  - **UI miuix / coui 对称**：Miuix 五屏迁入 `ui/miuix/`；共享层新增 `ui/CardListShared.kt`、`ui/OpenSourceShared.kt`、`ui/SharedThumbnails.kt`。
  - **欧加钱包 5.53.0 适配（r17h3）**：`hook/oppo/OppoFaceHookEngine.kt` 模型 / DAO / 混淆形状 / `loadBitmapSync` 适配、原生自定义卡面读取与递归黑屏热修；新增 `OppoWallet553TargetsTest.kt`。
  - **贴纸预设与图片轮廓特效精修**：`StickerPresetSheet.kt`、`BuiltinTransitPresets.kt`、`StickerPresetModels.kt`、`StickerPresetStore.kt`、`PanelDialog.kt`、`AdaptiveEditorUi.kt`、`EditorScreen.kt`、`FaceRenderer.kt`、`CardFacePreview.kt` 等；删除 `assets/transit_logos/t_union_official.png`；统一白边官方交联标、真实自定义预设缩略图、图片贴纸底发光与描边等。
- `repo/CHANGELOG.md`：保留工作区此前未提交的 `[0.2.33]` 精修修订，并新增 `[0.2.34] - 2026-12-16` 条目；`0.3.0` 预发布汇总范围更新为 `0.2.6 – 0.2.34`，补充分层重组条目并把 OPPO 支持版本补充为 `5.52.0 / 5.53.0`。
- `agent-logs`：已同步至 `repo/agent-logs`（含本日志），根目录与仓库日志保持一致。

## 5. 构建、签名与测试验证

### 5.1 本地 Release 构建与交付
- 命令：`pwsh -NoProfile -File work/scripts/build_release.ps1`（读取本地 `work/signing` 凭据，`:app:assembleRelease` + `--no-daemon`）。
- 结果：`BUILD SUCCESSFUL in 45s`，日志 `work/build-logs/dsh-github-v0234-release.log`（Gradle 日志 `work/build-logs/gradle-20261216-132453.log`）。
- 原生产物：`app/build/outputs/apk/release/app-release.apk`，`33,661,760` bytes。
- `apksigner verify --verbose --print-certs`：`Verifies`；V2 签名 `true`；证书 DN `CN=Card Personality, O=Open Source, C=CN`；证书 SHA-256 `6d98251bf02f2c175f6b78adfc4f3b98e29b0aef119e64addf9964d9d3c84a5e`；与 `v0.2.33` release 及 `Qoder` 日志记录的发布证书一致。对照 debug APK 证书为 `C=US, O=Android, CN=Android Debug`（`61902959…`），确认交付包不是 debug 签名。
- `aapt dump badging`：`package: name='com.cardpersonality.honor' versionCode='1' versionName='0.2.34'`。
- Release DEX 字符串校验：3 个 DEX 中 `0.2.34` 出现 4 次、`0.2.33` 出现 0 次。
- 本地交付 APK SHA-256：`6f565106f335031718989deec95e8e1ee35f0b9c4d9b51aec68b0239e72f60ed`。
- 本地交付文件：
  - `dist/CardPersonality-v0.2.34.apk`（与本地 release 产物字节一致）
  - `dist/药做卡面-v0.2.34.apk`（同一 APK 的中文文件名副本）
  - `dist/CardPersonality-v0.2.34.apk.sha256`

### 5.2 单元测试
- 命令：`pwsh -NoProfile -File scripts/build.ps1 -Tasks ':app:testDebugUnitTest' -NoDaemon`。
- 结果：`BUILD SUCCESSFUL in 33s`；JUnit XML 汇总 `11` 个测试文件、`41` 个测试，`0 failures / 0 errors / 0 skipped`。日志 `work/build-logs/dsh-github-v0234-unittests.log` 与 `work/build-logs/dsh-github-v0234-release.log`。
- **验证边界**：本轮仅做本地 release 构建、签名/版本静态校验、单元测试与 GitHub CI；未进行真机安装回归（用户本轮要求为升版、编译交付、PR 与发版）。

## 6. GitHub 同步、PR 与 Release

### 6.1 代理与身份
- 所有 GitHub 网络操作均显式走本机 Clash Verge 混合代理 `http://127.0.0.1:7897`：`curl -x` 探测 200；Git 使用 `-c http.proxy=... -c https.proxy=...` 并设置 `HTTPS_PROXY/HTTP_PROXY`；`gh` 设置 `HTTPS_PROXY/HTTP_PROXY`。
- `gh auth status`：已登录账号 `sofa7320`，scopes 含 `repo`、`workflow`，无需用户重新认证；未记录任何 token / 密码 / keystore 密码。

### 6.2 分支与 Pull Request
- 基于最新 `origin/main`（`caea551`，PR #24 合并提交）创建 `feat/v0.2.34-release-sync`，未直接在 `main` 提交。
- 代码提交：`1159676a2289d9e0203f57f508959fdf8d441f43` — `feat: v0.2.34 sync workspace hook/UI restructure, OPPO 5.53 support and sticker/image FX polish`。
- 已通过代理推送远端分支并创建 **PR #25**：<https://github.com/sofa7320/Honor-Cards-Personality/pull/25>。
- PR 状态：**OPEN / MERGEABLE / mergedAt=null**，未合并到 `main`；PR 检查 `Assemble debug APK` 成功。PR 描述末尾带官方 powered-by-dsh badge。
- 后续仅追加日志与索引文档提交到同一分支，不改变 tag/release 的代码提交。

### 6.3 GitHub Pre-release v0.2.34
- 发布地址：<https://github.com/sofa7320/Honor-Cards-Personality/releases/tag/v0.2.34>。
- `gh release view`：`isDraft=false`、`isPrerelease=true`、`name=v0.2.34`、`tagName=v0.2.34`、`targetCommitish=feat/v0.2.34-release-sync`；tag 指向 `1159676a2289d9e0203f57f508959fdf8d441f43`。
- 先通过 `gh release create` 手动发布本地验证过的 release 签名 APK、`.sha256` 与 `NOTICE.md`；随后 tag 触发的仓库 CI `Build` 工作流（run `49727332379`）重新构建并覆盖为 CI release 签名产物，两个任务（debug 构建、signed APK & publish Release）均成功。最终 Release notes 由 CI 按 `CHANGELOG.md` 的 `[0.2.34]` 章节生成。
- **最终远端资产（CI 覆盖后）**：
  - `CardPersonality-v0.2.34.apk`：`33,661,760` bytes，SHA-256 `50593f9897cda9d33198bbb684fd712e95957de1aa1a5d0c91b83423d135a8d2`；
  - `CardPersonality-v0.2.34.apk.sha256`：内容与远端 APK 实际摘要一致；
  - `NOTICE.md`。
- 已将最终远端 APK 下载到 `work/tmp/dsh-v0234-github-asset.apk` 做独立复核：`apksigner` 验证通过，V2 发布证书同样为 `CN=Card Personality, O=Open Source, C=CN` / `6d98251bf02f2c175f6b78adfc4f3b98e29b0aef119e64addf9964d9d3c84a5e`；`aapt` 为 `versionCode='1' versionName='0.2.34'`；DEX 含 `0.2.34`、不含 `0.2.33`。**远端发布资产为 release 签名，不是 debug 签名**。
- 说明：本地交付 APK 摘要 `6f565106…72f60ed` 与 GitHub 最终资产摘要 `50593f98…35a8d2` 不同，原因是 tag 触发的 CI 重新编译覆盖，两者同源、同大小、同发布证书且均为 release 构建；本地交付以 `dist` 文件摘要为准，下载 GitHub 资产以发布页 `.sha256` 为准。

## 7. 交接备注
1. **PR #25 仍待维护者合并**；合并前 `origin/main` 仍为 `caea551`（`v0.2.33`）。不要在未获指示时直接 push `main`。
2. 当前版本 `0.2.34`、`versionCode=1`；下次仅按用户明确指示修改 VersionName，VersionCode 固定为 1。若再升版，记得同步 `app/build.gradle.kts` 以及 `OppoFaceHookEngine.kt`、`XiaomiFaceHookEngine.kt` 的 `MODULE_VERSION`。
3. 发布使用 `work/scripts/build_release.ps1`（`-NoDaemon` 必须保留，否则复用的 Gradle daemon 可能读取不到 `RELEASE_*` 环境变量而回退 debug 签名）；构建后用 `apksigner --print-certs` 验证发布证书，不要只看文件名。
4. 推送 `v*` tag 会触发 `.github/workflows/build.yml` 的 release job 重建并覆盖 Release 资产；仓库 secrets 正常时 CI 产物为同一发布证书的 release 签名。发布后仍建议下载最终远端资产复核签名。
5. 本地交付文件位于 `dist/`；`work/tmp/dsh-v0234-github-asset.apk` 与 `.sha256` 为远端复核临时副本，不属于交付物。
6. 本轮未改 VersionName 以外的用户要求版本值，未提交任何签名凭据；`dist`、`work`、`*.apk`、keystore 按 `.gitignore` 不入库。
