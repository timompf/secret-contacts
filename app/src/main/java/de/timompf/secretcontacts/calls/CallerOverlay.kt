package de.timompf.secretcontacts.calls

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import de.timompf.secretcontacts.R

/** The small window with the caller's name that sits above the phone app while it rings. */
object CallerOverlay {
    private val handler = Handler(Looper.getMainLooper())
    private var view: View? = null
    private var stopListening: (() -> Unit)? = null
    private const val MAX_VISIBLE_MS = 60_000L

    fun canShow(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun show(context: Context, name: String, bookName: String) {
        if (!canShow(context)) return
        hide(context)
        val wm = context.getSystemService(WindowManager::class.java) ?: return
        // Dark in both themes: the window is there for hidden contacts, and hidden is always dark.
        val night = (context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        fun dp(v: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), context.resources.displayMetrics).toInt()

        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(14), dp(20), dp(14))
            background = GradientDrawable().apply {
                cornerRadius = dp(26).toFloat()
                setColor(if (night) 0xFF172B29.toInt() else 0xFF0E2B2A.toInt())
                setStroke(dp(1), if (night) 0xFF263B39.toInt() else 0xFF2B4B49.toInt())
            }
            elevation = dp(6).toFloat()
        }
        box.addView(TextView(context).apply {
            text = context.getString(R.string.overlay_label, bookName)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(if (night) 0xFF9DB5B0.toInt() else 0xFFA6C2BD.toInt())
        })
        box.addView(TextView(context).apply {
            text = name
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(if (night) 0xFFE3EDEA.toInt() else 0xFFEAF3F0.toInt())
            maxLines = 2
        })
        box.addView(TextView(context).apply {
            text = context.getString(R.string.overlay_hint)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(if (night) 0xFF9DB5B0.toInt() else 0xFFA6C2BD.toInt())
        })
        box.setOnClickListener { hide(context) }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(96)
            horizontalMargin = 0.04f
            width = context.resources.displayMetrics.widthPixels - dp(32)
        }
        try {
            wm.addView(box, params)
            view = box
        } catch (e: Exception) {
            return
        }
        handler.postDelayed({ hide(context) }, MAX_VISIBLE_MS)
        listenForCallEnd(context)
    }

    fun hide(context: Context) {
        handler.removeCallbacksAndMessages(null)
        stopListening?.invoke()
        stopListening = null
        val v = view ?: return
        view = null
        runCatching { context.getSystemService(WindowManager::class.java)?.removeView(v) }
    }

    /** Removes the window as soon as the call is answered or over. Needs the phone permission; without it the timeout applies. */
    @Suppress("DEPRECATION")
    private fun listenForCallEnd(context: Context) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) return
        val telephony = context.getSystemService(TelephonyManager::class.java) ?: return
        var sawRinging = false
        fun onState(state: Int) {
            when (state) {
                TelephonyManager.CALL_STATE_RINGING -> sawRinging = true
                TelephonyManager.CALL_STATE_OFFHOOK -> hide(context)
                TelephonyManager.CALL_STATE_IDLE -> if (sawRinging) hide(context)
            }
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val callback = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                    override fun onCallStateChanged(state: Int) = onState(state)
                }
                telephony.registerTelephonyCallback(context.mainExecutor, callback)
                stopListening = { runCatching { telephony.unregisterTelephonyCallback(callback) } }
            } else {
                val listener = object : PhoneStateListener() {
                    @Deprecated("Deprecated in Java")
                    override fun onCallStateChanged(state: Int, phoneNumber: String?) = onState(state)
                }
                telephony.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
                stopListening = { runCatching { telephony.listen(listener, PhoneStateListener.LISTEN_NONE) } }
            }
        } catch (e: Exception) {
            // Without the listener the window disappears after the timeout or on tap.
        }
    }
}
