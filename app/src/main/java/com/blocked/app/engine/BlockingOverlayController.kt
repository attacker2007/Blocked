package com.blocked.app.engine

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.blocked.app.R

/**
 * Displays a calm, non-intrusive intervention banner via `TYPE_ACCESSIBILITY_OVERLAY`,
 * which does NOT require the `SYSTEM_ALERT_WINDOW` permission.
 */
class BlockingOverlayController(
    private val context: Context,
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private var currentView: LinearLayout? = null
    private val autoDismissRunnable = Runnable { dismiss() }

    fun showBanner(
        title: String,
        message: String,
        canOverride: Boolean,
        overrideLabel: String,
        onReturnSafe: () -> Unit,
        onOverride: () -> Unit,
    ) {
        handler.post {
            dismissInternal()

            val card = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                val padH = dp(20)
                val padV = dp(18)
                setPadding(padH, padV, padH, padV)
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#18222B"))
                    cornerRadius = dp(20).toFloat()
                    setStroke(dp(1), Color.parseColor("#3B8D82"))
                }
                elevation = dp(10).toFloat()
            }

            val titleView = TextView(context).apply {
                text = title
                setTextColor(Color.parseColor("#F1F5F8"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
                paint.isFakeBoldText = true
            }

            val messageView = TextView(context).apply {
                text = message
                setTextColor(Color.parseColor("#C2CFD8"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setPadding(0, dp(6), 0, dp(14))
            }

            val buttonRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.END
            }

            if (canOverride) {
                val overrideBtn = Button(context).apply {
                    text = overrideLabel
                    isAllCaps = false
                    setTextColor(Color.parseColor("#88D4C9"))
                    setBackgroundColor(Color.TRANSPARENT)
                    setOnClickListener {
                        dismiss()
                        onOverride()
                    }
                }
                buttonRow.addView(overrideBtn)
            }

            val dismissBtn = Button(context).apply {
                text = context.getString(R.string.intervention_back_to_safe)
                isAllCaps = false
                setTextColor(Color.parseColor("#0D1C1A"))
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#6BC4B8"))
                    cornerRadius = dp(12).toFloat()
                }
                setPadding(dp(16), dp(8), dp(16), dp(8))
                setOnClickListener {
                    dismiss()
                    onReturnSafe()
                }
            }
            buttonRow.addView(dismissBtn)

            card.addView(titleView)
            card.addView(messageView)
            card.addView(buttonRow)

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = dp(48)
                horizontalMargin = 0.04f
            }

            runCatching {
                windowManager.addView(card, params)
                currentView = card
                handler.removeCallbacks(autoDismissRunnable)
                handler.postDelayed(autoDismissRunnable, 6_500L)
            }
        }
    }

    fun dismiss() {
        handler.post { dismissInternal() }
    }

    private fun dismissInternal() {
        handler.removeCallbacks(autoDismissRunnable)
        val view = currentView ?: return
        runCatching { windowManager.removeView(view) }
        currentView = null
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics,
        ).toInt()
}
