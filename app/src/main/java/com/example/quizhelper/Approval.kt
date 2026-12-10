package com.example.quizhelper

import android.content.Context
import android.provider.Settings
import java.net.HttpURLConnection
import java.net.URL

object Approval {
    @Volatile
    private var lastCheck = 0L

    @Volatile
    private var checking = false

    private const val VALID_MS = 24L * 60L * 60L * 1000L

    fun deviceId(c: Context): String =
        Settings.Secure.getString(c.contentResolver, Settings.Secure.ANDROID_ID) ?: "unknown"

    fun allowed(c: Context): Boolean {
        if (!Store.approved(c)) return false
        return System.currentTimeMillis() - Store.approvedAt(c) < VALID_MS
    }

    fun check(c: Context, minGapMs: Long) {
        val now = System.currentTimeMillis()

        synchronized(this) {
            if (checking || now - lastCheck < minGapMs) return
            lastCheck = now
            checking = true
        }

        val app = c.applicationContext

        Thread {
            var con: HttpURLConnection? = null
            try {
                if (BuildConfig.REPO.isEmpty()) return@Thread

                val u = URL(
                    "https://raw.githubusercontent.com/" +
                    BuildConfig.REPO + "/main/approved.txt?t=" + now
                )

                con = u.openConnection() as HttpURLConnection
                con.connectTimeout = 4000
                con.readTimeout = 4000
                con.setRequestProperty("User-Agent", "QuizHelper")
                con.setRequestProperty("Cache-Control", "no-cache")

                if (con.responseCode != 200) return@Thread

                val body = con.inputStream.bufferedReader().use { it.readText() }
                val id = deviceId(app).trim().lowercase()

                var ok = false
                for (line in body.split("\n")) {
                    val t = line.trim()
                    if (t.isEmpty() || t.startsWith("#")) continue

                    val first = t.substringBefore("|")
                        .trim()
                        .split(Regex("\\s+"))
                        .first()
                        .lowercase()

                    if (first == id) {
                        ok = true
                        break
                    }
                }

                Store.setApproved(app, ok)
                if (ok) Store.setApprovedAt(app, System.currentTimeMillis())

            } catch (e: Exception) {
                // Internet error par purani approval state rahegi.
            } finally {
                con?.disconnect()
                synchronized(this) {
                    checking = false
                }
            }
        }.start()
    }
}
