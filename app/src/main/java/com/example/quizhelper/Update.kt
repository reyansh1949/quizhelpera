package com.example.quizhelper

import android.content.Context
import android.os.Build
import java.net.HttpURLConnection
import java.net.URL

// GitHub ke latest release (tag "build-N") se apna build number compare karta hai.
// Naya build aa gaya ho to purana APK band ho jata hai.
object Update {
    @Volatile
    private var lastCheck = 0L

    fun myBuild(c: Context): Int {
        val pi = c.packageManager.getPackageInfo(c.packageName, 0)
        return if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode.toInt() else pi.versionCode
    }

    fun blocked(c: Context): Boolean = Store.latest(c) > myBuild(c)

    fun check(c: Context, minGapMs: Long) {
        val now = System.currentTimeMillis()
        if (now - lastCheck < minGapMs) return
        lastCheck = now
        val app = c.applicationContext
        Thread {
            try {
                if (BuildConfig.REPO.isEmpty()) return@Thread
                val u = URL("https://api.github.com/repos/" + BuildConfig.REPO + "/releases/latest")
                val con = u.openConnection() as HttpURLConnection
                con.connectTimeout = 8000
                con.readTimeout = 8000
                con.setRequestProperty("User-Agent", "QuizHelper")
                con.setRequestProperty("Accept", "application/vnd.github+json")
                if (con.responseCode != 200) return@Thread
                val body = con.inputStream.bufferedReader().readText()
                val m = Regex("\"tag_name\"\\s*:\\s*\"build-(\\d+)\"").find(body) ?: return@Thread
                Store.setLatest(app, m.groupValues[1].toInt())
            } catch (e: Exception) {
                // internet na ho to kuch nahi karte
            }
        }.start()
    }
}
