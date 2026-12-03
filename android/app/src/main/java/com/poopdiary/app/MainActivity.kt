package com.poopdiary.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.remember
import com.poopdiary.app.data.AppState
import com.poopdiary.app.data.PoopTimer
import com.poopdiary.app.data.Profile
import com.poopdiary.app.data.Store
import com.poopdiary.app.service.TimerOverlay
import com.poopdiary.app.service.TimerService
import com.poopdiary.app.ui.PoopDiaryTheme
import com.poopdiary.app.ui.RootScreen

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Profile.init(applicationContext)
        handleIntent(intent)

        setContent {
            PoopDiaryTheme {
                val state = remember { AppState(Store(applicationContext)) }
                RootScreen(state)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        // App 在前台时不盖自己的界面
        TimerOverlay.hide()
    }

    override fun onPause() {
        super.onPause()
        // 退到后台才把悬浮计时窗放出来
        if (PoopTimer.running.value) TimerOverlay.show(this)
    }

    /**
     * 通知栏和悬浮窗上的「结束 / 取消」都走 PendingIntent → Activity：
     * 只有 Activity 在前台时才能安全地停服务并跳到记录页，
     * 直接从后台服务去 startActivity 在 Android 10+ 会被拦。
     */
    private fun handleIntent(intent: Intent?) {
        when (intent?.action) {
            ACTION_FINISH_TIMER -> {
                TimerService.finishTiming(this)
                TimerOverlay.hide()
                intent.action = null
            }

            ACTION_CANCEL_TIMER -> {
                TimerService.cancelTiming(this)
                TimerOverlay.hide()
                intent.action = null
            }
        }
    }

    companion object {
        const val ACTION_OPEN_TIMER = "com.poopdiary.app.action.OPEN_TIMER"
        const val ACTION_FINISH_TIMER = "com.poopdiary.app.action.FINISH_TIMER"
        const val ACTION_CANCEL_TIMER = "com.poopdiary.app.action.CANCEL_TIMER"
    }
}
