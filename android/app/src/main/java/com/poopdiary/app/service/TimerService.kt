package com.poopdiary.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import com.poopdiary.app.MainActivity
import com.poopdiary.app.R
import com.poopdiary.app.data.PoopReporter
import com.poopdiary.app.data.PoopTimer
import com.poopdiary.app.data.Profile

/**
 * 计时前台服务。
 *
 * 为什么必须用前台服务：用户按下「开始计时」之后大概率会锁屏、切微信、刷视频，
 * 普通 Service 会被系统掐掉，计时就断了。前台服务带着常驻通知，
 * 系统知道这是用户可见的持续任务，不会随手回收。
 *
 * 通知本身用 setUsesChronometer(true)，秒数是系统渲染的，
 * 不需要我们每秒钟 post 一次通知（省电，也不会被通知栏合并掉）。
 */
class TimerService : Service() {

    private val handler = Handler(Looper.getMainLooper())

    /** 每分钟刷一次会话心跳，让「正在拉屎」统计保持在线 */
    private val pingTicker = object : Runnable {
        override fun run() {
            if (PoopTimer.running.value) {
                PoopReporter.ping()
                handler.postDelayed(this, PING_INTERVAL_MS)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        Profile.init(this)
        if (!PoopTimer.running.value) PoopTimer.begin()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!PoopTimer.running.value) PoopTimer.begin()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
        // 排行榜会话：解析城市并上报「正在拉」，随后按分钟心跳
        PoopReporter.startSession(this)
        handler.removeCallbacks(pingTicker)
        handler.postDelayed(pingTicker, PING_INTERVAL_MS)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(pingTicker)
        TimerOverlay.hide()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun ensureChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "排便计时",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "计时进行中的常驻通知"
                setShowBadge(false)
                enableVibration(false)
            }
            nm.createNotificationChannel(ch)
        }
    }

    private fun buildNotification(): Notification {
        val start = if (PoopTimer.startAt.longValue > 0L) PoopTimer.startAt.longValue
        else System.currentTimeMillis()

        val openIntent = PendingIntent.getActivity(
            this, 10,
            Intent(this, MainActivity::class.java).apply {
                action = MainActivity.ACTION_OPEN_TIMER
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val finishIntent = PendingIntent.getActivity(
            this, 11,
            Intent(this, MainActivity::class.java).apply {
                action = MainActivity.ACTION_FINISH_TIMER
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_poop)
            .setContentTitle("正在计时…")
            .setContentText("拉完点「结束并记录」")
            .setStyle(
                Notification.BigTextStyle()
                    .bigText("计时中。拉完之后点下面的按钮，顺手挑一下今天的形状。")
            )
            .setUsesChronometer(true)
            .setChronometerCountDown(false)
            .setWhen(start)
            .setShowWhen(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_STOPWATCH)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(openIntent)
            .addAction(
                Notification.Action.Builder(
                    null, "结束并记录", finishIntent
                ).build()
            )
            .build()
    }

    companion object {
        const val CHANNEL_ID = "poop_timer"
        const val NOTIF_ID = 1001
        private const val PING_INTERVAL_MS = 60_000L

        fun start(ctx: Context) {
            val i = Intent(ctx, TimerService::class.java)
            ctx.startForegroundService(i)
        }

        fun stop(ctx: Context) {
            ctx.stopService(Intent(ctx, TimerService::class.java))
        }

        /** 从通知或悬浮窗结束计时，结果放进 PoopTimer.pendingSeconds */
        fun finishTiming(ctx: Context) {
            val sec = if (PoopTimer.running.value) PoopTimer.finish() else 0
            PoopReporter.endSession(sec)
            stop(ctx)
        }

        fun cancelTiming(ctx: Context) {
            PoopTimer.running.value = false
            PoopTimer.startAt.longValue = 0L
            PoopTimer.consumePending()
            PoopReporter.cancelSession()
            stop(ctx)
        }
    }
}
