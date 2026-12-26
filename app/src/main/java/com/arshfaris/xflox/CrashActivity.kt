package com.arshfaris.xflox

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.PrintWriter
import java.io.StringWriter
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Dependency-free fallback Activity running in its own ":crash" process so any
 * uncaught startup or runtime crash displays the exact error message & stack trace
 * on screen with Copy and Restart controls instead of silently closing the app.
 */
class CrashActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val errorTitle = intent?.getStringExtra(EXTRA_ERROR_TITLE).orEmpty()
            .ifBlank { "Unexpected Startup Error" }
        val errorTrace = intent?.getStringExtra(EXTRA_ERROR_TRACE).orEmpty()
            .ifBlank { "No stack trace details were captured." }
        val fullReport = buildString {
            appendLine("X Flox Crash Report")
            appendLine("App Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE} / API ${Build.VERSION.SDK_INT})")
            appendLine("----------------------------------------")
            appendLine(errorTitle)
            appendLine()
            append(errorTrace)
        }

        val pad = dp(18)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#070A12"))
            setPadding(pad, dp(42), pad, dp(24))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val badge = TextView(this).apply {
            text = "X FLOX • CRASH DIAGNOSTICS"
            setTextColor(Color.parseColor("#00F0FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        root.addView(badge)

        val titleView = TextView(this).apply {
            text = errorTitle
            setTextColor(Color.parseColor("#FF5C8A"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(10), 0, dp(6))
        }
        root.addView(titleView)

        val subtitle = TextView(this).apply {
            text = "Copy this exact error and share it to fix immediately."
            setTextColor(Color.parseColor("#B5C4DC"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(0, 0, 0, dp(12))
        }
        root.addView(subtitle)

        val scrollCardBg = GradientDrawable().apply {
            setColor(Color.parseColor("#111728"))
            cornerRadius = dp(14).toFloat()
            setStroke(dp(1), Color.parseColor("#2A3B5E"))
        }

        val traceText = TextView(this).apply {
            text = fullReport
            setTextColor(Color.parseColor("#E6EEFC"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }

        val scrollView = ScrollView(this).apply {
            background = scrollCardBg
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            addView(traceText)
        }
        root.addView(scrollView)

        val buttonsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(14), 0, 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val copyBtn = Button(this).apply {
            text = "Copy Error"
            isAllCaps = false
            setTextColor(Color.parseColor("#040914"))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#00F0FF"))
                cornerRadius = dp(12).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                rightMargin = dp(8)
            }
            setOnClickListener {
                try {
                    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    clipboard?.setPrimaryClip(ClipData.newPlainText("X Flox Crash", fullReport))
                    Toast.makeText(this@CrashActivity, "Error copied to clipboard", Toast.LENGTH_SHORT).show()
                } catch (_: Throwable) {
                }
            }
        }

        val restartBtn = Button(this).apply {
            text = "Restart App"
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#FF1E86"))
                cornerRadius = dp(12).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                leftMargin = dp(8)
            }
            setOnClickListener {
                try {
                    val launch = packageManager.getLaunchIntentForPackage(packageName)?.apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    } ?: Intent(this@CrashActivity, MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    }
                    startActivity(launch)
                    finish()
                    Process.killProcess(Process.myPid())
                } catch (_: Throwable) {
                    finish()
                }
            }
        }

        buttonsRow.addView(copyBtn)
        buttonsRow.addView(restartBtn)
        root.addView(buttonsRow)

        setContentView(root)
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()

    companion object {
        const val EXTRA_ERROR_TITLE = "extra_error_title"
        const val EXTRA_ERROR_TRACE = "extra_error_trace"
        private const val TAG = "XfloxCrashHandler"
        private val installed = AtomicBoolean(false)
        private val handlingCrash = AtomicBoolean(false)

        fun installGlobalHandler(context: Context) {
            if (!installed.compareAndSet(false, true)) return
            val appContext = context.applicationContext ?: context
            val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                if (!handlingCrash.compareAndSet(false, true)) {
                    previousHandler?.uncaughtException(thread, throwable)
                    return@setDefaultUncaughtExceptionHandler
                }
                try {
                    Log.e(TAG, "Uncaught exception on thread ${thread.name}", throwable)
                    val title = "${throwable.javaClass.simpleName}: ${throwable.message.orEmpty().ifBlank { "Fatal error" }}"
                    val sw = StringWriter()
                    PrintWriter(sw).use { pw -> throwable.printStackTrace(pw) }
                    val trace = sw.toString().take(24_000)

                    val intent = Intent(appContext, CrashActivity::class.java).apply {
                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TASK or
                                Intent.FLAG_ACTIVITY_NO_ANIMATION
                        )
                        putExtra(EXTRA_ERROR_TITLE, title)
                        putExtra(EXTRA_ERROR_TRACE, trace)
                    }
                    appContext.startActivity(intent)
                    try {
                        Thread.sleep(600L)
                    } catch (_: Throwable) {
                    }
                } catch (handlerError: Throwable) {
                    Log.e(TAG, "Failed to launch CrashActivity", handlerError)
                    previousHandler?.uncaughtException(thread, throwable)
                } finally {
                    Process.killProcess(Process.myPid())
                    kotlin.system.exitProcess(10)
                }
            }
        }
    }
}
