package com.example.quizhelper

import android.content.Context
import android.provider.Settings
import java.net.HttpURLConnection
import java.net.URL

// Repo ki approved.txt mein is device ki ID ho to hi app chalta hai.
object Approval {
    @Volatile
    private var lastCheck = 0L
    private const val VALID_MS = 6L * 60L * 60L * 1000L   // approve hone ke baad offline mein itni der chalega

    fun deviceId(c: Context): String =
        Settings.Secure.getString(c.contentResolver, Settings.Secure.ANDROID_ID) ?: "unknown"

    fun allowed(c: Context): Boolean {
        if (!Store.approved(c)) return false
        return System.currentTimeMillis() - Store.approvedAt(c) < VALID_MS
    }

    fun check(c: Context, minGapMs: Long) {
        val now = System.currentTimeMillis()
        if (now - lastCheck < minGapMs) return
        lastCheck = now
        val app = c.applicationContext
        Thread {
            try {
                if (BuildConfig.REPO.isEmpty()) return@Thread
                val u = URL("https://raw.githubusercontent.com/" + BuildConfig.REPO + "/main/approved.txt?t=" + now)
                val con = u.openConnection() as HttpURLConnection
                con.connectTimeout = 8000
                con.readTimeout = 8000
                con.setRequestProperty("User-Agent", "QuizHelper")
                if (con.responseCode != 200) return@Thread
                val body = con.inputStream.bufferedReader().readText()
                val id = deviceId(app).trim().lowercase()
                var ok = false
                for (line in body.split("\n")) {
                    val t = line.trim()
                    if (t.isEmpty() || t.startsWith("#")) continue
                    val first = t.substringBefore("|").trim().split(Regex("\\s+")).first().lowercase()
                    if (first == id) ok = true
                }
                Store.setApproved(app, ok)
                if (ok) Store.setApprovedAt(app, System.currentTimeMillis())
            } catch (e: Exception) {
                // internet na ho to purani sthiti rehti hai
            }
        }.start()
    }
}
