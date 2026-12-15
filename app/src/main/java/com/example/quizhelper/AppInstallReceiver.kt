package com.example.quizhelper

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class AppInstallReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_PACKAGE_ADDED) return

        Logger.init(context.applicationContext)

        val packageId = intent.data?.schemeSpecificPart
        if (packageId.isNullOrEmpty()) {
            Logger.add("PACKAGE_ADDED received without package ID")
            return
        }

        val replacing = intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)
        Logger.add("PACKAGE_ADDED received | Package: $packageId | Replacing: $replacing")

        if (replacing) {
            Logger.add("Install ignored: app update/replacement")
            return
        }

        if (packageId == context.packageName) {
            Logger.add("Install ignored: QuizHelper itself")
            return
        }

        if (!Store.captureFirstTrackedInstall(context, packageId)) {
            Logger.add("Install ignored: no active first-install tracking | Package: $packageId")
            return
        }

        val appName = try {
            val info = context.packageManager.getApplicationInfo(packageId, 0)
            context.packageManager.getApplicationLabel(info).toString()
        } catch (_: Exception) {
            packageId
        }

        Store.queueFirstInstalledAppLaunch(context, packageId)
        Logger.add("FIRST APP INSTALLED | App: $appName | Package: $packageId")
        Logger.add("Newly installed app queued for automatic launch")
    }
}
