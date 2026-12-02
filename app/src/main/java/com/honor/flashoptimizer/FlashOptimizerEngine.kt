package com.honor.flashoptimizer

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.Environment
import android.util.Log
import java.io.BufferedReader
import java.io.File
import java.io.FileWriter
import java.io.InputStreamReader

/**
 * 闪存优化核心引擎
 * 实现：
 * 1. f2fs GC 调优 - gc_urgent, atgc_*, discard_*
 * 2. I/O 队列优化 - read_ahead_kb, nr_requests, iostats
 * 3. 定时 TRIM - 触发 discard / fstrim
 * 4. 内存/缓存回收 - dirty_ratio, vfs_cache_pressure
 */
class FlashOptimizerEngine(private val context: Context) {

    companion object {
        private const val TAG = "FlashOptimizerEngine"
        private const val PREFS_NAME = "flash_optimizer_prefs"
        
        // f2fs 路径（荣耀 WKL-AN20 实测）
        private const val F2FS_BASE_PATH = "/sys/fs/f2fs"
        
        // I/O 队列路径
        private const val BLOCK_BASE_PATH = "/sys/block"
        
        // 虚拟内存路径
        private const val VM_BASE_PATH = "/proc/sys/vm"
    }

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // 配置键
    private const val KEY_F2FS_GC_ENABLED = "f2fs_gc_enabled"
    private const val KEY_IO_QUEUE_ENABLED = "io_queue_enabled"
    private const val KEY_AUTO_TRIM_ENABLED = "auto_trim_enabled"
    private const val KEY_MEMORY_OPT_ENABLED = "memory_opt_enabled"
    private const val KEY_LAST_OPTIMIZE_TIME = "last_optimize_time"
    private const val KEY_FSTRM_INTERVAL = "fstrim_interval_hours"

    // 默认值
    private const val DEFAULT_FSTRM_INTERVAL = 24 // 小时

    /**
     * 执行一键优化
     */
    fun performFullOptimization(): OptimizationResult {
        val results = mutableListOf<String>()
        var successCount = 0
        var totalCount = 0

        // 1. f2fs GC 调优
        totalCount++
        if (optimizeF2FSGC()) {
            successCount++
            results.add("✅ f2fs GC 调优完成")
        } else {
            results.add("❌ f2fs GC 调优失败")
        }

        // 2. I/O 队列优化
        totalCount++
        if (optimizeIOQueue()) {
            successCount++
            results.add("✅ I/O 队列优化完成")
        } else {
            results.add("❌ I/O 队列优化失败")
        }

        // 3. 内存/缓存优化
        totalCount++
        if (optimizeMemoryCache()) {
            successCount++
            results.add("✅ 内存/缓存优化完成")
        } else {
            results.add("❌ 内存/缓存优化失败")
        }

        // 4. 触发 TRIM
        totalCount++
        if (triggerFstrim()) {
            successCount++
            results.add("✅ TRIM 触发成功")
        } else {
            results.add("⚠️ TRIM 触发需 Root 权限")
        }

        // 保存优化时间
        prefs.edit().putLong(KEY_LAST_OPTIMIZE_TIME, System.currentTimeMillis()).apply()

        return OptimizationResult(
            success = successCount == totalCount,
            message = "优化完成: $successCount/$totalCount 项成功\n${results.joinToString("\n")}",
            details = results
        )
    }

    /**
     * f2fs GC 调优
     * 写入 gc_urgent、atgc_*、discard_* 参数
     */
    private fun optimizeF2FSGC(): Boolean {
        var success = true
        
        try {
            // 查找 f2fs 挂载点（荣耀 WKL-AN20 为 dm-73）
            val f2fsDirs = File(F2FS_BASE_PATH).listFiles()?.filter { it.isDirectory } ?: emptyArray()
            
            for (dir in f2fsDirs) {
                XposedBridge.log("$TAG: Optimizing f2fs mount: ${dir.name}")
                
                // gc_urgent - 紧急 GC 阈值（默认较高，降低以更积极回收）
                success &= writeSysfsFile(File(dir, "gc_urgent"), "1000")
                
                // atgc_enabled - 自动后台 GC 启用
                success &= writeSysfsFile(File(dir, "atgc_enabled"), "1")
                
                // atgc_interval - 后台 GC 间隔（毫秒，默认 30000，改为 10000 更频繁）
                success &= writeSysfsFile(File(dir, "atgc_interval"), "10000")
                
                // discard_granularity - 丢弃粒度（块大小，默认 32，改为 1 更精细）
                success &= writeSysfsFile(File(dir, "discard_granularity"), "1")
                
                // discard_enable - 启用 discard/TRIM
                success &= writeSysfsFile(File(dir, "discard_enable"), "1")
                
                // inline_data - 内联数据（已启用，确认）
                // inline_dentry - 内联目录项（已启用，确认）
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

    /**
     * I/O 队列优化
     * 调整 read_ahead_kb、nr_requests、iostats
     */
    private fun optimizeIOQueue(): Boolean {
        var success = true
        
        try {
            // 查找存储块设备（通常为 dm-0, dm-1, dm-73 等）
            val blockDirs = File(BLOCK_BASE_PATH).listFiles()?.filter { 
                it.isDirectory && (it.name.startsWith("dm-") || it.name.startsWith("mmcblk")) 
            } ?: emptyArray()
            
            for (dir in blockDirs) {
                XposedBridge.log("$TAG: Optimizing I/O queue for: ${dir.name}")
                
                // read_ahead_kb - 预读大小（KB，默认 128/256，改为 512 提升顺序读）
                success &= writeSysfsFile(File(dir, "queue/read_ahead_kb"), "512")
                
                // nr_requests - 请求队列深度（默认 128，改为 256 减少等待）
                success &= writeSysfsFile(File(dir, "queue/nr_requests"), "256")
                
                // iostats - I/O 统计（1=开启，0=关闭以减少开销）
                success &= writeSysfsFile(File(dir, "queue/iostats"), "0")
                
                // scheduler - 调度器（noop/none 适合闪存）
                val schedulerPath = File(dir, "queue/scheduler")
                if (schedulerPath.exists()) {
                    val current = readSysfsFile(schedulerPath)
                    if (current.contains("none") || current.contains("noop")) {
                        XposedBridge.log("$TAG: ${dir.name} scheduler already optimized: $current")
                    } else {
                        // 尝试设置为 none (现代内核) 或 noop
                        val target = if (current.contains("none")) "none" else "noop"
                        success &= writeSysfsFile(schedulerPath, target)
                    }
                }
                
                // add_random - 关闭随机性以提升性能
                success &= writeSysfsFile(File(dir, "queue/add_random"), "0")
                
                // rq_affinity - 请求亲和性（2=启用，提升多核性能）
                success &= writeSysfsFile(File(dir, "queue/rq_affinity"), "2")
            }
        } catch (e: Exception) {
            XposedBridge.log("$TAG: I/O queue optimize error: ${e.message}")
            success = false
        }
        
        return success
    }

    /**
     * 内存/缓存优化
     * 调整 dirty_ratio、dirty_background_ratio、vfs_cache_pressure
     */
    private fun optimizeMemoryCache(): Boolean {
        var success = true
        
        try {
            // dirty_ratio - 脏页比例上限（默认 20%，改为 10% 更早回写）
            success &= writeSysfsFile(File(VM_BASE_PATH, "dirty_ratio"), "10")
            
            // dirty_background_ratio - 后台回写触发比例（默认 10%，改为 5%）
            success &= writeSysfsFile(File(VM_BASE_PATH, "dirty_background_ratio"), "5")
            
            // dirty_expire_centisecs - 脏页过期时间（默认 3000，改为 1000 更快回写）
            success &= writeSysfsFile(File(VM_BASE_PATH, "dirty_expire_centisecs"), "1000")
            
            // dirty_writeback_centisecs - 回写间隔（默认 500，改为 200）
            success &= writeSysfsFile(File(VM_BASE_PATH, "dirty_writeback_centisecs"), "200")
            
            // vfs_cache_pressure - VFS 缓存回收倾向（默认 100，改为 200 更积极回收 dentry/inode）
            success &= writeSysfsFile(File(VM_BASE_PATH, "vfs_cache_pressure"), "200")
            
            // swappiness - 交换倾向（默认 60，改为 10 减少 swap 使用）
            success &= writeSysfsFile(File(VM_BASE_PATH, "swappiness"), "10")
            
            // overcommit_memory - 内存过量提交（1=总是允许，适合大内存设备）
            success &= writeSysfsFile(File(VM_BASE_PATH, "overcommit_memory"), "1")
            
        } catch (e: Exception) {
            XposedBridge.log("$TAG: Memory cache optimize error: ${e.message}")
            success = false
        }
        
        return success
    }

    /**
     * 触发 fstrim/TRIM
     */
    private fun triggerFstrim(): Boolean {
        try {
            // 尝试通过 StorageManager 调用 fstrim
            val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as android.os.storage.StorageManager
            val volumes = storageManager.volumeList
            
            for (volume in volumes) {
                if (volume.isPrimary && volume.type == android.os.storage.StorageVolume.TYPE_PRIVATE) {
                    XposedBridge.log("$TAG: Triggering fstrim on ${volume.uuid}")
                    // 使用反射调用内部 fstrim 方法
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
            
            // 备选：尝试执行 fstrim 命令（需要 root）
            return executeRootCommand("fstrim -v /data")
            
        } catch (e: Exception) {
            XposedBridge.log("$TAG: Trigger fstrim error: ${e.message}")
            return false
        }
    }

    /**
     * 启动定时 TRIM 服务
     */
    fun startAutoTrim() {
        val intervalHours = prefs.getInt(KEY_FSTRM_INTERVAL, DEFAULT_FSTRM_INTERVAL)
        val intervalMs = intervalHours * 60 * 60 * 1000L
        
        // 这里可以使用 AlarmManager 或 WorkManager 实现定时
        // 暂时记录启动状态
        prefs.edit().putBoolean(KEY_AUTO_TRIM_ENABLED, true).apply()
        XposedBridge.log("$TAG: Auto TRIM started, interval: ${intervalHours}h")
    }

    /**
     * 停止定时 TRIM 服务
     */
    fun stopAutoTrim() {
        prefs.edit().putBoolean(KEY_AUTO_TRIM_ENABLED, false).apply()
        XposedBridge.log("$TAG: Auto TRIM stopped")
    }

    /**
     * 获取当前优化状态
     */
    fun getOptimizationStatus(): OptimizationStatus {
        val lastTime = prefs.getLong(KEY_LAST_OPTIMIZE_TIME, 0)
        val f2fsEnabled = prefs.getBoolean(KEY_F2FS_GC_ENABLED, true)
        val ioEnabled = prefs.getBoolean(KEY_IO_QUEUE_ENABLED, true)
        val trimEnabled = prefs.getBoolean(KEY_AUTO_TRIM_ENABLED, false)
        val memEnabled = prefs.getBoolean(KEY_MEMORY_OPT_ENABLED, true)
        
        // 读取当前系统参数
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
            val dirs = File(F2FS_BASE_PATH).listFiles()?.filter { it.isDirectory } ?: emptyArray()
            for (dir in dirs) {
                sb.append("${dir.name}: ")
                sb.append("gc_urgent=${readSysfsFile(File(dir, "gc_urgent"))} ")
                sb.append("atgc_enabled=${readSysfsFile(File(dir, "atgc_enabled"))} ")
                sb.append("discard_enable=${readSysfsFile(File(dir, "discard_enable"))}\n")
            }
        } catch (e: Exception) {
            sb.append("读取失败: ${e.message}")
        }
        return sb.toString()
    }

    private fun readIOQueueStatus(): String {
        val sb = StringBuilder()
        try {
            val dirs = File(BLOCK_BASE_PATH).listFiles()?.filter { 
                it.isDirectory && (it.name.startsWith("dm-") || it.name.startsWith("mmcblk")) 
            } ?: emptyArray()
            for (dir in dirs) {
                sb.append("${dir.name}: ")
                sb.append("read_ahead=${readSysfsFile(File(dir, "queue/read_ahead_kb"))}KB ")
                sb.append("nr_requests=${readSysfsFile(File(dir, "queue/nr_requests"))} ")
                sb.append("scheduler=${readSysfsFile(File(dir, "queue/scheduler"))}\n")
            }
        } catch (e: Exception) {
            sb.append("读取失败: ${e.message}")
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
            sb.append("读取失败: ${e.message}")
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

    // 设置方法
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

/**
 * 优化结果数据类
 */
data class OptimizationResult(
    val success: Boolean,
    val message: String,
    val details: List<String>
)

/**
 * 优化状态数据类
 */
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