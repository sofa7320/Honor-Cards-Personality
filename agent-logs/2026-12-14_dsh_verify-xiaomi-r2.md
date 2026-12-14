# 2026-12-14 · DSH verifier · 小米卡面 hook r2 + 三侧日志重构 独立审查

## 智能体身份
- 名称：`8bf81624-782b-4b19-b5a9-3375e3faa852`（verifier / 狗鑫，DeepSeek Harness agent）
- 角色：独立安全与正确性审查（只读 `app/src/main/**`；无小米真机，仅静态 + 构建/单测验证）

## 工作时间
- 开始：2026-12-14 18:31（Asia/Shanghai）
- 结束：2026-12-14 18:40
- 当前状态：**已完成**（结论：**需修改**，见下）

## 审查对象（当前工作区，含 lead 审查期间的 3 处追加修改）
1. `app/src/main/java/com/cardpersonality/honor/hook/xiaomi/DexClassIndex.kt`（新增，纯 JVM DEX 类索引）
2. `app/src/main/java/com/cardpersonality/honor/hook/xiaomi/XiaomiFaceHookEngine.kt`（r2 重写）
3. `app/src/main/java/com/cardpersonality/honor/ui/util/DiagnosticExporter.kt`（八段式报告）
4. `app/src/main/java/com/cardpersonality/honor/data/bridge/PanelBridgeServer.kt`（心跳按 walletKind 打标 + `pushFace` 路由守卫 `needsWalletSidePush`）
5. `app/src/main/java/com/cardpersonality/honor/ui/WalletCatalog.kt`（`XIAOMI_SUPPORTED_VERSION = 26.10.09.4.f`）
6. `app/src/test/java/com/cardpersonality/honor/hook/xiaomi/DexClassIndexTest.kt` + `app/build.gradle.kts`（仅 `testImplementation("junit:junit:4.13.2")`）
7. 追加：`XiaomiFaceHookEngine.buildIndex()`（dexElements 不可读时 `sourceDir/splitSourceDirs` 兜底）

## 构建与单测（独立复现）
- 命令：`pwsh -NoProfile -File scripts/build.ps1 -Tasks ':app:testDebugUnitTest :app:assembleDebug'`
  - 结果：**BUILD SUCCESSFUL**（首次全 UP-TO-DATE）
- 强制真跑：`-Tasks ':app:testDebugUnitTest --no-build-cache --rerun-tasks'`
  - 结果：**BUILD SUCCESSFUL，27 tasks executed**（日志 `work/build-logs/gradle-20261214-183*`，本会话另存 `work/tmp_verify_r2_test2.log`）
  - `test-results/testDebugUnitTest/TEST-…DexClassIndexTest.xml`：`tests=1 skipped=0 failures=0 errors=0`
  - system-out（真实 APK，`多端适配/小米智能卡.apk`）：
    - `dex=3 classes=18630 elapsed=105ms failed=[]`
    - `CustomGlideUrl -> com.miui.tsmclient.util.o0 (classes2.dex)`
    - `super -> y3.h source=GlideUrl.java`
    - `RequestManager -> [com.bumptech.glide.l$a, com.bumptech.glide.l$b, com.bumptech.glide.l]`
    - `CardInfo subclasses=14 sample=[BLECarKeyInfo, BankCardInfo, CarKeyCardInfo, PayableCardInfo, DCEPCardInfo]`
- APK 产物：`app/build/outputs/apk/debug/app-debug.apk` 54,063,949 B，sha256 **4C9D691711792CA4DEEEE5979FB6A60007FD2355B854D710DE2D83C65E6C8A32**（与 lead 最新冻结哈希一致）；`versionName=0.2.31`、`versionCode=1`、label 药做卡面。

## 产物静态校验（PASS）
- `META-INF/xposed/{java_init.list,module.prop,scope.list}` 均在 APK 内；`scope.list` 含 **com.miui.tsmclient**（另有 honor + 5 个欧加包）；源码目录 `app/src/main/resources/META-INF/xposed/*` 时间戳 2026-11-17（本轮未改）
- APK dex 含 `XiaomiFaceHookEngine`(95)、`DexClassIndex`(67)、字符串 `CustomGlideUrl.java`(2)、`RequestManager.java`(2)、`WALLET_CLASS_ALIASES`(1)、`hook alias mapped`(1)
- `versionCode=1 / versionName=0.2.31` 未变；`app/build.gradle.kts` 依赖仅新增 `testImplementation("junit:junit:4.13.2")`

## hook 契约交叉验证（dex_query / dexdump，PASS）
- `com.miui.tsmclient.util.o0`（classes2.dex，source=`CustomGlideUrl.java`，super=`Ly3/h;`）
  - `i(Ljava/lang/String;)Ljava/lang/Object;` access **0x0009 (PUBLIC STATIC)** ✓（engine 的 `isStatic + return Object` 形状匹配）
  - `c()Ljava/lang/String;` ✓（继承 GlideUrl 的 URL getter）
  - 反汇编进一步确认：`i()` 对非空 String 直接返回原 String，对空串 new `o0(i4.h(...))` —— 返回值声明为 Object，39 处调用点直传 `RequestManager.load(Object)` 成立
- `com.bumptech.glide.l;.t(Ljava/lang/Object;)Lcom/bumptech/glide/k;` ✓（RequestManager.load(Object)）
  - 该类仅 `t(Object)`/`u(String)` 命中 engine 的 load 形状（`d(Class)`/`s(Integer)` 不在允许参数集，不会误 hook）
- 单测 `CustomGlideUrl.java` 唯一性断言为 `==1`，与当前 APK 一致

## 通过项（逐条）
- **fail-open**：`XposedDispatch.dispatch` 整体 try/catch；`XiaomiFaceHookEngine.install` 各段 try/catch；worker 发现整体 try/catch/finally；每个 before/after hook 回调体内 try/catch（异常绝不上抛钱包进程）；`XiaomiBridge` 全部 I/O try/catch；`hookLogged` 自身 catch 并返回 null。
- **索引失败兜底**：`DexClassIndex.fromClassLoader/fromFiles/fromDexBytes` 全部吞异常并返回可用（可能空）索引；单测 `failed=[]`；`buildIndex` 在 classCount==0 时用 `ProviderClient.appContext().applicationInfo.sourceDir/splitSourceDirs` 兜底（try/catch，worker 线程）。
- **类型安全**：工厂 hook 仅接受 `static (String)->Object`（实测 0x0009），`param.setResult(File)` 对 Object 返回类型安全；RequestManager 仅在参数为 `Object`/`File` 时替换 `args[0]`，`String`/`Uri` 只记录不替换（并写 `xiaomi_rm_skip_*` 限频日志）；不修改其他参数。
- **线程/ANR**：dex 解析只在命名 worker 线程（`worker.execute`）；socket 连接也在 worker（`connectLoop`）；`XiaomiBridge.start` 仅同步读小 JSON（config/urls map）——轻微启动 IO；`sendLine` 为短写入 + try/catch；心跳在 `mainHandler` 每 15s。
- **诊断报告结构**：0 导航 + 1 公共 / 2 Root 与 LSPosed / 3 荣耀 / 4 OPPO / 5 小米 / 6 共享 / 7 卡片 / 8 异常，八段齐全；所有 root 调用都有 `runCommand` try/catch + 超时参数 + 失败文案；最终有 2MB 字节上限检查（超限返回错误）；OpLog 解析容错（`|` 分隔，坏行归 raw）。
- **分侧日志打标**：`XiaomiBridge.oplog` 固定 source=`xiaomi`；`PanelBridgeServer.mergeProcessHeartbeat` 按 hello 的 `walletKind=xiaomi`/包名归 `xiaomi`，否则 `oppo`；`pushFace` 新增 `needsWalletSidePush = walletPackage==null || WalletScope.isOppo(...)`，小米只走 socket broadcast + `push-face-broadcast` 日志，不再 3 端口×4 次无效重试。

## 问题清单（按严重度）

### P1（阻断：正确性，建议发布前修）— 泛图片 URL 会被当作“卡片”上报，且可能被“按卡类型默认卡面”替换
- 位置：`XiaomiFaceHookEngine.resolveFaceFor()`（factory 与 RequestManager 两条路径）
- 事实链（当前源码已复核）：
  1) `resolveFaceFor` 对通过宽松启发式的 URL **无条件调用 `recordCard(identity, url, ...)`**；`identityFor` 对无 id query 的 URL 生成 `u_<sha16>`，`readableName(url)` 还可能把文件名当作卡名 → 任何 `o0.i` 加载的广告/插图/背景图都可能变成一条 “小米·交通卡 / <文件名>” 的**虚假卡片上报**（进入 `report.json`，面板卡片列表可见），即使没有配置任何自定义卡面。
  2) `face = faceByUrl ?: XiaomiBridge.resolveFace(identity)`；`candidateKeys` 包含 **type-default** 键 `"<pkg>|type:<type>"`。当用户给小米交通卡配置“按卡类型默认卡面”时，同一批泛图片还会被**替换成该默认卡面**（非卡面图片被错误替换、UI 可见异常）。
- 影响：面板出现虚假卡片 + 钱包非卡面图片被误替换；非崩溃、非安全漏洞，但属本轮泛入口 hook 的核心正确性缺陷。
- 调用点证据（dexdump classes2.dex：39 处 `invoke-static …o0.i:`，按调用方法分组）包含明显非卡面用途：`CommonSingleLineItemView.setLogo`、`SlideView.c/.d`（轮播/横幅）、`CashierItem.a`（收银台）、`AppletUpgradeBulletinActivity.B0`（公告/推广）、`ServerIconRadioButtonPreference.f1`（服务器图标）、`ExtendTextPreference.g1`、`URImageView.a`、`CardInfoView.setIcon` 等 → **无自定义卡面时也会产生虚假 “小米交通卡” 上报；有 type-default 时还会替换这些 UI 图片**。
- 建议：
  - 仅当 `known`（exact URL alias 命中）或该 URL 已被 CardInfo getter 观测时才 `recordCard`；未知 URL 只做计数/诊断，不上报卡片；
  - `source == "factory"`（及 RequestManager 宽松分支）的替换只在 `faceByUrl != null` 或 `known` 时执行，未知 URL 不回退 type-default（或给 `resolveFace(identity, allowTypeDefault=false)` 加参数）；
  - 补 JVM 单测：未知 URL + type-default 存在时不得记录卡片、不得返回 face。

### P2（应修：诊断报告可用性）— `runCommand` 超时对“阻塞读”无效，导出可能无限等待
- 位置：`DiagnosticExporter.runCommand`
- 事实：先 `reader.readLine()` 读 stdout（循环中仅读到行后才检查 deadline），之后才 `waitFor(timeout)`；子进程 **stdin 未关闭**。若 `su -c ...` 在等待输入/授权（无输出且不退出），`readLine()` 会永久阻塞 → `export()` 的 IO 协程永不返回（About 页一直转圈，只能强退）。
- 建议：启动后立即 `process.outputStream.close()`；把 stdout 读取放到独立线程/协程，主线程 `waitFor(timeout)` + `destroyForcibly()`；或重定向到临时文件后按 `waitFor(timeout)` 检查大小读取（并清理临时文件）。

### P2（应修：诊断归类/字段）— 荣耀侧卡片列表取错字段且未按钱包过滤
- 位置：`DiagnosticExporter` 第 3 段
- 事实：`getReport` 返回的是**全局** `report.json`（含 honor/oppo/xiaomi 全部卡）；卡片 JSON 的 id 字段名是 **`identity`**，不是 `id`；`hasCustomFace` 也不在 report 卡对象中（在 FaceConfig）。因此第 3 段：`id` 恒为 `-`、`hasFace` 恒为 false，且 Xiaomi/OPPO 卡会出现在“荣耀侧”列表里。
- 建议：按 `c.optString("wallet") == Wallets.HONOR` 过滤并改用 `optString("identity")`；`hasCustomFace` 从 `FaceRepository.resolveConfig` 取（第 7 段已有此逻辑）。

### P2（应修：隐私/日志）— 诊断里存在未掩码的卡号与 URL 片段
- `XiaomiFaceHookEngine`：`oplog("url-recorded", ... id=${identity.id})`、`oplog("card", ... id=${finalIdentity.id})` 直接写入 `m_<cardId>` 或 `u_<hash>`；诊断第 5 段会把 xiaomi OpLog 原样输出 → **卡号（m_ 前缀来自 cardId 查询参数）进入报告**。
- `XiaomiBridge.resolveFaceByUrl` 的 `replace-hit`/`replace-miss` 写 `url=${rawUrl.take(80)}`（可能含签名 query 前段），同样进入报告。
- 建议：OpLog 统一用 `maskIdentity()`/`maskForState()`（host+path 截断+query keys）输出；或诊断导出时对 xiaomi 源再做一层掩码。

### 其余（非阻断，建议排期）
1. `SHARED_SOURCES`/分侧集合遗漏：实际写入的 `render`（FaceRepository.kt:381）与 `ui`（OppoFaceUrlPush.kt:36）不属于任何一段 → 诊断中丢失；`import` 在集合里但当前无写入。建议补 `render`/`ui` 到共享段。
2. `maskForState()` 保留 path（≤80 字符）与 query **keys**；若卡号/令牌出现在 path 中仍会泄露，建议对 path 再做数字段掩码。
3. `XiaomiBridge.urlAliases` 的 basename 别名（注释说 “unique” 但未做唯一性校验）：两张卡卡面文件名相同时可能互相命中 → 错卡面风险；建议仅在 basename 全局唯一时加入。
4. `DexClassIndex` 字符串解码用 `Charsets.UTF_8`（DEX 实为 MUTF-8/CESU-8），非 BMP 字符会被替换；类名/source_file 为 ASCII，故当前无影响，建议注释说明或按 MUTF-8 解码。
5. `buildIndex` 兜底只在 `classCount == 0` 触发；若索引非空但缺 `CustomGlideUrl.java`（部分 dex 不可读），不会重试。建议条件改为“按 source 找不到目标”时尝试 sourceDir 兜底一次。
6. 工厂路径按 source 找到的**所有**类都会 hook（当前 APK 恰好 1 个，单测断言 ==1）；未来若同 source_file 多类，会多 hook。建议限定 super source == `GlideUrl.java`（fallback 已这样做）。
7. 单测在 APK 缺失时 `assumeTrue` 跳过（CI 无 APK 时绿但未覆盖 discovery）；建议在 CI 报告/日志里显式标注 skipped 原因，或把 APK 作为可选 test fixture。
8. `DiagnosticExporter` 2MB 保护以字符数截断（`take(MAX/4)`），CJK 下实际约 1.5MB 安全；若含 4 字节字符理论上仍可能超限并返回错误而非截断——概率低。
9. `XiaomiBridge.sendLine` 在 hook 线程上同步写 socket；面板不读且缓冲满时可能卡住 Glide 线程（loopback + 小报文，风险低）；建议后续改为有界队列异步写。
10. `install()` 的 `installed` 检查非原子（`if (installed) return; installed = true`）；单进程一次 dispatch，风险低。
11. 红线核对：`DiagnosticExporter` 仍会向 `/sdcard/Download/honor_cards_personality/logs` 写诊断报告（MediaStore/Environment，用户主动触发，属既有产品功能，非本轮引入）。与“模块不得写 /sdcard”字面冲突，请确认红线是否仅指测试/智能体产物；本轮改动文件本身无新增 /sdcard 写入。

## 结论
- **需修改**：P1 泛图片被当作卡片上报 + 类型默认卡面误替换（`resolveFaceFor` 的 recordCard/type-default 回退）为发布前唯一阻断项；P2 三项（导出阻塞超时、荣耀侧字段/过滤、OpLog 卡号/URL 泄露）建议同轮修复。
- fail-open、类型安全（File 模型 vs Object 返回）、worker-only dex 解析、产物/元数据/版本/依赖红线均通过；构建与真实 APK 单测独立复现成功。

## 交接备注
- 当前工作区 APK 哈希 `4C9D6917…` 与 lead 冻结一致；如我构建后有人再改源码，需重跑 `:app:testDebugUnitTest :app:assembleDebug` 并核对新哈希。
- 无小米真机，未做设备侧验证（按要求）；小米侧“实际替换”仅到静态/构建/单测层，P1 的判断也基于静态路径推导（`resolveFaceFor` → `candidateKeys` type-default），建议修复后用小米真机或至少补一条 JVM 单测覆盖该决策（可给 `resolveFaceFor` 抽出可测纯函数）。
- 建议补的代码级单测：①泛 URL（无 alias、无 CardInfo 观测）在 type-default 存在时不得被替换；②`DiagnosticExporter.runCommand` 阻塞子进程在超时后返回；③第 3 段卡片过滤只含 honor。
- 未修改 `app/src/main/**`；仅写本日志与 `work/` 下临时/验证文件。

