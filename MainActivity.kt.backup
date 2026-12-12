package com.example.quizhelper

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var unknown: TextView
    private lateinit var banner: TextView
    private lateinit var screen: TextView
    private lateinit var updateBtn: Button
    private lateinit var content: ScrollView
    private lateinit var approvalBox: LinearLayout
    private lateinit var answers: EditText
    private val handler = Handler(Looper.getMainLooper())
    private val refresh = object : Runnable {
        override fun run() {
            val blocked = Update.blocked(this@MainActivity)
            banner.visibility = if (blocked) View.VISIBLE else View.GONE
            updateBtn.visibility = if (blocked) View.VISIBLE else View.GONE
            val approved = Approval.allowed(this@MainActivity)
            approvalBox.visibility =
                if (!blocked && !approved) View.VISIBLE else View.GONE
            content.visibility =
                if (!blocked && approved) View.VISIBLE else View.GONE
            status.text = if (serviceOn()) "Service: ON" else "Service: OFF"

            val newUnknown = Store.unknown(this@MainActivity).ifEmpty { "None" }
            if (unknown.text.toString() != newUnknown) unknown.text = newUnknown

            val newScreen = Store.screen(this@MainActivity).ifEmpty { "Empty" }
            if (screen.text.toString() != newScreen) screen.text = newScreen
            handler.postDelayed(this, 1000)
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun label(t: String): TextView {
        val tv = TextView(this)
        tv.text = t
        tv.textSize = 16f
        tv.setPadding(0, dp(16), 0, dp(4))
        tv.setTypeface(tv.typeface, android.graphics.Typeface.BOLD)
        return tv
    }

    private fun serviceOn(): Boolean {
        val s = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        return s.contains(packageName + "/" + QuizService::class.java.name)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(16), dp(16), dp(16), dp(32))

        val title = TextView(this)
        title.text = "Quiz Helper"
        title.textSize = 22f
        col.addView(title)

        status = TextView(this)
        status.setPadding(0, dp(8), 0, dp(8))
        col.addView(status)

        val open = Button(this)
        open.text = "Open Accessibility Settings"
        open.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        col.addView(open)

        val sw = Switch(this)
        sw.isChecked = Store.enabled(this)
        sw.text = "Helper — ${if (sw.isChecked) "ON" else "OFF"}"
        sw.setOnCheckedChangeListener { _, on ->
            Store.setEnabled(this, on)
            sw.text = "Helper — ${if (on) "ON" else "OFF"}"
        }
        sw.setPadding(0, dp(12), 0, dp(12))
        col.addView(sw)

        col.addView(label("Quiz List (One Line: Question | Answer)"))
        answers = EditText(this)
        answers.setText(Store.answers(this))
        answers.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        answers.minLines = 2
        answers.gravity = Gravity.TOP
        answers.hint = "Which planet is red? | Mars\nYour Questions"
        col.addView(answers, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)

        val save = Button(this)
        save.text = "Save Quiz"
        save.setOnClickListener {
            Store.setAnswers(this, answers.text.toString())
            Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show()
        }
        col.addView(save)

        col.addView(label("Unanswered Questions"))
        unknown = TextView(this)
        unknown.setTextIsSelectable(true)
        col.addView(unknown)
        val clr = Button(this)
        clr.text = "Clear"
        clr.setOnClickListener { Store.setUnknown(this, "") }
        col.addView(clr)

        val liveLogBtn = Button(this)
        liveLogBtn.text = "Live Log"
        liveLogBtn.setOnClickListener {
            startActivity(Intent(this, LiveLogActivity::class.java))
        }
        col.addView(liveLogBtn)

        val adDebugBtn = Button(this)
        adDebugBtn.text = "Ad Debug"
        adDebugBtn.setOnClickListener {
            startActivity(Intent(this, AdDebugActivity::class.java))
        }
        col.addView(adDebugBtn)

        // Dump controls at the top
        val dumpControls = LinearLayout(this)
        dumpControls.orientation = LinearLayout.HORIZONTAL

        val dumpBtn = Button(this)
        dumpBtn.text = "Start"
        dumpBtn.setOnClickListener {
            Store.setDumpAt(this, System.currentTimeMillis() + 2000L)
            Toast.makeText(this, "Go to that Screen in 2 Seconds", Toast.LENGTH_LONG).show()
        }

        val copyBtn = Button(this)
        copyBtn.text = "Copy"
        copyBtn.setOnClickListener {
            val cm = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("dump", Store.screen(this)))
            Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show()
        }

        val clearDumpBtn = Button(this)
        clearDumpBtn.text = "Clear"
        clearDumpBtn.setOnClickListener {
            Store.setScreen(this, "")
            Store.setDumpAt(this, 0L)
            screen.text = "Empty"
            Toast.makeText(this, "Dump Cleared", Toast.LENGTH_SHORT).show()
        }

        dumpControls.addView(dumpBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        dumpControls.addView(copyBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        dumpControls.addView(clearDumpBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        col.addView(dumpControls)

        // Screen Dump output below the buttons
        col.addView(label("Screen Dump"))
        screen = TextView(this)
        screen.textSize = 11f
        screen.setTextIsSelectable(true)
        col.addView(screen)

        val sv = ScrollView(this)
        sv.addView(col)
        content = sv

        banner = TextView(this)
        banner.text = "You Need to Update Your Application"
        banner.textSize = 24f
        banner.setTextColor(android.graphics.Color.RED)
        banner.gravity = Gravity.CENTER
        banner.setPadding(dp(16), dp(80), dp(16), dp(24))
        banner.visibility = View.GONE

        updateBtn = Button(this)
        updateBtn.text = "Download Latest Version of Application"
        updateBtn.visibility = View.GONE
        updateBtn.setOnClickListener {
            if (BuildConfig.REPO.isNotEmpty()) {
                startActivity(Intent(
                    Intent.ACTION_VIEW,
                    android.net.Uri.parse("https://github.com/" + BuildConfig.REPO + "/releases/latest")
                ))
            }
        }

        approvalBox = LinearLayout(this)
        approvalBox.orientation = LinearLayout.VERTICAL
        approvalBox.setPadding(dp(16), dp(80), dp(16), dp(16))

        val approvalTitle = TextView(this)
        approvalTitle.text = "Device is not Approved"
        approvalTitle.textSize = 24f
        approvalTitle.setTypeface(approvalTitle.typeface, android.graphics.Typeface.BOLD)
        approvalBox.addView(approvalTitle)

        val approvalSubtitle = TextView(this)
        approvalSubtitle.text = "Get Approval from Admin"
        approvalSubtitle.textSize = 17f
        approvalSubtitle.setPadding(0, dp(12), 0, dp(20))
        approvalBox.addView(approvalSubtitle)

        val deviceLabel = TextView(this)
        deviceLabel.text = "Your Device ID:"
        approvalBox.addView(deviceLabel)

        val deviceIdView = TextView(this)
        deviceIdView.text = Approval.deviceId(this)
        deviceIdView.textSize = 16f
        deviceIdView.setTextIsSelectable(true)
        deviceIdView.setPadding(0, dp(8), 0, dp(16))
        approvalBox.addView(deviceIdView)

        val copyDeviceBtn = Button(this)
        copyDeviceBtn.text = "Copy Device ID"
        copyDeviceBtn.setOnClickListener {
            val cm = getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText(
                "Device ID", Approval.deviceId(this)
            ))
            Toast.makeText(this, "Device ID copied", Toast.LENGTH_SHORT).show()
        }
        approvalBox.addView(copyDeviceBtn)

        val retryBtn = Button(this)
        retryBtn.text = "Check Again"
        retryBtn.setOnClickListener {
            Approval.check(this, 0L)
            Toast.makeText(this, "Checking approval...", Toast.LENGTH_SHORT).show()
        }
        approvalBox.addView(retryBtn)

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.addView(banner)
        root.addView(updateBtn)
        root.addView(approvalBox)
        root.addView(sv)
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        Update.check(this, 60000L)
        Approval.check(this, 0L)
        handler.post(refresh)
    }

    override fun onPause() {
        handler.removeCallbacks(refresh)
        Store.setAnswers(this, answers.text.toString())
        super.onPause()
    }
}
