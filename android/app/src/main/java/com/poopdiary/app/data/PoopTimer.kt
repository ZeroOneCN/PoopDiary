package com.poopdiary.app.data

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf

/**
 * 计时状态。放在单例里，Activity / Service / 悬浮窗共享同一份真相，
 * 避免三处各自维护一个 timer 然后对不上。
 */
object PoopTimer {

    val running = mutableStateOf(false)
    val startAt = mutableLongStateOf(0L)

    /** 计时结束后带出的时长（秒），记录页消费完清零 */
    val pendingSeconds = mutableIntStateOf(0)

    fun begin(at: Long = System.currentTimeMillis()) {
        startAt.longValue = at
        running.value = true
    }

    fun elapsedSec(now: Long = System.currentTimeMillis()): Int {
        if (startAt.longValue == 0L) return 0
        return ((now - startAt.longValue) / 1000L).toInt().coerceAtLeast(0)
    }

    /** 结束并返回用时秒数 */
    fun finish(): Int {
        val sec = elapsedSec()
        running.value = false
        startAt.longValue = 0L
        pendingSeconds.intValue = sec
        return sec
    }

    fun consumePending() {
        pendingSeconds.intValue = 0
    }

    /** 03:12 / 12:05 / 1:02:33 */
    fun format(sec: Int): String {
        val h = sec / 3600
        val m = (sec % 3600) / 60
        val s = sec % 60
        return if (h > 0) String.format("%d:%02d:%02d", h, m, s)
        else String.format("%02d:%02d", m, s)
    }

    fun humanDuration(sec: Int): String = when {
        sec <= 0 -> "未计时"
        sec < 60 -> "${sec} 秒"
        else -> "${sec / 60} 分 ${sec % 60} 秒"
    }
}
