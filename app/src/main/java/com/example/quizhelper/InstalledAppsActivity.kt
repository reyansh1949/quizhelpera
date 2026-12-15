package com.example.quizhelper

import android.app.Activity
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.*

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

        val clear = Button(this)
        clear.text = "Clear"
        clear.setOnClickListener {
            Store.clearTrackedInstalledApps(this)
            search.setText("")
            loadApps()
            Toast.makeText(this, "Installed Apps list cleared", Toast.LENGTH_SHORT).show()
        }

        actions.addView(back, LinearLayout.LayoutParams(0, -2, 1f))
        actions.addView(refresh, LinearLayout.LayoutParams(0, -2, 1f))
        actions.addView(clear, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(actions)

        list = LinearLayout(this)
        list.orientation = LinearLayout.VERTICAL

        val scroll = ScrollView(this)
        scroll.addView(list)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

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

        val query = search.text.toString().trim().lowercase()

        val apps = Store.trackedInstalledApps(this)
            .map { packageId ->
                val appName = try {
                    val info = packageManager.getApplicationInfo(packageId, 0)
                    packageManager.getApplicationLabel(info).toString()
                } catch (_: Exception) {
                    packageId
                }
                Pair(appName, packageId)
            }
            .filter {
                it.first.lowercase().contains(query) ||
                it.second.lowercase().contains(query)
            }
            .sortedBy { it.first.lowercase() }

        count.text = "Captured Apps: ${apps.size}"
        list.removeAllViews()

        if (apps.isEmpty()) {
            val empty = TextView(this)
            empty.text = "No tracked apps yet"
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

            val packageView = TextView(this)
            packageView.text = packageId
            packageView.textSize = 12f

            item.addView(appName)
            item.addView(packageView)
            list.addView(item)

            val divider = android.view.View(this)
            divider.setBackgroundColor(0xFFCCCCCC.toInt())
            list.addView(divider, LinearLayout.LayoutParams(-1, dp(1)))
        }
    }

    override fun onResume() {
        super.onResume()
        if (::list.isInitialized) loadApps()
    }
}
