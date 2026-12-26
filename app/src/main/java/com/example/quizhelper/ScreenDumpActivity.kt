package com.example.quizhelper

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class ScreenDumpActivity : Activity() {

    private lateinit var dumpView: TextView
    private val handler = Handler(Looper.getMainLooper())

    private val refresh = object : Runnable {
        override fun run() {
            val current = Store.screen(this@ScreenDumpActivity).ifEmpty { "Empty" }
            if (dumpView.text.toString() != current) dumpView.text = current
            handler.postDelayed(this, 1000)
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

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

        val start = Button(this)
        start.text = "Start"
        start.setOnClickListener {
            Store.setRootDump(this, false)
            Store.setDumpAt(this, System.currentTimeMillis() + 2000L)
            Toast.makeText(this, "Go to that Screen in 2 Seconds", Toast.LENGTH_LONG).show()
        }

        val copy = Button(this)
        copy.text = "Copy"
        copy.setOnClickListener {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("dump", Store.screen(this)))
            Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show()
        }

        val clear = Button(this)
        clear.text = "Clear"
        clear.setOnClickListener {
            Store.setScreen(this, "")
            Store.setDumpAt(this, 0L)
            Store.setRootDump(this, false)
            dumpView.text = "Empty"
            Toast.makeText(this, "Dump Cleared", Toast.LENGTH_SHORT).show()
        }

        actions.addView(start, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        actions.addView(copy, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        actions.addView(clear, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        val rootDump = Button(this)
        rootDump.text = "Root Dump"
        rootDump.setOnClickListener {
            Store.setRootDump(this, true)
            Store.setDumpAt(this, System.currentTimeMillis() + 2000L)
            Toast.makeText(this, "Active window dump 2 seconds mein capture hoga", Toast.LENGTH_LONG).show()
        }

        val rootDumpRow = LinearLayout(this)
        rootDumpRow.orientation = LinearLayout.HORIZONTAL
        rootDumpRow.addView(rootDump, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        val title = TextView(this)
        title.text = "Screen Dump"
        title.textSize = 20f
        title.setTypeface(title.typeface, android.graphics.Typeface.BOLD)
        title.setPadding(0, dp(16), 0, dp(4))
        root.addView(title)

        root.addView(actions)
        root.addView(rootDumpRow)

        val back = Button(this)
        back.text = "Back"
        back.setOnClickListener { finish() }
        root.addView(back)

        dumpView = TextView(this)
        dumpView.textSize = 11f
        dumpView.setTextIsSelectable(true)

        val scroll = ScrollView(this)
        scroll.addView(dumpView)
        root.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        handler.post(refresh)
    }

    override fun onPause() {
        handler.removeCallbacks(refresh)
        super.onPause()
    }
}
