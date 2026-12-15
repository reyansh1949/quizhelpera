from pathlib import Path
from datetime import datetime
import shutil
import subprocess
import sys

ROOT = Path.cwd()

# Galat repository mein changes hone se bachao.
try:
    remote = subprocess.check_output(
        ["git", "remote", "get-url", "origin"],
        text=True
    ).strip()
except Exception:
    sys.exit("ERROR: Git repository/origin nahi mila.")

if "quizhelpera" not in remote.lower():
    sys.exit(
        "ERROR: Origin quizhelpera nahi hai.\n"
        f"Current origin: {remote}\n"
        "Koi file change nahi hui."
    )

main_path = ROOT / "app/src/main/java/com/example/quizhelper/MainActivity.kt"
store_path = ROOT / "app/src/main/java/com/example/quizhelper/Store.kt"

for path in (main_path, store_path):
    if not path.exists():
        sys.exit(f"ERROR: File nahi mili: {path}")

main = main_path.read_text()
store = store_path.read_text()

old_start = '        col.addView(label("Special Features"))'
old_end = '        val sv = ScrollView(this)'

start = main.find(old_start)
end = main.find(old_end, start)

if start < 0 or end < 0:
    sys.exit("ERROR: MainActivity ka purana App Link UI nahi mila.")

old_store = '''    fun appLink(c: Context): String = p(c).getString("appLink1", "") ?: ""
    fun setAppLink(c: Context, v: String) { p(c).edit().putString("appLink1", v).apply() }'''

if old_store not in store:
    sys.exit("ERROR: Store.kt ka original appLink code nahi mila.")

new_ui = '''        col.addView(label("Special Features"))

        // App Link 1 se 20 tak
        for (index in 1..20) {
            col.addView(label("App Link $index"))

            val appLinkRow = LinearLayout(this)
            appLinkRow.orientation = LinearLayout.HORIZONTAL

            val appLinkInput = EditText(this)
            appLinkInput.hint = "Paste URL here"
            appLinkInput.setSingleLine(true)
            appLinkInput.inputType =
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            appLinkInput.setText(Store.appLink(this, index))

            appLinkRow.addView(
                appLinkInput,
                LinearLayout.LayoutParams(0, dp(52), 1f)
            )

            val saveButton = Button(this)
            saveButton.text = "Save"

            appLinkRow.addView(
                saveButton,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    dp(52)
                )
            )

            col.addView(appLinkRow)

            val nameInput = EditText(this)
            nameInput.hint = "App Name"
            nameInput.setSingleLine(true)
            nameInput.inputType =
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            nameInput.setText(Store.appName(this, index))

            col.addView(
                nameInput,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(52)
                )
            )

            saveButton.setOnClickListener {
                val url = appLinkInput.text.toString().trim()
                val name = nameInput.text.toString().trim()

                if (url.isEmpty() && name.isEmpty()) {
                    Toast.makeText(
                        this,
                        "App Link aur App Name dono khali hain",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    Store.setAppLink(this, index, url)
                    Store.setAppName(this, index, name)

                    Toast.makeText(
                        this,
                        "App Link $index saved",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }

'''

new_main = main[:start] + new_ui + main[end:]

new_store = '''    // Purane App Link 1 methods compatibility ke liye rakhe gaye hain.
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
    }'''

new_store_content = store.replace(old_store, new_store, 1)

# Backup before modifying either file.
backup = Path.home() / "quizhelpera_backups" / (
    "before_20_app_links_" + datetime.now().strftime("%Y%m%d_%H%M%S")
)
backup.mkdir(parents=True, exist_ok=False)

shutil.copy2(main_path, backup / "MainActivity.kt")
shutil.copy2(store_path, backup / "Store.kt")

try:
    main_path.write_text(new_main)
    store_path.write_text(new_store_content)
except Exception:
    shutil.copy2(backup / "MainActivity.kt", main_path)
    shutil.copy2(backup / "Store.kt", store_path)
    sys.exit("ERROR: Changes failed. Original files restored.")

print("SUCCESS: App Link 1-20 added.")
print("SUCCESS: App Name field added.")
print("SUCCESS: Separate Save buttons added.")
print("SUCCESS: Old App Link 1 compatibility preserved.")
print("QuizService.kt: NOT CHANGED")
print("Backup:", backup)
