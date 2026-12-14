# 2026-12-14 · DSH verifier · 小米卡面 hook r2 + 三侧日志重构 第三轮（最终）复核

## 智能体身份
- 名称：`8bf81624-782b-4b19-b5a9-3375e3faa852`（verifier / 狗鑫，DeepSeek Harness agent）
- 角色：独立审查最终复核（只读 `app/src/main/**`；无小米真机，仅静态 + 构建/单测）

## 工作时间
- 开始：2026-12-14 18:46（Asia/Shanghai）
- 结束：2026-12-14 18:53
- 当前状态：**已完成 — 终审结论：通过**

## 复核对象（当前工作区，第三轮修复后）
- `XiaomiFacePolicy.kt`（重写为纯“正面证据”策略）、`XiaomiFacePolicyTest.kt`（5 条）
- `XiaomiFaceHookEngine.kt`（删除启发式；`cardArtObserved`；`Product` 车钥匙 getter；resolveFaceFor 新门禁）
- `XiaomiBridge.kt`（`urlAliases` 去 basename；`loadUrlMap` 过滤；basename 唯一性兜底；`maskFileKey`/`maskPath`/`maskUrlForLog`）
- `DiagnosticExporter.kt`（`maskUrl`/`maskPathSegments`）
- 源码 mtime 18:46:29–18:47:22；lead clean 日志 `work/build-logs/lead-xiaomi-r7-clean.log`

## 独立 clean 构建与单测（PASS）
- 命令：`pwsh -NoProfile -File scripts/build.ps1 -Tasks ':app:clean :app:testDebugUnitTest :app:assembleDebug'`
- 结果：**BUILD SUCCESSFUL**（46 tasks；本会话日志 `work/tmp_verify_r2recheck2_clean.log`）
- 产物：**50,589,674 bytes**，sha256 **`C2DCF50F65EA5AC91BC79F7ECDC0F200E1EE5F15601950BC0ED1EE36C8474437`** — 与 lead r7 clean 冻结值 **完全一致** ✓
- 单测：`DexClassIndexTest` tests=1 failures=0 errors=0 skipped=0；`XiaomiFacePolicyTest` tests=5 failures=0 errors=0 skipped=0 → **6/6 通过**
- `DexClassIndexTest` system-out：`dex=3 classes=18630 failed=[]`；`CustomGlideUrl -> com.miui.tsmclient.util.o0`；`super -> y3.h source=GlideUrl.java`；`RequestManager -> [l$a, l$b, l]`；`CardInfo subclasses=14`
- 产物静态校验（C2DCF50F…）：`META-INF/xposed/{java_init.list,module.prop,scope.list}` 齐全、scope 含 `com.miui.tsmclient` ✓；classes4 含 `XiaomiFaceHookEngine`(98)/`DexClassIndex`(67)/`XiaomiFacePolicy`(3) 及 `CustomGlideUrl.java`/`RequestManager.java`/`tier=basename` ✓；`versionCode=1 / versionName=0.2.31`、label 药做卡面 ✓

## 逐条复核

### P1 — **已关闭（无自引用后门）**
- 启发式已彻底移除：`XiaomiFaceHookEngine.kt` 中 `looksLikeCardFace` / `looksLikeCardFaceLenient` / `IMAGE_EXTENSIONS` / `NON_FACE_WORDS` 引用数 **0**；`XiaomiFacePolicy` 仅 4 个布尔输入，无任何 URL 形状输入 ✓
- `cardArtObserved` 写入点仅 `reportCardInfo()`（L569-570），而 `reportCardInfo` 只由 `hookCardArtGetter` 的 after-hook 调用（真实卡面 getter：CardInfo/子类/Product）✓
- `urlToIdentity` 写入点仅 `aliasUrl()`（L732-733），`aliasUrl` 仅被 `reportCardInfo()`（observed）与 `resolveFaceFor()` 通过门禁后调用；`recordCard` 仅被 `reportCardInfo` 与门禁后的 `resolveFaceFor` 调用 → 未知 URL 不进入任何集合/别名/上报 ✓
- `resolveFaceFor` 门禁：`isCardCandidate(observed, faceByUrl != null, recorded)`，不通过直接 `skippedNonFace++; return null`（不 recordCard/不 alias/不替换）；`allowTypeDefault` 仅 `observedFromCardGetter` → 重复加载未知 URL 永远是 false（`XiaomiFacePolicyTest` 的 “repeated observations … cannot escalate” 锁死）；`exactPushedFaceUrl` 与 `previouslyRecorded` 均不解锁 type-default ✓
- 车钥匙正向证据：`hookCardArtGetters` 追加 `com.miui.tsmclient.entity.Product`；`reportCardInfo` 对 Product 固定 `CARKEY`；`NAME_GETTERS` 增 `getProductName` ✓
- basename 别名：`urlAliases` 不再生成 basename 变体；`loadUrlMap` 跳过不含 `'/'` 的旧持久化别名；`resolveFaceByUrl` 先走完整别名 `faceForAlias`，未命中才 basename 兜底，且要求 `urlPersist` 中同 basename 的条目只对应**唯一 fileKey**（出现第二个不同 fileKey 即 `ambiguous=true` → miss）；`resolveFaceByKey(ownerKey)` 再校验文件存在与版本 ✓（basename 匹配小写、去 query/fragment）

### P2-3 — **已关闭（本轮 Xiaomi 路径）**
- `XiaomiBridge`：`put-ok`、`put-fail`、`del-ok` 与 `HLog.i("face stored …")` 全部改用 `maskFileKey = "k_" + sha256(fileKey).take(12)` ✓（grep 确认无其它 HLog 打印 fileKey/URL；`config received` 仅打印长度）
- 引擎：`cardinfo`/`url-recorded`/`card` 的 id → `maskIdentityForLog`；`replace` → `mask()`（host+sha10）；`lastReplacement.key` → `keyHint=sha256(fileKey).take(12)`；无原始 id/URL/fileKey 进入 engineStateJson 或 OpLog ✓
- URL 掩码：`XiaomiBridge.maskUrlForLog` path 经 `maskPath`；引擎 `maskForState` path 经 `maskPathSegments`；`DiagnosticExporter.maskUrl` path 经 `maskPathSegments`、query 值一律 `=***`；三处规则一致（纯数字段 ≥6 或全 hex 段 ≥12 → `***`），不含 query 值 ✓

### 上一轮已关闭项（回归确认）
- P2-1 `runCommand`：stdin 关闭 + daemon 读线程排空（512K 字符上限）+ `waitFor(timeout)` + `destroyForcibly` + 有界 `latch.await`；未见改动回退 ✓
- P2-2 第 3 段：按 `wallet` 过滤（空或 `com.hihonor.wallet`）、`identity` 键 + `maskIdentity`、`faceUrl=有/无`、计数 `N（报告总计 M）` ✓
- `SHARED_SOURCES` 含 `render`/`ui` ✓

## 剩余非阻断建议（不影响本轮通过）
1. **basename 兜底仍可被“同名泛图”命中（极低概率）**：唯一性守卫只防两张卡同名；若仅推送过一张卡且其文件名很通用（如 `image.png`），任意同 basename 的 UI 图仍会命中 basename 兜底 → `faceByUrl != null` → 记为卡片并替换成该卡面。建议 basename 兜底再加 path 末两段或 host 匹配，或仅保留给带签名的原 URL 同路径变体。
2. **桥接层既有日志含原始 scoped fileKey（全钱包通用，非本轮引入）**：`PanelBridgeServer`/`FaceRepository` 的 `push-face-broadcast`、`push-face`、`push-face-skip`、`push-config` 等 `OpLog.record(..., "bridge", …)` 仍写 `key=$fileKey`（`pkg|type:id`），经诊断第 6 段（共享）与第 3/4/5 段可见，honor/oppo 同样存在。建议在 `OpLog.record` 或这些调用点统一改为哈希/尾 4 位。
3. `maskPathSegments` 仅掩码纯数字段（≥6）与纯 hex 段（≥12）；含字母的数字串/短令牌（如 `v2_123456789`、5 位数字）不掩码，可按需加强。
4. 之前提出的低风险项仍在（不阻断）：`DexClassIndex` 用 UTF-8 而非 MUTF-8 解字符串（非 BMP 字符会替换；类名/source_file 当前为 ASCII）；`buildIndex` 兜底仅 `classCount==0` 触发；CI 无小米 APK 时 `DexClassIndexTest` 以 `assumeTrue` 跳过（本地已真跑通过）；`cardArtObserved` 为进程内无界集合（每个经 getter 的 URL 一条，实际受卡片/图片数量约束）；`Product` 仅精确匹配该类本身（未含子类）。
5. 红线重申：`DiagnosticExporter` 仍按产品既有设计向 `/sdcard/Download/honor_cards_personality/logs` 写诊断报告（用户主动触发）；本轮改动未新增其它 /sdcard 写入。

## 结论
**终审：通过。**
- P1 自引用后门已无从发生（启发式删除、`cardArtObserved` 仅 getter after-hook 写入、`urlToIdentity` 无未知写入入口、allowTypeDefault 仅 getter 观测、basename 唯一性守卫到位）
- P2-3 Xiaomi 路径的 fileKey/URL 泄露已关闭（maskFileKey / maskIdentityForLog / keyHint / path 段掩码 / query 一律 ***）
- clean 构建可复现：**50,589,674 B / `C2DCF50F65EA5AC91BC79F7ECDC0F200E1EE5F15601950BC0ED1EE36C8474437`**，与 lead 冻结值一致；6/6 单测通过
- 无新引入的类型/空指针/死锁问题（纯布尔策略；`resolveFace` 新参数有默认值；`ConcurrentHashMap` 迭代为弱一致，无锁嵌套）

## 交接备注
- 本轮只读 `app/src/main/**`；仅新建本日志与 `work/` 下验证日志；未改动上一份日志或 lead 日志。
- 无小米真机：小米侧实际替换仍仅到静态/构建/单测层；建议真机验证时重点看 ① 卡包列表/卡面详情仍替换（`o0.i`→File）② 车钥匙 `Product.getCardArt()` 触发 `cardArtObserved` 后 type-default 生效 ③ 非卡面 UI 图不再出现在面板卡片列表、不再被替换。
- APK 已与 lead 冻结哈希一致，可交付；后续若再改源码需重新 clean 构建并更新哈希。
