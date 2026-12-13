from pathlib import Path

root = Path.home() / "quizhelper"
files = {
    "service": root / "app/src/main/java/com/example/quizhelper/QuizService.kt",
    "activity": root / "app/src/main/java/com/example/quizhelper/MainActivity.kt",
    "store": root / "app/src/main/java/com/example/quizhelper/Store.kt",
}
for name, path in files.items():
    if not path.is_file():
        raise SystemExit(f"Missing {name} file: {path}")

src = {name: path.read_text(encoding="utf-8") for name, path in files.items()}

# Validate every anchor before writing anything.
checks = [
    ("service import", "import android.accessibilityservice.AccessibilityService" in src["service"]),
    ("service timer", "    private var lastStartOfferTap = 0L" in src["service"]),
    ("service node collection", "        collect(root, nodes, 0)\n\n        // Mega Offer" in src["service"]),
    ("activity developer button", "        col.addView(developerSettingsBtn)\n\n        val sv = ScrollView(this)" in src["activity"]),
    ("activity setContentView", "        setContentView(root)\n    }\n\n    override fun onResume()" in src["activity"]),
    ("store prefs", "    private fun p(c: Context) = c.getSharedPreferences(\"qh\", Context.MODE_PRIVATE)" in src["store"]),
]
failed = [name for name, ok in checks if not ok]
if failed:
    raise SystemExit("Patch stopped; source did not match expected version: " + ", ".join(failed))

# Store: persist App Link 1 using the existing qh preferences.
s = src["store"]
s = s.replace(
    '    private fun p(c: Context) = c.getSharedPreferences("qh", Context.MODE_PRIVATE)\n',
    '    private fun p(c: Context) = c.getSharedPreferences("qh", Context.MODE_PRIVATE)\n\n'
    '    fun appLink(c: Context): String = p(c).getString("appLink1", "") ?: ""\n'
    '    fun setAppLink(c: Context, v: String) { p(c).edit().putString("appLink1", v).apply() }\n',
    1,
)
src["store"] = s

# MainActivity: add URL field + Save, and open the saved URL after the service launches QuizHelper.
a = src["activity"]
a = a.replace(
    '        col.addView(developerSettingsBtn)\n\n        val sv = ScrollView(this)',
    '''        col.addView(developerSettingsBtn)

        val appLinkTitle = label("App Link 1")
        col.addView(appLinkTitle)

        val appLinkRow = LinearLayout(this)
        appLinkRow.orientation = LinearLayout.HORIZONTAL

        val appLinkInput = EditText(this)
        appLinkInput.hint = "Paste URL here"
        appLinkInput.setSingleLine(true)
        appLinkInput.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        appLinkInput.setText(Store.appLink(this))
        appLinkRow.addView(
            appLinkInput,
            LinearLayout.LayoutParams(0, dp(52), 1f)
        )

        val saveAppLinkBtn = Button(this)
        saveAppLinkBtn.text = "Save"
        saveAppLinkBtn.setOnClickListener {
            val value = appLinkInput.text.toString().trim()
            if (value.isEmpty()) {
                Toast.makeText(this, "App Link 1 khali hai", Toast.LENGTH_SHORT).show()
            } else {
                Store.setAppLink(this, value)
                Toast.makeText(this, "App Link 1 saved", Toast.LENGTH_SHORT).show()
            }
        }
        appLinkRow.addView(
            saveAppLinkBtn,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(52))
        )
        col.addView(appLinkRow)

        val sv = ScrollView(this)''',
    1,
)
a = a.replace(
    '        setContentView(root)\n    }\n\n    override fun onResume()',
    '''        setContentView(root)
        openSavedLinkIfRequested(intent)
    }

    private fun openSavedLinkIfRequested(source: Intent?) {
        if (source?.getBooleanExtra("AUTO_OPEN_APP_LINK_1", false) != true) return
        source.removeExtra("AUTO_OPEN_APP_LINK_1")

        handler.postDelayed({
            val saved = Store.appLink(this).trim()
            if (saved.isEmpty()) {
                Toast.makeText(this, "Pehle App Link 1 save karo", Toast.LENGTH_LONG).show()
                return@postDelayed
            }

            val target = if (saved.contains("://")) saved else "https://$saved"
            try {
                startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(target)))
            } catch (e: Exception) {
                Toast.makeText(this, "Link open nahi hua: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }, 700L)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openSavedLinkIfRequested(intent)
    }

    override fun onResume()''',
    1,
)
src["activity"] = a

# QuizService: detect Go Back without clicking it; switch to QuizHelper and pass the auto-open request.
q = src["service"]
q = q.replace(
    'import android.accessibilityservice.AccessibilityService\n',
    'import android.accessibilityservice.AccessibilityService\nimport android.content.Intent\n',
    1,
)
q = q.replace(
    '    private var lastStartOfferTap = 0L\n',
    '    private var lastStartOfferTap = 0L\n    private var lastGoBackLaunch = 0L\n',
    1,
)
q = q.replace(
    '        collect(root, nodes, 0)\n\n        // Mega Offer',
    '''        collect(root, nodes, 0)

        // Go Back sirf detect karna hai; button par click/tap bilkul nahi karna.
        val goBackButton = nodes.firstOrNull {
            it.text.trim().equals("Go Back", ignoreCase = true) ||
            it.desc.trim().equals("Go Back", ignoreCase = true)
        }
        if (goBackButton != null && now - lastGoBackLaunch >= 5000L) {
            lastGoBackLaunch = now
            val launch = packageManager.getLaunchIntentForPackage(packageName)
            if (launch != null) {
                launch.putExtra("AUTO_OPEN_APP_LINK_1", true)
                launch.addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
                Logger.add("Go Back detect hua; button ko tap kiye bina QuizHelper open kar rahe hain")
                startActivity(launch)
            } else {
                Logger.add("QuizHelper launch intent nahi mila")
            }
            return
        }

        // Mega Offer''',
    1,
)
src["service"] = q

# Create a timestamped full-project backup before changing the source files.
import datetime, tarfile
stamp = datetime.datetime.now().strftime("%Y%m%d_%H%M%S")
backup = Path.home() / f"quizhelper_before_app_link_{stamp}.tar.gz"
with tarfile.open(backup, "w:gz") as tar:
    tar.add(root, arcname="quizhelper")

for name, path in files.items():
    path.write_text(src[name], encoding="utf-8")

print("SUCCESS: App Link 1 UI + Go Back detection patch applied.")
print(f"Backup: {backup}")
print("Go Back is only detected; no click/tap action is issued on that button.")
