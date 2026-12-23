#!/usr/bin/env python3
from pathlib import Path
from datetime import datetime
import shutil

ROOT = Path(__file__).resolve().parent
FILES = {
    "store": ROOT / "app/src/main/java/com/example/quizhelper/Store.kt",
    "service": ROOT / "app/src/main/java/com/example/quizhelper/QuizService.kt",
    "main": ROOT / "app/src/main/java/com/example/quizhelper/MainActivity.kt",
}

def replace_once(text, old, new, label):
    count = text.count(old)
    if count != 1:
        raise RuntimeError(f"{label}: expected exactly one match, found {count}")
    return text.replace(old, new, 1)

contents = {k: p.read_text(encoding="utf-8") for k, p in FILES.items()}

store_anchor = """    fun setAppName(c: Context, index: Int, value: String) {
        p(c).edit().putString("appName$index", value).apply()
    }
"""
store_add = store_anchor + """
    fun nextAppLinkIndex(c: Context): Int =
        p(c).getInt("nextAppLinkIndex", 1).coerceIn(1, 21)

    fun advanceAppLinkIndex(c: Context) {
        val prefs = p(c)
        val current = prefs.getInt("nextAppLinkIndex", 1).coerceIn(1, 21)
        prefs.edit().putInt("nextAppLinkIndex", (current + 1).coerceAtMost(21)).apply()
    }

    @Synchronized
    fun resetAppLinksAndInstalledApps(c: Context) {
        val editor = p(c).edit()
        for (index in 1..20) {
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
            .remove("targetGameLaunchAt")
            .commit()
    }
"""
contents["store"] = replace_once(contents["store"], store_anchor, store_add, "Store methods")

service_anchor = """        if (myOffersAdded) {
            if (!myOffersAddedBack) {
                myOffersAddedBack = true
                Logger.add("My Offers confirmation detected: Back pressed")
                back()
            }
            return
        } else {
            myOffersAddedBack = false
        }"""
service_new = """        if (myOffersAdded) {
            if (!myOffersAddedBack) {
                myOffersAddedBack = true
                val completedIndex = Store.nextAppLinkIndex(this)
                Store.advanceAppLinkIndex(this)
                Logger.add("My Offers confirmation detected for App Link $completedIndex; next link: ${Store.nextAppLinkIndex(this)}")
                back()
            }
            return
        } else {
            myOffersAddedBack = false
        }"""
contents["service"] = replace_once(contents["service"], service_anchor, service_new, "My Offers confirmation block")
contents["service"] = replace_once(
    contents["service"],
    'launch.putExtra("AUTO_OPEN_APP_LINK_1", true)',
    'launch.putExtra("AUTO_OPEN_NEXT_APP_LINK", true)',
    "Go Back launch extra"
)

main_anchor = '        col.addView(label("Special Features"))'
main_new = """        val specialFeaturesRow = LinearLayout(this)
        specialFeaturesRow.orientation = LinearLayout.HORIZONTAL
        val specialFeaturesTitle = label("Special Features")
        specialFeaturesRow.addView(
            specialFeaturesTitle,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        val resetAppLinksButton = Button(this)
        resetAppLinksButton.text = "Reset"
        resetAppLinksButton.setOnClickListener {
            Store.resetAppLinksAndInstalledApps(this)
            Toast.makeText(this, "App Links, App Names and Installed Apps reset", Toast.LENGTH_LONG).show()
            recreate()
        }
        specialFeaturesRow.addView(resetAppLinksButton)
        col.addView(specialFeaturesRow)"""
contents["main"] = replace_once(contents["main"], main_anchor, main_new, "Special Features header")

open_anchor = """    private fun openSavedLinkIfRequested(source: Intent?) {
        if (source?.getBooleanExtra("AUTO_OPEN_APP_LINK_1", false) != true) return
        source.removeExtra("AUTO_OPEN_APP_LINK_1")

        handler.postDelayed({
            val saved = Store.appLink(this).trim()
            if (saved.isEmpty()) {
                Toast.makeText(this, "Pehle App Link 1 save karo", Toast.LENGTH_LONG).show()
                return@postDelayed
            }"""
open_new = """    private fun openSavedLinkIfRequested(source: Intent?) {
        val shouldOpenNext = source?.getBooleanExtra("AUTO_OPEN_NEXT_APP_LINK", false) == true
        val shouldOpenLegacy = source?.getBooleanExtra("AUTO_OPEN_APP_LINK_1", false) == true
        if (!shouldOpenNext && !shouldOpenLegacy) return
        source?.removeExtra("AUTO_OPEN_NEXT_APP_LINK")
        source?.removeExtra("AUTO_OPEN_APP_LINK_1")

        handler.postDelayed({
            val linkIndex = if (shouldOpenNext) Store.nextAppLinkIndex(this) else 1
            if (linkIndex !in 1..20) {
                Logger.init(applicationContext)
                Logger.add("App Link sequence complete: all 20 links processed")
                Toast.makeText(this, "All 20 App Links complete. Press Reset to start again.", Toast.LENGTH_LONG).show()
                return@postDelayed
            }
            val saved = Store.appLink(this, linkIndex).trim()
            if (saved.isEmpty()) {
                Toast.makeText(this, "Pehle App Link $linkIndex save karo", Toast.LENGTH_LONG).show()
                return@postDelayed
            }"""
contents["main"] = replace_once(contents["main"], open_anchor, open_new, "App Link auto-open block")

contents["main"] = contents["main"].replace(
    "App Link 1 se khule Play Store page par Install detect karo.",
    "Selected App Link ke Play Store page par Install detect karo."
)
contents["main"] = contents["main"].replace(
    "App Link 1 open failed; install tracking stopped",
    "App Link $linkIndex open failed; install tracking stopped"
)
contents["main"] = contents["main"].replace(
    'Logger.add("App Link opened; waiting only for: $packageId")',
    'Logger.add("App Link $linkIndex opened; waiting only for: $packageId")'
)

stamp = datetime.now().strftime("%Y%m%d_%H%M%S")
for key, path in FILES.items():
    backup = path.with_name(path.stem + f"_before_app_link_sequence_{stamp}" + path.suffix)
    shutil.copy2(path, backup)
    path.write_text(contents[key], encoding="utf-8")
    print(f"UPDATED: {path.relative_to(ROOT)}")
    print(f"BACKUP:  {backup.name}")

print("\\nSUCCESS: App Link 1-20 sequence and Special Features Reset added.")
print("Reset clears App Link URLs/names, sequence, and tracked/pending installed-app state.")
