package com.honor.flashoptimizer

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.Button
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.isVisible
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var engine: FlashOptimizerEngine
    private lateinit var tvStatus: TextView
    private lateinit var tvDetails: TextView
    private lateinit var btnOptimize: Button
    private lateinit var switchF2FS: Switch
    private lateinit var switchIO: Switch
    private lateinit var switchTrim: Switch
    private lateinit var switchMemory: Switch
    private lateinit var progressBar: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        
        engine = FlashOptimizerEngine(this)
        
        initViews()
        setupListeners()
        refreshStatus()
    }

    private fun initViews() {
        tvStatus = findViewById(R.id.tvStatus)
        tvDetails = findViewById(R.id.tvDetails)
        btnOptimize = findViewById(R.id.btnOptimize)
        switchF2FS = findViewById(R.id.switchF2FS)
        switchIO = findViewById(R.id.switchIO)
        switchTrim = findViewById(R.id.switchTrim)
        switchMemory = findViewById(R.id.switchMemory)
        progressBar = findViewById(R.id.progressBar)
    }

    private fun setupListeners() {
        btnOptimize.setOnClickListener {
            performOptimization()
        }

        switchF2FS.setOnCheckedChangeListener { _, isChecked ->
            engine.setF2FSGCEnabled(isChecked)
            if (isChecked) optimizeF2FSOnly()
        }

        switchIO.setOnCheckedChangeListener { _, isChecked ->
            engine.setIOQueueEnabled(isChecked)
            if (isChecked) optimizeIOOnly()
        }

        switchTrim.setOnCheckedChangeListener { _, isChecked ->
            engine.setAutoTrimEnabled(isChecked)
        }

        switchMemory.setOnCheckedChangeListener { _, isChecked ->
            engine.setMemoryOptEnabled(isChecked)
            if (isChecked) optimizeMemoryOnly()
        }
    }

    private fun performOptimization() {
        btnOptimize.isEnabled = false
        progressBar.isVisible = true
        tvStatus.text = "正在优化..."
        
        CoroutineScope(Dispatchers.IO).launch {
            val result = engine.performFullOptimization()
            
            withContext(Dispatchers.Main) {
                btnOptimize.isEnabled = true
                progressBar.isVisible = false
                tvStatus.text = if (result.success) "优化完成 ✅" else "优化完成（部分项目需 Root） ⚠️"
                tvDetails.text = result.message
                Toast.makeText(this@MainActivity, result.message, Toast.LENGTH_LONG).show()
                refreshSwitches()
            }
        }
    }

    private fun optimizeF2FSOnly() {
        CoroutineScope(Dispatchers.IO).launch {
            val success = engine.optimizeF2FSGC()
            withContext(Dispatchers.Main) {
                Toast.makeText(this@MainActivity, if (success) "f2fs GC 优化完成" else "f2fs GC 优化失败（需 Root）", Toast.LENGTH_SHORT).show()
                refreshStatus()
            }
        }
    }

    private fun optimizeIOOnly() {
        CoroutineScope(Dispatchers.IO).launch {
            val success = engine.optimizeIOQueue()
            withContext(Dispatchers.Main) {
                Toast.makeText(this@MainActivity, if (success) "I/O 队列优化完成" else "I/O 队列优化失败（需 Root）", Toast.LENGTH_SHORT).show()
                refreshStatus()
            }
        }
    }

    private fun optimizeMemoryOnly() {
        CoroutineScope(Dispatchers.IO).launch {
            val success = engine.optimizeMemoryCache()
            withContext(Dispatchers.Main) {
                Toast.makeText(this@MainActivity, if (success) "内存/缓存优化完成" else "内存/缓存优化失败（需 Root）", Toast.LENGTH_SHORT).show()
                refreshStatus()
            }
        }
    }

    private fun refreshStatus() {
        CoroutineScope(Dispatchers.IO).launch {
            val status = engine.getOptimizationStatus()
            withContext(Dispatchers.Main) {
                updateUI(status)
            }
        }
    }

    private fun refreshSwitches() {
        val status = engine.getOptimizationStatus()
        switchF2FS.isChecked = status.f2fsGCEnabled
        switchIO.isChecked = status.ioQueueEnabled
        switchTrim.isChecked = status.autoTrimEnabled
        switchMemory.isChecked = status.memoryOptEnabled
    }

    private fun updateUI(status: OptimizationStatus) {
        val timeStr = if (status.lastOptimizeTime > 0) {
            android.text.format.DateFormat.format("yyyy-MM-dd HH:mm", status.lastOptimizeTime).toString()
        } else "从未优化"
        
        tvStatus.text = "上次优化: $timeStr\n" +
            "f2fs GC: ${if (status.f2fsGCEnabled) "开" else "关"} | " +
            "I/O 队列: ${if (status.ioQueueEnabled) "开" else "关"} | " +
            "自动 TRIM: ${if (status.autoTrimEnabled) "开" else "关"} | " +
            "内存优化: ${if (status.memoryOptEnabled) "开" else "关"}"
        
        tvDetails.text = "=== f2fs 状态 ===\n${status.f2fsDetails}\n" +
            "=== I/O 队列状态 ===\n${status.ioDetails}\n" +
            "=== 内存状态 ===\n${status.memoryDetails}"
        
        refreshSwitches()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_refresh -> {
                refreshStatus()
                true
            }
            R.id.action_settings -> {
                startActivity(android.content.Intent(this, SettingsActivity::class.java))
                true
            }
            R.id.action_about -> {
                Toast.makeText(this, getString(R.string.about_summary), Toast.LENGTH_LONG).show()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }
}