package com.example.quizhelper

import android.app.Activity
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class AddQuizActivity : Activity() {

    private fun dp(v: Int): Int =
        (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!Approval.allowed(this) || !DeveloperApproval.allowed(this)) {
            finish()
            return
        }


        val layout = LinearLayout(this)
        layout.orientation = LinearLayout.VERTICAL
        layout.setPadding(dp(16), dp(16), dp(16), dp(32))

        val title = TextView(this)
        title.text = "Add Quiz"
        title.textSize = 22f
        layout.addView(title)

        val heading = TextView(this)
        heading.text = "Quiz List (One Line: Question | Answer)"
        heading.textSize = 18f
        heading.setTypeface(
            heading.typeface,
            android.graphics.Typeface.BOLD
        )
        heading.setPadding(0, dp(24), 0, dp(8))
        layout.addView(heading)

        val answers = EditText(this)
        answers.setText(Store.answers(this))
        answers.inputType =
            InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_FLAG_MULTI_LINE
        answers.minLines = 5
        answers.gravity = Gravity.TOP
        answers.hint = "Which planet is red? | Mars\nYour Questions"

        layout.addView(
            answers,
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

        val save = Button(this)
        save.text = "Save Quiz"
        save.setOnClickListener {
            Store.setAnswers(this, answers.text.toString())
            Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show()
        }
        layout.addView(save)

        val scroll = android.widget.ScrollView(this)
        scroll.addView(layout)
        setContentView(scroll)
    }
}
