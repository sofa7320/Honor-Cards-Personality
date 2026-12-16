# 2026-12-15 · Qoder · 欧加钱包 5.53.0 卡面 hook 适配 + 两项卡面缺陷修复（r17）

## 1. 智能体身份

- **名称**：Qoder（Qoder Desktop 主智能体，本轮独立完成分析/实现/构建/收口）
- **角色**：OPPO 侧 hook 适配；前端 UI 由 Antigravity 负责，本轮**零 UI 改动**

## 2. 工作时间

- 开始：2026-12-15 22:05（Asia/Shanghai，约）
- 结束：2026-12-15 23:05（本轮收口）

## 3. 当前状态

**已完成（无 OPPO 实机验证，按用户约定免实机）**。versionName `0.2.33` / versionCode `1` 未变；
**未提交 PR、未发 Release、未推 GitHub**。交付 APK 见 §7。

## 4. 任务与用户补充要求

1. 阅读工作区既有工作（agent-logs 全量索引 + 小米 r2-r4 / 荣耀 v0.2.32-33 日志），同步进度；
2. 依据 `多端适配/OPPO侧诊断报告/PLQ110`（diagnostic_20261215-212749.txt + lspd verbose 日志）
   完成欧加钱包 **5.52.0 → 5.53.0** 的卡面 hook 更新适配（apk 在 `多端适配/欧加钱包_5.53.0.apk`）；
3. 用户中途补充两条问题报告（本轮一并修复，见 §5.2/§5.3）：
   - 钱包 app 内原生自定义过卡面时，模块只读到默认卡面、读不到自定义的；
   - 在模块应用卡面后，钱包 app 里不显示自定义卡面。
4. 约束：不动 UI；版本不变；不发 PR/Release；OPPO/小米免实机；安全审查；日志同步。

## 5. 根因与改动（全部经 5.52.0/5.53.0 双 APK dex 级核实，证据见
[work/re/oppo/OPPO-5.53.0-ADAPTATION.md](../work/re/oppo/OPPO-5.53.0-ADAPTATION.md)）

### 5.1 5.53.0（实为 5.52 起）目标失效 — 适配主体

| 问题 | dex 事实 | 修复 |
| --- | --- | --- |
| 4 个模型类 ClassNotFoundException（PLQ110 missed） | `PayCardInfo→com.nearme.common.domain.rsp`、`EntranceCard→com.nearme.wallet.db`（getter 是 getCardImgUrl/getLocalImgPath）、`VerifyIssuerCardRsp→com.finshell.wallet.iccoa.net`、`BackupCard→com.finshell.wallet.nfc.bus.net`；5.52 即已迁移 | 新位置为主键 + `MODEL_CLASS_ALIASES` 旧位置回退；新增 `PayCardInfoExtra`（覆写 getCardImg 的子类，必须单独钩） |
| 5 个 DAO 类 ClassNotFoundException | Room `*_Impl` 迁至 `com.nearme.wallet.room.dao.*`；实体混淆为**公开字段 bean**（5.52 `f60.x`→5.53 `d60.x`，无 getter，包名每版漂移） | `DAO_CANDIDATE_GROUPS` 稳定类名分组回退；`firstGetter`/`balanceOf` getter 优先+字段回退；`daoTypeHint` 补类型；**不钩 BankCardRoomDao**（实体无卡面 URL、身份 virtualCardNo 与 aid 不一致，会产生重复银行卡） |
| CNIV 混淆名漂移 | 消费页加载器 5.52 `f1(String,int,boolean)` → 5.53 `i1`（FrameVH.updateCardImg 反汇编确认）；`s1` 由尺寸设置变为加载器；新增 c1/l1/m1/n1/o1/p1/q1/t1/u1 加载漏斗 | **按形状发现**：实例方法+首参 String+返回 void/Glide；删除 CNIV_NAMES 白名单（布尔检查助手 F0/I0/G0/z0 自动排除，纠正旧版误钩 F0） |
| H-E 亮度钩子静默失配（真·5.53 回归） | `loadBitmapSync` 由 (Context,String) 变 **(Context,String,int,int)**，旧按 parameterCount==2 匹配落空（PLQ110 只有 he2 无 he） | 按名字+index1 String+返回 Bitmap 匹配，不按参数个数 |
| DAO 延迟重试重复钩（旧缺陷，DAO 生效后显性） | hitLogged 守卫恒 false | 改按 `installedLabels` 去重 |

**卡包列表不替换的直接根因**：列表 `ModelData.imgUrl = PayCardInfo.getCardImg()`，PayCardInfo 钩不上
⇒ 列表 URL 无 url→identity 映射 ⇒ `lookupIdentity` 返回 null 静默跳过（PLQ110 交通卡/2 张门禁无任何
替换尝试、replaceCount=0）。修复后列表/首页/消费页/详情全链路 URL 均有映射。

### 5.2 问题报告 1：原生自定义卡面被读成默认

钱包语义（AutoSwitchListAdapter 反汇编）：`EntranceCard.localImgPath` 非空且 `File.exists()` → 显示本地
自定义；否则远程 `PayCardInfo.getCardImg()`。旧引擎以**最后到达的 getter** 为准：默认 http 后到即作废
本地原图快照并把默认 faceUrl 报给面板；面板 `ensureOriginalFace` 下载默认图且 `dlSide > hookSide` 时
优先下载图 → 永远显示默认。另面板合并 `faceUrl ?: old` 使报 null 无法清除旧 URL。

修复（`OppoFaceHookEngine`）：
- `localCustomFace` 状态 + `syncLocalCustomFace` 镜像钱包优先级；无 localImgPath 成员的实体（NfcCard 等）
  不得用默认 http 覆盖/作废活跃本地自定义；
- 活跃期间上报 **faceUrl=本地路径**（面板无法下载他应用私有路径 → 钩子原图快照胜出）；
- `EntranceCard.setLocalImgPath` after 只读观测：设置→立即登记+读盘送 ORIGINAL；清空→清状态+作废+恢复
  远程 faceUrl（主题重置语义完整）；widget 替换命中后的 recordCard 同样遵守本地优先。

面板数据层配套（`PanelBridgeServer`，非 UI）：`ORIGINAL_INVALID` 与 `refreshOriginal` 同时删除
URL 下载缓存（`cache/original`），旧默认下载图不得再与新快照比尺寸。荣耀/小米同走此路径，语义一致。

### 5.3 问题报告 2：应用后钱包不显示自定义卡面

除 §5.1 映射根因外，两处独立缺陷：
- `viewToLastUrl` 从未在 widget 命中时登记 → `refresh|views=0` 恒 0，CONFIG/PUT 到达后无法重载已显示
  视图（必须离开页面再回来）→ 命中即登记；`refreshAll` 改**主线程 post**（原在 bridge RX 线程直接调
  Glide into，必抛线程异常被静默吞掉）；`callWalletLoad` 对 Fin* 自绘容器回退内部 CNIV 重载；
- `lookupIdentity` 视图缓存优先 → RecyclerView 复用视图拿旧卡身份 → 改 **URL 优先**，视图缓存仅兜底。

### 5.4 改动文件清单

| 文件 | 改动 |
| --- | --- |
| `app/src/main/java/com/cardpersonality/honor/hook/oppo/OppoFaceHookEngine.kt` | §5.1-5.3 全部引擎改动；engineVersion r16→**r17**、moduleVersion 0.2.10→0.2.33；删除未用 CLASS_PROBES/CNIV_NAMES |
| `app/src/main/java/com/cardpersonality/honor/data/bridge/PanelBridgeServer.kt` | ORIGINAL_INVALID / refreshOriginal 增删 URL 下载缓存（各 ~4 行） |
| `app/src/main/java/com/cardpersonality/honor/ui/WalletCatalog.kt` | `OPPO_SUPPORTED_VERSION` 5.52.0→**5.53.0**（仅常量，无 UI 代码改动） |
| `app/src/test/java/com/cardpersonality/honor/hook/oppo/OppoWallet553TargetsTest.kt` | 新增：真实 5.53.0 APK 目标校验 4 条（新类存在/PayCardInfoExtra 继承/旧位置确不存在/DAO+控件存在） |
| `work/re/oppo/OPPO-5.53.0-ADAPTATION.md` | 本轮完整 dex 证据与契约 |
| `work/re/oppo/dex553/classes2.dex、classes6.dex` | 反汇编证据副本（329MB dump 文本已清理，可按文档命令复现） |

**未改动**：荣耀引擎、小米引擎、任何 UI/主题/渲染代码、`META-INF/xposed/*`、版本号、gradle 依赖。

## 6. 构建与验证结果

```
pwsh -File scripts/build.ps1 -Tasks ":app:testDebugUnitTest :app:assembleDebug"
BUILD SUCCESSFUL（work/build-logs/qoder-oppo-553-r5.log）
APK: app/build/outputs/apk/debug/app-debug.apk  54,666,957 B
sha256 757afa0619f13899e5300056b082feca2c0d6ff05c6d35c6d2ddef3e9fe88bcc
```

- 单测 **41/41 通过**（含新增 OppoWallet553TargetsTest 4 条，真实 APK 解析 9 dex、0 跳过；
  小米 r2-r4 全部回归通过）。
- aapt2 badging：`versionCode='1' versionName='0.2.33'` 未变。
- 产物静态校验：dex 字符串表含全部新目标类名（点分形式）+ `setLocalImgPath`/`loadBitmapSync`/`r17`；
  `META-INF/xposed/{java_init.list,module.prop,scope.list}` 齐备，scope 含欧加系 6 包+荣耀+小米。
- 安全审查：全部 hook fail-open；模型 getter/setter 均**只读观测不改返回值**；替换仅对已解析身份的
  String 参数生效；不触碰 NFC/支付/DB 写入；未连接/操作任何设备（本轮纯静态，荣耀设备零风险）；
  面板缓存删除仅限本应用私有 originals/cache 目录内按卡哈希命名的文件。
- 首次后台构建曾被系统终止（exit 137，daemon 未起），改前台重跑成功；与代码无关。

## 7. 交付

- `dist/CardPersonality-v0.2.33-oppo-553.apk` 与 `dist/药做卡面-v0.2.33-oppo-553.apk`（内容相同，
  debug 签名，54,666,957 B，sha256 同上）。原产物在 `app/build/outputs/apk/debug/app-debug.apk`。
- 安装：`adb install -r -d`（荣耀机可直接装，OPPO 侧改动不影响荣耀链路；OPPO 效果待有设备复测）。

## 8. 关键注意事项 / 交接备注

1. **OPPO 引擎现为 r17**：诊断报告 engine_state `engineVersion=r17`、`moduleVersion=0.2.33`；
   `refresh` 日志新增 `reloaded=N`；`classProbes.NfcCardRoomDao_Impl` 在 5.52+ 应为 true（DAO 真正生效）。
   其他 Agent 做诊断解析时注意这些字段语义变化。
2. **PLQ110 复测要点**（有 OPPO 设备时）：打开卡包列表 → replaceCount>0、`face-applied` 出现；
   应用卡面时钱包已停在列表 → `refresh views=N reloaded>0` 且画面即时更新；钱包内设置卡面主题 →
   编辑器原图为该主题（faceUrl 显示为本地路径、original-saved 出现）；重置主题 → 恢复远程默认。
3. **面板合并语义未动**：`faceUrl ?: old` 保留；OPPO 原生自定义活跃时引擎上报本地路径而非 null，
   这是绕过合并保留旧值的设计，勿改回 null。
4. **refreshOriginal 现在同时清 URL 下载缓存**（荣耀/小米/OPPO 通用）：语义是「刷新即弃旧缓存」，
   若后续有 Agent 依赖下载缓存常驻需注意。
5. 小米侧 r2-r4、荣耀侧 v0.2.32-33 成果未触碰；`repo/` 未同步（本轮不发 PR）。发版时需把
   `app/src`、`work/re/oppo/OPPO-5.53.0-ADAPTATION.md` 一并镜像。
6. 5.53.0 的 `f1` 已不是加载器、`s1` 变成加载器——**任何按旧白名单/旧名字的分析都已过时**，
   后续适配请以形状发现 + 本报告 dex 证据为准。
7. 本轮未做任何实机操作（含荣耀设备）；用户设备安全红线（禁硬重启等）未被触及。

## 9. 崩溃热修 r17h（2026-12-15 23:30 追加）

**用户报告：装 r17 后欧加钱包直接闪退，无法验证卡面。**

### 9.1 定位（依据 PLQ110 新日志 diagnostic_20261215-230251.txt + 完整 verbose 日志）

- r17 注入本身成功：hooks=59/59、missed=0、6 卡上报、`PayCardInfo#getCardImg` 命中、原生自定义卡
  （****4D04）faceUrl 已报为本地路径 `/data/user/0/com.finshell.wallet/files/EntranceLogo/…png`、
  交通卡面 v3 已存盘 → **§5 的适配与两项缺陷修复均生效**。
- 但主进程 **pid 15171**（23:01:56 装 r17）在 23:01:58 `flushed queued cards=1` 后**无任何 Java
  异常即静默死亡**，23:02:06 新主进程 pid 19527 重生（约 10s 寿命）→ **native 级崩溃**。
- `flushed queued cards=1` 证明 **DAO 兜底 hook 在 Room 数据库初始化关键路径上已触发**（r16 因
  `db.*Dao_Impl` 类找不到从未安装 DAO hook，故此前稳定运行数小时）。崩溃落在 DB 初始化期、卡面 UI
  渲染之前 → **DAO hook 为头号嫌疑**。verbose 日志中其余 FATAL 均为百度输入法/heytap cloud 等无关应用。

### 9.2 热修改动（稳定性优先，保留全部真实适配）

| 改动 | 说明 |
| --- | --- |
| **关闭 DAO 兜底** | `DAO_FALLBACK_ENABLED=false`，`hookDaoQueries` 首行返回。头号嫌疑；仅「不打开 UI 也上报卡片」的兜底用途，模型 getter 已覆盖全部 6 卡，核心功能不受影响。代码保留，待实机验证后再启用 |
| **CNIV 回退显式名单** | 恢复 `CNIV_NAMES`（r16 已验证稳定集，14 个名字，含 5.53 消费页 `i1`；去掉 r16 误钩的布尔检查助手 F0）。撤销「按形状钩全部 String 首参方法」——该改动未经实机验证，预防性回退；5.53 适配不丢 |
| 引擎标记 | `engineVersion`/HLog `r17`→**r17h** 便于诊断区分 |

**保留不动**：模型类新包名+别名、PayCardInfoExtra、EntranceCard getter、loadBitmapSync 4 参适配、
原生自定义卡面优先（localCustomFace + setLocalImgPath 观测 + 面板下载缓存失效）、应用后即时刷新
（viewToLastUrl 登记 + 主线程 refreshAll + URL 优先 lookupIdentity）。

### 9.3 热修验证与交付

- `scripts/build.ps1 -Tasks ":app:testDebugUnitTest :app:assembleDebug"` 成功；41/41 单测通过。
- 产物 dex 含 `r17h`/`setImageUrlByTemp`/新 PayCardInfo/`loadBitmapSync`；versionName 0.2.33 / versionCode 1 未变。
- 交付：`dist/CardPersonality-v0.2.33-oppo-553-hotfix.apk` 与 `dist/药做卡面-v0.2.33-oppo-553-hotfix.apk`
  （54,666,957 B，sha256 `e558d8f2b5a18e86e4d837646d9e489041f6fb9746512e2046edb08d63248cac`）。
- 构建日志：`work/build-logs/qoder-oppo-553-hotfix.log`。

### 9.4 交接备注（热修）

1. **r17h 诊断特征**：`engineVersion=r17h`、`daoHooksInstalled=false`、`classProbes.NfcCardRoomDao_Impl=false`、
   cniv-hooks methods=14（r17 为 24）。其他 Agent 解析诊断时据此区分 r17/r17h。
2. **若 r17h 仍闪退**：下一步嫌疑是新增模型 getter（PayCardInfo/EntranceCard 等）的 after-hook 在初始化期
   触发，或 CNIV 名单中某方法；需崩溃时刻的 tombstone/logcat（`adb logcat -b crash` 或
   `/data/tombstones/`）精确定位。本轮日志未捕获到 Java 堆栈（native 崩溃）。
3. **DAO 与 CNIV 形状发现均为可恢复项**：代码保留，待有 OPPO 实机逐项验证后再启用，勿在无实机时盲目打开。
4. 荣耀/小米侧不受热修影响（改动仅在 OPPO 引擎）。

## 10. 黑屏热修 r17h2（2026-12-16 00:20 追加）

**用户报告：PKB110 机主装上正确的 0.2.33 后，钱包不闪退但黑屏；LSP 日志里看不到本模块日志。**

### 10.1 日志核对（diagnostic_20261216-000716.txt）

- 应用版本 **0.2.33**、`engineVersion=r17h`、hooks=42/42、missed=0、`daoHooksInstalled=false`（DAO 已关）、
  4 进程心跳、`replaceCount=2`/`fileReplacements=2`/`faceSource={file:4}`，2 张交通卡 `replace-hit`+`face-applied`，
  oplog 无错误 → **r17h 已生效、核心替换正常、钱包进程存活（非崩溃）**。
- 「LSP 日志无本模块日志」与桥接心跳矛盾：心跳正来自模块进程，模块确在运行（机主可能看错日志文件；
  诊断第 2 节也显示面板无 root 读不到 modules_*.log）。
- **tombstones 全是 12-06 旧文件**，与本次 12-16 黑屏无关；黑屏非 native 崩溃，本就不产生 tombstone。

### 10.2 根因推断（对比 PKB110 上能正常显示的 r16/0.2.13）

r16 在 5.53 上：`loadBitmapSync` 因 2 参签名失配**从未钩上**、`refreshAll` **不主动重载**（views=0）→ 显示正常。
r17h 新增两处渲染干预，正是黑屏嫌疑：
1. **主动刷新重载**：桥接因多进程竞争**每 ~2s 重连**（oplog 持续 connected/config received），r17h 每次 CONFIG
   都主线程重载已登记卡面视图 → Glide 请求被不停取消/重启 → 卡面恒黑。
2. **亮度 loadBitmapSync 返回覆盖**：r17h 首次在 5.53 钩上 4 参版本并覆盖返回值，干预渲染 adjacent 路径。

### 10.3 r17h2 改动（可恢复门控，与 DAO 同模式）

| 门控 | 值 | 说明 |
| --- | --- | --- |
| `ACTIVE_REFRESH_ENABLED` | false | refreshAll 仅清缓存+记日志，不再主动重载视图（回到 r16 行为）；CNIV before-hook 仍在每次自然绑定时替换 URL，卡面照常生效（重新绑定/翻页刷新） |
| `BRIGHTNESS_SYNC_HOOK_ENABLED` | false | 关闭 H-E `loadBitmapSync` 返回覆盖；**保留** r16 已验证的 he2 `fetchBrightnessUnderTextView*` URL 参数替换 |

保留不动：CNIV 显式名单替换、模型类新包名+别名、原生自定义卡面优先、URL 优先 lookupIdentity、DAO 关闭。
引擎标记 `r17h`→**r17h2**。代码均保留，待实机验证后逐项恢复（主动刷新需先做 version-diff 防抖）。

### 10.4 验证与交付

- 构建成功；41/41 单测通过；dex 含 `r17h2`；versionName 0.2.33 / versionCode 1 未变。
- 交付：`dist/CardPersonality-v0.2.33-oppo-553-hotfix2.apk` 与 `dist/药做卡面-v0.2.33-oppo-553-hotfix2.apk`
  （54,666,957 B，sha256 `b200f0ea42c0fbeb624e909bb9e56f5b82b350bb6aa39f43b5143f00a4c2972c`）。
- 构建日志：`work/build-logs/qoder-oppo-553-hotfix2.log`。

### 10.5 交接备注（r17h2）

1. 诊断特征：`engineVersion=r17h2`、refresh 日志含 `(active refresh disabled)`、无 `he:...loadBitmapSync` 钩子行。
2. **若 r17h2 仍黑屏**：嫌疑转向 CNIV 替换本身或 he2 URL 替换；需机主提供**黑屏时刻**的 logcat（`adb logcat -d *:E`）
   与一张黑屏截图，并确认是「整个钱包黑」还是「仅卡面黑」。本轮 tombstone 无效（旧文件）。
3. 主动刷新（problem 2 的「应用后即时显示」）暂以 r16「翻页刷新」行为替代；恢复前必须实现 version-diff 防抖，
   否则桥接 2s 重连会再次刷黑。
4. 架构优化（用户已选「重组+后端适度优化」+荣耀实机回归）按用户指示**暂缓**，先修稳 OPPO。

## 11. 整页黑屏真根因修复 r17h3（2026-12-16 00:40 追加）

**用户补充关键事实：黑屏是「整个钱包页面」黑，不是单卡面黑；且暂不向机主发送 r17h2。**
此事实推翻了 §10 的「卡面刷新/亮度」假设，据此重审代码找到**确定性无限递归 bug**。

### 11.1 真根因（代码级可证，非猜测）

`EntranceCard.getLocalImgPath` 被钩 → after-hook `recordModel` → `syncLocalCustomFace` →
`localCustomOf` → `firstGetter(card, "getLocalImgPath")` → **反射再次调用被钩住的 getLocalImgPath**
→ 再触发 after-hook → …**无限递归** → `StackOverflowError` → 钱包卡包页数据绑定失败 →
**整页黑屏**。特征吻合：非 native 崩溃（无 tombstone）、模块其他进程仍心跳、r16 不钩
EntranceCard.getLocalImgPath 故正常、r17h/r17h2 均含此递归（**r17h2 仍会黑屏，幸亏未发送**）。
setter 重置分支 `firstGetter(card,"getCardImgUrl")`  likewise 会触发被钩 getter（次级重入）。

### 11.2 r17h3 修复

| 改动 | 说明 |
| --- | --- |
| `localCustomOf` 改**直接读字段** | `fieldByName(card,"localImgPath").get(card)`，不再调用被钩的 getter，从源头消除递归 |
| `recordModel` 加**线程级重入守卫** | `recording: ThreadLocal<Boolean>`；重入直接返回，body 移入 `recordModelInner`，try/finally 复位 |
| `setLocalImgPath` after-hook 同样加守卫 | 防止 setter 内 `firstGetter(getCardImgUrl/getCardImg)` 触发嵌套观测 |

§10 的两处门控（`ACTIVE_REFRESH_ENABLED=false`、`BRIGHTNESS_SYNC_HOOK_ENABLED=false`）**本轮保留关闭**：
真根因是递归而非它们，但为稳妥先保守关闭，待机主确认 r17h3 整页显示正常后再逐项恢复
（主动刷新恢复前建议加 version-diff 防抖；亮度恢复后即恢复自定义卡面文字色自适应）。

### 11.3 验证与交付

- 构建成功；41/41 单测通过；dex 含 `r17h3`；versionName 0.2.33 / versionCode 1 未变。
- 交付：`dist/CardPersonality-v0.2.33-oppo-553-hotfix3.apk` 与 `dist/药做卡面-v0.2.33-oppo-553-hotfix3.apk`
  （54,666,957 B，sha256 `aa44961fb4f16b1d920da834a93e1e5a8163e6bb84011b452fa1cc3cfd54855e`）。
- 构建日志：`work/build-logs/qoder-oppo-553-hotfix3.log`。

### 11.4 交接备注（r17h3）

1. 诊断特征：`engineVersion=r17h3`。递归消除后 EntranceCard 门禁卡观测应正常出现在 model-record，
   且不再 StackOverflow；整页应正常渲染。
2. **教训（重要）**：hook 住某 getter 后，after-hook 内部**绝不能再反射调用同一被钩 getter**——
   会无限递归。读自身属性一律走字段（`fieldByName`）或加重入守卫。后续新增观测 hook 务必遵守。
3. 若 r17h3 仍异常：需黑屏时刻 logcat（`adb logcat -d *:E`，应能看到 StackOverflowError 是否消失）+截图。
4. 待 r17h3 实机确认正常 → 再恢复亮度/主动刷新（逐项、带防抖）→ 然后才做架构优化。
