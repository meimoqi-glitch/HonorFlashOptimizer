package com.honor.flashoptimizer

import android.util.Log
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage
import de.robv.android.xposed.XC_MethodHook // 👈 去掉了 callbacks.
import de.robv.android.xposed.callbacks.XC_InitPackageResources
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.IXposedHookInitPackageResources

class HonorFlashOptimizerModule : IXposedHookLoadPackage, IXposedHookInitPackageResources {

    companion object {
        private const val TAG = "HonorFlashOptimizer"
        private const val PACKAGE_VOLD = "com.android.vold"
        private const val PACKAGE_STORAGE = "com.android.server.storage"
        private const val PACKAGE_ANDROID = "android"
    }

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (!lpparam.packageName.equals(PACKAGE_VOLD, ignoreCase = true) &&
            !lpparam.packageName.equals(PACKAGE_STORAGE, ignoreCase = true) &&
            !lpparam.packageName.equals(PACKAGE_ANDROID, ignoreCase = true)) {
            return
        }

        XposedBridge.log("$TAG: Hooking package: ${lpparam.packageName}")

        try {
            when (lpparam.packageName) {
                PACKAGE_VOLD -> hookVold(lpparam.classLoader)
                PACKAGE_STORAGE -> hookStorageManager(lpparam.classLoader)
                PACKAGE_ANDROID -> hookAndroidStorage(lpparam.classLoader)
            }
        } catch (e: Throwable) {
            XposedBridge.log("$TAG: Hook error: ${e.message}")
            XposedBridge.log(Log.getStackTraceString(e))
        }
    }

    private fun hookVold(classLoader: ClassLoader) {
        XposedBridge.log("$TAG: Hooking Vold...")

        try {
            XposedHelpers.findAndHookMethod("com.android.vold.Vold", classLoader, "doFstrim", Int::class.javaPrimitiveType, String::class.java, object : XC_MethodHook() {
                override fun beforeHookedMethod(param: XC_MethodHook.MethodHookParam) {
                    XposedBridge.log("$TAG: Vold.doFstrim called, args: ${param.args.contentToString()}")
                }

                override fun afterHookedMethod(param: XC_MethodHook.MethodHookParam) {
                    XposedBridge.log("$TAG: Vold.doFstrim returned: ${param.result}")
                }
            })

            XposedHelpers.findAndHookMethod("com.android.vold.Vold", classLoader, "getFstrimStatus", object : XC_MethodHook() {
                override fun afterHookedMethod(param: XC_MethodHook.MethodHookParam) {
                    XposedBridge.log("$TAG: Vold.getFstrimStatus returned: ${param.result}")
                }
            })

        } catch (e: Throwable) {
            XposedBridge.log("$TAG: Vold hook error: ${e.message}")
        }
    }

    private fun hookStorageManager(classLoader: ClassLoader) {
        XposedBridge.log("$TAG: Hooking StorageManager...")

        try {
            XposedHelpers.findAndHookMethod("com.android.server.storage.StorageManagerService", classLoader, "fstrim", Int::class.javaPrimitiveType, object : XC_MethodHook() {
                override fun beforeHookedMethod(param: XC_MethodHook.MethodHookParam) {
                    XposedBridge.log("$TAG: StorageManagerService.fstrim called with flags: ${param.args[0]}")
                }

                override fun afterHookedMethod(param: XC_MethodHook.MethodHookParam) {
                    XposedBridge.log("$TAG: StorageManagerService.fstrim completed")
                }
            })

            XposedHelpers.findAndHookMethod("com.android.server.storage.StorageManagerService", classLoader, "maybeRunIdleMaintenance", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: XC_MethodHook.MethodHookParam) {
                    XposedBridge.log("$TAG: maybeRunIdleMaintenance triggered")
                }
            })

        } catch (e: Throwable) {
            XposedBridge.log("$TAG: StorageManager hook error: ${e.message}")
        }
    }

    private fun hookAndroidStorage(classLoader: ClassLoader) {
        XposedBridge.log("$TAG: Hooking Android Storage...")

        try {
            XposedHelpers.findAndHookMethod("android.os.storage.StorageManager", classLoader, "fstrim", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: XC_MethodHook.MethodHookParam) {
                    XposedBridge.log("$TAG: StorageManager.fstrim() called")
                }
            })

        } catch (e: Throwable) {
            XposedBridge.log("$TAG: Android Storage hook error: ${e.message}")
        }
    }

    override fun handleInitPackageResources(resparam: XC_InitPackageResources.InitPackageResourcesParam) {
        // 可以在这里修改资源，如需要
    }
}
