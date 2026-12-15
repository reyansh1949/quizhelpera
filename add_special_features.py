from pathlib import Path
from datetime import datetime
import shutil

file = Path("app/src/main/java/com/example/quizhelper/MainActivity.kt")

src = file.read_text()

old = '''        val appLinkTitle = label("App Link 1")
        col.addView(appLinkTitle)'''

new = '''        col.addView(label("Special Features"))

        val appLinkTitle = label("App Link 1")
        col.addView(appLinkTitle)'''

if 'col.addView(label("Special Features"))' in src:
    print("Special Features heading already exists.")
    raise SystemExit(0)

if old not in src:
    print("ERROR: App Link 1 section not found. No changes made.")
    raise SystemExit(1)

backup = Path.home() / "quizhelpera_backups" / (
    "MainActivity_" + datetime.now().strftime("%Y%m%d_%H%M%S") + ".kt"
)
backup.parent.mkdir(parents=True, exist_ok=True)
shutil.copy2(file, backup)

file.write_text(src.replace(old, new, 1))

print("SUCCESS: Special Features heading added.")
print("Backup:", backup)
