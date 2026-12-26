package io.github.ohmynfccard.hook.oppo

import io.github.ohmynfccard.hook.api.HookBridge
import io.github.ohmynfccard.hook.oppo.bridge.OppoBridge
import io.github.ohmynfccard.hook.safeAfter

/**
 * 钱包卡包移除条目
 *
 * 卡包移除只在前端隐藏或删除服务端条目，不会删除本地 NFC_CARD 缓存行或再次调用 model getter。
 * 被移除的卡片只能靠移除动作本身从内存快照里清除。
 *
 * 卡包增删统一通过 QcpBaseRepo 的单条目可选操作：
 *   C(opt, bizId, nameText)
 * opt 为 DEL 时 bizId 对应卡片身份（如乘车码的 BIZ_ID / NFC 卡的 AID）
 */
internal fun HookState.hookCardPackageRemoval(cl: ClassLoader) {
    val className = "com.finshell.quickcardpkg.repo.QcpBaseRepo"
    val cls = try {
        Class.forName(className, false, cl)
    } catch (t: Throwable) {
        recordMiss("cardpkg:$className", t)
        return
    }
    val method = cls.declaredMethods.firstOrNull { m ->
        val ps = m.parameterTypes
        ps.size == 3 &&
            ps[0] == String::class.java &&
            ps[1] == String::class.java &&
            ps[2] == String::class.java &&
            m.returnType.name == "io.reactivex.Observable"
    }
    if (method == null) {
        recordMiss("cardpkg:$className#del", null)
        return
    }
    val unhook = attemptHook("cardpkg:${cls.simpleName}#${method.name}") {
        method.isAccessible = true
        HookBridge.hookMethod(method, safeAfter("OPPO-cardpkg-${method.name}") { param ->
            try {
                val args = param.args
                if (args.size < 3) return@safeAfter
                val opt = args[0] as? String
                val bizId = args[1] as? String
                val name = args[2] as? String
                if (opt != "DEL" || bizId.isNullOrBlank()) return@safeAfter
                removeDetectedByIdentity(bizId, name)
            } catch (t: Throwable) {
                OppoBridge.oplog("oppo", "card-remove-fail", t.javaClass.simpleName)
            }
        })
    }
    if (unhook != null) handles.add(unhook)
}
