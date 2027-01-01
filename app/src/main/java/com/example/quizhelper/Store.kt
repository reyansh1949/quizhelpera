package com.example.quizhelper

import android.content.Context
import java.io.File

object Store {
    private fun p(c: Context) = c.getSharedPreferences("qh", Context.MODE_PRIVATE)

    // Purane App Link 1 methods compatibility ke liye rakhe gaye hain.
    fun appLink(c: Context): String = appLink(c, 1)

    fun setAppLink(c: Context, v: String) {
        setAppLink(c, 1, v)
    }

    fun appLink(c: Context, index: Int): String =
        p(c).getString("appLink$index", "") ?: ""

    fun setAppLink(c: Context, index: Int, value: String) {
        p(c).edit().putString("appLink$index", value).apply()
    }

    fun appName(c: Context, index: Int): String =
        p(c).getString("appName$index", "") ?: ""

    fun setAppName(c: Context, index: Int, value: String) {
        p(c).edit().putString("appName$index", value).apply()
    }

    fun nextAppLinkIndex(c: Context): Int =
        p(c).getInt("nextAppLinkIndex", 1).coerceIn(1, 41)

    fun advanceAppLinkIndex(c: Context) {
        val prefs = p(c)
        val current = prefs.getInt("nextAppLinkIndex", 1).coerceIn(1, 41)
        prefs.edit().putInt("nextAppLinkIndex", (current + 1).coerceAtMost(41)).apply()
    }

    @Synchronized
    fun resetAppLinksAndInstalledApps(c: Context) {
        val editor = p(c).edit()
        for (index in 1..40) {
            editor.remove("appLink$index")
            editor.remove("appName$index")
        }
        editor.putInt("nextAppLinkIndex", 1)
            .putBoolean("trackFirstInstall", false)
            .remove("firstInstallExpectedPackage")
            .remove("pendingInstallPackage")
            .remove("pendingInstallAt")
            .remove("trackedInstalledApps")
            .remove("firstInstalledAppToLaunch")
            .remove("activeFirstInstalledApp")
            .remove("targetGameLaunchAt")
            .remove("blockGoBackWaiting")
            .remove("blockGoBackSince")
            .commit()
    }

    fun armPendingInstall(c: Context, packageId: String) {
        p(c).edit()
            .putString("pendingInstallPackage", packageId)
            .putLong("pendingInstallAt", android.os.SystemClock.elapsedRealtime())
            .apply()
    }

    fun pendingInstallPackage(c: Context): String =
        p(c).getString("pendingInstallPackage", "") ?: ""

    fun pendingInstallAt(c: Context): Long =
        p(c).getLong("pendingInstallAt", 0L)

    fun setAppLinkOpenedAt(c: Context) {
        p(c).edit().putLong("appLinkOpenedAt", android.os.SystemClock.elapsedRealtime()).apply()
    }

    fun appLinkOpenedAt(c: Context): Long =
        p(c).getLong("appLinkOpenedAt", 0L)

    fun clearPendingInstall(c: Context) {
        p(c).edit()
            .remove("pendingInstallPackage")
            .remove("pendingInstallAt")
            .apply()
    }

    // App Link session: capture only the first newly installed app.
    @Synchronized
    fun startFirstInstallTracking(c: Context) {
        p(c).edit().putBoolean("trackFirstInstall", true).commit()
    }

    @Synchronized
    fun stopFirstInstallTracking(c: Context) {
        p(c).edit()
            .putBoolean("trackFirstInstall", false)
            .remove("firstInstallExpectedPackage")
            .commit()
    }

    fun isFirstInstallTracking(c: Context): Boolean =
        p(c).getBoolean("trackFirstInstall", false)

    fun setFirstInstallExpectedPackage(c: Context, packageId: String) {
        p(c).edit().putString("firstInstallExpectedPackage", packageId).commit()
    }

    fun firstInstallExpectedPackage(c: Context): String =
        p(c).getString("firstInstallExpectedPackage", "") ?: ""

    fun clearFirstInstallExpectedPackage(c: Context) {
        p(c).edit().remove("firstInstallExpectedPackage").commit()
    }

    @Synchronized
    fun captureFirstTrackedInstall(c: Context, packageId: String): Boolean {
        val prefs = p(c)
        if (!prefs.getBoolean("trackFirstInstall", false)) return false

        val expectedPackage = prefs.getString("firstInstallExpectedPackage", "") ?: ""
        if (expectedPackage.isEmpty() || expectedPackage != packageId) return false

        val apps = prefs.getStringSet("trackedInstalledApps", emptySet())
            ?.toMutableSet() ?: mutableSetOf()

        apps.add(packageId)

        return prefs.edit()
            .putStringSet("trackedInstalledApps", apps)
            .putBoolean("trackFirstInstall", false)
            .remove("firstInstallExpectedPackage")
            .commit()
    }

    fun trackedInstalledApps(c: Context): List<String> =
        p(c).getStringSet("trackedInstalledApps", emptySet())
            ?.toList()
            ?.sorted() ?: emptyList()

    @Synchronized
    fun clearTrackedInstalledApps(c: Context) {
        p(c).edit().remove("trackedInstalledApps").commit()
    }

    fun queueFirstInstalledAppLaunch(c: Context, packageId: String) {
        p(c).edit().putString("firstInstalledAppToLaunch", packageId).commit()
    }

    fun pendingFirstInstalledApp(c: Context): String =
        p(c).getString("firstInstalledAppToLaunch", "") ?: ""

    fun clearPendingFirstInstalledApp(c: Context) {
        p(c).edit().remove("firstInstalledAppToLaunch").commit()
    }

    fun setActiveFirstInstalledApp(c: Context, packageId: String) {
        p(c).edit().putString("activeFirstInstalledApp", packageId).commit()
    }

    fun activeFirstInstalledApp(c: Context): String =
        p(c).getString("activeFirstInstalledApp", "") ?: ""

    fun clearActiveFirstInstalledApp(c: Context) {
        p(c).edit().remove("activeFirstInstalledApp").commit()
    }

    fun setTargetGameLaunchAt(c: Context, time: Long) {
        p(c).edit().putLong("targetGameLaunchAt", time).commit()
    }

    fun targetGameLaunchAt(c: Context): Long =
        p(c).getLong("targetGameLaunchAt", 0L)

    fun clearTargetGameLaunchAt(c: Context) {
        p(c).edit().remove("targetGameLaunchAt").commit()
    }

    fun splitScreen(c: Context): Boolean =
        p(c).getBoolean("splitScreen", false)

    fun setSplitScreen(c: Context, v: Boolean) {
        p(c).edit().putBoolean("splitScreen", v).apply()
    }

    fun multiWindow(c: Context): Boolean =
        p(c).getBoolean("multiWindow", false)

    fun setMultiWindow(c: Context, v: Boolean) {
        p(c).edit().putBoolean("multiWindow", v).apply()
    }

    fun multiWindowWindow(c: Context): Int =
        p(c).getInt("multiWindowWindow", 1).coerceIn(1, 9)

    fun setMultiWindowWindow(c: Context, v: Int) {
        p(c).edit().putInt("multiWindowWindow", v.coerceIn(1, 9)).apply()
    }

    fun block(c: Context): Boolean =
        p(c).getBoolean("block", false)

    fun setBlock(c: Context, v: Boolean) {
        p(c).edit().putBoolean("block", v).apply()
    }

    fun blockGoBackWaiting(c: Context): Boolean =
        p(c).getBoolean("blockGoBackWaiting", false)

    fun setBlockGoBackWaiting(c: Context, v: Boolean) {
        p(c).edit().putBoolean("blockGoBackWaiting", v).apply()
    }

    fun blockGoBackSince(c: Context): Long =
        p(c).getLong("blockGoBackSince", 0L)

    fun setBlockGoBackSince(c: Context, v: Long) {
        p(c).edit().putLong("blockGoBackSince", v).apply()
    }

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
    fun rootDump(c: Context): Boolean = p(c).getBoolean("rootDump", false)
    fun setRootDump(c: Context, v: Boolean) { p(c).edit().putBoolean("rootDump", v).apply() }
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
    private var logFile: File? = null
    private var appContext: Context? = null

    @Synchronized
    fun init(context: Context) {
        appContext = context.applicationContext
        logFile = File(context.applicationContext.filesDir, "live_log.txt")
    }

    @Synchronized
    fun add(msg: String) {
        val file = logFile ?: return
        val t = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US)
            .format(java.util.Date())
        try {
            file.appendText("$t $msg\n", Charsets.UTF_8)
        } catch (_: Exception) { }
    }

    @Synchronized
    fun localText(): String {
        val file = logFile ?: return ""
        return try {
            if (!file.exists()) return ""
            file.readLines(Charsets.UTF_8).asReversed().joinToString("\n")
        } catch (_: Exception) { "" }
    }

    fun text(): String {
        val context = appContext ?: return localText()
        val local = localText().lineSequence()
            .filter { it.isNotBlank() }
            .map { "QuizHelper | $it" }
            .toList()

        val remote = try {
            context.contentResolver.call(
                android.net.Uri.parse("content://com.example.captchahelper.sharedlogs"),
                "get_logs", null, null
            )?.getString("logs").orEmpty()
                .lineSequence()
                .filter { it.isNotBlank() }
                .map { "CaptchaHelper | $it" }
                .toList()
        } catch (_: Exception) { emptyList() }

        return (local + remote)
            .sortedByDescending { it.substringAfter("| ").substringBefore(" ") }
            .joinToString("\n")
    }

    @Synchronized
    fun clearLocal() {
        try { logFile?.writeText("", Charsets.UTF_8) } catch (_: Exception) { }
    }

    fun clear() {
        clearLocal()
        val context = appContext ?: return
        try {
            context.contentResolver.call(
                android.net.Uri.parse("content://com.example.captchahelper.sharedlogs"),
                "clear_logs", null, null
            )
        } catch (_: Exception) { }
    }
}
