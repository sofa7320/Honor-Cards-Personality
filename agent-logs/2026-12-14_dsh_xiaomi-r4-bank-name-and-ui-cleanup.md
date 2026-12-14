# 小米适配 r4：银行卡真实名称 + 移除首页小米智能卡监测提示块

- **智能体**：DSH-Lead（根 Agent）
- **工作时间**：2026-12-14 23:07 起
- **当前状态**：已完成（clean 构建 + 26/26 单测 + 独立复审通过；无小米真机，实机待用户确认）
- **完成时间**：2026-12-14 23:14（Asia/Shanghai）

## 1. 用户真机反馈（r3 验收通过）

- r3 真机报告 `多端适配/小米侧诊断报告/diagnostic_20261214-230253.txt`：`已生效（2 进程 / 替换 13 次 / 卡片 3）`；主进程 `cards=3 recordedCards=3 bindingHits=15 bindingAdopted=15`，`binders=3`（`com.miui.tsmclient.ui.r3, z7.a` + `SlideView#g`）；报告 §7 三张卡：
  - `access` 门禁卡 `name=宿舍`，自定义卡面已保留（已自定义）；
  - `transit` 交通卡 `name=京津冀互联互通卡`；
  - `bank` 银行卡 `name=Mi Pay`（用户截图显示为「银行卡 · 1 / Mi Pay」，应为对应银行名称）。
- 用户本轮要求：
  1. 修正银行卡名：不要显示默认 `Mi Pay`，要显示其对应卡名；
  2. 删除首页模块状态卡里「小米智能卡 / 已检测到小米智能卡；如卡片未显示，请打开小米智能卡后返回本页刷新。」整块（截图红框）。本轮用户明确授权这处 UI 删除，其余 UI 不改。
- 红线继续：versionName 0.2.31 / versionCode 1；不提交 PR、不发 Release；无小米真机，本机验证；结束时更新 agent-logs。

## 2. 初步定位

- 银行卡名：`XiaomiFaceHookEngine.firstGetter(card, NAME_GETTERS)` 取 `getCardName()`，对 `BankCardInfo` 返回继承的 `mCardName`，用户卡该值为服务端默认 `"Mi Pay"`。`BankCardInfo` 还有 public 字段 `mBankName`（JSON `title` 之外独立由 `bank_name` 解析）与 `mCardProductName`。钱包自己的 `TSMCardFunctions.resolveCardName(CardInfo)` 对 `BankCardInfo` 优先返回非空 `mBankName`，否则回退 `mCardName`。r4 按钱包官方显示逻辑取 `mBankName`。
- UI 提示块：`HomeScreen.kt`（Miuix）与 `ui/coui/CouiHomeScreen.kt`（COUI）各有一份 `if (xiaomiDetected) { 分割线 + Column(Text("小米智能卡"), Text("已检测到...")) }`；需两套主题都删，保留空态引导（未识别到卡片时提示打开钱包）和模块状态卡本身。

## 3. 实现结果

### 3.1 银行卡真实名称

- 静态证据（详见 `work/re/xiaomi/XIAOMI-HOOK-r4.md`）：
  - `BankCardInfo.<init>` 默认 `mCardName="Mi Pay"`；`BankCardInfo.parse(JSONObject)` 将 `"title"`→`mCardName`、`"bank_name"`→public 字段 `mBankName`、`"bank_card_product_name"`→public 字段 `mCardProductName`（`mBankName/mCardProductName` 均 PUBLIC String 字段）。
  - 钱包官方 `TSMCardFunctions.resolveCardName(CardInfo)`：若为 `BankCardInfo` 且 `mBankName` 非空直接返回 `mBankName`，否则返回 `mCardName`；多处以 `mBankName` 作为银行展示名。
- 新增 `app/src/main/java/com/cardpersonality/honor/hook/xiaomi/XiaomiCardNaming.kt`（纯 JVM）：仅 `type==BANK` 时按 `mBankName → mCardProductName → rawCardName` 选显示名；非银行原样返回。
- `XiaomiFaceHookEngine.reportCardInfo`：保留 `rawName` 供未知卡日志/其它卡；分类后仅对 `BANK` 调 `XiaomiCardNaming.displayName`，后续 identity/meta/日志/报告均用最终名。新增 `stringField()` 沿继承链只读 String 字段，trim、空转 null、异常 fail-open。
- 不改身份 key（仍 `m_<id>`，该卡 ****1001）与 faceUrl；`FaceRepository.reportCards` 同 `scopedFileKey` 以新上报 `card.copy(...)` 覆盖，旧 `"Mi Pay"` 在新模块重新观察上报后更新；无需迁移配置。
- 若某卡 `mBankName` 与 `mCardProductName` 都为空，则按官方兜底回退 raw title（即仍可能显示 Mi Pay，仅服务端无银行数据时）。

### 3.2 移除首页小米检测提示块

- `app/src/main/java/com/cardpersonality/honor/ui/HomeScreen.kt`（Miuix）：`StatusCard` 内 `if (xiaomiDetected) { HorizontalDivider; Column(Text("小米智能卡"), Text("已检测到…")) }` 整块删除；`StatusCard` 形参/调用实参移除已不再使用的 `xiaomiDetected`。`EmptyState` 的 `xiaomiDetected` 空态引导保留。
- `app/src/main/java/com/cardpersonality/honor/ui/coui/CouiHomeScreen.kt`（COUI）：`CouiStatusCard` 对称删除整块及未使用形参/实参；`CouiEmptyState` 保留。
- 其它 UI 页面/功能未动（仅这两套首页主题的模块状态卡提示块，按用户本轮明确授权/截图红框）；无残留「已检测到小米智能卡」字样；`xiaomiDetected` 变量仍用于空态，无孤儿分割线。

## 4. 改动文件

- 新增：`app/src/main/java/com/cardpersonality/honor/hook/xiaomi/XiaomiCardNaming.kt`、`app/src/test/java/com/cardpersonality/honor/hook/xiaomi/XiaomiCardNamingTest.kt`。
- 修改：`app/src/main/java/com/cardpersonality/honor/hook/xiaomi/XiaomiFaceHookEngine.kt`（仅银行卡名称解析 + 只读 `stringField`）、`app/src/main/java/com/cardpersonality/honor/ui/HomeScreen.kt`、`app/src/main/java/com/cardpersonality/honor/ui/coui/CouiHomeScreen.kt`。
- 文档：`work/re/xiaomi/XIAOMI-HOOK-r4.md`；本日志、README。
- 未改：`app/build.gradle.kts`、其他 UI 文件、OPPO/荣耀逻辑、`META-INF/xposed/*`、scope。versionName `0.2.31` / versionCode `1`；未提交 PR/Release。

## 5. 验证与审查

- clean 构建：`pwsh -File scripts/build.ps1 -Tasks ":app:clean :app:testDebugUnitTest :app:assembleDebug"`，日志 `work/build-logs/lead-r4-clean1.log`，exit 0，**BUILD SUCCESSFUL**。
- 单测 **26/26 通过，0 failures/errors/skipped**：`XiaomiCardNamingTest 4`（新）+ 既有 `XiaomiReportReconcilerTest 6`、`DexClassIndexTest 1`、`XiaomiArtworkIndexTest 5`、`XiaomiCardClassifierTest 5`、`XiaomiFacePolicyTest 5`。`XiaomiCardNamingTest` 覆盖：银行名压过 Mi Pay、缺 bankName 用产品名、全缺回退 raw、非 bank/未知类型不受银行字段影响。
- 编译仅既有 `HomeScreen.kt`/`CouiHomeScreen.kt` 的 `runCatching` unused return warning，无新增错误；独立只读 verifier 复审结论「**通过**」：字节码/官方 resolveCardName 证据匹配、反射只读 public 字段 fail-open、不改身份/隐私、旧名由 report merge 更新；双主题提示块与未使用参数删除正确、空态保留、无残留 UI/孤儿分割线、版本/范围合规。
- 最终冻结 APK：`app/build/outputs/apk/debug/app-debug.apk`
  - 大小 **50,622,442 bytes**
  - SHA-256 **`5698D135CB1ABE69712B9A82007DEDB508E55E625D762CD17EFD83CB2CDFC84E`**
  - debug 签名 V2，证书 SHA-256 `6190295941835605b312a513c692bcf0308f64fb4c4d0cf7f1701a732234452e`（与 r2/r3 相同可覆盖）
  - badging：`com.cardpersonality.honor versionCode='1' versionName='0.2.31'`；Xposed entries 齐备，scope 含 `com.miui.tsmclient`。
- 无小米真机：真机显示的实际银行名字符串与界面删块效果待用户覆盖安装后确认（按字节码规则预期银行名取 `mBankName`）。

## 6. 交付副本

- `dist/药做卡面-v0.2.31-xiaomi-r4.apk`（50,622,442 B，SHA-256 `5698D135…FC84E`）
- `dist/CardPersonality-v0.2.31-xiaomi-r4.apk`（同一文件 ASCII 名）
- r2/r3 旧副本保留。

## 7. 用户验收提示

1. 覆盖安装 r4 APK；**强行停止小米智能卡再打开**（让新注入代码在钱包进程生效，否则旧进程仍跑 r3 名称/行为），滑一遍三张卡；回药做卡面刷新。
2. 预期：首页绿色状态卡下方不再出现「小米智能卡 / 已检测到…」块（Miuix 与 COUI 两主题均已删）；仅剩交通卡/门禁卡/银行卡真实列表与按卡类型设置。
3. 预期：银行卡条目不再显示 `Mi Pay`，显示 `BankCardInfo.mBankName`（用户这张 ICBC 卡应为对应的工商银行名；若 `mBankName` 为空则用 `mCardProductName`，都空才回退 `Mi Pay`）。
4. 如有异常，新导出诊断 §7 的 bank `name=` 与小米侧 `cardinfo ... type=bank name=…` 可确认最终名字；若仍为 Mi Pay 说明该卡 `mBankName/mCardProductName` 运行时均为空，需要真机诊断进一步确认服务器字段。

## 8. Timeline

本轮 tree `tree-ad1844a0f6b7ee94`；README 索引已更新为「已完成（无真机）」。
