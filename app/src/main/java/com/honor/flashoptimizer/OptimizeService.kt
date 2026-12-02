package com.honor.flashoptimizer

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat

class OptimizeService : Service() {

    companion object {
        private const val CHANNEL_ID = "FlashOptimizerChannel"
        private const val NOTIFICATION_ID = 1001
        const val ACTION_OPTIMIZE = "com.honor.flashoptimizer.ACTION_OPTIMIZE"
        const val ACTION_TRIM = "com.honor.flashoptimizer.ACTION_TRIM"
    }

    private lateinit var engine: FlashOptimizerEngine
    private var notificationManager: NotificationManager? = null

    override fun onCreate() {
        super.onCreate()
        engine = FlashOptimizerEngine(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        when (action) {
            ACTION_OPTIMIZE -> performOptimization()
            ACTION_TRIM -> performTrim()
        }
        return START_NOT_STICKY
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "闪存优化服务",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "后台闪存与存储优化服务"
            }
            notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager?.createNotificationChannel(channel)
        }
    }

    private fun startForegroundService() {
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("荣耀闪存优化")
            .setContentText("后台优化服务运行中")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()
        
        startForeground(NOTIFICATION_ID, notification)
    }

    private fun performOptimization() {
        startForegroundService()
        
        Thread {
            val result = engine.performFullOptimization()
            Log.d("OptimizeService", "Optimization result: ${result.message}")
            
            // 发送完成通知（注意这里改成了 this@OptimizeService）
            val notification = NotificationCompat.Builder(this@OptimizeService, CHANNEL_ID)
                .setContentTitle("优化完成")
                .setContentText(if (result.success) "全部优化项目成功" else "部分项目需 Root 权限")
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .build()
            
            notificationManager?.notify(NOTIFICATION_ID + 1, notification)
            stopForeground(true)
            stopSelf()
        }.start()
    }

    private fun performTrim() {
        startForegroundService()
        
        Thread {
            val success = engine.triggerFstrim()
            Log.d("OptimizeService", "TRIM result: $success")
            
            // 发送完成通知（注意这里改成了 this@OptimizeService）
            val notification = NotificationCompat.Builder(this@OptimizeService, CHANNEL_ID)
                .setContentTitle("TRIM 完成")
                .setContentText(if (success) "存储 TRIM 成功" else "TRIM 需要 Root 权限")
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .build()
            
            notificationManager?.notify(NOTIFICATION_ID + 2, notification)
            stopForeground(true)
            stopSelf()
        }.start()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        stopForeground(true)
    }
}
