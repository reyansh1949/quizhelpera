package com.example.quizhelper

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class AdDebugActivity : Activity() {

    private lateinit var debugView: TextView
    private val handler = Handler(Looper.getMainLooper())

    private val refreshDebug = object : Runnable {
        override fun run() {
            val value = Store.debug(this@AdDebugActivity).ifEmpty { "Empty" }
            if (debugView.text.toString() != value) {
                debugView.text = value
            }
            handler.postDelayed(this, 1000)
        }
    }

    private fun dp(v: Int): Int =
        (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!Approval.allowed(this) || !DeveloperApproval.allowed(this)) {
            finish()
            return
        }


        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(16), dp(16), dp(16), dp(16))

        val actions = LinearLayout(this)
        actions.orientation = LinearLayout.HORIZONTAL

        val copy = Button(this)
        copy.text = "Copy"
        copy.setOnClickListener {
            val value = Store.debug(this)
            val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("debug", value))
            Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show()
        }
        actions.addView(copy, LinearLayout.LayoutParams(0, -2, 1f))

        val clear = Button(this)
        clear.text = "Clear"
        clear.setOnClickListener {
            Store.setDebug(this, "")
            debugView.text = "Empty"
            Toast.makeText(this, "Debug cleared", Toast.LENGTH_SHORT).show()
        }
        actions.addView(clear, LinearLayout.LayoutParams(0, -2, 1f))

        val title = TextView(this)
        title.text = "Ad Debug (When Close Button not Found)"
        title.textSize = 20f
        title.setTypeface(title.typeface, android.graphics.Typeface.BOLD)
        title.setPadding(0, dp(16), 0, dp(8))
        root.addView(title)

        root.addView(actions)

        val back = Button(this)
        back.text = "Back"
        back.setOnClickListener { finish() }
        root.addView(back)

        debugView = TextView(this)
        debugView.textSize = 12f
        debugView.setTextIsSelectable(true)
        debugView.text = Store.debug(this).ifEmpty { "Empty" }

        val scroll = ScrollView(this)
        scroll.addView(debugView)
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
        handler.post(refreshDebug)
    }

    override fun onPause() {
        handler.removeCallbacks(refreshDebug)
        super.onPause()
    }
}
