package com.poopdiary.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.remember
import com.poopdiary.app.data.AppState
import com.poopdiary.app.data.Store
import com.poopdiary.app.service.TimerService
import com.poopdiary.app.ui.PoopDiaryTheme
import com.poopdiary.app.ui.RootScreen

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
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

    /**
     * 通知栏和悬浮岛上的「结束」都走 PendingIntent → Activity：
     * 只有 Activity 在前台时才能安全地停服务并跳到记录页，
     * 直接从后台服务去 startActivity 在 Android 10+ 会被拦。
     */
    private fun handleIntent(intent: Intent?) {
        if (intent?.action == ACTION_FINISH_TIMER) {
            TimerService.finishTiming(this)
            intent.action = null
        }
    }

    companion object {
        const val ACTION_OPEN_TIMER = "com.poopdiary.app.action.OPEN_TIMER"
        const val ACTION_FINISH_TIMER = "com.poopdiary.app.action.FINISH_TIMER"
    }
}
