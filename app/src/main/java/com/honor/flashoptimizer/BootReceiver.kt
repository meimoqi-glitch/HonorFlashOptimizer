package com.honor.flashoptimizer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

class BootReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "BootReceiver"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == Intent.ACTION_BOOT_COMPLETED || action == "android.intent.action.QUICKBOOT_POWERON") {
            Log.d(TAG, "Boot completed, starting auto optimization")
            
            // 检查是否启用了自动优化
            val prefs = context.getSharedPreferences("flash_optimizer_prefs", Context.MODE_PRIVATE)
            val autoTrimEnabled = prefs.getBoolean("auto_trim_enabled", false)
            val f2fsEnabled = prefs.getBoolean("f2fs_gc_enabled", true)
            val ioEnabled = prefs.getBoolean("io_queue_enabled", true)
            val memEnabled = prefs.getBoolean("memory_opt_enabled", true)
            
            if (autoTrimEnabled || f2fsEnabled || ioEnabled || memEnabled) {
                // 延迟启动，等待系统稳定
                Thread {
                    try {
                        Thread.sleep(30000) // 30秒延迟
                        val engine = FlashOptimizerEngine(context)
                        
                        if (f2fsEnabled) engine.optimizeF2FSGC()
                        if (ioEnabled) engine.optimizeIOQueue()
                        if (memEnabled) engine.optimizeMemoryCache()
                        if (autoTrimEnabled) engine.triggerFstrim()
                        
                        Log.d(TAG, "Auto optimization completed on boot")
                    } catch (e: Exception) {
                        Log.e(TAG, "Auto optimization error: ${e.message}")
                    }
                }.start()
            }
        }
    }
}