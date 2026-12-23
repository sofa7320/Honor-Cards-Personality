package io.github.ohmynfccard.hook

import io.github.ohmynfccard.hook.api.HookBridge
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface

/**
 * 模块入口文件
 */
class XposedEntry : XposedModule() {

    override fun onModuleLoaded(param: XposedModuleInterface.ModuleLoadedParam) {
        try {
            HookBridge.attach(this)
            HookBridge.setProcessName(param.processName)
            HLog.i(
                "XPOSED_ALIVE process=${param.processName} system=${param.isSystemServer} " +
                    "api=$apiVersion framework=${frameworkName} ${frameworkVersion}",
            )
        } catch (t: Throwable) {
            try {
                HLog.e("xposed onModuleLoaded failed", t)
            } catch (_: Throwable) {
            }
        }
    }

    override fun onPackageReady(param: XposedModuleInterface.PackageReadyParam) {
        try {
            val pkg = param.packageName
            val proc = HookBridge.processName
            HLog.i("XPOSED_READY pkg=$pkg proc=$proc api=$apiVersion")
            XposedDispatch.dispatch(pkg, proc, param.classLoader)
        } catch (t: Throwable) {
            try {
                HLog.e("xposed onPackageReady failed for ${param.packageName}", t)
            } catch (_: Throwable) {
            }
        }
    }
}
