# 2026-12-16 · Qoder · r20：软件侧日志系统优化 — LSPosed/模块日志免 root 自采入诊断

## 1. 智能体身份
- **名称**：Qoder（Qoder Desktop 主智能体）
- **角色**：日志/诊断链路优化（数据层，非 UI 视觉改动）

## 2. 工作时间
- 开始：2026-12-16 22:42（Asia/Shanghai，约）
- 结束：2026-12-16 22:48

## 3. 当前状态
**已完成**。versionName `0.2.34` / versionCode `1` 未变；无 PR、无 gh Release；release 签名交付（§6）。
含 r19 全部改动（反优化/主进程独占等），本轮在其上叠加日志自采。

## 4. 需求与原理
- 用户痛点：每次排障都要机主手动去拿 `/data/adb/lspd/log` 的 LSP 日志（OPPO 机无 root 入口时尤其麻烦）。
- 原理（已核实）：LSPosed 的模块 log() 行以**宿主进程 UID** 写入 logcat（tag `LSPosedFramework`，
  消息含 `[com.cardpersonality.honor,…]`；owner 提供的 verbose 日志行 pid 即钱包 pid）；HLog 另写
  tag `CARD_PERSONALITY`。Android 允许进程读**自己 UID** 的 logcat（无需 READ_LOGS/root）→
  在钱包进程内 `logcat -d -s CARD_PERSONALITY:V LSPosedFramework:V` 自采，过滤只留本模块相关行。
- 局限（如实）：system_server/其他 UID 写的框架行（如注入调度、其他模块日志）读不到；
  有 root 时原 su 读 modules_*.log 路径保留，二者互补。

## 5. 改动清单

| 文件 | 改动 |
| --- | --- |
| `hook/LspLogCollector.kt`（新增） | `filterLines`（纯逻辑、可单测）+ `collect()`（logcat 自读、3s waitFor、fail-open 空串） |
| `data/bridge/LspLogStore.kt`（新增） | 按进程存 `files/lsp-log/<proc>.txt`；最新快照替换（logcat -d 全量缓冲，追加会重复）；256KB 上限；snapshots/tail |
| `hook/oppo/OppoBridge.kt` / `hook/xiaomi/XiaomiBridge.kt` | 新增 `sendLspLog(proc,text)` → `LSPLOG\t<proc>\t<base64>` 帧 |
| `hook/oppo/OppoFaceHookEngine.kt` / `hook/xiaomi/XiaomiFaceHookEngine.kt` | 心跳循环每 4 tick（≈60s，首推 15s）worker 采集并回推 |
| `hook/ProviderClient.kt` | `maybePushLspLog()`（report 成功后节流 60s、独立 daemon 线程）→ provider call `pushLspLog` |
| `FaceProvider.kt` | `CALL_LSP_LOG="pushLspLog"` 分支 → LspLogStore.save |
| `data/bridge/PanelBridgeServer.kt` | upstream `LSPLOG` 分支 → 解码存快照 + oplog `bridge/lsp-log lines=N` |
| `ui/util/DiagnosticExporter.kt` | §2 新增「[LSPosed 相关日志 · 模块自采]」：逐进程更新时间+尾 60 行；无快照时提示首推时机 |
| `app/src/test/.../LspLogCollectorTest.kt`（新增） | 3 条：过滤保留/丢弃、截尾、空输入 |

## 6. 验证与交付
- `scripts/build.ps1 -Tasks ":app:testDebugUnitTest :app:assembleDebug"` **BUILD SUCCESSFUL**；
  **45/45 单测**（42+3）；debug 54,094,776 B。
- release：`work/scripts/build_release.ps1` **BUILD SUCCESSFUL**；apksigner `CN=Card Personality`
  （sha256 6d98251b… 同官方证书）；badging versionCode 1 / versionName 0.2.34。
- 交付：`dist/CardPersonality-v0.2.34-lsplog-r20.apk` 与 `dist/药做卡面-v0.2.34-lsplog-r20.apk`
  （34,832,887 B，sha256 `7e4909f8c2fa510ca2f132bc69879cbc6fde2eafc9d244ce578099191f2700c4`）。
- 构建日志：`work/build-logs/qoder-lsplog-r20.log`、`qoder-lsplog-r20-release.log`。
- 安全审查：logcat 自读仅本进程 UID 行；采集在 worker/daemon 线程、3s 超时、fail-open；
  快照只写本应用私有 files/lsp-log；不触钱包数据/NFC/支付；未操作任何设备（荣耀无线 ADB 仍离线）。
- **实机验证待补**：荣耀设备恢复连接后装 debug 包，打开荣耀钱包→回面板导出诊断，§2 应出现
  自采小节（含 CARD_PERSONALITY/XPOSED102_ALIVE 行）；OPPO 侧由机主装 r20 后同验（看 `lsp-log` oplog）。

## 7. 交接备注
1. 诊断 §2 现在有两路 LSP 日志：su 文件路（有 root 更全）+ 模块自采路（免 root）；排障优先看自采路。
2. 自采快照按进程名存（`com.finshell.wallet` / `:temp` / `:plugin` / 荣耀/小米包名），最新替换；
   若需历史累积再改 LspLogStore.save 为追加+去重（当前刻意替换防重复膨胀）。
3. `LSPLOG` 帧 base64(utf8) ≤ ~80KB（400 行），远小于 2MB 行上限；荣耀 provider 走 Bundle 字符串无行限制。
4. 过滤关键词为 `CARD_PERSONALITY` 与 `com.cardpersonality.honor`；若未来改 HLog.TAG 或包名需同步
   LspLogCollector.filterLines（有单测钉住行为）。
5. 引擎 hook 逻辑本轮零改动（engineVersion 仍 r19）；r19 的复测要点（deopt/model-hit/original-saved）不变。
6. 三门控（DAO/ACTIVE_REFRESH/BRIGHTNESS_SYNC）仍关闭，恢复顺序不变。
