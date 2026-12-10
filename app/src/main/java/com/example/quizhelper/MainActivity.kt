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
    private lateinit var log: TextView
    private lateinit var unknown: TextView
    private lateinit var debug: TextView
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
            val apr = Approval.allowed(this@MainActivity)
            approvalBox.visibility = if (!blocked && !apr) View.VISIBLE else View.GONE
            content.visibility = if (!blocked && apr) View.VISIBLE else View.GONE
            status.text = if (serviceOn()) "Service: CHALU hai" else "Service: BAND hai - neeche button se Accessibility mein chalu karo"
            log.text = Logger.text()
            unknown.text = Store.unknown(this@MainActivity).ifEmpty { "(koi nahi)" }
            debug.text = Store.debug(this@MainActivity).ifEmpty { "(khali)" }
            screen.text = Store.screen(this@MainActivity).ifEmpty { "(khali)" }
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
        open.text = "Accessibility settings kholo"
        open.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        col.addView(open)

        val sw = Switch(this)
        sw.text = "Auto-answer / ad close  ON"
        sw.isChecked = Store.enabled(this)
        sw.setOnCheckedChangeListener { _, on -> Store.setEnabled(this, on) }
        sw.setPadding(0, dp(12), 0, dp(12))
        col.addView(sw)

        col.addView(label("Jawab list  (ek line: sawal | jawab)"))
        answers = EditText(this)
        answers.setText(Store.answers(this))
        answers.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        answers.minLines = 6
        answers.gravity = Gravity.TOP
        answers.hint = "Which planet is red? | Mars\nCapital of India? | B"
        col.addView(answers, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)

        val save = Button(this)
        save.text = "Jawab list save karo"
        save.setOnClickListener {
            Store.setAnswers(this, answers.text.toString())
            Toast.makeText(this, "Save ho gaya", Toast.LENGTH_SHORT).show()
        }
        col.addView(save)

        col.addView(label("Jin sawalon ka jawab nahi mila"))
        unknown = TextView(this)
        unknown.setTextIsSelectable(true)
        col.addView(unknown)
        val clr = Button(this)
        clr.text = "Ye list saaf karo"
        clr.setOnClickListener { Store.setUnknown(this, "") }
        col.addView(clr)

        col.addView(label("Live log"))
        log = TextView(this)
        log.textSize = 12f
        log.setTextIsSelectable(true)
        col.addView(log)

        col.addView(label("Ad debug (jab Close button na mile)"))
        debug = TextView(this)
        debug.textSize = 11f
        debug.setTextIsSelectable(true)
        col.addView(debug)
        val clrd = Button(this)
        clrd.text = "Debug saaf karo"
        clrd.setOnClickListener { Store.setDebug(this, "") }
        col.addView(clrd)

        col.addView(label("Screen dump (kisi bhi screen ka code)"))
        val dumpBtn = Button(this)
        dumpBtn.text = "Dump lo (6 second baad)"
        dumpBtn.setOnClickListener {
            Store.setDumpAt(this, System.currentTimeMillis() + 6000L)
            Toast.makeText(this, "6 second mein us screen par jao", Toast.LENGTH_LONG).show()
        }
        col.addView(dumpBtn)
        screen = TextView(this)
        screen.textSize = 11f
        screen.setTextIsSelectable(true)
        col.addView(screen)
        val copyBtn = Button(this)
        copyBtn.text = "Dump copy karo"
        copyBtn.setOnClickListener {
            val cm = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("dump", Store.screen(this)))
            Toast.makeText(this, "Copy ho gaya", Toast.LENGTH_SHORT).show()
        }
        col.addView(copyBtn)

        val sv = ScrollView(this)
        sv.addView(col)
        content = sv

        banner = TextView(this)
        banner.text = "You need to update your application"
        banner.textSize = 24f
        banner.setTextColor(android.graphics.Color.RED)
        banner.gravity = Gravity.CENTER
        banner.setPadding(dp(16), dp(80), dp(16), dp(24))
        banner.visibility = View.GONE

        updateBtn = Button(this)
        updateBtn.text = "Naya APK download karo"
        updateBtn.visibility = View.GONE
        updateBtn.setOnClickListener {
            val url = "https://github.com/" + BuildConfig.REPO + "/releases/latest"
            startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)))
        }

        approvalBox = LinearLayout(this)
        approvalBox.orientation = LinearLayout.VERTICAL
        approvalBox.setPadding(dp(16), dp(80), dp(16), dp(16))
        approvalBox.visibility = View.GONE
        val aTitle = TextView(this)
        aTitle.text = "Device is not Approved"
        aTitle.textSize = 24f
        aTitle.setTextColor(android.graphics.Color.RED)
        aTitle.gravity = Gravity.CENTER
        approvalBox.addView(aTitle)
        val aSub = TextView(this)
        aSub.text = "Get Approval from Admin"
        aSub.textSize = 18f
        aSub.gravity = Gravity.CENTER
        aSub.setPadding(0, dp(8), 0, dp(24))
        approvalBox.addView(aSub)
        val aIdLabel = TextView(this)
        aIdLabel.text = "Your Device ID:"
        approvalBox.addView(aIdLabel)
        val aId = TextView(this)
        aId.text = Approval.deviceId(this)
        aId.textSize = 18f
        aId.setTextIsSelectable(true)
        aId.setPadding(0, dp(4), 0, dp(12))
        approvalBox.addView(aId)
        val aCopy = Button(this)
        aCopy.text = "Device ID copy karo"
        aCopy.setOnClickListener {
            val cm = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("id", Approval.deviceId(this)))
            Toast.makeText(this, "Copy ho gaya", Toast.LENGTH_SHORT).show()
        }
        approvalBox.addView(aCopy)
        val aRetry = Button(this)
        aRetry.text = "Dobara check karo"
        aRetry.setOnClickListener {
            Approval.check(this, 0L)
            Toast.makeText(this, "Check ho raha hai...", Toast.LENGTH_SHORT).show()
        }
        approvalBox.addView(aRetry)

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
        Approval.check(this, 5000L)
        handler.post(refresh)
    }

    override fun onPause() {
        handler.removeCallbacks(refresh)
        Store.setAnswers(this, answers.text.toString())
        super.onPause()
    }
}
