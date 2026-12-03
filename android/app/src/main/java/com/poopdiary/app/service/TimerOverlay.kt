package com.poopdiary.app.service

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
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
import kotlin.math.abs
import kotlin.math.max

/**
 * 计时悬浮窗：一颗可拖动的暖色小卡片，显示计时并提供「结束 / 取消」两个按钮。
 *
 * 相比原先贴在状态栏的「灵动岛」，悬浮窗不再受系统状态栏层级遮挡，
 * 可以拖动到任意位置，按钮也能真正点到。
 * 需要「显示在其他应用上层」权限。
 */
object TimerOverlay {

    private var view: DragTimerView? = null

    fun canShow(ctx: Context): Boolean = Settings.canDrawOverlays(ctx)

    fun show(ctx: Context) {
        if (view != null) return
        if (!canShow(ctx)) return
        runCatching {
            val wm = ctx.getSystemService(WindowManager::class.java)
            val density = ctx.resources.displayMetrics.density
            val widthPx = (200 * density).toInt()
            val heightPx = (66 * density).toInt()
            val screenW = ctx.resources.displayMetrics.widthPixels
            val screenH = ctx.resources.displayMetrics.heightPixels

            val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val savedX = prefs.getInt(KEY_X, -1)
            val savedY = prefs.getInt(KEY_Y, -1)
            val defaultX = max(0, screenW - widthPx - (12 * density).toInt())
            val defaultY = max(0, screenH - heightPx - (140 * density).toInt())
            val x = (if (savedX >= 0) savedX else defaultX).coerceIn(0, max(0, screenW - widthPx))
            val y = (if (savedY >= 0) savedY else defaultY).coerceIn(0, max(0, screenH - heightPx))

            val v = DragTimerView(ctx, widthPx, heightPx)
            val params = WindowManager.LayoutParams(
                widthPx,
                heightPx,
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
                gravity = Gravity.TOP or Gravity.START
                this.x = x
                this.y = y
            }
            v.attach(wm, params, screenW, screenH, prefs)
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

    private const val PREFS = "timer_window"
    private const val KEY_X = "x"
    private const val KEY_Y = "y"
}

@SuppressLint("ViewConstructor")
private class DragTimerView(
    context: Context,
    private val viewW: Int,
    private val viewH: Int
) : View(context) {

    private val d = context.resources.displayMetrics.density
    private fun dp(v: Float) = v * d

    private var wm: WindowManager? = null
    private var params: WindowManager.LayoutParams? = null
    private var screenW = 0
    private var screenH = 0
    private var prefs: android.content.SharedPreferences? = null

    private var downRawX = 0f
    private var downRawY = 0f
    private var startX = 0
    private var startY = 0
    private var dragging = false
    private var touchedButton = 0 // 0 无 / 1 结束 / 2 取消

    private val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
        color = 0x1FFFFFFF
    }
    private val iconBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFE3C2.toInt() }
    private val poopPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF3A2A1E.toInt() }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFC9A98C.toInt()
        textSize = dp(9.5f)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = dp(21f)
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    private val finishPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF5FBF9A.toInt() }
    private val cancelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33FFFFFF }
    private val markPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(2f)
        strokeCap = Paint.Cap.ROUND
        color = Color.WHITE
    }
    private val cancelMarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1.8f)
        strokeCap = Paint.Cap.ROUND
        color = 0xFFFFB59C.toInt()
    }

    private val rect = RectF()
    private val iconRect = RectF()
    private val finishRect = RectF()
    private val cancelRect = RectF()

    private val handler = Handler(Looper.getMainLooper())

    private val ticker = object : Runnable {
        override fun run() {
            if (PoopTimer.running.value) {
                invalidate()
                handler.postDelayed(this, 1000)
            }
        }
    }

    fun attach(
        windowManager: WindowManager,
        layoutParams: WindowManager.LayoutParams,
        screenWidth: Int,
        screenHeight: Int,
        preferences: android.content.SharedPreferences
    ) {
        wm = windowManager
        params = layoutParams
        screenW = screenWidth
        screenH = screenHeight
        prefs = preferences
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
        val w = viewW.toFloat()
        val h = viewH.toFloat()
        val r = dp(21f)

        // 卡片：暖棕渐变 + 极细高光边
        cardPaint.shader = LinearGradient(
            0f, 0f, w, h,
            intArrayOf(0xFF3D2B1D.toInt(), 0xFF241A12.toInt()),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        rect.set(0f, 0f, w, h)
        canvas.drawRoundRect(rect, r, r, cardPaint)
        cardPaint.shader = null
        canvas.drawRoundRect(rect, r, r, rimPaint)

        // 左侧圆形图标
        val iconCx = dp(33f)
        val cy = h / 2f
        canvas.drawCircle(iconCx, cy, dp(18f), iconBgPaint)
        val ix = iconCx
        canvas.drawOval(ix - dp(7f), cy + dp(1f), ix + dp(7f), cy + dp(6f), poopPaint)
        canvas.drawOval(ix - dp(5.2f), cy - dp(3f), ix + dp(5.2f), cy + dp(2.8f), poopPaint)
        canvas.drawOval(ix - dp(3.4f), cy - dp(7f), ix + dp(3.4f), cy - dp(1.8f), poopPaint)
        canvas.drawCircle(ix, cy - dp(8.6f), dp(1.3f), poopPaint)

        // 计时文字
        val sec = PoopTimer.elapsedSec()
        val textLeft = dp(58f)
        canvas.drawText("计时中", textLeft, cy - dp(4f), labelPaint)
        // 超过 1 小时变成 7 个字符，缩小字号避免压到右侧按钮
        timePaint.textSize = dp(if (sec >= 3600) 17f else 21f)
        val txt = PoopTimer.format(sec)
        canvas.drawText(txt, textLeft, cy + dp(15f), timePaint)

        // 右侧按钮
        val finishR = dp(15f)
        val finishCx = w - dp(52f)
        finishRect.set(finishCx - finishR, cy - finishR, finishCx + finishR, cy + finishR)
        canvas.drawCircle(finishCx, cy, finishR, finishPaint)
        markPaint.strokeWidth = dp(2f)
        canvas.drawLine(finishCx - dp(5.5f), cy, finishCx - dp(1.5f), cy + dp(4f), markPaint)
        canvas.drawLine(finishCx - dp(1.5f), cy + dp(4f), finishCx + dp(6f), cy - dp(4.5f), markPaint)

        val cancelR = dp(13f)
        val cancelCx = w - dp(19f)
        cancelRect.set(cancelCx - cancelR, cy - cancelR, cancelCx + cancelR, cy + cancelR)
        canvas.drawCircle(cancelCx, cy, cancelR, cancelPaint)
        cancelMarkPaint.strokeWidth = dp(1.8f)
        canvas.drawLine(cancelCx - dp(4f), cy - dp(4f), cancelCx + dp(4f), cy + dp(4f), cancelMarkPaint)
        canvas.drawLine(cancelCx - dp(4f), cy + dp(4f), cancelCx + dp(4f), cy - dp(4f), cancelMarkPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val layout = params ?: return false
        val windowManager = wm ?: return false

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = event.rawX
                downRawY = event.rawY
                startX = layout.x
                startY = layout.y
                dragging = false
                touchedButton = when {
                    finishRect.contains(event.x, event.y) -> 1
                    cancelRect.contains(event.x, event.y) -> 2
                    else -> 0
                }
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val dx = event.rawX - downRawX
                val dy = event.rawY - downRawY
                if (!dragging && (abs(dx) > dp(6f) || abs(dy) > dp(6f))) dragging = true
                if (dragging) {
                    layout.x = (startX + dx).toInt().coerceIn(0, max(0, screenW - viewW))
                    layout.y = (startY + dy).toInt().coerceIn(0, max(0, screenH - viewH))
                    runCatching { windowManager.updateViewLayout(this, layout) }
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                if (dragging) {
                    prefs?.edit()?.putInt("x", layout.x)?.putInt("y", layout.y)?.apply()
                } else {
                    when (touchedButton) {
                        1 -> fire(MainActivity.ACTION_FINISH_TIMER, 31)
                        2 -> fire(MainActivity.ACTION_CANCEL_TIMER, 32)
                        else -> fire(MainActivity.ACTION_OPEN_TIMER, 30)
                    }
                }
                touchedButton = 0
                dragging = false
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                touchedButton = 0
                dragging = false
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun fire(action: String, requestCode: Int) {
        runCatching {
            val intent = Intent(context, MainActivity::class.java).apply {
                this.action = action
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            ).send()
        }
    }
}
