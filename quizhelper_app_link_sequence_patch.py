#!/usr/bin/env python3
from pathlib import Path
from datetime import datetime
import shutil

ROOT = Path.cwd()
FILES = {
    "main": ROOT / "app/src/main/java/com/example/quizhelper/MainActivity.kt",
    "service": ROOT / "app/src/main/java/com/example/quizhelper/QuizService.kt",
    "store": ROOT / "app/src/main/java/com/example/quizhelper/Store.kt",
}
for path in FILES.values():
    if not path.is_file():
        raise SystemExit(f"ERROR: {path} not found. Run this from ~/quizhelper.")

stamp = datetime.now().strftime("%Y%m%d_%H%M%S")
for path in FILES.values():
    shutil.copy2(path, path.with_name(path.stem + f"_{stamp}.bak" + path.suffix))

def replace_once(text, old, new, label):
    count = text.count(old)
    if count != 1:
        raise RuntimeError(f"{label}: expected exactly 1 match, found {count}")
    return text.replace(old, new, 1)

# Store.kt
p = FILES["store"]
s = p.read_text()
anchor = """    fun setAppName(c: Context, index: Int, value: String) {
        p(c).edit().putString("appName$index", value).apply()
    }
"""
addition = anchor + """
    // Next App Link to open after the My Offers confirmation.
    fun currentAppLinkIndex(c: Context): Int =
        p(c).getInt("currentAppLinkIndex", 1).coerceIn(1, 21)

    @Synchronized
    fun markMyOffersConfirmation(c: Context): Boolean {
        val prefs = p(c)
        if (prefs.getBoolean("myOffersConfirmationHandled", false)) return false

        val current = prefs.getInt("currentAppLinkIndex", 1).coerceIn(1, 21)
        val next = (current + 1).coerceAtMost(21)
        return prefs.edit()
            .putBoolean("myOffersConfirmationHandled", true)
            .putInt("currentAppLinkIndex", next)
            .commit()
    }

    fun clearMyOffersConfirmationLatch(c: Context) {
        p(c).edit().putBoolean("myOffersConfirmationHandled", false).commit()
    }

    @Synchronized
    fun resetAppLinks(c: Context) {
        val edit = p(c).edit()
        for (index in 1..20) {
            edit.remove("appLink$index")
            edit.remove("appName$index")
        }
        edit.putInt("currentAppLinkIndex", 1)
            .putBoolean("myOffersConfirmationHandled", false)
            .putBoolean("trackFirstInstall", false)
            .remove("firstInstallExpectedPackage")
            .remove("pendingInstallPackage")
            .remove("pendingInstallAt")
            .remove("firstInstalledAppToLaunch")
            .remove("targetGameLaunchAt")
            .remove("trackedInstalledApps")
            .commit()
    }
"""
s = replace_once(s, anchor, addition, "Store sequence methods")
p.write_text(s)

# QuizService.kt
p = FILES["service"]
s = p.read_text()
s = replace_once(s, "    private var myOffersAddedBack = false\n", "", "remove in-memory confirmation flag")
old = """        if (myOffersAdded) {
            if (!myOffersAddedBack) {
                myOffersAddedBack = true
                Logger.add("My Offers confirmation detected: Back pressed")
                back()
            }
            return
        } else {
            myOffersAddedBack = false
        }
"""
new = """        if (myOffersAdded) {
            if (Store.markMyOffersConfirmation(this)) {
                val nextIndex = Store.currentAppLinkIndex(this)
                if (nextIndex <= 20) {
                    Logger.add("My Offers confirmation detected: next App Link is $nextIndex; Back pressed")
                } else {
                    Logger.add("My Offers confirmation detected: all 20 App Links completed; Back pressed")
                }
                back()
            }
            return
        } else {
            Store.clearMyOffersConfirmationLatch(this)
        }
"""
s = replace_once(s, old, new, "My Offers confirmation sequence")
s = replace_once(s, 'launch.putExtra("AUTO_OPEN_APP_LINK_1", true)', 'launch.putExtra("AUTO_OPEN_NEXT_APP_LINK", true)', "pass next-link launch intent")
p.write_text(s)

# MainActivity.kt
p = FILES["main"]
s = p.read_text()
old = """        col.addView(developerSettingsBtn)

        col.addView(label("Special Features"))

        // App Link 1 se 20 tak
"""
new = """        col.addView(developerSettingsBtn)

        val specialFeaturesRow = LinearLayout(this)
        specialFeaturesRow.orientation = LinearLayout.HORIZONTAL
        specialFeaturesRow.gravity = Gravity.CENTER_VERTICAL

        val specialFeaturesTitle = label("Special Features")
        specialFeaturesRow.addView(
            specialFeaturesTitle,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )

        val resetLinksButton = Button(this)
        resetLinksButton.text = "Reset"
        specialFeaturesRow.addView(
            resetLinksButton,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                dp(44)
            )
        )
        col.addView(specialFeaturesRow)

        val appLinkUrlInputs = ArrayList<EditText>()
        val appLinkNameInputs = ArrayList<EditText>()

        // App Link 1 se 20 tak
"""
s = replace_once(s, old, new, "Special Features reset button row")
s = replace_once(s, '            appLinkInput.setText(Store.appLink(this, index))\n', '            appLinkInput.setText(Store.appLink(this, index))\n            appLinkUrlInputs.add(appLinkInput)\n', "collect URL edit fields")
s = replace_once(s, '            nameInput.setText(Store.appName(this, index))\n', '            nameInput.setText(Store.appName(this, index))\n            appLinkNameInputs.add(nameInput)\n', "collect App Name edit fields")

old = """        }

        val sv = ScrollView(this)
"""
new = """        }

        resetLinksButton.setOnClickListener {
            Store.resetAppLinks(this)
            appLinkUrlInputs.forEach { it.setText("") }
            appLinkNameInputs.forEach { it.setText("") }
            Toast.makeText(
                this,
                "All App Links cleared. Sequence reset to App Link 1.",
                Toast.LENGTH_LONG
            ).show()
            Logger.init(applicationContext)
            Logger.add("All 20 App Links and names cleared; sequence reset to 1")
        }

        val sv = ScrollView(this)
"""
s = replace_once(s, old, new, "Reset button behavior")

old = """    private fun openSavedLinkIfRequested(source: Intent?) {
        if (source?.getBooleanExtra("AUTO_OPEN_APP_LINK_1", false) != true) return
        source.removeExtra("AUTO_OPEN_APP_LINK_1")

        handler.postDelayed({
            val saved = Store.appLink(this).trim()
            if (saved.isEmpty()) {
                Toast.makeText(this, "Pehle App Link 1 save karo", Toast.LENGTH_LONG).show()
                return@postDelayed
            }
"""
new = """    private fun openSavedLinkIfRequested(source: Intent?) {
        if (source?.getBooleanExtra("AUTO_OPEN_NEXT_APP_LINK", false) != true) return
        source.removeExtra("AUTO_OPEN_NEXT_APP_LINK")

        handler.postDelayed({
            val index = Store.currentAppLinkIndex(this)
            if (index > 20) {
                Toast.makeText(this, "All 20 App Links completed. Press Reset to start again.", Toast.LENGTH_LONG).show()
                Logger.add("App Link sequence complete; Reset required to start from App Link 1")
                return@postDelayed
            }

            val saved = Store.appLink(this, index).trim()
            if (saved.isEmpty()) {
                Toast.makeText(this, "Pehle App Link $index save karo", Toast.LENGTH_LONG).show()
                Logger.add("App Link $index is empty; sequence was not advanced")
                return@postDelayed
            }
"""
s = replace_once(s, old, new, "Open current sequence link")
s = replace_once(s, 'Logger.add("App Link opened; waiting only for: $packageId")', 'Logger.add("App Link $index opened; waiting only for: $packageId")', "link-index install log")
s = replace_once(s, 'Logger.add("Invalid App Link package ID; install tracking not started")', 'Logger.add("Invalid App Link $index package ID; install tracking not started")', "link-index invalid log")
s = replace_once(s, 'Logger.add("App Link 1 open failed; install tracking stopped")', 'Logger.add("App Link $index open failed; install tracking stopped")', "link-index error log")
p.write_text(s)

print("SUCCESS: App Link 1–20 sequence + persistent confirmation guard + Reset added.")
print("Backups:")
for path in FILES.values():
    print(" ", path.with_name(path.stem + f"_{stamp}.bak" + path.suffix))
print("\nNext checks:")
print("  git diff --check")
print("  git diff -- app/src/main/java/com/example/quizhelper/{MainActivity,QuizService,Store}.kt")
