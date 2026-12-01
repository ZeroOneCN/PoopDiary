package com.poopdiary.app.service

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import com.poopdiary.app.MainActivity
import com.poopdiary.app.data.PoopTimer
import kotlin.math.min

/**
 * 「灵动岛」——顶部居中的悬浮计时条。
 *
 * Android 没有系统级灵动岛，能做的是用 SYSTEM_ALERT_WINDOW 悬浮窗
 * 在状态栏下方画一条胶囊，切到微信、刷视频、锁屏解锁之后都还在。
 * 需要用户手动授予「显示在其他应用上层」。
 */
object OverlayController {

    private var view: IslandView? = null

    fun canShow(ctx: Context): Boolean = Settings.canDrawOverlays(ctx)

    @SuppressLint("InflateParams")
    fun show(ctx: Context) {
        if (view != null) return
        if (!canShow(ctx)) return
        runCatching {
            val wm = ctx.getSystemService(WindowManager::class.java)
            val v = IslandView(ctx)
            val density = ctx.resources.displayMetrics.density
            val statusBar = statusBarHeight(ctx)

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                else
                    @Suppress("DEPRECATION")
                    WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = statusBar + (8 * density).toInt()
            }

            wm.addView(v, params)
            view = v
        }
    }

    fun hide() {
        val v = view ?: return
        view = null
        runCatching {
            val wm = v.context.getSystemService(WindowManager::class.java)
            wm.removeView(v)
        }
    }

    private fun statusBarHeight(ctx: Context): Int {
        val id = ctx.resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) ctx.resources.getDimensionPixelSize(id) else (24 * ctx.resources.displayMetrics.density).toInt()
    }
}

@SuppressLint("ViewConstructor")
private class IslandView(context: Context) : View(context) {

    private val d = context.resources.displayMetrics.density
    private fun dp(v: Float) = v * d

    private val w = dp(176f)
    private val h = dp(52f)

    private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xF21F1712.toInt() }
    private val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFEBD3") }
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2C231C") }
    private val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = dp(19f)
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        letterSpacing = 0.04f
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#C9A98C")
        textSize = dp(8.5f)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val stopBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#3A2C22") }
    private val stopFg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F07A56") }
    private val pressedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33FFFFFF }

    private val rect = RectF()
    private val stopRect = RectF()

    private val handler = Handler(Looper.getMainLooper())
    private var pressed = false
    private var pressedStop = false

    private val ticker = object : Runnable {
        override fun run() {
            if (PoopTimer.running.value) {
                invalidate()
                handler.postDelayed(this, 1000)
            }
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        handler.post(ticker)
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacks(ticker)
        super.onDetachedFromWindow()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(w.toInt(), h.toInt())
    }

    override fun onDraw(canvas: Canvas) {
        val r = h / 2f
        rect.set(0f, 0f, w, h)
        canvas.drawRoundRect(rect, r, r, bg)

        // 左侧小图标：三团 + 一点
        val cx = dp(26f)
        val cy = h / 2f
        canvas.drawOval(cx - dp(11f), cy + dp(3f), cx + dp(11f), cy + dp(11f), body)
        canvas.drawOval(cx - dp(8f), cy - dp(3f), cx + dp(8f), cy + dp(6f), body)
        canvas.drawOval(cx - dp(5f), cy - dp(10f), cx + dp(5f), cy - dp(2f), body)
        canvas.drawCircle(cx, cy - dp(12.5f), dp(2.2f), body)

        // 文案 + 秒表
        canvas.drawText("计时中", dp(44f), cy - dp(6f), labelPaint)
        val txt = PoopTimer.format(PoopTimer.elapsedSec())
        val fm = timePaint.fontMetrics
        canvas.drawText(txt, dp(43f), cy + dp(6f) + (fm.ascent + fm.descent) / -2f, timePaint)

        // 右侧结束键
        stopRect.set(w - dp(42f), cy - dp(15f), w - dp(12f), cy + dp(15f))
        canvas.drawRoundRect(stopRect, dp(15f), dp(15f), if (pressedStop) pressedPaint else stopBg)
        val s = dp(4.5f)
        canvas.drawRoundRect(
            RectF(
                stopRect.centerX() - s, stopRect.centerY() - s,
                stopRect.centerX() + s, stopRect.centerY() + s
            ),
            dp(1.5f), dp(1.5f), stopFg
        )

        if (pressed && !pressedStop) {
            canvas.drawRoundRect(rect, r, r, pressedPaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pressed = true
                pressedStop = event.x > w - dp(56f)
                invalidate()
                return true
            }

            MotionEvent.ACTION_MOVE -> return true

            MotionEvent.ACTION_UP -> {
                val onStop = pressedStop
                pressed = false
                pressedStop = false
                invalidate()
                if (onStop) fire(MainActivity.ACTION_FINISH_TIMER) else fire(MainActivity.ACTION_OPEN_TIMER)
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                pressed = false
                pressedStop = false
                invalidate()
            }
        }
        return super.onTouchEvent(event)
    }

    private fun fire(action: String) {
        runCatching {
            val intent = Intent(context, MainActivity::class.java).apply {
                this.action = action
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            PendingIntent.getActivity(
                context,
                if (action == MainActivity.ACTION_FINISH_TIMER) 21 else 20,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            ).send()
        }
    }
}
