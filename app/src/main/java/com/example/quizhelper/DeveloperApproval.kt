package com.example.quizhelper

import android.content.Context
import java.net.HttpURLConnection
import java.net.URL

object DeveloperApproval {
    @Volatile private var lastCheck = 0L
    @Volatile private var checking = false

    private const val VALID_MS = 24L * 60L * 60L * 1000L

    fun allowed(c: Context): Boolean {
        if (!Store.developerApproved(c)) return false
        return System.currentTimeMillis() - Store.developerApprovedAt(c) < VALID_MS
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

                val url = URL(
                    "https://raw.githubusercontent.com/" +
                    BuildConfig.REPO + "/main/developer.txt?t=" + now
                )

                con = url.openConnection() as HttpURLConnection
                con.connectTimeout = 4000
                con.readTimeout = 4000
                con.setRequestProperty("User-Agent", "QuizHelper")
                con.setRequestProperty("Cache-Control", "no-cache")

                if (con.responseCode != 200) return@Thread

                val body = con.inputStream.bufferedReader().use { it.readText() }
                val id = Approval.deviceId(app).trim().lowercase()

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

                Store.setDeveloperApproved(app, ok)
                Store.setDeveloperApprovedAt(app, System.currentTimeMillis())

            } catch (e: Exception) {
                // Network error: cached approval remains unchanged.
            } finally {
                con?.disconnect()
                synchronized(this) {
                    checking = false
                }
            }
        }.start()
    }
}
