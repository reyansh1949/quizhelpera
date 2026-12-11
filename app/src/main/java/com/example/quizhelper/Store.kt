package com.example.quizhelper

import android.content.Context

object Store {
    private fun p(c: Context) = c.getSharedPreferences("qh", Context.MODE_PRIVATE)

    fun enabled(c: Context): Boolean = p(c).getBoolean("enabled", true)
    fun setEnabled(c: Context, v: Boolean) { p(c).edit().putBoolean("enabled", v).apply() }

    fun answers(c: Context): String = p(c).getString("answers", "") ?: ""
    fun setAnswers(c: Context, v: String) { p(c).edit().putString("answers", v).apply() }

    fun unknown(c: Context): String = p(c).getString("unknown", "") ?: ""
    fun setUnknown(c: Context, v: String) { p(c).edit().putString("unknown", v).apply() }
    fun addUnknown(c: Context, q: String) {
        val cur = unknown(c)
        if (cur.split("\n").contains(q)) return
        setUnknown(c, cur + q + "\n")
    }

    fun dumpAt(c: Context): Long = p(c).getLong("dumpAt", 0L)
    fun setDumpAt(c: Context, v: Long) { p(c).edit().putLong("dumpAt", v).apply() }
    fun screen(c: Context): String = p(c).getString("screen", "") ?: ""
    fun setScreen(c: Context, v: String) { p(c).edit().putString("screen", v).apply() }

    fun approved(c: Context): Boolean = p(c).getBoolean("approved", false)
    fun setApproved(c: Context, v: Boolean) {
        p(c).edit().putBoolean("approved", v).apply()
    }
    fun approvedAt(c: Context): Long = p(c).getLong("approvedAt", 0L)
    fun setApprovedAt(c: Context, v: Long) {
        p(c).edit().putLong("approvedAt", v).apply()
    }

    // Separate developer access; normal approval remains unchanged.
    fun developerApproved(c: Context): Boolean =
        p(c).getBoolean("developerApproved", false)

    fun setDeveloperApproved(c: Context, v: Boolean) {
        p(c).edit().putBoolean("developerApproved", v).apply()
    }

    fun developerApprovedAt(c: Context): Long =
        p(c).getLong("developerApprovedAt", 0L)

    fun setDeveloperApprovedAt(c: Context, v: Long) {
        p(c).edit().putLong("developerApprovedAt", v).apply()
    }

    fun latest(c: Context): Int = p(c).getInt("latest", 0)
    fun setLatest(c: Context, v: Int) { p(c).edit().putInt("latest", v).apply() }

    fun debug(c: Context): String = p(c).getString("debug", "") ?: ""
    fun setDebug(c: Context, v: String) { p(c).edit().putString("debug", v).apply() }
}

object Logger {
    private val lines = ArrayList<String>()

    @Synchronized
    fun add(msg: String) {
        val t = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(java.util.Date())
        lines.add("$t $msg")
        while (lines.size > 40) lines.removeAt(0)
    }

    @Synchronized
    fun text(): String = lines.reversed().joinToString("\n")
}
