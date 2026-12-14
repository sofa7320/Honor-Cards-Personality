# 小米智能卡适配 r3：补全卡种识别、修复门禁误判

- **智能体**：DSH-Lead（根 Agent）
- **工作时间**：2026-12-14 22:21 起
- **当前状态**：已完成（本机验证：clean 构建 + 22/22 单测 + 独立复审通过；无小米真机，实机待用户验收）
- **完成时间**：2026-12-14 22:48（Asia/Shanghai）

## 1. 用户真机反馈（首版 r2 已实机生效）

- r2 编译产物在小米设备（型号 2410DPN6CC / haotian / Android 17 / HyperOS 4.0.5）注入成功：
  LSPosed 日志有 `Xposed102 alive`、9 个 hook 安装成功、bridge 连通；诊断报告「5. 小米侧」关键结论为「已生效」。
- 新问题：
  1. 银行卡与交通卡无法识别（药做卡面只列出 1 张卡）；
  2. 门禁卡被错误识别为「交通卡」。
- 真机证据：`多端适配/小米侧诊断报告/diagnostic_20261214-214034.txt`、`log/modules_*.log`、`log/dump_hook_debug_*.log`、`log/verbose_*.log`。

## 2. 首轮证据速记（详见后续章节）

- 报告 §5：`cards=1 observedUrls=14 recordedCards=1 replace=1 skippedNonFace=10`；
  `cardinfo #1 MifareCardInfo id=****C600 name=宿舍 type=? url=host cnbj1.../door-card-img/door_card_2.0/小区.png`。
- 9 个 hook 都装上（factory `com.miui.tsmclient.util.o0#i`、RequestManager `l#t/l#u`、6 个卡面 getter）。
- 全 APK 39 处 `o0.i` 调用中，只有 `z7.a.w`（CleanCardListAdapter）是列表绑定适配器；首版只 hook 了 getter，银行卡/交通卡在适配器里并不调用已 hook 的 getter。

## 3. 根因（静态反汇编确认）

完整证据链、字节码偏移与查询命令见 `work/re/xiaomi/XIAOMI-HOOK-r3.md`。

1. **门禁误判**：`MifareCardInfo.<init>` 设 `mCardType="MIFARE_ENTRANCE"`；`CardInfo.getCardType()` 返回它。r2 `mapCardInfoType()` 未映射 → `null`，`identityFor()` 默认 `type ?: TRANSIT`，于是以 `transit:u_<hash>` 入表并 alias，工厂只能沿用它。真机 `cardinfo MifareCardInfo … type=? url=/door-card-img/door_card_2.0/小区.png`，随后 `url-recorded … type=transit`，完全吻合。
2. **银行/交通卡漏识别**：r2 正面证据仅来自 6 个 getter hook；真机也仅 `MifareCardInfo#getImageUrl` 命中。主列表实际不调这些 getter：
   - `CleanCardListAdapter`（`z7.a`，source `CleanCardListAdapter.java`）`w(holder,int)`：银行卡读 public 字段 `BankCardInfo.mCardArt` 再经 `ImageUtil(r1).a(…, adapter.o)` 生成 `did-cdn.pay.xiaomi.com/mfc/thumbnail/webp/w…/NextPay/…`；交通卡读 `PayableCardInfo.mCardUIInfo.getBackground()`（`mPersonalCardFace` 或 `mCardIssuedListBgHdUrl`）；最后统一 `o0.i(v4)`→Glide。真机被 skip 的 did-cdn URL 正是这些。
   - `ChildCardListAdapter`（`com.miui.tsmclient.ui.r3`，source `ChildCardListAdapter.java`）`w(holder,int)`：列表元素直接 `CardInfo`，读 `mCardUIInfo` 后 `o0.i`。
   - `SlideView`（source `SlideView.java`）`g(CardInfo)`：按卡种选 URL；银行卡 `mCardArt→ImageUtil.a(mCardArt, sizeCb)`，普通交通卡/其它走 `mCardUIInfo` 的 background/personal face 等，最后经 `c(Context,String,int,boolean)`/`d(Context,String)` → `o0.i`→Glide。银行 logo 走直接 `RequestManager.u(String)`，不经过工厂。
3. **其它已核事实**：`PayableCardInfo.isTransCard()=true`、`BankCardInfo.isBankCard()=true`、`MifareCardInfo.isMiFareCard()=true`；`CardInfo` 常量还含 `BANKCARD/QRBANKCARD/SPTC/SPTC_NEW/SZT/SZT_MOT/LNT/BLECAR/DIGITALKEY/ICCOADIGITALKEY/TRADITIONALCARKEYCARD/…`。

## 4. 本轮改动文件

- `app/src/main/java/com/cardpersonality/honor/hook/xiaomi/XiaomiFaceHookEngine.kt`
  - r3 版本 `engineVersion=xiaomi-r3`；`hookCardBindingPaths()` 按 source 找 `CleanCardListAdapter`/`ChildCardListAdapter`（`void (ViewHolder,int)` 形状）与 `SlideView`（`void (CardInfo)` 形状），before-hook 从实际绑定参数取 live `CardInfo` 放入 ThreadLocal，after-hook 清除；工厂 `o0.i` before-hook 消费上下文并返回 live `CardIdentity`。
  - 多卡共用 URL：新增 `XiaomiArtworkIndex` 多身份别名，`adoptPendingCard` 始终上报当前 live 卡；`resolveFaceFor` 有绑定时严格按当前卡 identity，无绑定多候选 fail-closed；provisional u_ 仅在真实 m_ 到来时按同 family 清理。
  - 去掉所有默认 transit；未知类型返回 null、只记 `card-unknown`。
  - 身份优先 `CardInfo.getCardId()` → `m_<id>`，无可用 id 才 URL 哈希；`typeForUrl` 返回可空；`sampleUrl` 仅采样准入卡面。
  - 诊断新增 `cardListAdapterClass/Classes`、`cardListBindMethod`、`slideViewClass/BindMethod`、`bindingHooks/Hits/Adopted`；原 r2 计数保留。
- `app/src/main/java/com/cardpersonality/honor/hook/xiaomi/XiaomiCardClassifier.kt`（新）：纯 JVM，谓词→类名→rawType；MIFARE→access、BANK→bank、transit 品牌码/实体→transit、车钥匙→carkey、未知 null。
- `app/src/main/java/com/cardpersonality/honor/hook/xiaomi/XiaomiArtworkIndex.kt`（新）：纯 JVM 线程安全多身份 URL 索引。
- `app/src/main/java/com/cardpersonality/honor/hook/xiaomi/XiaomiBridge.kt`：`candidateKeys`/精确键改用 `CardKey(type,id).fileKey`，与面板身份清洗一致；无逻辑/协议变化。
- `app/src/main/java/com/cardpersonality/honor/data/XiaomiReportReconciler.kt`（新）：纯 JVM stale 判定（小米同 wallet、同原始 faceUrl、同名或同 id；跨类型误标，或同类型 u_→m_）。
- `app/src/main/java/com/cardpersonality/honor/data/FaceRepository.kt`：`reportCards` 仅对小米做 stale 核对；写盘后迁移旧 key 的 config/export 到新 key 并重新渲染、推给钱包 bridge；不覆盖新 key 已有配置；迁移失败记 `reclassify-migrate-fail`；`saveCard`/`renderExport` 两处 OpLog 改用 `OpLog.maskKey`。
- `app/src/main/java/com/cardpersonality/honor/ui/util/DiagnosticExporter.kt`：仅「5. 小米侧」追加绑定器/绑定计数诊断行（非 UI 页面）。
- 单测：`XiaomiCardClassifierTest.kt`（5，新）、`XiaomiArtworkIndexTest.kt`（5，新）、`XiaomiReportReconcilerTest.kt`（6，新）；`DexClassIndexTest.kt` 增断言真实 APK 找到 `CleanCardListAdapter.java→z7.a`、`ChildCardListAdapter.java→ui.r3`、`SlideView.java→SlideView`；r2 `XiaomiFacePolicyTest`（5）不变。
- 文档：`work/re/xiaomi/XIAOMI-HOOK-r3.md`、`work/device/ACCEPTANCE-xiaomi-r3.md`；`work/scripts/smali_extract.py`（只读反汇编抽取辅助）。
- 未改：`app/build.gradle.kts`、任何 UI 页面、`META-INF/xposed/*`、scope.list。versionName `0.2.31` / versionCode `1` 不变；未提交 PR、未发 Release。

## 5. 验证与独立审查

- clean 构建命令：`pwsh -File scripts/build.ps1 -Tasks ":app:clean :app:testDebugUnitTest :app:assembleDebug"`，日志 `work/build-logs/lead-r3-clean-final.log`：**BUILD SUCCESSFUL**，exit 0。
- 单测 **22/22 通过，0 failures/errors/skipped**：
  `XiaomiReportReconcilerTest 6`、`DexClassIndexTest 1`、`XiaomiArtworkIndexTest 5`、`XiaomiCardClassifierTest 5`、`XiaomiFacePolicyTest 5`。
- 独立 verifier 首轮结论「需修改」：B1 共用 URL 多卡被单值 alias 合并/互删；B2 同类型 u_→m_ 迁移遗漏。主 Agent 修复后复审「**通过：B1、B2 均已关闭，未发现新的阻断项**」（原文回报见本轮会话；复审核对当前磁盘文件 hash 与测试 XML 22:45:26）。
- 最终冻结产物（clean）：`app/build/outputs/apk/debug/app-debug.apk`
  - 大小 **50,622,442 bytes**
  - SHA-256 **`CA4CFDEE9833367AB2626D4BC8975F148AFB69E24BF91205F68DE4193715FE9C`**
  - debug 签名 V2，证书 SHA-256 `6190295941835605b312a513c692bcf0308f64fb4c4d0cf7f1701a732234452e`（与 r2 相同）
  - `aapt2 dump badging`：`com.cardpersonality.honor versionCode='1' versionName='0.2.31'`；minSdk28/targetSdk36/compileSdk37
  - `META-INF/xposed/{java_init.list,module.prop,scope.list}` 齐备，scope 仍含 `com.miui.tsmclient` 等 7 个钱包。
- **无小米真机**：未做实机运行验证；仅以用户 r2 真机日志 + APK 静态反汇编 + 纯 JVM 测试 + 独立审查为依据。

## 6. 交付副本

- `dist/药做卡面-v0.2.31-xiaomi-r3.apk`（50,622,442 B，SHA-256 `CA4CFDE…FE9C`）
- `dist/CardPersonality-v0.2.31-xiaomi-r3.apk`（同一文件 ASCII 名）
- 旧 r2 交付副本保留在 dist，未删。

## 7. 残余风险 / 交接

1. 真机是否把三张卡都渲染为预期类型、旧「交通卡·宿舍」是否被迁移为「门禁卡·宿舍」且自定义卡面保留，需用户覆盖安装后导出新报告确认（步骤与期望见 `work/device/ACCEPTANCE-xiaomi-r3.md`）。
2. 同 URL 的真实 m_ 卡与只能取到 u_ 回退身份的另一张同 family 卡同时存在时，u_ 临时记录会被清（窄边界，真机多卡可观察）；8 线程测试只覆盖 add 并发，未覆盖 add+prune 交错。
3. 迁移异常仅记日志、无自动待重试队列；概率低，若用户报告迁移失败可按 `reclassify-migrate-fail` 诊断手工/后续补。
4. 无绑定上下文的共享默认 URL 多候选时 fail-closed 保留原图（不误套别卡卡面）；需要覆盖其它页面时按诊断 `bindings`/`missed` 再补 binder。
5. 长期项：`getCardId()` 返回 mAid 的唯一性（钱包 equals 用 mAid+mCardDevice）；Mifare 承载车钥匙语义时 isMifare 优先归 access 的可能；placeholder 仍 alias。OPPO 既有 raw 日志遗留非本轮范围。

## 8. Timeline

本轮 tree `tree-d04f9eaa09ceef27`；README 已更新索引为「已完成（无真机）」。
