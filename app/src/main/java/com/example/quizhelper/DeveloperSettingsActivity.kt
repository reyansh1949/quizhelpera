package com.example.quizhelper

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class DeveloperSettingsActivity : Activity() {

    private fun dp(v: Int): Int =
        (v * resources.displayMetrics.density).toInt()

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
        title.text = "Developer Settings"
        title.textSize = 22f
        col.addView(title)

        fun addPageButton(text: String, page: Class<*>) {
            val button = Button(this)
            button.text = text
            button.setOnClickListener {
                startActivity(Intent(this, page))
            }
            col.addView(
                button,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
        }

        addPageButton("Add Quiz", AddQuizActivity::class.java)
        addPageButton("Unanswered Questions", UnansweredQuestionsActivity::class.java)
        addPageButton("Live Log", LiveLogActivity::class.java)
        addPageButton("Ad Debug", AdDebugActivity::class.java)
        addPageButton("Screen Dump", ScreenDumpActivity::class.java)
        addPageButton("Installed Apps", InstalledAppsActivity::class.java)

        val scroll = ScrollView(this)
        scroll.addView(col)
        setContentView(scroll)
    }
}
