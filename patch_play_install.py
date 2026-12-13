from pathlib import Path
from datetime import datetime
import shutil

base = Path("app/src/main/java/com/example/quizhelper")
files = ["Store.kt", "MainActivity.kt", "QuizService.kt"]

stamp = datetime.now().strftime("%Y%m%d_%H%M%S")
backup = Path.home() / "quizhelper_backups" / f"before_play_install_{stamp}"
backup.mkdir(parents=True, exist_ok=True)

for name in files:
    src = base / name
    if not src.exists():
        raise SystemExit(f"ERROR: File nahi mili: {src}")
    shutil.copy2(src, backup / name)

def replace_once(content, old, new, name):
    count = content.count(old)
    if count != 1:
        raise SystemExit(f"ERROR: {name}: expected 1 matching block, found {count}. Koi source file change nahi ki.")
    return content.replace(old, new, 1)

# Store.kt
p = base / "Store.kt"
s = p.read_text()
old = '    fun setAppLink(c: Context, v: String) { p(c).edit().putString("appLink1", v).apply() }\n'
new = old + '''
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

    fun clearPendingInstall(c: Context) {
        p(c).edit()
            .remove("pendingInstallPackage")
            .remove("pendingInstallAt")
            .apply()
    }
'''
s = replace_once(s, old, new, "Store.kt")
p.write_text(s)

# MainActivity.kt
p = base / "MainActivity.kt"
s = p.read_text()
old = '''            val target = if (saved.contains("://")) saved else "https://$saved"
            try {
                startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(target)))
            } catch (e: Exception) {
'''
new = '''            val target = if (saved.contains("://")) saved else "https://$saved"
            try {
                val uri = android.net.Uri.parse(target)
                val packageId = uri.getQueryParameter("id")?.trim().orEmpty()
                val validPackageId =
                    packageId.matches(Regex("[A-Za-z0-9_]+(\\\\.[A-Za-z0-9_]+)+"))

                if (validPackageId) {
                    Store.armPendingInstall(this, packageId)
                    Toast.makeText(
                        this,
                        "Play Store target saved: $packageId",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    Store.clearPendingInstall(this)
                    Toast.makeText(
                        this,
                        "Install automation ke liye Play Store URL mein id=package.name hona chahiye",
                        Toast.LENGTH_LONG
                    ).show()
                }

                startActivity(Intent(Intent.ACTION_VIEW, uri))
            } catch (e: Exception) {
'''
s = replace_once(s, old, new, "MainActivity.kt")
p.write_text(s)

# QuizService.kt
p = base / "QuizService.kt"
s = p.read_text()
old = '''        if (pkg != PKG) {
            wasAd = false
'''
new = '''        // App Link 1 se khole gaye Play Store page par Install detect karo.
        // Sirf saved Play Store URL ke package ID ke saath armed session mein.
        if (pkg == "com.android.vending") {
            val expectedPackage = Store.pendingInstallPackage(this)
            val pendingAt = Store.pendingInstallAt(this)
            val pendingAge = now - pendingAt

            if (expectedPackage.isNotEmpty() && pendingAge in 0L..30000L) {
                val playNodes = ArrayList<N>()
                collect(root, playNodes, 0)

                val installLabel = playNodes.firstOrNull {
                    it.text.trim().equals("Install", ignoreCase = true) ||
                    it.desc.trim().equals("Install", ignoreCase = true)
                }

                if (installLabel != null) {
                    val cx = installLabel.r.centerX()
                    val cy = installLabel.r.centerY()

                    val clickableParent = playNodes
                        .filter { it.clickable && it.r.contains(cx, cy) }
                        .minByOrNull {
                            it.r.width().toLong() * it.r.height().toLong()
                        }

                    if (clickableParent != null) {
                        clickNode(clickableParent)
                    } else {
                        tapXY(cx, cy)
                    }

                    Store.clearPendingInstall(this)
                    lastAdTime = 0L
                    Logger.add("App Link target=$expectedPackage; Play Store Install button tapped")
                }
                return
            }

            if (expectedPackage.isNotEmpty() && pendingAge > 30000L) {
                Store.clearPendingInstall(this)
                Logger.add("Play Store pending install session expired")
            }
        }

        if (pkg != PKG) {
            wasAd = false
'''
s = replace_once(s, old, new, "QuizService.kt")
p.write_text(s)

print("SUCCESS: App Link Play Store Install logic patched.")
print(f"Backup: {backup}")
