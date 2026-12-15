package com.example.quizhelper

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class AppInstallReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_PACKAGE_ADDED) return
        if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return

        val packageId = intent.data?.schemeSpecificPart ?: return
        if (packageId == context.packageName) return

        // If no App Link session is active, ignore this installation.
        if (!Store.captureFirstTrackedInstall(context, packageId)) return

        val appName = try {
            val info = context.packageManager.getApplicationInfo(packageId, 0)
            context.packageManager.getApplicationLabel(info).toString()
        } catch (_: Exception) {
            packageId
        }

        Store.queueFirstInstalledAppLaunch(context, packageId)

        Logger.init(context.applicationContext)
        Logger.add("FIRST APP INSTALLED | App: $appName | Package: $packageId")
        Logger.add("Newly installed app queued for automatic launch")
    }
}
