package com.example.quizhelper

import android.app.Activity
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class UnansweredQuestionsActivity : Activity() {

    private lateinit var questions: TextView

    private fun dp(v: Int): Int =
        (v * resources.displayMetrics.density).toInt()

    private fun refreshQuestions() {
        questions.text = Store.unknown(this).ifEmpty { "None" }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!Approval.allowed(this) || !DeveloperApproval.allowed(this)) {
            finish()
            return
        }


        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(16), dp(16), dp(16), dp(24))

        val title = TextView(this)
        title.text = "Unanswered Questions"
        title.textSize = 22f
        col.addView(title)

        questions = TextView(this)
        questions.textSize = 16f
        questions.setTextIsSelectable(true)
        questions.setPadding(0, dp(16), 0, dp(16))
        col.addView(
            questions,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        val clear = Button(this)
        clear.text = "Clear"
        clear.setOnClickListener {
            Store.setUnknown(this, "")
            refreshQuestions()
        }
        col.addView(clear)

        val scroll = ScrollView(this)
        scroll.addView(col)
        setContentView(scroll)

        refreshQuestions()
    }

    override fun onResume() {
        super.onResume()
        if (::questions.isInitialized) refreshQuestions()
    }
}
