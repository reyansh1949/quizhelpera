from pathlib import Path
import re
import shutil
import sys
from datetime import datetime

service = Path("app/src/main/java/com/example/quizhelper/QuizService.kt")
activity = Path("app/src/main/java/com/example/quizhelper/MainActivity.kt")

files = {
    service: service.read_text(),
    activity: activity.read_text()
}

s = files[service]
a = files[activity]

def replace_once(content, old, new, label):
    count = content.count(old)
    if count != 1:
        raise RuntimeError(f"{label}: expected 1 match, found {count}")
    return content.replace(old, new, 1)

try:
    # 1. Block ON par manual app opening ka wait hatao.
    old = """        // First detected app ko open karo, ya Block ON par manual opening ka wait karo.
        val pendingApp = Store.pendingFirstInstalledApp(this)
        if (pendingApp.isNotEmpty()) {
            if (Store.block(this)) {
                val activePackage = rootInActiveWindow?.packageName?.toString() ?: ""
                val manuallyOpened = activePackage == pendingApp ||
                    getWindows().any { window ->
                        (window.isActive || window.isFocused) &&
                        window.root?.packageName?.toString() == pendingApp
                    }

                if (manuallyOpened) {
                    Store.clearPendingFirstInstalledApp(this)
                    Store.setActiveFirstInstalledApp(this, pendingApp)
                    Store.setTargetGameLaunchAt(this, now + 132000L)
                    Logger.add("Block: manually opened installed app detected: $pendingApp")
                    Logger.add("2.2-minute timer started")
                }
                return
            }

            Store.clearPendingFirstInstalledApp(this)
"""
    new = """        // First detected app ko automatically open karo.
        val pendingApp = Store.pendingFirstInstalledApp(this)
        if (pendingApp.isNotEmpty()) {
            Store.clearPendingFirstInstalledApp(this)
"""
    s = replace_once(s, old, new, "Pending installed app")

    # 2. Foreground retry Block se independent.
    s = replace_once(
        s,
        """            if (!Store.block(this) &&
                firstApp.isNotEmpty() &&
""",
        """            if (firstApp.isNotEmpty() &&
""",
        "Foreground retry"
    )

    # 3. Timer complete hone par Block wala early return hatao.
    old = """            if (Store.block(this)) {
                Store.setBlockGoBackWaiting(this, true)
                Store.setBlockGoBackSince(this, 0L)
                Logger.add("Block: 2.2 minutes complete; waiting for installed app Go Back")
                return
            }

"""
    s = replace_once(s, old, "", "Timer Block branch")

    # 4. Single/full-screen Go Back ko Block se independent rakho.
    s = replace_once(
        s,
        """        if (!Store.block(this) &&
            goBackButton != null &&
""",
        """        if (goBackButton != null &&
""",
        "Single Go Back condition"
    )

    old = """                    if (!Store.block(this@QuizService)) {
                        val launch = packageManager.getLaunchIntentForPackage(packageName)
                        if (launch != null) {
                            launch.putExtra("AUTO_OPEN_NEXT_APP_LINK", true)
                            launch.addFlags(
                                Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP
                            )
                            Logger.add("Go Back ke 3 seconds baad QuizHelper open kar rahe hain")
                            startActivity(launch)
                        } else {
                            Logger.add("QuizHelper launch intent nahi mila")
                        }
                    } else {
                        Logger.add("Block ON: delayed Go Back action skipped")
                    }
"""
    new = """                    val launch = packageManager.getLaunchIntentForPackage(packageName)
                    if (launch != null) {
                        launch.putExtra("AUTO_OPEN_NEXT_APP_LINK", true)
                        launch.addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                        )
                        Logger.add("Go Back ke 3 seconds baad QuizHelper open kar rahe hain")
                        startActivity(launch)
                    } else {
                        Logger.add("QuizHelper launch intent nahi mila")
                    }
"""
    s = replace_once(s, old, new, "Single Go Back delayed action")

    # Double Go Back ka Block check zaroori hai; verify only, do not modify.
    if s.count('Block ON: split-screen Double Go Back detected; automatic actions skipped') != 1:
        raise RuntimeError("Split-screen Double Go Back Block protection missing or duplicated")

    if s.count('if (!Store.block(this@QuizService)) {') < 1:
        raise RuntimeError("Delayed Double Go Back Block protection missing")

    # 5. Automatic App Link opening ko Block se independent rakho.
    old = """        if (Store.block(this)) {
            Logger.init(applicationContext)
            Logger.add("Block ON: automatic App Link opening skipped")
            return
        }

"""
    a = replace_once(a, old, "", "MainActivity App Link Block")

    # All checks passed. Now backup and write.
    stamp = datetime.now().strftime("%Y%m%d_%H%M%S")
    backups = {}
    for path in files:
        backup = path.with_name(path.name + ".before_block_fix_" + stamp)
        shutil.copy2(path, backup)
        backups[path] = backup

    service.write_text(s)
    activity.write_text(a)

    print("PATCH SUCCESSFUL")
    print("Backups:")
    for path, backup in backups.items():
        print(f"  {backup}")
    print("\nSplit-screen Double Go Back Block protection preserved.")
    print("No CaptchaHelper files touched.")

except Exception as e:
    print("\nPATCH ABORTED:", e)
    print("Koi file write nahi hui.")
    sys.exit(1)
