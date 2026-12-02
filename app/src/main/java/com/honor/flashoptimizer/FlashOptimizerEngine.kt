package com.honor.flashoptimizer

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.util.Log
import de.robv.android.xposed.XposedBridge
import java.io.BufferedReader
import java.io.File
import java.io.FileWriter
import java.io.InputStreamReader

class FlashOptimizerEngine(private val context: Context) {

    companion object {
        private const val TAG = "FlashOptimizerEngine"
        private const val PREFS_NAME = "flash_optimizer_prefs"
        private const val F2FS_BASE_PATH = "/sys/fs/f2fs"
        private const val BLOCK_BASE_PATH = "/sys/block"
        private const val VM_BASE_PATH = "/proc/sys/vm"

        // 常量移到 companion object 里
        private const val KEY_F2FS_GC_ENABLED = "f2fs_gc_enabled"
        private const val KEY_IO_QUEUE_ENABLED = "io_queue_enabled"
        private const val KEY_AUTO_TRIM_ENABLED = "auto_trim_enabled"
        private const val KEY_MEMORY_OPT_ENABLED = "memory_opt_enabled"
        private const val KEY_LAST_OPTIMIZE_TIME = "last_optimize_time"
        private const val KEY_FSTRM_INTERVAL = "fstrim_interval_hours"

        private const val DEFAULT_FSTRM_INTERVAL = 24
    }

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun performFullOptimization(): OptimizationResult {
        val results = mutableListOf<String>()
        var successCount = 0
        var totalCount = 0

        totalCount++
        if (optimizeF2FSGC()) {
            successCount++
            results.add("f2fs GC optimization completed")
        } else {
            results.add("f2fs GC optimization failed")
        }

        totalCount++
        if (optimizeIOQueue()) {
            successCount++
            results.add("I/O queue optimization completed")
        } else {
            results.add("I/O queue optimization failed")
        }

        totalCount++
        if (optimizeMemoryCache()) {
            successCount++
            results.add("Memory cache optimization completed")
        } else {
            results.add("Memory cache optimization failed")
        }

        totalCount++
        if (triggerFstrim()) {
            successCount++
            results.add("TRIM triggered successfully")
        } else {
            results.add("TRIM requires Root")
        }

        prefs.edit().putLong(KEY_LAST_OPTIMIZE_TIME, System.currentTimeMillis()).apply()

        return OptimizationResult(
            success = successCount == totalCount,
            message = "Optimization completed: $successCount/$totalCount\n${results.joinToString("\n")}",
            details = results
        )
    }

    fun optimizeF2FSGC(): Boolean {
        var success = true
        try {
            // 将 emptyArray() 改为 emptyList()
            val f2fsDirs = File(F2FS_BASE_PATH).listFiles()?.filter { it.isDirectory } ?: emptyList()
            for (dir in f2fsDirs) {
                XposedBridge.log("$TAG: Optimizing f2fs mount: ${dir.name}")
                success = success and writeSysfsFile(File(dir, "gc_urgent"), "1000")
                success = success and writeSysfsFile(File(dir, "atgc_enabled"), "1")
                success = success and writeSysfsFile(File(dir, "atgc_interval"), "10000")
                success = success and writeSysfsFile(File(dir, "discard_granularity"), "1")
                success = success and writeSysfsFile(File(dir, "discard_enable"), "1")
                
                val inlineData = readSysfsFile(File(dir, "inline_data"))
                val inlineDentry = readSysfsFile(File(dir, "inline_dentry"))
                XposedBridge.log("$TAG: ${dir.name} inline_data=$inlineData, inline_dentry=$inlineDentry")
            }
        } catch (e: Exception) {
            XposedBridge.log("$TAG: f2fs GC optimize error: ${e.message}")
            success = false
        }
        return success
    }

    fun optimizeIOQueue(): Boolean {
        var success = true
        try {
            // 将 emptyArray() 改为 emptyList()
            val blockDirs = File(BLOCK_BASE_PATH).listFiles()?.filter { 
                it.isDirectory && (it.name.startsWith("dm-") || it.name.startsWith("mmcblk")) 
            } ?: emptyList()
            
            for (dir in blockDirs) {
                XposedBridge.log("$TAG: Optimizing I/O queue for: ${dir.name}")
                success = success and writeSysfsFile(File(dir, "queue/read_ahead_kb"), "512")
                success = success and writeSysfsFile(File(dir, "queue/nr_requests"), "256")
                success = success and writeSysfsFile(File(dir, "queue/iostats"), "0")
                
                val schedulerPath = File(dir, "queue/scheduler")
                if (schedulerPath.exists()) {
                    val current = readSysfsFile(schedulerPath)
                    if (current.contains("none") || current.contains("noop")) {
                        XposedBridge.log("$TAG: ${dir.name} scheduler already optimized: $current")
                    } else {
                        val target = if (current.contains("none")) "none" else "noop"
                        success = success and writeSysfsFile(schedulerPath, target)
                    }
                }
                
                success = success and writeSysfsFile(File(dir, "queue/add_random"), "0")
                success = success and writeSysfsFile(File(dir, "queue/rq_affinity"), "2")
            }
        } catch (e: Exception) {
            XposedBridge.log("$TAG: I/O queue optimize error: ${e.message}")
            success = false
        }
        return success
    }

    fun optimizeMemoryCache(): Boolean {
        var success = true
        try {
            success = success and writeSysfsFile(File(VM_BASE_PATH, "dirty_ratio"), "10")
            success = success and writeSysfsFile(File(VM_BASE_PATH, "dirty_background_ratio"), "5")
            success = success and writeSysfsFile(File(VM_BASE_PATH, "dirty_expire_centisecs"), "1000")
            success = success and writeSysfsFile(File(VM_BASE_PATH, "dirty_writeback_centisecs"), "200")
            success = success and writeSysfsFile(File(VM_BASE_PATH, "vfs_cache_pressure"), "200")
            success = success and writeSysfsFile(File(VM_BASE_PATH, "swappiness"), "10")
            success = success and writeSysfsFile(File(VM_BASE_PATH, "overcommit_memory"), "1")
        } catch (e: Exception) {
            XposedBridge.log("$TAG: Memory cache optimize error: ${e.message}")
            success = false
        }
        return success
    }

    fun triggerFstrim(): Boolean {
        try {
            val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as android.os.storage.StorageManager
            
            // 使用 storageVolumes 替代隐藏的 volumeList
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                val volumes = storageManager.storageVolumes
                for (volume in volumes) {
                    if (volume.isPrimary) {
                        XposedBridge.log("$TAG: Triggering fstrim on ${volume.uuid}")
                        try {
                            val method = storageManager.javaClass.getDeclaredMethod("fstrim", Int::class.javaPrimitiveType)
                            method.isAccessible = true
                            method.invoke(storageManager, 0)
                            return true
                        } catch (e: Exception) {
                            XposedBridge.log("$TAG: fstrim via reflection failed: ${e.message}")
                        }
                    }
                }
            }
            return executeRootCommand("fstrim -v /data")
        } catch (e: Exception) {
            XposedBridge.log("$TAG: Trigger fstrim error: ${e.message}")
            return false
        }
    }

    fun startAutoTrim() {
        val intervalHours = prefs.getInt(KEY_FSTRM_INTERVAL, DEFAULT_FSTRM_INTERVAL)
        prefs.edit().putBoolean(KEY_AUTO_TRIM_ENABLED, true).apply()
        XposedBridge.log("$TAG: Auto TRIM started, interval: ${intervalHours}h")
    }

    fun stopAutoTrim() {
        prefs.edit().putBoolean(KEY_AUTO_TRIM_ENABLED, false).apply()
        XposedBridge.log("$TAG: Auto TRIM stopped")
    }

    fun getOptimizationStatus(): OptimizationStatus {
        val lastTime = prefs.getLong(KEY_LAST_OPTIMIZE_TIME, 0)
        val f2fsEnabled = prefs.getBoolean(KEY_F2FS_GC_ENABLED, true)
        val ioEnabled = prefs.getBoolean(KEY_IO_QUEUE_ENABLED, true)
        val trimEnabled = prefs.getBoolean(KEY_AUTO_TRIM_ENABLED, false)
        val memEnabled = prefs.getBoolean(KEY_MEMORY_OPT_ENABLED, true)
        
        val f2fsStatus = readF2FSStatus()
        val ioStatus = readIOQueueStatus()
        val memStatus = readMemoryStatus()
        
        return OptimizationStatus(
            lastOptimizeTime = lastTime,
            f2fsGCEnabled = f2fsEnabled,
            ioQueueEnabled = ioEnabled,
            autoTrimEnabled = trimEnabled,
            memoryOptEnabled = memEnabled,
            f2fsDetails = f2fsStatus,
            ioDetails = ioStatus,
            memoryDetails = memStatus
        )
    }

    private fun readF2FSStatus(): String {
        val sb = StringBuilder()
        try {
            // 将 emptyArray() 改为 emptyList()
            val dirs = File(F2FS_BASE_PATH).listFiles()?.filter { it.isDirectory } ?: emptyList()
            for (dir in dirs) {
                sb.append("${dir.name}: ")
                sb.append("gc_urgent=${readSysfsFile(File(dir, "gc_urgent"))} ")
                sb.append("atgc_enabled=${readSysfsFile(File(dir, "atgc_enabled"))} ")
                sb.append("discard_enable=${readSysfsFile(File(dir, "discard_enable"))}\n")
            }
        } catch (e: Exception) {
            sb.append("Read failed: ${e.message}")
        }
        return sb.toString()
    }

    private fun readIOQueueStatus(): String {
        val sb = StringBuilder()
        try {
            // 将 emptyArray() 改为 emptyList()
            val dirs = File(BLOCK_BASE_PATH).listFiles()?.filter { 
                it.isDirectory && (it.name.startsWith("dm-") || it.name.startsWith("mmcblk")) 
            } ?: emptyList()
            for (dir in dirs) {
                sb.append("${dir.name}: ")
                sb.append("read_ahead=${readSysfsFile(File(dir, "queue/read_ahead_kb"))}KB ")
                sb.append("nr_requests=${readSysfsFile(File(dir, "queue/nr_requests"))} ")
                sb.append("scheduler=${readSysfsFile(File(dir, "queue/scheduler"))}\n")
            }
        } catch (e: Exception) {
            sb.append("Read failed: ${e.message}")
        }
        return sb.toString()
    }

    private fun readMemoryStatus(): String {
        val sb = StringBuilder()
        try {
            sb.append("dirty_ratio=${readSysfsFile(File(VM_BASE_PATH, "dirty_ratio"))}% ")
            sb.append("dirty_bg_ratio=${readSysfsFile(File(VM_BASE_PATH, "dirty_background_ratio"))}% ")
            sb.append("vfs_cache_pressure=${readSysfsFile(File(VM_BASE_PATH, "vfs_cache_pressure"))} ")
            sb.append("swappiness=${readSysfsFile(File(VM_BASE_PATH, "swappiness"))}\n")
        } catch (e: Exception) {
            sb.append("Read failed: ${e.message}")
        }
        return sb.toString()
    }

    private fun writeSysfsFile(file: File, value: String): Boolean {
        try {
            if (!file.exists()) {
                XposedBridge.log("$TAG: File not found: ${file.absolutePath}")
                return false
            }
            FileWriter(file).use { it.write(value) }
            XposedBridge.log("$TAG: Written ${file.name}=$value")
            return true
        } catch (e: Exception) {
            XposedBridge.log("$TAG: Write failed ${file.name}: ${e.message}")
            return false
        }
    }

    private fun readSysfsFile(file: File): String {
        return try {
            if (file.exists()) {
                BufferedReader(java.io.FileReader(file)).use { it.readLine() ?: "N/A" }
            } else {
                "N/A"
            }
        } catch (e: Exception) {
            "Error"
        }
    }

    private fun executeRootCommand(command: String): Boolean {
        try {
            val process = Runtime.getRuntime().exec("su")
            process.outputStream.use { os ->
                os.write("$command\n".toByteArray())
                os.write("exit\n".toByteArray())
                os.flush()
            }
            val exitCode = process.waitFor()
            val output = BufferedReader(InputStreamReader(process.inputStream)).readText()
            val error = BufferedReader(InputStreamReader(process.errorStream)).readText()
            XposedBridge.log("$TAG: Root cmd exit=$exitCode, out=$output, err=$error")
            return exitCode == 0
        } catch (e: Exception) {
            XposedBridge.log("$TAG: Root command failed: ${e.message}")
            return false
        }
    }

    fun setF2FSGCEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_F2FS_GC_ENABLED, enabled).apply()
    }

    fun setIOQueueEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_IO_QUEUE_ENABLED, enabled).apply()
    }

    fun setAutoTrimEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_TRIM_ENABLED, enabled).apply()
        if (enabled) startAutoTrim() else stopAutoTrim()
    }

    fun setMemoryOptEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MEMORY_OPT_ENABLED, enabled).apply()
    }

    fun setFstrimInterval(hours: Int) {
        prefs.edit().putInt(KEY_FSTRM_INTERVAL, hours).apply()
    }
}

data class OptimizationResult(
    val success: Boolean,
    val message: String,
    val details: List<String>
)

data class OptimizationStatus(
    val lastOptimizeTime: Long,
    val f2fsGCEnabled: Boolean,
    val ioQueueEnabled: Boolean,
    val autoTrimEnabled: Boolean,
    val memoryOptEnabled: Boolean,
    val f2fsDetails: String,
    val ioDetails: String,
    val memoryDetails: String
)
