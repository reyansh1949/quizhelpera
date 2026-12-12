package com.example.quizhelper

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class LiveLogActivity : Activity() {

    private lateinit var logView: TextView
    private lateinit var scroll: ScrollView
    private val handler = Handler(Looper.getMainLooper())

    private val refreshLog = object : Runnable {
        override fun run() {
            val newLog = Logger.text().ifEmpty { "Empty" }
            if (logView.text.toString() != newLog) {
                logView.text = newLog
                scroll.post {
                    scroll.fullScroll(ScrollView.FOCUS_DOWN)
                }
            }
            handler.postDelayed(this, 1000)
        }
    }

    private fun dp(v: Int): Int =
        (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Logger.init(applicationContext)

        if (!Approval.allowed(this) || !DeveloperApproval.allowed(this)) {
            finish()
            return
        }

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(16), dp(16), dp(16), dp(16))

        val title = TextView(this)
        title.text = "Live Log"
        title.textSize = 22f
        title.setTypeface(title.typeface, android.graphics.Typeface.BOLD)
        root.addView(title)

        val actions = LinearLayout(this)
        actions.orientation = LinearLayout.HORIZONTAL

        val back = Button(this)
        back.text = "Back"
        back.setOnClickListener { finish() }
        actions.addView(back, LinearLayout.LayoutParams(0, -2, 1f))

        val clear = Button(this)
        clear.text = "Clear"
        clear.setOnClickListener {
            Logger.clear()
            logView.text = "Empty"
        }
        actions.addView(clear, LinearLayout.LayoutParams(0, -2, 1f))

        root.addView(actions)

        logView = TextView(this)
        logView.textSize = 12f
        logView.setTextIsSelectable(true)
        logView.text = Logger.text().ifEmpty { "Empty" }

        scroll = ScrollView(this)
        scroll.addView(logView)

        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        handler.removeCallbacks(refreshLog)
        handler.post(refreshLog)
    }

    override fun onPause() {
        handler.removeCallbacks(refreshLog)
        super.onPause()
    }
}
