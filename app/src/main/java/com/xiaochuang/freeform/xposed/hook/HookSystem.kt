package com.xiaochuang.freeform.xposed.hook

import android.content.Intent
import android.content.pm.IPackageManager
import android.util.Log
import com.github.kyuubiran.ezxhelper.init.EzXHelperInit
import com.github.kyuubiran.ezxhelper.utils.findMethod
import com.github.kyuubiran.ezxhelper.utils.hookAfter
import com.github.kyuubiran.ezxhelper.utils.hookBefore
import com.xiaochuang.freeform.BuildConfig
import com.xiaochuang.freeform.xposed.services.UserService
import com.xiaochuang.freeform.xposed.services.YAMFManager
import com.xiaochuang.freeform.xposed.utils.log
import com.qauxv.util.Initiator
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.IXposedHookZygoteInit
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.XposedHelpers.findAndHookMethod
import de.robv.android.xposed.callbacks.XC_LoadPackage
import kotlin.concurrent.thread


private fun defaultReturnValue(returnType: Class<*>): Any? = when (returnType) {
    java.lang.Void.TYPE -> null
    java.lang.Integer.TYPE -> 0
    java.lang.Long.TYPE -> 0L
    java.lang.Boolean.TYPE -> true
    java.lang.Short.TYPE -> 0.toShort()
    java.lang.Byte.TYPE -> 0.toByte()
    java.lang.Character.TYPE -> '\u0000'
    java.lang.Float.TYPE -> 0f
    java.lang.Double.TYPE -> 0.0
    else -> null
}

class HookSystem : IXposedHookZygoteInit, IXposedHookLoadPackage {
    companion object {
        private const val TAG = "reYAMF_HookSystem"
    }

    override fun initZygote(startupParam: IXposedHookZygoteInit.StartupParam) {
        EzXHelperInit.initZygote(startupParam)
    }

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName != "android") return
        log(TAG, "xposed init")
        log(TAG, "buildtype: ${BuildConfig.VERSION_NAME}(${BuildConfig.VERSION_CODE}) ${BuildConfig.BUILD_TYPE}")
        EzXHelperInit.initHandleLoadPackage(lpparam)
        Initiator.init(lpparam.classLoader)

         var serviceManagerHook: XC_MethodHook.Unhook? = null
         serviceManagerHook = findMethod("android.os.ServiceManager") {
             name == "addService"
         }.hookBefore { param ->
             if (param.args[0] == "package") {
                 serviceManagerHook?.unhook()
                 val pms = param.args[1] as IPackageManager
                 log(TAG, "Got pms: $pms")
                 thread {
                     runCatching {
                         UserService.register(pms)
                         log(TAG, "UserService started")
                     }.onFailure {
                         log(TAG, "UserService failed to start", it)
                     }
                 }
             }
         }

         var activityManagerServiceSystemReadyHook: XC_MethodHook.Unhook? = null
         runCatching {
             val amsClass = lpparam.classLoader.loadClass("com.android.server.am.ActivityManagerService")
             val allSystemReady = amsClass.declaredMethods.filter { it.name == "systemReady" }
             val overloadSummary = allSystemReady.map { m -> m.parameterTypes.map { it.simpleName }.joinToString(",") }
             log(TAG, "systemReady overloads: ${allSystemReady.size} -> $overloadSummary")
             val candidates = allSystemReady.filter { m -> m.parameterTypes.any { p -> Runnable::class.java.isAssignableFrom(p) } }
             log(TAG, "systemReady candidates with Runnable: ${candidates.size}")
             val hooks = mutableListOf<XC_MethodHook.Unhook>()
             candidates.forEach { method ->
                 hooks.add(XposedBridge.hookMethod(method, object : XC_MethodHook() {
                     override fun afterHookedMethod(param: MethodHookParam) {
                         runCatching {
                             hooks.forEach { it.unhook() }
                             YAMFManager.activityManagerService = param.thisObject
                             YAMFManager.systemReady()
                             val m = param.method as? java.lang.reflect.Method
                             val paramCount = m?.parameterTypes?.size ?: -1
                             log(TAG, "system ready (param count=$paramCount)")
                         }.onFailure { e -> log(TAG, "systemReady body failed", e) }
                     }
                 }))
             }
             if (candidates.isEmpty()) {
                 log(TAG, "systemReady hook install failed: no candidates with Runnable param")
             }
         }.onFailure { e -> log(TAG, "systemReady hook setup failed", e) }
        runCatching {
            findMethod("com.android.server.am.ActivityManagerService") {
                name == "checkBroadcastFromSystem" && parameterTypes.any { it == Intent::class.java }
            }.hookBefore {
                val intent = it.args.firstOrNull { a -> a is Intent } as? Intent
                if (intent?.action == HookLauncher.ACTION_RECEIVE_LAUNCHER_CONFIG) {
                    log(TAG, "checkBroadcastFromSystem(AMS): allow ${intent.action}")
                    it.result = defaultReturnValue((it.method as? java.lang.reflect.Method)?.returnType ?: java.lang.Void.TYPE)
                }
            }
        }.onFailure {
            log(TAG, "ActivityManagerService checkBroadcastFromSystem fail", it)
        }

        runCatching {
            findMethod("com.android.server.am.BroadcastController") {
                name == "checkBroadcastFromSystem" && parameterTypes.any { it == Intent::class.java }
            }.hookBefore {
                val intent = it.args.firstOrNull { a -> a is Intent } as? Intent
                if (intent?.action == HookLauncher.ACTION_RECEIVE_LAUNCHER_CONFIG) {
                    log(TAG, "checkBroadcastFromSystem(BroadcastController): allow ${intent.action}")
                    it.result = defaultReturnValue((it.method as? java.lang.reflect.Method)?.returnType ?: java.lang.Void.TYPE)
                }
            }
        }.onFailure {
            log(TAG, "BroadcastController checkBroadcastFromSystem fail", it)
        }

        try {
            val clazz = XposedHelpers.findClass(
                "com.android.server.wm.InputMonitor",
                lpparam.classLoader
            )

            findAndHookMethod(
                clazz,
                "requestFocus",
                android.os.IBinder::class.java,
                String::class.java,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        runCatching {
                            val thisObject = param.thisObject
                            val displayId = XposedHelpers.getIntField(thisObject, "mDisplayId")
                            YAMFManager.currentDisplayId = displayId
                        }.onFailure { e -> log(TAG, "requestFocus body failed", e) }
                    }
                }
            )
            log(TAG, "requestFocus hooked successfully")
        } catch (e: Throwable) {
            XposedBridge.log("[XposedHook] Error hooking requestFocus: ${e.message}")
            log(TAG, "requestFocus hook failed: ${e.message}", e)
        }
    }
}