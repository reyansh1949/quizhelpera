from pathlib import Path
from datetime import datetime
import shutil

service = Path("app/src/main/java/com/example/quizhelper/QuizService.kt")
manifest = Path("app/src/main/AndroidManifest.xml")

s = service.read_text()
m = manifest.read_text()

anchor1 = "    private var lastTargetSeenAt = 0L\n"
if anchor1 not in s:
    raise SystemExit("ERROR: Service variable anchor missing")

anchor2 = '''        if (pkg != PKG) {
            wasAd = false
'''
if anchor2 not in s:
    raise SystemExit("ERROR: Tick anchor missing")

anchor3 = '<manifest xmlns:android="http://schemas.android.com/apk/res/android">\n'
if anchor3 not in m:
    raise SystemExit("ERROR: Manifest anchor missing")

if "lastVivoOpenAt" in s or "com.vivo.appstore" in s:
    raise SystemExit("ERROR: Vivo automation already exists; no changes made")

backup = Path.home() / "quizhelper_backups" / (
    "before_vivo_open_" + datetime.now().strftime("%Y%m%d_%H%M%S")
)
backup.mkdir(parents=True)
shutil.copy2(service, backup / service.name)
shutil.copy2(manifest, backup / manifest.name)

s = s.replace(
    anchor1,
    anchor1 + "    private var lastVivoOpenAt = 0L\n",
    1
)

code = '''        if (pkg == "com.vivo.appstore" &&
            now - lastVivoOpenAt >= 600000L
        ) {
            val vivoNodes = ArrayList<N>()
            collect(root, vivoNodes, 0)

            val openButton = vivoNodes.firstOrNull {
                it.cls.endsWith("Button") &&
                it.desc.trim().equals("Open", ignoreCase = true) &&
                it.r.left == 562 &&
                it.r.top == 543 &&
                it.r.right == 1008 &&
                it.r.bottom == 681
            }

            if (openButton != null) {
                lastVivoOpenAt = now
                clickNode(openButton)
                Logger.add("Vivo App Store Open button tapped")

                handler.postDelayed({
                    try {
                        val launchIntent =
                            packageManager.getLaunchIntentForPackage(PKG)

                        if (launchIntent != null) {
                            launchIntent.addFlags(
                                Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP
                            )
                            startActivity(launchIntent)
                            Logger.add("2.2 minutes complete: target app launched")
                        } else {
                            Logger.add("Target app launch intent nahi mila")
                        }
                    } catch (e: Exception) {
                        Logger.add("Target app launch error: " + e.message)
                    }
                }, 132000L)

                return
            }
        }

'''

s = s.replace(anchor2, anchor2 + code, 1)

queries = '''<queries>
    <package android:name="com.quiz.earn.money.game" />
</queries>

'''

m = m.replace(anchor3, anchor3 + queries, 1)

service.write_text(s)
manifest.write_text(m)

print("SUCCESS: Vivo Open + 132-second target launch added.")
print("Backup:", backup)
