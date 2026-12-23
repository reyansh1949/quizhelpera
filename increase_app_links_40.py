from pathlib import Path
import shutil
import sys

base = Path("app/src/main/java/com/example/quizhelper")

changes = {
    "Store.kt": [
        ("coerceIn(1, 21)", "coerceIn(1, 41)", 2),
        ("coerceAtMost(21)", "coerceAtMost(41)", 1),
        ("for (index in 1..20)", "for (index in 1..40)", 1),
    ],
    "MainActivity.kt": [
        ("App Link 1 se 20 tak", "App Link 1 se 40 tak", 1),
        ("for (index in 1..20)", "for (index in 1..40)", 1),
        ("linkIndex !in 1..20", "linkIndex !in 1..40", 1),
        ("all 20 links processed", "all 40 links processed", 1),
        ("All 20 App Links complete.", "All 40 App Links complete.", 1),
    ]
}

for filename, replacements in changes.items():
    path = base / filename
    original = path.read_text(encoding="utf-8")
    updated = original

    for old, new, expected in replacements:
        count = updated.count(old)
        if count != expected:
            print(f"FAILED: {filename}: {old!r}, found {count}, expected {expected}")
            sys.exit(1)
        updated = updated.replace(old, new)

    shutil.copy2(path, str(path) + ".before_40")
    path.write_text(updated, encoding="utf-8")
    print("UPDATED:", filename)

print("SUCCESS: App Link sequence limit is now 40.")
