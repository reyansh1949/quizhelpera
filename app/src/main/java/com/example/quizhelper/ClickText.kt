package com.example.quizhelper

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo

object ClickText {
    // ===== YAHAN APNI SETTING LIKHO =====
    const val PKG = "com.quiz.earn.money.game"   // kis app mein dabana hai (dump ki pehli line: package: ...)
    const val TEXT = "Skip to Google Play"         // TextView ka poora text, jaisa dump mein hai
    const val GAP_MS = 3000L             // ek tap ke baad itne millisecond ruko
    // =====================================
    private var last = 0L

    private fun find(n: AccessibilityNodeInfo, depth: Int): Rect? {
        val t = (n.text?.toString() ?: "").replace("\n", " ").trim()
        if (t == TEXT) {
            val r = Rect()
            n.getBoundsInScreen(r)
            if (r.width() > 0 && r.height() > 0) return r
        }
        if (depth > 40) return null
        for (i in 0 until n.childCount) {
            val c = n.getChild(i) ?: continue
            val r = find(c, depth + 1)
            if (r != null) return r
        }
        return null
    }

    fun step(svc: AccessibilityService, now: Long) {
        if (PKG == "com.package.name") return
        if (now - last < GAP_MS) return
        val roots = ArrayList<AccessibilityNodeInfo>()
        try {
            for (w in svc.windows) {
                val r = w.root
                if (r != null) roots.add(r)
            }
        } catch (e: Exception) {
        }
        if (roots.isEmpty()) {
            val r = svc.rootInActiveWindow
            if (r != null) roots.add(r)
        }
        for (root in roots) {
            if (root.packageName?.toString() != PKG) continue
            val b = find(root, 0) ?: continue
            last = now
            val p = Path()
            p.moveTo(b.centerX().toFloat(), b.centerY().toFloat())
            val g = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(p, 0L, 50L))
                .build()
            svc.dispatchGesture(g, null, null)
            Logger.add("ClickText: '" + TEXT + "' dabaya")
            return
        }
    }
}
