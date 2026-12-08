package com.example.quizhelper

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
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
    private lateinit var answers: EditText
    private val handler = Handler(Looper.getMainLooper())
    private val refresh = object : Runnable {
        override fun run() {
            status.text = if (serviceOn()) "Service: CHALU hai" else "Service: BAND hai - neeche button se Accessibility mein chalu karo"
            log.text = Logger.text()
            unknown.text = Store.unknown(this@MainActivity).ifEmpty { "(koi nahi)" }
            debug.text = Store.debug(this@MainActivity).ifEmpty { "(khali)" }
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

        val sv = ScrollView(this)
        sv.addView(col)
        setContentView(sv)
    }

    override fun onResume() {
        super.onResume()
        handler.post(refresh)
    }

    override fun onPause() {
        handler.removeCallbacks(refresh)
        Store.setAnswers(this, answers.text.toString())
        super.onPause()
    }
}
