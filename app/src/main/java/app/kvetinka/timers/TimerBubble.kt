package app.kvetinka.timers

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.TextView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import kotlin.math.abs

/**
 * A small round clock that floats over other apps while a timer runs and you've left
 * Kvetinka. Shows the soonest timer; tap it to come back, drag it out of the way.
 * Needs Android's "Display over other apps" permission, asked for only when you turn it on.
 */
object TimerBubble {
    private const val FILE = "kvetinka_settings"
    private const val KEY = "timer_bubble"

    var enabled by mutableStateOf(false)
        private set

    private var view: TextView? = null
    private val handler = Handler(Looper.getMainLooper())
    private var appInForeground = true
    private lateinit var appContext: Context

    fun load(context: Context) {
        appContext = context.applicationContext
        enabled = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY, false)
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) { appInForeground = true; hide() }
            override fun onStop(owner: LifecycleOwner) { appInForeground = false; refresh() }
        })
    }

    fun permitted(context: Context) = Settings.canDrawOverlays(context)

    fun askPermission(context: Context) = context.startActivity(
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )

    fun setEnabled(context: Context, value: Boolean) {
        enabled = value
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY, value).apply()
        if (!value) hide()
    }

    /** Shows or hides the bubble to match the timers and whether you're in the app. */
    fun refresh() {
        if (!::appContext.isInitialized) return
        val show = enabled && !appInForeground && KitchenTimers.running.isNotEmpty() && permitted(appContext)
        if (show) showBubble() else hide()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showBubble() {
        if (view != null) return
        val ctx = appContext
        val dp = { v: Float -> TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, ctx.resources.displayMetrics).toInt() }
        val tv = TextView(ctx).apply {
            setTextColor(0xFFFFFFFF.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            gravity = Gravity.CENTER
            setPadding(dp(10f), dp(10f), dp(10f), dp(10f))
            minWidth = dp(76f); minHeight = dp(76f)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xEE0B4EA2.toInt()) // Slovak blue
                setStroke(dp(2f), 0xFFFFFFFF.toInt())
            }
            elevation = dp(6f).toFloat()
        }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.END; x = dp(12f); y = dp(160f) }
        val wm = ctx.getSystemService(WindowManager::class.java)
        var downX = 0f; var downY = 0f; var startX = 0; var startY = 0; var moved = false
        tv.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { downX = e.rawX; downY = e.rawY; startX = lp.x; startY = lp.y; moved = false; true }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX; val dy = e.rawY - downY
                    if (abs(dx) + abs(dy) > dp(6f)) moved = true
                    lp.x = startX - dx.toInt(); lp.y = startY + dy.toInt() // x counts from the right edge.
                    runCatching { wm.updateViewLayout(tv, lp) }; true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) runCatching { TimerNotifications.openAppIntent(ctx).send() }
                    true
                }
                else -> false
            }
        }
        runCatching { wm.addView(tv, lp); view = tv }
        tick()
    }

    private fun tick() {
        val tv = view ?: return
        val next = KitchenTimers.running.minByOrNull { it.endsAtMillis }
        if (next == null) { hide(); return }
        val more = KitchenTimers.running.size - 1
        tv.text = (if (next.isShort) "🥚\n" else "⏲\n") + KitchenTimers.format(next.remainingSeconds()) + (if (more > 0) "\n+$more" else "")
        handler.postDelayed({ tick() }, 500)
    }

    fun hide() {
        handler.removeCallbacksAndMessages(null)
        val v = view ?: return
        view = null
        runCatching { appContext.getSystemService(WindowManager::class.java).removeView(v) }
    }
}
