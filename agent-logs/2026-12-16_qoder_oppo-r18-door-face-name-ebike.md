# 2026-12-16 · Qoder · OPPO 门禁卡面/名称/两轮车归类三缺陷修复（r18）+ release 交付

## 1. 智能体身份
- **名称**：Qoder（Qoder Desktop 主智能体）
- **角色**：OPPO 侧 hook 缺陷修复；零 UI 代码改动（仅数据层显示名常量）

## 2. 工作时间
- 开始：2026-12-16 17:50（Asia/Shanghai，约）
- 结束：2026-12-16 18:25

## 3. 当前状态
**已完成（无 OPPO 实机，按约定免实机；荣耀实机本轮不可达，见 §5）**。
versionName `0.2.34` / versionCode `1` 未变；无 PR、无 gh Release。交付 **release 签名**包（§6）。

## 4. 用户反馈与根因（证据：diagnostic_20261216-174506.txt + verbose_2026-12-16T04_46_56 日志 + 5.53.0 dex 反汇编）

| 反馈 | 根因 | 修复 |
| --- | --- | --- |
| 1 门禁原生自定义卡面模块内不显示（明日方舟/原神/小区/门禁卡5） | ① ORIGINAL 快照 base64 超 `OppoBridge.MAX_LINE=512KB` 被 `sendLine` 截断 → 面板 decode 失败静默丢弃（诊断从无 `original-saved`；PUT 大卡面同隐患）；② 门禁自定义封面/改名在 `EntranceCard`（localImgPath/localImgSelPath/cardName），卡包列表绑的 `NfcCard` 无这些成员 → 部分卡看不到自定义 | MAX_LINE→2MB（OPPO+小米桥）；快照改 `shrink()`（≤1600 长边/≤700KB）；`entranceMeta` 按 aid 字段直读联接 + `hookEntranceMeta` 5 个元数据观测钩子（重入守卫）；`metaOf`/`syncLocalCustomFace` 优先联接 |
| 2 名称读错（「门禁卡5」实为钱包顶部蓝门禁卡） | `NfcCard.displayName` 是默认名；用户改名在 `EntranceCard.cardName` | 联接 cardName 优先；setter/getter 观测即时刷新上报 |
| 3 两轮车误归门禁卡 | 两轮车钥匙走门禁 applet（appCode 形似 door）但 cardType=21 / sceneType="ebike"（`NfcCardPageFactory.createPageBy` 路由 21=EBikeCardPage；`DoorCardPage.onActivityResult` 写回 sceneType） | `cardTypeOf` 对齐钱包路由（1/10/12/15=bank、5/33=transit、6=door、21=ebike、14=campus、9=carkey）+ `ebikeMarker`（sceneType/subType/subCardType/appCode/extMap subCardType/联接 appCode）；`recordCard` 增 `dedupe-type` 防同卡双族 |
| 附：4D05 faceUrl=`-` | `getLocalImgPath` 返回已删除文件的旧路径 → `sanitizedFaceUrl` 非 http→null | 死路径回退 `cardImgUrl` 字段远程默认（镜像钱包 File.exists 优先级） |

dex 证据与方法级反汇编详见 [work/re/oppo/OPPO-5.53.0-ADAPTATION.md §6](../work/re/oppo/OPPO-5.53.0-ADAPTATION.md)
（新增 classes3.dex/dump3.txt/dump6.txt 副本与 `wf/c.j`、`NfcCardPageFactory` 提取件）。

## 5. 改动清单与验证

| 文件 | 改动 |
| --- | --- |
| `hook/oppo/OppoFaceHookEngine.kt` | §4 全部引擎改动；`entranceMeta`/`aidType`/`hookEntranceMeta`/`reportEntrance`/`ebikeMarker`/`fileExists`；快照 shrink+captureCount 计数；classProbes 增 EntranceCard；engineVersion **r18** |
| `hook/oppo/OppoBridge.kt`、`hook/xiaomi/XiaomiBridge.kt` | MAX_LINE 512KB→2MB（截断根因） |
| `data/CardModels.kt` | `CardTypes.EBIKE` 显示名「电动车钥匙」→「两轮车钥匙」（钱包官方分类词；数据层常量，荣耀/小米同用该词亦准确） |
| `app/src/test/.../OppoWallet553TargetsTest.kt` | +1 测试：r18 目标 7 类存在性（EntranceCard/NfcCardPageFactory/EBikeCardPage/DoorCardPage/CarKeyCardPage/SchoolCardPage/QuickCardPkgItemBean） |
| `work/re/oppo/OPPO-5.53.0-ADAPTATION.md` | §6 r18 证据与契约 |

- 构建：`scripts/build.ps1 -Tasks ":app:testDebugUnitTest :app:assembleDebug"` **BUILD SUCCESSFUL**；
  **42/42 单测通过**（41+新增 1）；debug 包 52,390,366 B，dex 含 r18/entrance:/ebike/dedupe-type/
  local-file-captured/getLocalImgSelPath/getSceneType；badging versionCode 1 / versionName 0.2.34。
- release：`work/scripts/build_release.ps1`（-NoDaemon）**BUILD SUCCESSFUL**；apksigner 证书
  `CN=Card Personality, O=Open Source, C=CN`（sha256 6d98251b…，与 v0.2.34 官方 release 同证书）。
- **荣耀实机 smoke 本轮未做**：`adb connect 192.168.31.10:5555` 两次超时（10060，设备列表空）——
  手机无线调试不可达（离线/调试开关关闭）。本轮改动不触荣耀 hook 链路（仅 OPPO 引擎 + 桥常量 +
  显示名），编译/单测/静态校验覆盖；设备恢复后建议补一次 smoke。
- 安全审查：新增钩子全部 after 只读、fail-open、字段直读不反射被钩 getter（重入守卫沿用 r17h3 教训）；
  不写钱包 DB、不触 NFC/支付；未对任何设备执行操作（连接失败即止）。
- 构建日志仅 5 条既有 Kotlin 风格 **warning**（如 java.util.List 建议），**0 error**；用户所见「报错」
  实为 ADB 连接超时与 warning，非编译失败。

## 6. 交付
- `dist/CardPersonality-v0.2.34-oppo-r18.apk` 与 `dist/药做卡面-v0.2.34-oppo-r18.apk`
  （33,661,760 B，release 签名，sha256 `f34509f599194f5fca621ff7d90d40b1e7b74945ad25d3e2390144ac4d9f4d83`）。
- 原产物 `app/build/outputs/apk/release/app-release.apk`；debug 回归包 `app/build/outputs/apk/debug/app-debug.apk`。
- 构建日志：`work/build-logs/qoder-oppo-r18.log`、`work/build-logs/qoder-oppo-r18-release.log`。

## 7. 交接备注
1. **诊断特征 r18**：`engineVersion=r18`、classProbes 含 `EntranceCard`、oplog 新增
   `dedupe-type`/`local-file-captured`（成功读盘快照）；`captureCount` 现在含读盘快照（旧义仅视图捕获）。
2. **PLQ110 复测要点**：门禁卡自定义卡面应出现在模块列表/编辑器（original-saved 出现）；
   「门禁卡5」应显示钱包真实改名；两轮车应归「两轮车钥匙」组；应用卡面后钱包即时性仍受
   ACTIVE_REFRESH 门控限制（翻页刷新），恢复门控前需 version-diff 防抖。
3. 三个保守门控（DAO/ACTIVE_REFRESH/BRIGHTNESS_SYNC）**仍关闭**，待 OPPO 实机逐项恢复。
4. `EntranceCard` 联接为字段直读（aid/cardName/cardImgUrl/localImgPath/localImgSelPath/appCode），
   不依赖 getter 是否存在；若未来版本字段改名需按 §6 流程补 dex 核实。
5. 荣耀设备无线 ADB 本轮不可达；其他 Agent 如需实机请先确认手机无线调试开关与同网段。
6. EBIKE 显示名改为「两轮车钥匙」影响全钱包该族分组标题（荣耀/小米电动车钥匙同词），UI Agent 知悉即可。
