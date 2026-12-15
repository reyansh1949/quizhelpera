from pathlib import Path
from datetime import datetime
import shutil

base = Path("app/src/main/java/com/example/quizhelper")
store = base / "Store.kt"
activity = base / "MainActivity.kt"
service = base / "QuizService.kt"

stamp = datetime.now().strftime("%Y%m%d_%H%M%S")
backup = Path.home() / "quizhelper_backups" / f"before_play_install_fix_{stamp}"
backup.mkdir(parents=True, exist_ok=True)

files = (store, activity, service)
for p in files:
    if not p.exists():
        raise SystemExit(f"Missing: {p}")

for p in files:
    shutil.copy2(p, backup / p.name)

s = store.read_text()
anchor = '    fun setAppLink(c: Context, v: String) { p(c).edit().putString("appLink1", v).apply() }\n'

addition = '''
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

if s.count(anchor) != 1:
    raise SystemExit("Store.kt anchor mismatch. No source files changed.")
s = s.replace(anchor, anchor + addition, 1)

a = activity.read_text()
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
                    Toast.makeText(this, "Target app: $packageId", Toast.LENGTH_SHORT).show()
                } else {
                    Store.clearPendingInstall(this)
                    Toast.makeText(this, "URL mein id=package.name nahi mila", Toast.LENGTH_LONG).show()
                }

                startActivity(Intent(Intent.ACTION_VIEW, uri))
            } catch (e: Exception) {
'''

if a.count(old) != 1:
    raise SystemExit("MainActivity.kt anchor mismatch. No source files changed.")
a = a.replace(old, new, 1)

q = service.read_text()

anchor = '    private var lastAdTime = 0L\n'
if q.count(anchor) != 1:
    raise SystemExit("QuizService lastAdTime anchor mismatch. No source files changed.")

q = q.replace(
    anchor,
    anchor + '    private var lastTargetSeenAt = 0L\n',
    1
)

old = '''        if (pkg != PKG) {
            wasAd = false
            // ad par galti se click ho gaya to Play Store/Chrome khulta hai: Back se wapas
            if ((pkg == "com.android.vending" || pkg == "com.android.chrome") &&
                now - lastAdTime < 20000L && backs < 3
            ) {
                backs++
                back()
                Logger.add("ad ke baad Play Store/Chrome khula, Back dabaya ($backs)")
            }
            return
        }

        val nodes = ArrayList<N>()
'''

new = '''        if (pkg != PKG) {
            wasAd = false

            // App Link 1 se khule Play Store page par Install detect karo.
            if (pkg == "com.android.vending") {
                val expectedPackage = Store.pendingInstallPackage(this)
                val pendingAt = Store.pendingInstallAt(this)
                val age = now - pendingAt

                if (expectedPackage.isNotEmpty() && pendingAt > 0L &&
                    age in 0L..30000L
                ) {
                    val playNodes = ArrayList<N>()
                    collect(root, playNodes, 0)

                    val install = playNodes.firstOrNull {
                        it.text.trim().equals("Install", ignoreCase = true) ||
                        it.desc.trim().equals("Install", ignoreCase = true)
                    }

                    if (install != null) {
                        Logger.add("Play Store Install found for App Link target: $expectedPackage")
                        clickNode(install)
                        Store.clearPendingInstall(this)
                    }
                    return
                }

                if (expectedPackage.isNotEmpty() && age > 30000L) {
                    Store.clearPendingInstall(this)
                    Logger.add("Play Store install session expired")
                }

                // Target app ke andar se Play Store khula ho to Back.
                if (lastTargetSeenAt > 0L &&
                    now - lastTargetSeenAt < 20000L
                ) {
                    lastTargetSeenAt = 0L
                    back()
                    Logger.add("Target app se Play Store khula, Back dabaya")
                    return
                }
            }

            // Existing ad ke baad Play Store/Chrome Back logic.
            if ((pkg == "com.android.vending" || pkg == "com.android.chrome") &&
                now - lastAdTime < 20000L && backs < 3
            ) {
                backs++
                back()
                Logger.add("ad ke baad Play Store/Chrome khula, Back dabaya ($backs)")
            }
            return
        }

        lastTargetSeenAt = now

        val nodes = ArrayList<N>()
'''

if q.count(old) != 1:
    raise SystemExit("QuizService main branch anchor mismatch. No source files changed.")

q = q.replace(old, new, 1)

# Write only after all checks have passed.
store.write_text(s)
activity.write_text(a)
service.write_text(q)

print("SUCCESS: Both Play Store behaviors patched.")
print(f"Backup: {backup}")
