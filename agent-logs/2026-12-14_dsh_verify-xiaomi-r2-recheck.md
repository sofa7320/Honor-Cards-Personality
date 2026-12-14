# 2026-12-14 · DSH verifier · 小米卡面 hook r2 + 三侧日志重构 复核（recheck）

## 智能体身份
- 名称：`8bf81624-782b-4b19-b5a9-3375e3faa852`（verifier / 狗鑫，DeepSeek Harness agent）
- 角色：独立审查复核（只读 `app/src/main/**`；无小米真机，仅静态 + 构建/单测）

## 工作时间
- 开始：2026-12-14 18:35（Asia/Shanghai）
- 结束：2026-12-14 18:47
- 当前状态：**已完成**（结论：**仍需修改**，见下）

## 复核对象（当前工作区，修复后）
- 新增 `app/src/main/java/com/cardpersonality/honor/hook/xiaomi/XiaomiFacePolicy.kt`
- 修改 `XiaomiFaceHookEngine.kt`（resolveFaceFor 门禁 / 掩码 / keyHint）、`XiaomiBridge.kt`（resolveFace 参数 / maskUrlForLog）、`DiagnosticExporter.kt`（runCommand / 第 3 段 / SHARED_SOURCES）
- 新增 `app/src/test/java/com/cardpersonality/honor/hook/xiaomi/XiaomiFacePolicyTest.kt`
- 源码 mtime：18:26–18:40:03（均早于 lead 构建 18:40:13）

## 构建与单测（独立复现）
- 命令 A：`pwsh -NoProfile -File scripts/build.ps1 -Tasks ':app:testDebugUnitTest :app:assembleDebug'` → BUILD SUCCESSFUL
- 命令 B（强制真跑，绕过 up-to-date/cache）：`-Tasks ':app:cleanTestDebugUnitTest :app:testDebugUnitTest :app:assembleDebug --no-build-cache --rerun-tasks'` → **BUILD SUCCESSFUL，46 tasks executed**；日志 `work/tmp_verify_r2recheck_build.log` / `work/build-logs/gradle-*.log`
- 命令 C（clean 基准）：`-Tasks ':app:clean :app:testDebugUnitTest :app:assembleDebug'` → **BUILD SUCCESSFUL**，APK 与 B 完全一致
- 单测：`DexClassIndexTest tests=1 failures=0 errors=0 skipped=0`；`XiaomiFacePolicyTest tests=4 failures=0 errors=0 skipped=0` → **5/5 通过**
- 单测 system-out（真实 APK）：`dex=3 classes=18630 failed=[]`；`CustomGlideUrl -> com.miui.tsmclient.util.o0`；`super -> y3.h source=GlideUrl.java`；`RequestManager -> [com.bumptech.glide.l$a, com.bumptech.glide.l$b, com.bumptech.glide.l]`；`CardInfo subclasses=14`
- **APK 哈希不一致（需 lead 确认）**：我的 B/C 两次独立构建均产出 **50,589,674 B / sha256 `DFB17F533282E711C6BA04DF68DADE369232877858DAFE551E73DA2D839CAE56`**，**不是** `AC6A92C6…`（54,063,949 B）。主 dex 内容与 r5 基本一致（13 dex 合计 48,978,556 B，比 r5 多 3,992 B ≈ 新增 XiaomiFacePolicy/测试相关），非 dex 条目合计仅 ~1.80MB；clean 构建与 `--rerun-tasks --no-build-cache` 结果一致 → 当前源码/依赖的确定性产物是 50.59MB。r5/r6 的 54.06MB 日志中 `mergeExtDexDebug`/`mergeLibDexDebug` 均为 UP-TO-DATE，推测冻结 APK 来自含旧缓存的增量状态（多出 ~3.47MB 外部库 dex）；工作区已不存在 54,063,949 B 的副本，无法复算 AC6A。**建议 lead 以 clean 构建重新冻结并在文档中更新哈希/大小。**

## 产物静态校验（以我重建的 DFB17F53… 为准）
- `META-INF/xposed/{java_init.list,module.prop,scope.list}` 齐全；scope 含 `com.miui.tsmclient` ✓
- dex（classes4）：`XiaomiFaceHookEngine`、`DexClassIndex`、**`XiaomiFacePolicy`**、字符串 `CustomGlideUrl.java`、`RequestManager.java` ✓
- `versionCode=1 / versionName=0.2.31` ✓

## 逐条复核

### P1 — 部分关闭；**仍残留“known 自引用”后门（阻断）**
已确认关闭的部分：
- 代码中已删除 `lenient` 分支；`resolveFaceFor` 现为 `if (!XiaomiFacePolicy.isCardCandidate(known, looksLikeCardFace(url))) { skippedNonFace++; return null }`，通过门禁后才 `recordCard` 与解析 face ✓
- `XiaomiBridge.resolveFace(identity, allowTypeDefault)` 为 false 时只用精确键 `"$walletPackage|${identity.type}:${identity.id}"`（与 `WalletScope.configFileKey` 的 `pkg|type:id` 一致）；`faceUri()` 仍默认 true（未被替换路径调用）✓
- `XiaomiFacePolicyTest` 4 条覆盖 isCardCandidate / allowTypeDefault 的纯函数真值表 ✓

**残留问题（P1 阻断）**：
1. `resolveFaceFor` 对 `known=false、strict=true` 的 URL 仍然调用 `recordCard(identity, url, ...)`，而 `recordCard` 内部会 `aliasUrl(faceUrl, finalIdentity)` 写入 `urlToIdentity[url]` 与 normalized 键。→ **第二次加载同一 URL 时 `known=true`**，`allowTypeDefault(known)` 变为 true → 若配置了按类型默认卡面，该泛图片仍会被替换。`known` 的“earlier pass recorded it”语义正是后门。
   - 触发条件：非卡面 UI 图通过 `looksLikeCardFace`（仅要求 宽松过滤 + 扩展名/大尺寸段/transform；如 `bg_xxx.png` 等带图片扩展名的横幅/插图即可）；同进程内该 URL 被再次加载（滚动/重进页面/多 View）。
   - 同时首次即会把该类图上报为 `u_<hash>` 的“小米交通卡”虚假卡片（面板污染仍在，只是范围从“几乎所有 UI 图”缩到“带图片扩展名/大尺寸段的 UI 图”）。
2. `faceByUrl = XiaomiBridge.resolveFaceByUrl(url)` 的 `urlAliases` 仍含 **basename 别名**（未做唯一性校验）；若推送卡面的文件名（如 `image.png`）与某 UI 图同名，该 UI 图会直接 `faceByUrl != null → known=true` 并被替换成卡面（与上一轮 P3 同源，未修）。
- 建议：`recordCard`/`aliasUrl` 仅对 **CardInfo getter 已观测** 的 URL（或 `faceByUrl` 精确 raw/noQuery 命中）执行；strict-only URL 不入 `urlToIdentity`、不上报卡片、不允许 type-default；`allowTypeDefault` 依据单独的 `cardInfoObservedUrls` 集合而非 `urlToIdentity`；basename 别名仅在全局唯一时启用。为“strict-only URL 重复观测仍不得 allowTypeDefault”补一条可测的决策函数单测（当前 Policy 仅测真值表，不覆盖自引用）。

### P2-1 `runCommand` 无限阻塞 — **已关闭**
- stdin 立即关闭；stdout/stderr 由 daemon 线程 `read(CharArray)` 持续排空（512K 字符上限，超限继续读丢弃避免子进程阻塞）；`process.waitFor(timeoutMs)` 强制超时；超时 `destroyForcibly()` + `done.await(400ms)` 返回部分输出 + 超时提示；正常退出 `done.await(800ms)`；`done.countDown()` 在 finally；`output` 访问加锁。无死锁/无限等待路径（读线程为 daemon，latch await 全部有界）✓
- 小提示（非阻断）：超时后子进程若未立刻退出，daemon 读线程可能短暂留存；`destroyForcibly` 后未 `waitFor` 回收僵尸（进程 reaper 会处理）。

### P2-2 荣耀侧卡片字段/过滤 — **已关闭**
- 先按 `wallet` 过滤（空或 `com.hihonor.wallet`）；改用 `identity` 并 `maskIdentity()`；`hasCustomFace` 移除、改为 `faceUrl=有/无`；计数文案 `getReport 卡片数：N（报告总计 M）` ✓

### P2-3 日志泄露 — **部分关闭**
已修：引擎 `url-recorded`/`card`/`cardinfo` 的 id → `maskIdentityForLog`（`****`+后4位）；`lastReplacement.key` → `keyHint=sha256(fileKey).take(12)`（原 `key` 已移除）；`XiaomiBridge` 的 `replace-hit`/`replace-miss`/`put-ok` URL → `maskUrlForLog`（len+sha+scheme+host+path前64+queryKeys，不含 query 值）✓
**残留（应修）**：
- `XiaomiBridge.onPut` 的 `oplog("put-ok", "$fileKey v=…")` 仍把 **原始 `$fileKey`**（`com.miui.tsmclient|type:<卡号>`）写入 OpLog；`put-fail`（`${fileKey.take(60)}`）与 `del-ok`（`fileKey.take(80)`）同样保留原始 fileKey → 第 5 段诊断原样输出，仍泄露卡号。
- 对应 `HLog.i("Xiaomi bridge: face stored $fileKey …")` 进入 logcat/LSPosed 日志尾部（诊断第 2 段会附 120 行 LSPosed 模块日志）→ 同样泄露 fileKey。建议三处 OpLog 与 HLog 一并改用 `sha256(fileKey).take(12)` 或 `maskIdentityForLog`。
- `maskUrlForLog`/`maskForState` 保留 path 前 64/80 字符（若路径中含卡号/令牌仍会泄露）——非阻断建议对 path 的数字段/长随机段再做掩码。

### 非阻断顺手修 — **已关闭**
- `SHARED_SOURCES` 已加入 `render`、`ui` ✓

## 结论
- **仍需修改**：
  1. **P1 残留（阻断）**：strict-only URL 仍被 `recordCard→aliasUrl` 自引用，二次加载后 `known=true` → 重新允许 type-default 并误替换泛 UI 图，且首次仍会生成虚假卡片上报；`urlAliases` basename 未做唯一性校验也会让 `known` 被同名 UI 图命中。
  2. **P2-3 残留（应修）**：`put-ok`/`put-fail`/`del-ok` 的 OpLog 及 `HLog face stored` 仍输出原始 `fileKey`（含卡号）。
  3. **产物哈希不可复现（需 lead 处理）**：当前源码的 clean / no-cache 确定性构建为 `DFB17F53…`（50,589,674 B），非 `AC6A92C6…`（54,063,949 B）；建议以 clean 构建重新冻结并更新文档哈希。
- 已确认修复：P2-1、P2-2、P2-3 的引擎/URL 部分、SHARED_SOURCES、单测 5/5（含 XiaomiFacePolicyTest 4 条）通过；类型安全/空指针/死锁检查未发现新问题（`resolveFace` 新参数有默认值、调用点编译通过；`runCommand` latch/锁均为有界）。

## 交接备注
- 本轮只读 `app/src/main/**`，仅写本日志与 `work/` 下验证日志；未触碰 lead 日志。
- 若修复 P1 自引用后重冻结，请再次给新哈希；建议先 `:app:clean` 再 `:app:testDebugUnitTest :app:assembleDebug` 取确定性产物，避免旧 ext/lib dex 缓存导致哈希/大小漂移。
- 无小米真机：小米侧“实际替换”仍仅到静态/构建/单测层；建议修复后用小米真机验证 `o0.i` 返回 File 后 `CardInfo.getCardArt` 观测→type-default 路径仍生效（即 `known=true` 的正向路径不要被误伤）。
