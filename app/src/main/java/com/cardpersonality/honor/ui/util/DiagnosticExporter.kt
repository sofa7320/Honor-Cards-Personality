package com.cardpersonality.honor.ui.util

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.cardpersonality.honor.hook.Wallets
import com.cardpersonality.honor.ui.WalletProbe
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * One-tap diagnostic report used by the About page.
 *
 * **Report layout (2026-12, "按钱包分侧"):**
 *   1. 公共信息            应用 / 设备 / 系统 / 已安装钱包一览
 *   2. Root 与 LSPosed     注入环境本身（su、LSPosed 进程、模块日志尾部）
 *   3. 荣耀侧              荣耀钱包安装、注入判定、上报卡片、hook 记录
 *   4. OPPO 侧             欧加系包安装、loopback bridge、引擎进程明细
 *   5. 小米侧              小米智能卡安装、bridge 心跳、dex 发现/hook 明细、现场证据
 *   6. 共享通道与面板日志   bridge/config/wallet 等不属于单一钱包的记录
 *   7. 卡片与开关状态
 *   8. 异常文件摘要
 *
 * Why the split: a single flat "engine_state" blob made it impossible to tell which wallet a
 * failure belonged to (a device can have Honor + Xiaomi installed at once). Every side now opens
 * with a one-line 关键结论 so a user can paste the report without further explanation, followed by
 * the raw material support needs (hook labels, missed targets, heartbeat ages, file evidence).
 *
 * Everything is best-effort: a missing root binary, denied command, missing LSPosed directory or a
 * missing OpLog file only produces an explanatory line in the report — collection never throws to
 * the caller and the exported file is always plain UTF-8 text (< 2 MB).
 */
object DiagnosticExporter {

    data class Result(val path: String?, val error: String? = null) {
        val ok: Boolean get() = path != null
    }

    private const val MAX_FILE_BYTES = 2 * 1024 * 1024
    private const val SECTION_BYTES = 400 * 1024
    private const val RELATIVE_DIR = "Download/honor_cards_personality/logs"

    private val PROP_KEYS = listOf(
        "ro.build.version.release",
        "ro.build.version.sdk",
        "ro.build.version.security_patch",
        "ro.debuggable",
        "ro.secure",
        "ro.build.type",
        "ro.build.tags",
        "ro.product.brand",
        "ro.product.manufacturer",
        "ro.product.model",
        "ro.product.device",
        "ro.product.name",
        "ro.boot.verifiedbootstate",
        "ro.boot.flash.locked",
        "ro.boot.veritymode",
        "persist.sys.timezone",
    )

    /** Wallet packages probed for "is the card-face UI even present" (never hooked). */
    private const val MIPAY_WALLET = "com.mipay.wallet"
    private const val XIAOMI_WEB = "com.miui.nextpay"

    /** OpLog sources that belong to exactly one wallet side. */
    private val HONOR_SOURCES = setOf("hook", "access")
    private val OPPO_SOURCES = setOf("oppo")
    private val XIAOMI_SOURCES = setOf("xiaomi")

    /** Panel/shared sources that are not attributable to a single wallet. */
    private val SHARED_SOURCES = setOf(
        "bridge", "config", "wallet", "zip", "png", "font", "import", "render", "ui",
    )

    suspend fun export(ctx: Context): Result = withContext(Dispatchers.IO) {
        try {
            val text = buildReport(ctx)
            writeReport(ctx, text)
        } catch (t: Throwable) {
            Result(null, t.message?.take(200) ?: t.javaClass.simpleName)
        }
    }

    // ------------------------------------------------------------------ report body

    private fun buildReport(ctx: Context): String {
        val sb = StringBuilder()
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        sb.appendLine("荣耀卡面工坊 · 诊断报告")
        sb.appendLine("生成时间：$stamp")
        sb.appendLine()

        // ---- shared inputs (collected once, reused by every wallet side) -------------------
        val snapshot = runCatching { WalletProbe.query(ctx) }.getOrNull()
        val installed = snapshot?.wallets?.associateBy { it.packageName }.orEmpty()
        val cards = runCatching {
            com.cardpersonality.honor.data.FaceRepository.cards(ctx)
        }.getOrDefault(emptyList())
        val opRows = runCatching {
            parseOpLog(com.cardpersonality.honor.data.OpLog.read(ctx, 300))
        }.getOrDefault(emptyList())
        val bridgeJson = runCatching {
            com.cardpersonality.honor.data.bridge.PanelBridgeServer.engineStateJson(ctx)
        }.getOrDefault("{}")
        val bridgeProcesses = runCatching { processesOf(bridgeJson) }.getOrDefault(emptyList())
        val honorEngineJson = runCatching { providerCallExtra(ctx, "engine_state", "engine") }
            .getOrDefault("{}")
        val reportJson = runCatching { providerCall(ctx, "getReport") }.getOrDefault("{}")

        section(sb, "0. 报告导航") {
            appendLine("1 公共信息          应用 / 设备 / 系统 / 已安装钱包")
            appendLine("2 Root 与 LSPosed   注入环境、LSPosed 模块日志尾部")
            appendLine("3 荣耀侧            荣耀钱包：安装 / 注入 / 上报卡片 / hook 记录")
            appendLine("4 OPPO 侧           欧加系：loopback bridge / 引擎进程明细")
            appendLine("5 小米侧            小米智能卡：bridge 心跳 / dex 发现与 hook 明细 / 现场证据")
            appendLine("6 共享通道与面板    非单一钱包的 bridge/config/wallet 记录")
            appendLine("7 卡片与开关状态")
            appendLine("8 异常文件摘要")
        }

        section(sb, "1. 公共信息") {
            appendLine("应用版本：${com.cardpersonality.honor.BuildConfig.VERSION_NAME}（versionCode ${com.cardpersonality.honor.BuildConfig.VERSION_CODE}）")
            appendLine("包名：${ctx.packageName}")
            appendLine("构建类型：${com.cardpersonality.honor.BuildConfig.BUILD_TYPE}")
            appendLine("Android 版本：${Build.VERSION.RELEASE}（API ${Build.VERSION.SDK_INT}）")
            appendLine("品牌 / 厂商：${Build.BRAND} / ${Build.MANUFACTURER}")
            appendLine("型号 / 设备 / 产品：${Build.MODEL} / ${Build.DEVICE} / ${Build.PRODUCT}")
            appendLine("指纹：${Build.FINGERPRINT}")
            appendLine("系统 ABI：${Build.SUPPORTED_ABIS.joinToString(", ")}")
            appendLine("语言 / 时区：${Locale.getDefault()} / ${TimeZone.getDefault().id}")
            val dm = ctx.resources.displayMetrics
            appendLine("屏幕：${dm.widthPixels}×${dm.heightPixels} px，密度 ${dm.density}（${dm.densityDpi} dpi）")
            appendLine()
            appendLine("已安装的被支持钱包：")
            if (snapshot == null) {
                appendLine("  （wallets provider 未返回数据）")
            } else {
                snapshot.wallets.forEach { wallet ->
                    appendLine(
                        "  - ${wallet.label} / ${wallet.packageName} / kind=${wallet.kind} / " +
                            "installed=${wallet.installed} / version=${wallet.versionName ?: "未知"}",
                    )
                }
                appendLine("  activeWalletPackage：${snapshot.activeWalletPackage ?: "（无）"}")
            }
            appendLine("其他相关包（仅探测，不 hook）：")
            appendLine("  - 小米钱包 $MIPAY_WALLET：" + packageVersion(ctx, MIPAY_WALLET))
            appendLine("  - 小米智能卡网页组件 $XIAOMI_WEB：" + packageVersion(ctx, XIAOMI_WEB))
        }

        section(sb, "2. Root 与 LSPosed 环境") {
            appendLine("[su]")
            val suPaths = listOf(
                "/system/bin/su",
                "/system/xbin/su",
                "/sbin/su",
                "/data/adb/ksu/bin/su",
            )
            val suFound = suPaths.filter { File(it).exists() }
            appendLine("  su 路径：" + (if (suFound.isEmpty()) "未检测到" else suFound.joinToString(", ")))
            appendLine("  Magisk /data/adb/magisk：" + File("/data/adb/magisk").exists())
            appendLine("  KernelSU /data/adb/ksu：" + File("/data/adb/ksu").exists())
            appendLine("  APatch /data/adb/ap：" + File("/data/adb/ap").exists())
            appendLine("  su -c id（超时 3s）：" + runCommand(listOf("su", "-c", "id"), 3000))
            appendLine("  getenforce：" + runCommand(listOf("getenforce"), 2000))
            appendLine("[system props]")
            for (key in PROP_KEYS) {
                appendLine("  $key = " + runCommand(listOf("getprop", key), 1500))
            }
            appendLine("[LSPosed]")
            appendLine("  /data/adb/modules/zygisk_lsposed 存在：" + File("/data/adb/modules/zygisk_lsposed").exists())
            appendLine("  /data/adb/lspd 存在：" + File("/data/adb/lspd").exists())
            appendLine("  /data/adb/modules 列表：" + listDir("/data/adb/modules"))
            val lspctl = runCommand(listOf("su", "-c", "lspctl status"), 5000)
            appendLine("  lspctl status（前 30 行）：")
            lspctl.lineSequence().take(30).forEach { appendLine("    " + it) }
            appendLine("  provider ping：" + providerCall(ctx, "ping"))
            appendLine("[LSPosed module log] （模块加载即会在这里留下 XPOSED102_ALIVE）")
            val logs = runCommand(
                listOf("su", "-c", "ls -t /data/adb/lspd/log/modules_*.log 2>/dev/null | head -1"),
                3000,
            ).trim()
            if (logs.isEmpty() || logs.startsWith("（") || logs.contains("No such")) {
                appendLine("  未找到 /data/adb/lspd/log/modules_*.log（或无权访问）")
            } else {
                appendLine("  最新文件：$logs")
                appendLine("  尾部 120 行：")
                runCommand(listOf("su", "-c", "tail -n 120 '$logs'"), 5000)
                    .lineSequence().forEach { appendLine("    " + it) }
            }
            // r20: module-self-collected LSPosed logs (host-process logcat self-read, no root).
            appendLine("[LSPosed 相关日志 · 模块自采] （钱包进程 logcat 自读回推，无需 root/手动取 LSP 日志）")
            val snaps = com.cardpersonality.honor.data.bridge.LspLogStore.snapshots(ctx)
            if (snaps.isEmpty()) {
                appendLine("  （暂无自采快照：钱包进程未运行或模块未注入；注入后约 15s 首推、之后每 60s 刷新）")
            } else {
                val fmt = java.text.SimpleDateFormat("MM-dd HH:mm:ss", java.util.Locale.US)
                for ((proc, file) in snaps) {
                    appendLine("  ── $proc （更新 ${fmt.format(java.util.Date(file.lastModified()))}，尾部 60 行）")
                    com.cardpersonality.honor.data.bridge.LspLogStore.tail(file, 60)
                        .forEach { appendLine("    " + it) }
                }
            }
        }

        section(sb, "3. 荣耀侧") {
            val honorInfo = installed[Wallets.HONOR]
            appendLine("关键结论：${honorVerdict(honorInfo?.installed == true, reportJson, opRows)}")
            appendLine()
            appendLine("[安装]")
            appendLine("  包名：${Wallets.HONOR}")
            appendLine("  已安装 / 版本：" + packageVersion(ctx, Wallets.HONOR))
            appendLine("[注入与上报]")
            val updatedAt = runCatching { JSONObject(reportJson).optLong("updatedAt", 0L) }.getOrDefault(0L)
            appendLine("  getReport.updatedAt：" + if (updatedAt <= 0L) "（无）" else "$updatedAt（${ageText(updatedAt)}）")
            val reportCards = runCatching {
                JSONObject(reportJson).optJSONArray("cards") ?: JSONArray()
            }.getOrDefault(JSONArray())
            // getReport is the GLOBAL report.json: keep only Honor cards here (legacy entries without
            // a wallet field are Honor's), and read the real key `identity` (not `id`).
            val honorCards = ArrayList<JSONObject>()
            for (i in 0 until reportCards.length()) {
                val c = reportCards.optJSONObject(i) ?: continue
                val w = c.optString("wallet")
                if (w.isEmpty() || w == Wallets.HONOR) honorCards.add(c)
            }
            appendLine("  getReport 卡片数：${honorCards.size}（报告总计 ${reportCards.length()}）")
            honorCards.take(40).forEach { c ->
                appendLine(
                    "    - type=" + c.optString("type") +
                        " id=" + maskIdentity(c.optString("identity")) +
                        " name=" + c.optString("name").take(30) +
                        " faceUrl=" + (if (c.optString("faceUrl").isBlank()) "无" else "有"),
                )
            }
            appendLine("  engine_state 进程（provider 合并结果）：")
            val honorProcesses = runCatching {
                JSONObject(honorEngineJson).optJSONArray("processes") ?: JSONArray()
            }.getOrDefault(JSONArray())
            if (honorProcesses.length() == 0) {
                appendLine("    （无进程心跳：钱包未打开过 / 模块未启用 / 作用域未勾选）")
            } else {
                for (i in 0 until honorProcesses.length()) {
                    val p = honorProcesses.optJSONObject(i) ?: continue
                    appendLine("    - " + processSummaryLine(p))
                }
            }
            appendLine("  最近一次 hook 记录：" + lastHookText(opRows, HONOR_SOURCES))
            appendLine("[操作记录 · 荣耀侧]（source ∈ ${HONOR_SOURCES.joinToString("/")}）")
            appendLine(oplogText(opRows, HONOR_SOURCES, 80))
            appendLine()
            appendLine("[排障建议]")
            appendLine("  1) LSPosed 中启用本模块并确认作用域勾选 ${Wallets.HONOR}；")
            appendLine("  2) 打开一次荣耀钱包的卡包页/详情页，再回到本应用刷新；")
            appendLine("  3) 若 updatedAt 有值但卡面未变，多为钱包版本与 hook 点不匹配，请附本报告反馈。")
        }

        section(sb, "4. OPPO 侧") {
            val oppoInstalled = Wallets.OPPO_PACKAGES.filter { installed[it]?.installed == true }
            appendLine("关键结论：${oppeVerdict(oppoInstalled, bridgeJson, opRows)}")
            appendLine()
            appendLine("[安装] 候选包：")
            Wallets.OPPO_PACKAGES.forEach { pkg ->
                appendLine("  - $pkg：${packageVersion(ctx, pkg)}")
            }
            appendLine("[loopback bridge]")
            val connected = runCatching {
                com.cardpersonality.honor.data.bridge.PanelBridgeServer.isConnected()
            }.getOrDefault(false)
            val port = runCatching { com.cardpersonality.honor.data.bridge.PanelBridgeServer.port() }
                .getOrDefault(0)
            val helloAt = runCatching {
                com.cardpersonality.honor.data.bridge.PanelBridgeServer.lastHelloAt()
            }.getOrDefault(0L)
            val helloProcess = runCatching {
                com.cardpersonality.honor.data.bridge.PanelBridgeServer.lastHelloProcess()
            }.getOrDefault("")
            appendLine("  isConnected=$connected port=$port lastHelloProcess=${helloProcess.ifEmpty { "（无）" }}")
            appendLine("  lastHelloAt=" + if (helloAt <= 0L) "（无）" else "$helloAt（${ageText(helloAt)}）")
            appendLine("  bridge 端口列表 / 引擎原始 JSON：")
            appendLine("  " + bridgeJson.take(4000))
            appendLine("[引擎进程明细]（walletKind=oppo 或 walletPackage 属欧加系）")
            val oppoProcesses = bridgeProcesses.filter {
                val kind = it.optString("walletKind")
                val pkg = it.optString("walletPackage")
                kind == "oppo" || (pkg.isNotEmpty() && pkg in Wallets.OPPO_PACKAGES)
            }
            if (oppoProcesses.isEmpty()) {
                appendLine("  （无 OPPO 进程心跳）")
            } else {
                oppoProcesses.forEach { p ->
                    appendLine("  - " + processSummaryLine(p))
                    appendLine("    原始：" + p.toString().take(1200))
                }
            }
            appendLine("[旧 provider 字段（历史参考）]")
            appendLine("  摘要：" + summarizeEngine(honorEngineJson))
            appendLine("  engine_state：")
            appendLine("  " + honorEngineJson.take(2000))
            appendLine("[操作记录 · OPPO 侧]（source ∈ ${OPPO_SOURCES.joinToString("/")}）")
            appendLine(oplogText(opRows, OPPO_SOURCES, 80))
            appendLine()
            appendLine("[排障建议]")
            appendLine("  1) 确认已安装欧加钱包且在 LSPosed 作用域内；")
            appendLine("  2) 打开一次欧加钱包卡包页，回到本应用后桥接应出现 HELLO；")
            appendLine("  3) 有 HELLO 但 replaceCount=0：多为 hook 点未命中，请附本报告反馈。")
        }

        section(sb, "5. 小米侧") {
            val xiaomiProcesses = bridgeProcesses.filter {
                it.optString("walletKind") == "xiaomi" ||
                    it.optString("walletPackage") == Wallets.XIAOMI
            }
            appendLine("关键结论：${xiaomiVerdict(installed[Wallets.XIAOMI]?.installed == true, xiaomiProcesses)}")
            appendLine()
            appendLine("[安装]")
            appendLine("  ${Wallets.XIAOMI}（小米智能卡）：" + packageVersion(ctx, Wallets.XIAOMI))
            appendLine("  $MIPAY_WALLET（小米钱包，卡面不在其中，仅信息）：" + packageVersion(ctx, MIPAY_WALLET))
            appendLine("  $XIAOMI_WEB（小米智能卡网页组件，仅信息）：" + packageVersion(ctx, XIAOMI_WEB))
            appendLine("[注入与 hook 明细]")
            if (xiaomiProcesses.isEmpty()) {
                appendLine("  未收到小米智能卡进程心跳。这意味着 **模块从未在 com.miui.tsmclient 进程内运行**，")
                appendLine("  与应用侧配置无关。请依次确认：")
                appendLine("    1) LSPosed 中「药做卡面」模块已启用；")
                appendLine("    2) 模块作用域中已勾选 com.miui.tsmclient（小米智能卡）；")
                appendLine("    3) 强行停止并重新打开小米智能卡（从桌面图标进入卡包页）；")
                appendLine("    4) 回到本应用刷新，再导出一次本报告；")
                appendLine("    5) 若仍无心跳，请附上第 2 节“LSPosed module log 尾部”。")
            } else {
                xiaomiProcesses.forEach { p ->
                    appendLine("  进程：${p.optString("processName").ifEmpty { "（未知）" }}" +
                        "  主进程=${p.optBoolean("isMainProcess", false)}" +
                        "  armed=${p.optBoolean("armed", false)}")
                    appendLine("    心跳：" + ageText(p.optLong("lastSeen", 0L)))
                    appendLine("    classLoader=" + p.optString("classLoaderName").take(160))
                    appendLine("    引擎版本=" + p.optString("engineVersion") +
                        " / 模块版本=" + p.optString("moduleVersion"))
                    appendLine("    bridge：connected=" + p.optBoolean("bridgeConnected", false) +
                        " port=" + p.optInt("bridgePort", 0) +
                        " pendingCards=" + p.optInt("pendingCards", 0) +
                        " pendingOplogs=" + p.optInt("pendingOplogs", 0))
                    appendLine("    dex 发现：" + p.opt("discovery")?.toString().orEmpty().ifEmpty { "（未上报，旧引擎）" })
                    appendLine("    CustomGlideUrl 类=" + p.optString("customGlideUrlClass").ifEmpty { "（未找到）" } +
                        " / super.source=" + p.optString("customGlideUrlSuperSource").ifEmpty { "?" })
                    appendLine("    工厂 hook=" + p.optString("customGlideUrlFactory").ifEmpty { "（miss）" })
                    appendLine("    RequestManager 类=" + p.optString("requestManagerClass").ifEmpty { "（未找到）" })
                    appendLine("    CardInfo 子类=" + p.opt("cardInfoClasses")?.toString().orEmpty().ifEmpty { "（无）" })
                    if (p.has("cardListAdapterClass")) {
                        val adapterClasses = p.optJSONArray("cardListAdapterClasses")
                        val adapterText = if (adapterClasses != null && adapterClasses.length() > 0) {
                            (0 until adapterClasses.length()).joinToString(", ") { adapterClasses.optString(it) }
                        } else {
                            p.optString("cardListAdapterClass").ifEmpty { "（miss）" }
                        }
                        appendLine("    卡列表绑定器=" + adapterText +
                            " / " + p.optString("cardListBindMethod").ifEmpty { "（miss）" })
                        appendLine("    SlideView 绑定=" + p.optString("slideViewClass").ifEmpty { "（miss）" } +
                            " / " + p.optString("slideViewBindMethod").ifEmpty { "（miss）" })
                    }
                    appendLine("    hook 统计：installed=" + p.optInt("installedCount", 0) +
                        " attempted=" + p.optInt("attemptedCount", 0) +
                        " factory=" + p.optInt("factoryHooks", 0) +
                        " glide=" + p.optInt("glideHooks", 0) +
                        " cardInfo=" + p.optInt("cardInfoHooks", 0) +
                        " binders=" + p.optInt("bindingHooks", 0))
                    appendLine("    运行计数：cards=" + p.optInt("cardCount", 0) +
                        " observedUrls=" + p.optInt("observedUrls", 0) +
                        " recordedCards=" + p.optInt("recordedCards", 0) +
                        " replace=" + p.optInt("replaceCount", 0) +
                        " skippedNonFace=" + p.optInt("skippedNonFace", 0) +
                        " bindingHits=" + p.optInt("bindingHits", 0) +
                        " bindingAdopted=" + p.optInt("bindingAdopted", 0))
                    val labels = p.optJSONArray("hookLabels")
                    if (labels != null && labels.length() > 0) {
                        appendLine("    已装 hook（前 30）：")
                        for (i in 0 until minOf(labels.length(), 30)) {
                            appendLine("      - " + labels.optString(i))
                        }
                    }
                    val missed = p.optJSONArray("missed")
                    if (missed != null && missed.length() > 0) {
                        appendLine("    未命中目标（前 30）：")
                        for (i in 0 until minOf(missed.length(), 30)) {
                            appendLine("      - " + missed.optString(i))
                        }
                    }
                    appendLine("    最近一次替换：" + p.opt("lastReplacement")?.toString().orEmpty().ifEmpty { "（无）" })
                    val urls = p.optJSONArray("urlSamples")
                    if (urls != null && urls.length() > 0) {
                        appendLine("    最近观察到的 URL（前 20，已掩码）：")
                        for (i in 0 until minOf(urls.length(), 20)) {
                            appendLine("      - " + urls.optString(i))
                        }
                    }
                    appendLine("    引擎原始 JSON（截断）：")
                    appendLine("    " + p.toString().take(2500))
                }
            }
            appendLine("[现场证据 · 钱包私有目录]（需 root；写入即证明模块在该进程运行过）")
            val xiaomiDir = "/data/user/0/${Wallets.XIAOMI}/files/cardpersonality"
            appendLine("  ls $xiaomiDir：")
            runCommand(listOf("su", "-c", "ls -la '$xiaomiDir' 2>&1 | head -20"), 4000)
                .lineSequence().forEach { appendLine("    " + it) }
            appendLine("  config.json 头部：")
            runCommand(listOf("su", "-c", "head -c 600 '$xiaomiDir/config.json' 2>&1"), 4000)
                .lineSequence().forEach { appendLine("    " + it) }
            appendLine("  faces 文件数：")
            appendLine("    " + runCommand(
                listOf("su", "-c", "ls '$xiaomiDir/faces' 2>/dev/null | wc -l"),
                4000,
            ).trim())
            appendLine("[操作记录 · 小米侧]（source=xiaomi，最近 150 条）")
            appendLine(oplogText(opRows, XIAOMI_SOURCES, 150))
            appendLine()
            appendLine("[排障建议]")
            appendLine("  1) 卡片列表为空：打开小米智能卡卡包页 → 回本应用刷新；")
            appendLine("  2) 有卡片但替换不生效：看 replaceCount 与“最近一次替换”，replace>0 而画面未变说明")
            appendLine("     Glide 未按 File 模型解码，请反馈“最近一次替换”与 hookLabels；")
            appendLine("  3) hookLabels 里没有 CustomGlideUrl 工厂：说明钱包版本变化导致类/方法变化，请附本报告。")
        }

        section(sb, "6. 共享通道与面板日志") {
            appendLine("[bridge]")
            appendLine("  engine_state：" + bridgeJson.take(1200))
            appendLine("  进程数：" + bridgeProcesses.size)
            bridgeProcesses.forEach { p ->
                appendLine("  - " + processSummaryLine(p))
            }
            appendLine("[provider]")
            appendLine("  ping：" + providerCall(ctx, "ping"))
            appendLine("[操作记录 · 共享]（source ∈ ${SHARED_SOURCES.sorted().joinToString("/")}）")
            appendLine(oplogText(opRows, SHARED_SOURCES, 120))
        }

        section(sb, "7. 卡片与开关状态") {
            appendLine("自动吸附开关：" + com.cardpersonality.honor.ui.util.EditorPrefs.isSnapEnabled(ctx))
            appendLine("上报卡片数量：" + cards.size)
            cards.take(120).forEach { card ->
                val cfg = runCatching {
                    com.cardpersonality.honor.data.FaceRepository.resolveConfig(ctx, card.key.type, card.key.id)
                }.getOrNull()
                val hidden = runCatching {
                    com.cardpersonality.honor.data.FaceRepository.hiddenAppElements(ctx, card.key.type, card.key.id)
                }.getOrDefault(emptyList())
                appendLine(
                    "卡片：wallet=${card.walletPackage} / type=${card.type} / " +
                        "identity=${maskIdentity(card.key.id)} / name=${card.name.take(40)} / " +
                        "faceUrl=${maskUrl(card.faceUrl)} / hasCustomFace=${cfg?.hasCustomFace ?: false} / " +
                        "hidden=${hidden.size} / stickers=${cfg?.stickers?.size ?: 0}",
                )
            }
        }

        section(sb, "8. 异常文件摘要") {
            val crashDir = File(ctx.filesDir, "crash")
            val crashFiles = crashDir.listFiles()?.map { it.name }?.sorted().orEmpty()
            appendLine("应用 crash 目录（${crashDir.absolutePath}）：" + if (crashFiles.isEmpty()) "（空）" else crashFiles.take(30).joinToString(", "))
            appendLine("最近 ANR trace（需 root）：" + runCommand(listOf("su", "-c", "ls -t /data/anr | head -5"), 3000))
            appendLine("OpLog 落盘：" + runCommand(listOf("su", "-c", "ls -l '${File(ctx.filesDir, "oplog.txt").absolutePath}'"), 2000))
        }

        val text = sb.toString()
        return if (text.toByteArray(Charsets.UTF_8).size <= MAX_FILE_BYTES) {
            text
        } else {
            text.take(MAX_FILE_BYTES / 4)
        }
    }

    private inline fun section(sb: StringBuilder, title: String, body: StringBuilder.() -> Unit) {
        sb.appendLine("==================================================================")
        sb.appendLine(title)
        sb.appendLine("==================================================================")
        val sectionBuilder = StringBuilder()
        sectionBuilder.body()
        val text = sectionBuilder.toString()
        sb.append(if (text.toByteArray(Charsets.UTF_8).size <= SECTION_BYTES) text else text.take(SECTION_BYTES / 4))
        sb.appendLine()
    }

    // ------------------------------------------------------------------ op log

    private data class OpRow(val time: String, val source: String, val action: String, val detail: String) {
        fun line(): String = "$time|$source|$action|$detail"
    }

    /** "时间|来源|操作|详情" -> rows; malformed lines are kept as-is under source "raw". */
    private fun parseOpLog(lines: List<String>): List<OpRow> {
        return lines.mapNotNull { raw ->
            if (raw.isBlank()) return@mapNotNull null
            val parts = raw.split('|', limit = 4)
            if (parts.size < 3) OpRow("", "raw", "", raw.take(300))
            else OpRow(parts[0], parts[1], parts[2], parts.getOrElse(3) { "" })
        }
    }

    private fun oplogText(rows: List<OpRow>, sources: Set<String>, limit: Int): String {
        val filtered = rows.filter { it.source in sources }
        if (filtered.isEmpty()) return "（暂无该侧操作记录）"
        return filtered.takeLast(limit).joinToString("\n") { it.line() }
    }

    private fun lastHookText(rows: List<OpRow>, sources: Set<String>): String {
        val last = rows.lastOrNull { it.source in sources } ?: return "（无）"
        return "${last.time} ${last.action} ${last.detail}".trim()
    }

    // ------------------------------------------------------------------ verdicts

    private fun honorVerdict(installed: Boolean, reportJson: String, rows: List<OpRow>): String {
        if (!installed) return "未安装荣耀钱包（本机不适用）"
        val updatedAt = runCatching { JSONObject(reportJson).optLong("updatedAt", 0L) }.getOrDefault(0L)
        val hooks = rows.count { it.source in HONOR_SOURCES }
        return when {
            updatedAt > 0L -> "已注入（最近上报 ${ageText(updatedAt)}，hook 记录 $hooks 条）"
            hooks > 0 -> "有 hook 日志但无上报（多为钱包页面未渲染卡面）"
            else -> "未检测到注入（无心跳、无 hook 记录）"
        }
    }

    private fun oppeVerdict(installedPackages: List<String>, bridgeJson: String, rows: List<OpRow>): String {
        if (installedPackages.isEmpty()) return "未安装欧加系钱包（本机不适用）"
        val processes = runCatching {
            processesOf(bridgeJson).count {
                it.optString("walletKind") == "oppo" || it.optString("walletPackage") in Wallets.OPPO_PACKAGES
            }
        }.getOrDefault(0)
        val oppoLogs = rows.count { it.source in OPPO_SOURCES }
        return when {
            processes > 0 -> "已注入（$processes 个进程心跳，OPPO 日志 $oppoLogs 条）"
            oppoLogs > 0 -> "有 OPPO 日志但无进程心跳（bridge 未连上）"
            else -> "未检测到注入（无心跳、无日志）"
        }
    }

    private fun xiaomiVerdict(installed: Boolean, processes: List<JSONObject>): String {
        if (!installed) return "未安装小米智能卡（本机不适用）"
        if (processes.isEmpty()) {
            val evidence = runCommand(
                listOf("su", "-c", "ls '/data/user/0/${Wallets.XIAOMI}/files/cardpersonality' 2>/dev/null | head -3"),
                3000,
            ).trim()
            val hasEvidence = evidence.isNotEmpty() && !evidence.startsWith("（")
            return if (hasEvidence) {
                "模块曾在该进程运行过（钱包私有目录有痕迹：${evidence.replace("\n", ",")}），但当前无心跳"
            } else {
                "未检测到注入（模块从未在 com.miui.tsmclient 内运行：检查 LSPosed 启用与作用域）"
            }
        }
        val armed = processes.count { it.optBoolean("armed", false) }
        val replace = processes.sumOf { it.optInt("replaceCount", 0) }
        val cards = processes.sumOf { it.optInt("cardCount", 0) }
        val factory = processes.mapNotNull { p ->
            p.optString("customGlideUrlFactory").takeIf { it.isNotEmpty() && it != "miss" }
        }
        return when {
            armed == 0 -> "已注入但未 armed（hook 全部未安装：看 missed 列表）"
            replace > 0 -> "已生效（${processes.size} 进程 / 替换 $replace 次 / 卡片 $cards）"
            cards > 0 -> "已注入并识别到卡片（$cards），但还没有替换（未推送卡面或 URL 未命中）"
            factory.isEmpty() -> "已注入但未命中 CustomGlideUrl 工厂（钱包版本变化？）"
            else -> "已注入，等待打开卡包页（工厂=${factory.first()}，卡片 0）"
        }
    }

    // ------------------------------------------------------------------ helpers

    private fun processesOf(json: String): List<JSONObject> {
        val obj = JSONObject(json)
        val arr = obj.optJSONArray("processes") ?: return emptyList()
        val out = ArrayList<JSONObject>(arr.length())
        for (i in 0 until arr.length()) {
            arr.optJSONObject(i)?.let { out.add(it) }
        }
        return out
    }

    private fun processSummaryLine(p: JSONObject): String {
        val name = p.optString("processName").ifEmpty { p.optString("process").ifEmpty { "（未知进程）" } }
        val wallet = p.optString("walletPackage").ifEmpty { p.optString("walletKind").ifEmpty { "-" } }
        val at = p.optLong("lastSeen", p.optLong("lastHookReportAt", 0L))
        return "$name | wallet=$wallet | armed=${p.optBoolean("armed", false)}" +
            " | hooks=${p.optInt("installedCount", p.optInt("hooks", 0))}/${p.optInt("attemptedCount", 0)}" +
            " | cards=${p.optInt("cardCount", 0)}" +
            " | replace=${p.optInt("replaceCount", 0)}" +
            " | 心跳=${if (at <= 0L) "无" else ageText(at)}"
    }

    private fun ageText(at: Long): String {
        if (at <= 0L) return "无"
        val age = (System.currentTimeMillis() - at).coerceAtLeast(0L)
        return when {
            age <= 90_000L -> "${age / 1000}s 前"
            age <= 90 * 60_000L -> "${age / 60_000L} 分钟前"
            else -> "${age / 3_600_000L} 小时前"
        }
    }

    private fun packageVersion(ctx: Context, pkg: String): String {
        return try {
            val info = ctx.packageManager.getPackageInfo(pkg, 0)
            "已安装（versionName=${info.versionName ?: "?"}）"
        } catch (_: Throwable) {
            "未安装"
        }
    }

    private fun maskIdentity(identity: String?): String {
        if (identity.isNullOrEmpty()) return "-"
        return if (identity.length <= 4) "****" else "****" + identity.takeLast(4)
    }

    /** Keeps host + path shape but hides long query values (card-face URLs are signed). */
    private fun maskUrl(url: String?): String {
        if (url.isNullOrEmpty()) return "-"
        val q = url.indexOf('?')
        val head = maskPathSegments((if (q < 0) url else url.substring(0, q)).take(120))
        if (q < 0) return head
        val query = url.substring(q + 1)
        val masked = query.split('&').joinToString("&") { pair ->
            val eq = pair.indexOf('=')
            if (eq < 0) pair else pair.substring(0, eq) + "=***"
        }
        return (head + "?" + masked).take(160)
    }

    /** Long digit runs / hex segments in a path may be card numbers or tokens: replace with ***. */
    private fun maskPathSegments(path: String): String = path.split('/').joinToString("/") { seg ->
        val digits = seg.isNotEmpty() && seg.all { it.isDigit() }
        val hex = seg.length >= 12 && seg.all { it in "0123456789abcdefABCDEF" }
        if ((digits && seg.length >= 6) || hex) "***" else seg
    }

    private fun listDir(path: String): String {
        return try {
            val dir = File(path)
            if (!dir.isDirectory) return "（不可读）"
            dir.list()?.sorted()?.take(30)?.joinToString(", ") ?: "（空）"
        } catch (_: Throwable) {
            "（不可读）"
        }
    }

    private fun providerCall(ctx: Context, method: String): String {
        return try {
            val bundle = ctx.contentResolver.call(
                Uri.parse("content://" + com.cardpersonality.honor.data.FaceRepository.AUTHORITY),
                method,
                null,
                null,
            ) ?: return "（无返回）"
            val json = bundle.getString("json")
            if (!json.isNullOrBlank()) json.take(4000) else bundle.keySet().joinToString(", ")
        } catch (t: Throwable) {
            "调用失败：" + (t.message?.take(120) ?: t.javaClass.simpleName)
        }
    }

    /** Human summary of the OPPO legacy provider engine JSON (pair/capture counters). */
    private fun summarizeEngine(json: String): String {
        return try {
            val obj = JSONObject(json)
            val pair = obj.optInt("pairCount", -1)
            val capture = obj.optInt("captureCount", -1)
            val source = obj.optJSONObject("faceSource")
            val sourceText = if (source == null) {
                "无"
            } else {
                "url:" + source.optInt("url", 0) +
                    " file:" + source.optInt("file", 0) +
                    " bitmap:" + source.optInt("bitmap", 0) +
                    " none:" + source.optInt("none", 0)
            }
            "配对 ${if (pair < 0) "?" else pair} / 抓图 ${if (capture < 0) "?" else capture} / 来源 $sourceText"
        } catch (_: Throwable) {
            "（无法解析 engine JSON）"
        }
    }

    /** Reads one Bundle extra from a provider call (e.g. engine_state -> "engine"). */
    private fun providerCallExtra(ctx: Context, method: String, key: String): String {
        return try {
            val bundle = ctx.contentResolver.call(
                Uri.parse("content://" + com.cardpersonality.honor.data.FaceRepository.AUTHORITY),
                method,
                null,
                null,
            ) ?: return "（无返回）"
            val value = bundle.getString(key)
            if (!value.isNullOrBlank()) value.take(4000) else "（无 $key 字段）"
        } catch (t: Throwable) {
            "调用失败：" + (t.message?.take(120) ?: t.javaClass.simpleName)
        }
    }

    /**
     * Runs a command with a hard wall-clock timeout; never throws.
     *
     * The previous version read `readLine()` on the calling thread and only checked the deadline
     * *after* a line arrived — a `su -c` that waits for input or prints nothing (or a child that
     * inherits stdin) could block the diagnostic export forever. Now: stdin is closed immediately,
     * stdout/stderr are drained on a daemon thread, and the timeout is enforced by
     * `waitFor(timeout)` + `destroyForcibly()` regardless of whether any bytes arrived.
     */
    private fun runCommand(command: List<String>, timeoutMs: Long): String {
        return try {
            val process = ProcessBuilder(command).redirectErrorStream(true).start()
            try {
                process.outputStream.close()
            } catch (_: Throwable) {
            }
            val output = StringBuilder()
            val done = java.util.concurrent.CountDownLatch(1)
            val reader = Thread {
                try {
                    process.inputStream.bufferedReader(Charsets.UTF_8).use { br ->
                        val buf = CharArray(1024)
                        while (true) {
                            val n = br.read(buf)
                            if (n < 0) break
                            synchronized(output) {
                                if (output.length < 512 * 1024) output.append(buf, 0, n)
                            }
                        }
                    }
                } catch (_: Throwable) {
                } finally {
                    done.countDown()
                }
            }
            reader.isDaemon = true
            reader.start()
            val finished = process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
            if (!finished) {
                process.destroyForcibly()
                done.await(400, TimeUnit.MILLISECONDS)
                val partial = synchronized(output) { output.toString().trim() }
                return (partial + "\n（超时 ${timeoutMs}ms，已终止）").trim()
            }
            // The process exited; its pipe closes right after. Give the drain thread a short grace.
            done.await(800, TimeUnit.MILLISECONDS)
            val text = synchronized(output) { output.toString().trim() }
            text.ifEmpty { "（无输出，exit=${process.exitValue()}）" }
        } catch (t: Throwable) {
            "（执行失败：" + (t.message?.take(120) ?: t.javaClass.simpleName) + "）"
        }
    }

    // ------------------------------------------------------------------ writing

    private fun writeReport(ctx: Context, text: String): Result {
        val bytes = text.toByteArray(Charsets.UTF_8)
        if (bytes.size > MAX_FILE_BYTES) {
            return Result(null, "报告超过 2MB 上限（${bytes.size} bytes）")
        }
        val fileName = "diagnostic_" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + ".txt"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val written = writeViaMediaStore(ctx, fileName, bytes)
            if (written != null) return Result(written)
        }
        val legacy = writeToPublicDownload(fileName, bytes)
        if (legacy != null) return Result(legacy)
        return writeToAppFiles(ctx, fileName, bytes)
    }

    private fun writeViaMediaStore(ctx: Context, fileName: String, bytes: ByteArray): String? {
        return try {
            val resolver = ctx.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                put(MediaStore.Downloads.RELATIVE_PATH, RELATIVE_DIR)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
            try {
                resolver.openOutputStream(uri)?.use { it.write(bytes); it.flush() } ?: return null
                val done = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
                resolver.update(uri, done, null, null)
                "/sdcard/$RELATIVE_DIR/$fileName"
            } catch (t: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun writeToPublicDownload(fileName: String, bytes: ByteArray): String? {
        return try {
            @Suppress("DEPRECATION")
            val base = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val dir = File(base, "honor_cards_personality/logs").apply { mkdirs() }
            val file = File(dir, fileName)
            file.writeBytes(bytes)
            file.absolutePath
        } catch (_: Throwable) {
            null
        }
    }

    private fun writeToAppFiles(ctx: Context, fileName: String, bytes: ByteArray): Result {
        return try {
            val dir = File(ctx.filesDir, "diagnostics").apply { mkdirs() }
            val file = File(dir, fileName)
            file.writeBytes(bytes)
            Result(file.absolutePath, "已回退到应用私有目录")
        } catch (t: Throwable) {
            Result(null, "写入失败：" + (t.message?.take(120) ?: t.javaClass.simpleName))
        }
    }
}
