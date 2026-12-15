package com.example.quizhelper

import android.app.Activity
import android.os.Bundle
import android.widget.*
import android.text.Editable
import android.text.TextWatcher

class InstalledAppsActivity : Activity() {

    private lateinit var list: LinearLayout
    private lateinit var count: TextView
    private lateinit var search: EditText

    private fun dp(v: Int) =
        (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!Approval.allowed(this) || !DeveloperApproval.allowed(this)) {
            finish()
            return
        }

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(16), dp(12), dp(16), dp(16))

        val title = TextView(this)
        title.text = "Installed Apps"
        title.textSize = 22f
        title.setTypeface(null, android.graphics.Typeface.BOLD)
        root.addView(title)

        count = TextView(this)
        count.setPadding(0, dp(8), 0, dp(8))
        root.addView(count)

        search = EditText(this)
        search.hint = "Search apps"
        root.addView(search)

        val actions = LinearLayout(this)
        actions.orientation = LinearLayout.HORIZONTAL

        val back = Button(this)
        back.text = "Back"
        back.setOnClickListener { finish() }

        val refresh = Button(this)
        refresh.text = "Refresh"
        refresh.setOnClickListener { loadApps() }

        actions.addView(back, LinearLayout.LayoutParams(0, -2, 1f))
        actions.addView(refresh, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(actions)

        list = LinearLayout(this)
        list.orientation = LinearLayout.VERTICAL

        val scroll = ScrollView(this)
        scroll.addView(list)

        root.addView(
            scroll,
            LinearLayout.LayoutParams(-1, 0, 1f)
        )

        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                loadApps()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        setContentView(root)
        loadApps()
    }

    private fun loadApps() {
        if (!::list.isInitialized) return

        if (!Approval.allowed(this) || !DeveloperApproval.allowed(this)) {
            finish()
            return
        }

        val pm = packageManager
        val query = search.text.toString().trim().lowercase()

        val apps = pm.getInstalledApplications(0)
            .filter {
                it.packageName != packageName
            }
            .map {
                val label = pm.getApplicationLabel(it).toString()
                Pair(label, it.packageName)
            }
            .filter {
                it.first.lowercase().contains(query) ||
                it.second.lowercase().contains(query)
            }
            .sortedBy { it.first.lowercase() }

        count.text = "Installed Apps: ${apps.size}"
        list.removeAllViews()

        if (apps.isEmpty()) {
            val empty = TextView(this)
            empty.text = "No apps found"
            empty.setPadding(0, dp(16), 0, dp(16))
            list.addView(empty)
            return
        }

        apps.forEach { (name, packageId) ->
            val item = LinearLayout(this)
            item.orientation = LinearLayout.VERTICAL
            item.setPadding(0, dp(10), 0, dp(10))

            val appName = TextView(this)
            appName.text = name
            appName.textSize = 16f
            appName.setTypeface(null, android.graphics.Typeface.BOLD)

            val packageNameView = TextView(this)
            packageNameView.text = packageId
            packageNameView.textSize = 12f

            item.addView(appName)
            item.addView(packageNameView)
            list.addView(item)

            val divider = android.view.View(this)
            divider.setBackgroundColor(0xFFCCCCCC.toInt())
            list.addView(
                divider,
                LinearLayout.LayoutParams(-1, dp(1))
            )
        }
    }

    override fun onResume() {
        super.onResume()
        if (::list.isInitialized) loadApps()
    }
}
