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
import kotlin.math.max

/**
 * 「灵动岛」——贴在状态栏那一排的悬浮胶囊。
 *
 * 定位是关键：窗口从屏幕顶端 y = 0 开始画，高度正好等于状态栏高度，
 * 水平居中，于是它正好压住居中的挖孔摄像头，和系统岛的物理位置完全重合。
 * （真正的系统级岛需要改 SystemUI / 有 ROM 权限，第三方 App 只能做到这一步。）
 *
 * 需要「显示在其他应用上层」权限。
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
            val density = ctx.resources.displayMetrics.density
            val barHeight = statusBarHeight(ctx)
            // 宽度卡在状态栏左右图标群之间的空档里，避免被信号/电量压住
            val widthPx = (138 * density).toInt()
            // MIUI 把状态栏排在应用悬浮层之上，顶部这一条收不到触摸。
            // 所以岛要往下探出一截，把内容放到状态栏下沿之外才点得到。
            // 与状态栏等高、贴合屏幕顶端：正是挖孔所在的位置
            val v = IslandView(ctx, barHeight, widthPx)

            val params = WindowManager.LayoutParams(
                widthPx,
                barHeight,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                else
                    @Suppress("DEPRECATION")
                    WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                x = 0
                y = 0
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
        val h = if (id > 0) ctx.resources.getDimensionPixelSize(id) else 0
        val fallback = (32 * ctx.resources.displayMetrics.density).toInt()
        return max(h, fallback)
    }
}

@SuppressLint("ViewConstructor")
private class IslandView(
    context: Context,
    private val viewH: Int,
    private val viewW: Int
) : View(context) {

    private val d = context.resources.displayMetrics.density
    private fun dp(v: Float) = v * d

    private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0F0B08.toInt() }
    private val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
        color = 0xFF4A3728.toInt()
    }
    private val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFE3C2") }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFE3C2")
        textSize = dp(12f)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = dp(15.5f)
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }

    private val rect = RectF()
    private val handler = Handler(Looper.getMainLooper())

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
        setMeasuredDimension(viewW, viewH)
    }

    override fun onDraw(canvas: Canvas) {
        val h = viewH.toFloat()
        val w = viewW.toFloat()
        val r = h / 2f
        val cy = h / 2f

        rect.set(0f, 0f, w, h)
        canvas.drawRoundRect(rect, r, r, bg)
        canvas.drawRoundRect(rect, r, r, border)

        // A 区（摄像头左侧）：图标 + 短文本，对齐小米大岛「图文组件 1」
        val ix = dp(20f)
        canvas.drawOval(ix - dp(8f), cy + dp(1f), ix + dp(8f), cy + dp(7f), body)
        canvas.drawOval(ix - dp(6f), cy - dp(3f), ix + dp(6f), cy + dp(4f), body)
        canvas.drawOval(ix - dp(4f), cy - dp(8f), ix + dp(4f), cy - dp(2f), body)
        canvas.drawCircle(ix, cy - dp(10f), dp(1.5f), body)

        // B 区（摄像头右侧）：等宽数字，对齐「模版 6 · 等宽数字文本组件」
        val txt = PoopTimer.format(PoopTimer.elapsedSec())
        val tw = timePaint.measureText(txt)
        val tf = timePaint.fontMetrics
        canvas.drawText(txt, w - dp(11f) - tw, cy - (tf.ascent + tf.descent) / 2f, timePaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        // 注意：MIUI 把状态栏排在应用悬浮层之上，这一条区域收不到触摸。
        // 这里保留点击是为了 AOSP / 其他 ROM 上仍能一点唤起 App，MIUI 上退化为纯 HUD。
        if (event.actionMasked == MotionEvent.ACTION_UP) {
            fire(MainActivity.ACTION_OPEN_TIMER)
            return true
        }
        return true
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
