package com.example.quizhelper

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class QuizService : AccessibilityService() {
    private var megaScreenScrolled = false
    private var superScreenScrolled = false
    private var myOffersAddedBack = false
    private var myOffersBackInProgress = false
    private var myOffersBackCount = 0
    private var myOffersBackRunnable: Runnable? = null

    class N(
        val cls: String,
        val text: String,
        val desc: String,
        val r: Rect,
        val clickable: Boolean,
        val node: AccessibilityNodeInfo
    )

    companion object {
        const val PKG = "com.quiz.earn.money.game"
        const val CAPTCHA_APP_PKG = "com.earn.money.online.cash.earning"
        const val GUARD_MS = 5000L      // same sawal par dobara tap se pehle
        const val CGUARD_MS = 2000L     // Collect button dobara dabane se pehle
        const val AD_WAIT_MS = 0L    // ad dikhne ke kitni der baad Close try kare
        
        const val AD_MAX = 90
        val AD_LABELS = setOf(
            "close", "close ad", "skip", "skip all", "skip ad", "skip ads", "skip video",
            "x", "×", "✕", "✖", "छोड़ें", "बंद करें"
        )
    }

    private val handler = Handler(Looper.getMainLooper())
    private val loop = object : Runnable {
        override fun run() {
            try {
                tick()
            } catch (e: Exception) {
                Logger.add("error: " + e.message)
            }
            handler.postDelayed(this, 300)
        }
    }

    private var lastClass = ""
    private var lastQ = ""
    private var lastNumber = ""
    private var lastNumberTap = 0L
    private var lastTap = 0L
    private var lastCollect = 0L
    private var collectNoAdAt = 0L
    private var collectNoAdAdSeen = false
    private var noAdRecentStage = 0
    private var noAdSwipeCompletedAt = 0L
    private var noAdSwipeMissingCount = 0
    private var noAdSwipeRetryCount = 0
    private var noAdLastSwipeAttemptAt = 0L
    private var appCardAfterSwipeStage = 0
    private var appCardAfterSwipeAt = 0L
    private var lastMegaOfferTap = 0L
    private var lastMegaClaimTap = 0L
    private var megaOfferMissingLogged = false
    private var lastStartOfferTap = 0L
    private var lastGoBackLaunch = 0L
    private var goBackActionPending = false
    private var splitGoBackHandled = false
    private var switchExitBackHandled = false
    private var lastVivoBackAt = 0L
    private var adSeen = 0L
    private var adTries = 0
    private var lastAdTry = 0L
    private var lastAdTime = 0L
    private var lastTargetSeenAt = 0L
    private var vivoFourWindowHoldUntil = 0L
    private var vivoFourWindowHoldStarted = false
    private var recentAppTapPending = false
    private var recentAppTapDeadline = 0L
    private var lastFirstAppRetryAt = 0L

    // HOME_TEXT_REPEAT_PATCH
    private var homeTextLastTap = 0L
    private var homeTextScenario = ""

    private var backs = 0
    private var adBackRunnable: Runnable? = null
    private var wasAd = false
    private var answersRaw = "\u0000"
    private var answers: Map<String, String> = HashMap()
    private var debugSaved = false
    private var blockLogged = false
    private var apprLogged = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        Logger.init(applicationContext)
        handler.removeCallbacks(loop)
        handler.post(loop)
        Logger.add("service chalu")
    }

    override fun onDestroy() {
        handler.removeCallbacks(loop)
        myOffersBackRunnable?.let { handler.removeCallbacks(it) }
        myOffersBackRunnable = null
        myOffersBackInProgress = false
        super.onDestroy()
    }

    override fun onInterrupt() {}

    private fun isIgnoredIcon(n: N): Boolean {
        val d = (n.desc + " " + n.text).lowercase()
        return d.contains("mute") || d.contains("sound") || d.contains("volume") || d.contains("ad choices")
    }

    private fun nearIgnored(n: N, ig: List<N>): Boolean {
        for (g in ig) {
            if (n.r.contains(g.r.centerX(), g.r.centerY()) || g.r.contains(n.r.centerX(), n.r.centerY())) return true
        }
        return false
    }

    private fun cornerDist(n: N, w: Int): Double {
        val dl = Math.hypot(n.r.centerX().toDouble(), n.r.centerY().toDouble())
        val dr = Math.hypot((w - n.r.centerX()).toDouble(), n.r.centerY().toDouble())
        return Math.min(dl, dr)
    }

    private fun isAdClass(c: String): Boolean {
        val s = c.lowercase()
        return s.contains("adactivity") || s.contains(".ads.") || s.contains("vungle") ||
            s.contains("inmobi") || s.contains("applovin") || s.contains("unity3d") ||
            s.contains("mbridge") || s.contains("mintegral") || s.contains("ironsource") ||
            s.contains("chartboost") || s.contains("adcolony") || s.contains("startapp") ||
            s.contains("pangle") || s.contains("bytedance") || s.contains("fyber") ||
            s.contains("audiencenetwork")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            (event.packageName?.toString() == PKG || event.packageName?.toString() == "com.earn.money.online.cash.earning")
        ) {
            lastClass = event.className?.toString() ?: ""
        }
    }

    // ---------- screen padhna ----------
    private fun collect(node: AccessibilityNodeInfo, out: MutableList<N>, depth: Int) {
        val r = Rect()
        node.getBoundsInScreen(r)
        out.add(
            N(
                node.className?.toString() ?: "",
                (node.text?.toString() ?: "").replace("\n", " "),
                (node.contentDescription?.toString() ?: "").replace("\n", " "),
                r,
                node.isClickable,
                node
            )
        )
        if (depth > 40) return
        for (i in 0 until node.childCount) {
            val c = node.getChild(i) ?: continue
            collect(c, out, depth + 1)
        }
    }

    // ---------- tap ----------
    private fun tapXY(x: Int, y: Int): Boolean {
        val p = Path()
        p.moveTo(x.toFloat(), y.toFloat())
        val g = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(p, 0L, 50L))
            .build()
        return dispatchGesture(g, null, null)
    }

    private fun clickNode(n: N) {
        if (n.clickable && n.node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return
        tapXY(n.r.centerX(), n.r.centerY())
    }

    private fun startMyOffersBackSequence() {
        myOffersBackRunnable?.let { handler.removeCallbacks(it) }
        myOffersBackInProgress = true
        myOffersBackCount = 0

        val task = object : Runnable {
            override fun run() {
                if (!myOffersBackInProgress) {
                    myOffersBackRunnable = null
                    return
                }

                back()
                myOffersBackCount++
                Logger.add("My Offers Back ${myOffersBackCount}/5")

                if (myOffersBackCount < 5) {
                    handler.postDelayed(this, 2000L)
                } else {
                    myOffersBackInProgress = false
                    myOffersBackRunnable = null
                    Logger.add("My Offers: 5 Back presses completed")
                }
            }
        }

        myOffersBackRunnable = task
        handler.post(task)
    }

    private fun back(): Boolean {
        return performGlobalAction(GLOBAL_ACTION_BACK)
    }

    private fun hasGoBackInPackage(packageId: String): Boolean {
        if (packageId.isEmpty()) return false

        for (window in getWindows()) {
            val windowRoot = window.root ?: continue
            if (windowRoot.packageName?.toString() != packageId) continue

            val windowNodes = ArrayList<N>()
            collect(windowRoot, windowNodes, 0)

            if (windowNodes.any {
                it.text.trim().equals("Go Back", ignoreCase = true) ||
                it.desc.trim().equals("Go Back", ignoreCase = true)
            }) return true
        }

        val activeRoot = rootInActiveWindow ?: return false
        if (activeRoot.packageName?.toString() != packageId) return false

        val activeNodes = ArrayList<N>()
        collect(activeRoot, activeNodes, 0)
        return activeNodes.any {
            it.text.trim().equals("Go Back", ignoreCase = true) ||
            it.desc.trim().equals("Go Back", ignoreCase = true)
        }
    }


    // BACK_ON_REFERRAL_MISSIONS_PATCH
    private var referralMissionsBackHandled = false
    private var lastReferralMissionsBackAttempt = 0L

    private fun handleReferralMissionsBack(
        selectedRoot: AccessibilityNodeInfo? = null
    ): Boolean {
        val targetPackages = setOf(PKG)
        // Back only when every exact text in a screen group is present.
        val requiredTextGroups = mutableListOf(
            listOf(
                "Invite Friends & Earn",
                "Get 300 coins when your friend makes their first withdrawal!"
            ),
            listOf(
                "Daily Login Reward",
                "Claim your daily bonus!"
            ),
            listOf(
                "Compete for daily & weekly bonus coins"
            ),
            listOf("your quiz n’ earn account is linked"),
            listOf("your quiz n' earn account is linked")
        )

        val nodes = ArrayList<N>()
        var targetWindowFound = false

        if (Store.multiWindow(this)) {
            val root = selectedRoot
            if (root != null && root.packageName?.toString() == PKG) {
                targetWindowFound = true
                collect(root, nodes, 0)
            }
        } else {
            for (window in getWindows()) {
                val windowRoot = window.root ?: continue
                val packageId = windowRoot.packageName?.toString() ?: continue
                if (packageId !in targetPackages) continue

                targetWindowFound = true
                collect(windowRoot, nodes, 0)
            }

            if (!targetWindowFound) {
                val root = rootInActiveWindow
                val packageId = root?.packageName?.toString() ?: ""
                if (root != null && packageId in targetPackages) {
                    targetWindowFound = true
                    collect(root, nodes, 0)
                }
            }
        }

        if (!targetWindowFound) {
            referralMissionsBackHandled = false
            lastReferralMissionsBackAttempt = 0L
            return false
        }

        val exactTexts = nodes.flatMap { node ->
            listOf(node.text.toString().trim(), node.desc.toString().trim())
        }.filter { it.isNotEmpty() }.toSet()

        // Every text in at least one complete group must match exactly.
        val matched = requiredTextGroups.any { group ->
            group.all { required -> required in exactTexts }
        }

        if (!matched) {
            referralMissionsBackHandled = false
            lastReferralMissionsBackAttempt = 0L
            return false
        }

        if (referralMissionsBackHandled) return false

        val now = SystemClock.elapsedRealtime()
        if (now - lastReferralMissionsBackAttempt < 1200L) return false
        lastReferralMissionsBackAttempt = now

        if (back()) {
            referralMissionsBackHandled = true
            Logger.add("Referral/Missions detected; system Back action dispatched")
            return true
        }

        Logger.add("Referral/Missions detected; system Back action failed, will retry")
        return false
    }

    private fun swipeRecentAppCard(card: Rect): Boolean {
        val left = card.left.coerceAtLeast(0)
        val right = card.right.coerceAtMost(resources.displayMetrics.widthPixels)
        val top = card.top.coerceAtLeast(0)
        val bottom = card.bottom.coerceAtMost(resources.displayMetrics.heightPixels)

        if (right - left < 300 || bottom - top < 700) return false

        val x = (left + right) / 2f
        val startY = (bottom - 140).coerceAtLeast(top + 500).toFloat()
        val endY = (top + 250).coerceAtMost(bottom - 500).toFloat()
        if (startY <= endY) return false

        val path = Path().apply {
            moveTo(x, startY)
            lineTo(x, endY)
        }

        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 450L))
            .build()

        return dispatchGesture(
            gesture,
            object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    noAdSwipeCompletedAt = SystemClock.uptimeMillis()
                    noAdSwipeMissingCount = 0
                    noAdRecentStage = 2
                    Logger.add("Recent Apps: target app card swipe completed")
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    noAdSwipeCompletedAt = 0L
                    noAdRecentStage = 1
                    Logger.add("Recent Apps: app card swipe cancelled; waiting for retry")
                }
            },
            null
        )
    }

    @Suppress("DEPRECATION")
    private fun isHomeLauncherVisible(): Boolean {
        val homeIntent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_HOME)
        val homePackage = packageManager.resolveActivity(
            homeIntent, 0
        )?.activityInfo?.packageName ?: "com.android.launcher3"

        return getWindows().any {
            it.root?.packageName?.toString() == homePackage
        } || rootInActiveWindow?.packageName?.toString() == homePackage
    }

    private fun handleAppCardAfterSwipe(): Boolean {
        when (appCardAfterSwipeStage) {
            0 -> return false

            // Wait for Home after the Recent Apps card has disappeared.
            1 -> {
                if (!isHomeLauncherVisible()) return true

                if (tapXY(143, 292)) {
                    appCardAfterSwipeStage = 2
                    Logger.add("App Card flow: Home (143,292) tapped for Captcha Earn")
                } else {
                    Logger.add("App Card flow: Captcha Earn Home tap dispatch failed")
                }
                return true
            }

            // Wait until Captcha Earn is actually foreground.
            2 -> {
                val foreground = rootInActiveWindow
                    ?.packageName?.toString() ?: ""
                if (foreground != CAPTCHA_APP_PKG) return true

                val w = resources.displayMetrics.widthPixels.toFloat()
                val h = resources.displayMetrics.heightPixels.toFloat()

                val gesture = GestureDescription.Builder()
                    .addStroke(
                        GestureDescription.StrokeDescription(
                            Path().apply {
                                moveTo(w * 0.20f, h * 0.84f)
                                lineTo(w * 0.20f, h * 0.16f)
                            }, 0L, 420L
                        )
                    )
                    .addStroke(
                        GestureDescription.StrokeDescription(
                            Path().apply {
                                moveTo(w * 0.50f, h * 0.84f)
                                lineTo(w * 0.50f, h * 0.16f)
                            }, 0L, 420L
                        )
                    )
                    .addStroke(
                        GestureDescription.StrokeDescription(
                            Path().apply {
                                moveTo(w * 0.80f, h * 0.84f)
                                lineTo(w * 0.80f, h * 0.16f)
                            }, 0L, 420L
                        )
                    )
                    .build()

                // Stage 3 means the gesture is in flight; don't dispatch duplicates.
                appCardAfterSwipeStage = 3
                val dispatched = dispatchGesture(
                    gesture,
                    object : GestureResultCallback() {
                        override fun onCompleted(
                            gestureDescription: GestureDescription?
                        ) {
                            appCardAfterSwipeAt =
                                SystemClock.uptimeMillis() + 2000L
                            appCardAfterSwipeStage = 4
                            Logger.add("App Card flow: three simultaneous swipes completed; waiting 2 seconds")
                        }

                        override fun onCancelled(
                            gestureDescription: GestureDescription?
                        ) {
                            appCardAfterSwipeStage = 2
                            Logger.add("App Card flow: three-swipe gesture cancelled; retrying")
                        }
                    },
                    null
                )

                if (!dispatched) {
                    appCardAfterSwipeStage = 2
                    Logger.add("App Card flow: three-swipe dispatch failed; retrying")
                } else {
                    Logger.add("App Card flow: three simultaneous upward swipes dispatched")
                }
                return true
            }

            // Wait 2 seconds after callback, then detect Home Launcher.
            3 -> return true

            4 -> {
                if (SystemClock.uptimeMillis() < appCardAfterSwipeAt) return true
                if (!isHomeLauncherVisible()) return true

                if (tapXY(341, 292)) {
                    appCardAfterSwipeStage = 5
                    Logger.add("App Card flow: Home (341,292) tapped for Quiz & Earn")
                } else {
                    Logger.add("App Card flow: Quiz & Earn Home tap dispatch failed")
                }
                return true
            }

            // Finish only after Quiz & Earn reaches foreground.
            5 -> {
                val foreground = rootInActiveWindow
                    ?.packageName?.toString() ?: ""
                if (foreground == PKG) {
                    Logger.add("App Card flow: Quiz & Earn foreground verified; sequence complete")
                    appCardAfterSwipeStage = 0
                    appCardAfterSwipeAt = 0L
                }
                return true
            }

            else -> {
                appCardAfterSwipeStage = 0
                appCardAfterSwipeAt = 0L
                return true
            }
        }
    }

    private fun handleNoAdRecentAppsFlow(): Boolean {
        if (noAdRecentStage == 0) return false
        val windows = getWindows()
        val title = "Ⅱ·Captcha Earn/Ⅱ·Quiz & Earn"
        var card: Rect? = null
        for (window in windows) {
            val root = window.root ?: continue
            val nodes = ArrayList<N>()
            collect(root, nodes, 0)
            val titleNode = nodes.firstOrNull {
                it.cls.endsWith("TextView") && it.text.trim() == title
            } ?: continue
            var ancestor = titleNode.node.parent
            while (ancestor != null) {
                val bounds = Rect()
                ancestor.getBoundsInScreen(bounds)
                if (ancestor.className?.toString()?.endsWith("FrameLayout") == true &&
                    bounds.width() >= 500 && bounds.height() >= 1000
                ) {
                    card = bounds
                    break
                }
                ancestor = ancestor.parent
            }
            if (card != null) break
        }
        when (noAdRecentStage) {
            1 -> {
                val uptime = SystemClock.uptimeMillis()
                if (card != null && uptime - noAdLastSwipeAttemptAt >= 1000L) {
                    noAdLastSwipeAttemptAt = uptime
                    if (swipeRecentAppCard(card!!)) {
                        noAdRecentStage = 2
                        Logger.add("No-ad fallback: exact Recent Apps card swipe dispatched")
                    } else {
                        Logger.add("No-ad fallback: Recent Apps card swipe dispatch failed")
                    }
                }
                return true
            }
            2 -> {
                val age = SystemClock.uptimeMillis() - noAdSwipeCompletedAt
                if (noAdSwipeCompletedAt > 0L && card == null && age >= 700L) {
                    noAdSwipeMissingCount++
                    if (noAdSwipeMissingCount >= 2) {
                        noAdRecentStage = 0
                        noAdSwipeCompletedAt = 0L
                        noAdSwipeMissingCount = 0
                        noAdSwipeRetryCount = 0
                        if (appCardAfterSwipeStage == 0) {
                            appCardAfterSwipeStage = 1
                            appCardAfterSwipeAt = 0L
                            Logger.add("No-ad fallback: card disappearance confirmed twice; Home-to-app flow started")
                        }
                    }
                } else if (noAdSwipeCompletedAt > 0L && card != null && age >= 1800L) {
                    noAdSwipeMissingCount = 0
                    if (noAdSwipeRetryCount < 2) {
                        noAdSwipeRetryCount++
                        noAdRecentStage = 1
                        noAdSwipeCompletedAt = 0L
                        Logger.add("No-ad fallback: card remains; swipe retry " + noAdSwipeRetryCount + "/2")
                    } else {
                        noAdRecentStage = 0
                        noAdSwipeCompletedAt = 0L
                        noAdSwipeRetryCount = 0
                        Logger.add("No-ad fallback: card remained after two retries; stopped")
                    }
                } else {
                    noAdSwipeMissingCount = 0
                }
                return true
            }
        }
        return true
    }

    // ---------- main loop ----------
    private fun tick() {

        val dAt = Store.dumpAt(this)
        if (dAt > 0L && System.currentTimeMillis() >= dAt) {
            Store.setDumpAt(this, 0L)
            val rootOnlyDump = Store.rootDump(this)
            Store.setRootDump(this, false)
            val sb = StringBuilder()
            var total = 0
            val accessibleWindows = if (rootOnlyDump) emptyList() else getWindows()

            if (accessibleWindows.isNotEmpty()) {
                for ((windowIndex, window) in accessibleWindows.withIndex()) {
                    val rt = window.root ?: continue
                    val nodes = ArrayList<N>()
                    collect(rt, nodes, 0)

                    sb.append("===== WINDOW ").append(windowIndex + 1)
                        .append(" | package: ").append(rt.packageName)
                        .append(" | title: ").append(window.title ?: "")
                        .append(" | type: ").append(window.type)
                        .append(" | active: ").append(window.isActive)
                        .append(" | focused: ").append(window.isFocused)
                        .append(" =====\n")

                    var count = 0
                    for (n in nodes) {
                        if (count >= 250) break
                        if (n.r.height() < 20 && n.text.isEmpty() && n.desc.isEmpty()) continue

                        val cls = n.cls.substringAfterLast('.')
                        var line = "[${n.r.left},${n.r.top}][${n.r.right},${n.r.bottom}] | $cls | text=${n.text} | desc=${n.desc} | click=${n.clickable}"
                        if (line.length > 160) line = line.substring(0, 160)

                        sb.append(line).append("\n")
                        count++
                    }
                    total += count
                }
            } else {
                val rt = rootInActiveWindow
                if (rt != null) {
                    val nodes = ArrayList<N>()
                    collect(rt, nodes, 0)

                    sb.append("===== ACTIVE WINDOW | package: ")
                        .append(rt.packageName)
                        .append(" | window: ").append(lastClass)
                        .append(" =====\n")

                    for (n in nodes) {
                        if (total >= 250) break
                        if (n.r.height() < 20 && n.text.isEmpty() && n.desc.isEmpty()) continue

                        val cls = n.cls.substringAfterLast('.')
                        var line = "[${n.r.left},${n.r.top}][${n.r.right},${n.r.bottom}] | $cls | text=${n.text} | desc=${n.desc} | click=${n.clickable}"
                        if (line.length > 160) line = line.substring(0, 160)

                        sb.append(line).append("\n")
                        total++
                    }
                }
            }

            if (sb.isNotEmpty()) {
                Store.setScreen(this, sb.toString())
                Logger.add("multi-window screen dump saved ($total elements, ${accessibleWindows.size} windows)")
            }
        }
        // Window numbering matches Screen Dump: unfiltered getWindows() order.
        val multiWindowEnabled = Store.multiWindow(this)
        val selectedMultiWindowRoot = if (multiWindowEnabled) {
            val selectedWindow = getWindows().getOrNull(
                Store.multiWindowWindow(this) - 1
            )
            val selectedRoot = selectedWindow?.root
            selectedRoot?.takeIf {
                it.packageName?.toString() == PKG
            }
        } else {
            null
        }

        // Referral/Missions detector runs even when Block or automation is ON.
        // In Multi-Window mode it only inspects the selected target window.
        if (handleReferralMissionsBack(selectedMultiWindowRoot)) return

        if (!Store.enabled(this)) return
        Update.check(this, 300000L)
        if (Update.blocked(this)) {
            if (!blockLogged) {
                blockLogged = true
                Logger.add("You need to update your application - naya APK install karo")
            }
            return
        }
        Approval.check(this, if (Approval.allowed(this)) 300000L else 1000L)
        if (!Approval.allowed(this)) {
            if (!apprLogged) {
                apprLogged = true
                Logger.add("Device is not Approved - Get Approval from Admin")
            }
            return
        }
        apprLogged = false

        val now = SystemClock.elapsedRealtime()

        // My Offers confirmation: scan all accessible windows before other automation returns.
        val myOffersAddedMessages = listOf(
            "Your app has been added to My Offers. Complete milestones to earn more coins!",
            "Verification Successful!",
            "App added to your offers. Complete milestones to earn more!"
        )

        val myOffersAddedEarly = if (multiWindowEnabled) {
            val selectedRoot = selectedMultiWindowRoot
            if (selectedRoot == null) {
                false
            } else {
                val windowNodes = ArrayList<N>()
                collect(selectedRoot, windowNodes, 0)
                windowNodes.any { node ->
                    myOffersAddedMessages.any { message ->
                        node.text.contains(message, ignoreCase = true) ||
                        node.desc.contains(message, ignoreCase = true)
                    }
                }
            }
        } else {
            getWindows().any { window ->
                val windowRoot = window.root ?: return@any false
                val windowNodes = ArrayList<N>()
                collect(windowRoot, windowNodes, 0)
                windowNodes.any { node ->
                    myOffersAddedMessages.any { message ->
                        node.text.contains(message, ignoreCase = true) ||
                        node.desc.contains(message, ignoreCase = true)
                    }
                }
            }
        }

        if (myOffersAddedEarly) {
            if (!myOffersAddedBack) {
                myOffersAddedBack = true
                val completedIndex = Store.nextAppLinkIndex(this)
                Store.advanceAppLinkIndex(this)
                Logger.add("My Offers confirmation detected for App Link $completedIndex; next link: ${Store.nextAppLinkIndex(this)}")
                Logger.add("My Offers: starting 5 Back presses")
                startMyOffersBackSequence()
            }
            return
        }

        if (myOffersBackInProgress) return
        myOffersAddedBack = false


        // VIVO_SWITCH_EXIT_BACK_PATCH
        val switchExitWindows = getWindows()

        val requiredPackages = setOf(
            "com.vivo.card",
            "com.vivo.upslide",
            "com.android.systemui",
            "com.android.vending"
        )
        val currentPackages = switchExitWindows.mapNotNull {
            it.root?.packageName?.toString()
        }.toSet()

        val playStoreWindow = switchExitWindows.firstOrNull {
            it.root?.packageName?.toString() == "com.android.vending"
        }

        val exactFourWindowState =
            switchExitWindows.size == 4 &&
            currentPackages == requiredPackages &&
            playStoreWindow != null &&
            playStoreWindow.isActive &&
            playStoreWindow.isFocused

        if (exactFourWindowState) {
            if (!vivoFourWindowHoldStarted) {
                vivoFourWindowHoldStarted = true
                vivoFourWindowHoldUntil = now + 10000L
                Logger.add("Exact Vivo 4-window state; Play Store Back held for 10s")
            }
        } else {
            vivoFourWindowHoldStarted = false
            vivoFourWindowHoldUntil = 0L
        }

        val switchExitPopup = switchExitWindows.any { window ->
            val root = window.root ?: return@any false
            if (root.packageName?.toString() != "com.android.systemui") {
                false
            } else {
                val nodes = ArrayList<N>()
                collect(root, nodes, 0)

                val hasSwitchApps = nodes.any {
                    it.cls.endsWith("TextView") &&
                    it.text.trim().equals("Switch apps", ignoreCase = true) &&
                    it.r.left == 463 && it.r.top == 1323 &&
                    it.r.right == 744 && it.r.bottom == 1426
                }

                val hasExitApp = nodes.any {
                    it.cls.endsWith("TextView") &&
                    it.text.trim().equals("Exit app", ignoreCase = true) &&
                    it.r.left == 463 && it.r.top == 1480 &&
                    it.r.right == 744 && it.r.bottom == 1535
                }

                hasSwitchApps && hasExitApp
            }
        }

        val quizGameWindowFocused = switchExitWindows.any { window ->
            window.root?.packageName?.toString() == PKG &&
            window.isActive && window.isFocused
        }

        if (switchExitPopup && quizGameWindowFocused) {
            if (!switchExitBackHandled) {
                switchExitBackHandled = true
                Logger.add("Switch/Exit exact bounds; Quiz game focused; no Back action")
            }
        } else {
            switchExitBackHandled = false
        }

        // Separate no-ad fallback; existing Switch apps + Exit app logic is unchanged.
        if (collectNoAdAt > 0L && !collectNoAdAdSeen &&
            now - collectNoAdAt >= 10000L &&
            noAdRecentStage == 0 && appCardAfterSwipeStage == 0
        ) {
            if (performGlobalAction(GLOBAL_ACTION_RECENTS)) {
                noAdRecentStage = 1
                noAdSwipeRetryCount = 0
                noAdSwipeCompletedAt = 0L
                noAdSwipeMissingCount = 0
                Logger.add("Collect Gem: 10 seconds tak ad nahi mila; Recent Apps opened")
            } else {
                Logger.add("Collect Gem no-ad fallback: Recent Apps action failed")
            }
            collectNoAdAt = 0L
        }
        if (handleAppCardAfterSwipe()) return
        if (handleNoAdRecentAppsFlow()) return

        if (goBackActionPending) return


        // Recent Apps mein target TextView ko dhoondhkar ek baar tap karo.
        if (recentAppTapPending) {
            if (now >= recentAppTapDeadline) {
                recentAppTapPending = false
                recentAppTapDeadline = 0L
                Logger.add("Recent Apps: target TextView nahi mila; timeout")
            } else {
                var targetTextView: N? = null

                for (window in getWindows()) {
                    val windowRoot = window.root ?: continue
                    val windowNodes = ArrayList<N>()
                    collect(windowRoot, windowNodes, 0)

                    targetTextView = windowNodes.firstOrNull {
                        it.cls.endsWith("TextView") &&
                        it.text.trim().equals(
                            "Captcha Earn/Quiz & Earn",
                            ignoreCase = true
                        )
                    }

                    if (targetTextView != null) break
                }

                if (targetTextView != null) {
                    clickNode(targetTextView)
                    recentAppTapPending = false
                    recentAppTapDeadline = 0L
                    return
                }
            }
        }

        // PACKAGE_ADDED broadcast miss ho jaye to expected App Link package poll karo.
        val expectedInstall = Store.firstInstallExpectedPackage(this)
        if (expectedInstall.isNotEmpty() && Store.isFirstInstallTracking(this)) {
            try {
                packageManager.getApplicationInfo(expectedInstall, 0)

                if (Store.captureFirstTrackedInstall(this, expectedInstall)) {
                    Store.queueFirstInstalledAppLaunch(this, expectedInstall)
                    Logger.add("FIRST APP INSTALLED | Package: $expectedInstall | Detected by package polling")
                    Logger.add("Newly installed app queued for automatic launch")
                }
            } catch (_: android.content.pm.PackageManager.NameNotFoundException) {
                // App abhi install nahi hui; next service tick mein dobara check hoga.
            } catch (e: Exception) {
                Logger.add("Install polling error for $expectedInstall: " + e.message)
            }
        }

        // First detected app ko automatically open karo.
        val pendingApp = Store.pendingFirstInstalledApp(this)
        if (pendingApp.isNotEmpty()) {
            Store.clearPendingFirstInstalledApp(this)

            try {
                val appIntent = packageManager.getLaunchIntentForPackage(pendingApp)

                if (appIntent != null) {
                    appIntent.addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                    )

                    startActivity(appIntent)
                    Store.setActiveFirstInstalledApp(this, pendingApp)
                    Store.setTargetGameLaunchAt(
                        this,
                        SystemClock.elapsedRealtime() + 132000L
                    )
                    Logger.add("First installed app opened: $pendingApp")
                    Logger.add("Target game will launch after 2.2 minutes")
                } else {
                    Logger.add("Installed app has no launch activity: $pendingApp")
                }
            } catch (e: Exception) {
                Logger.add("Installed app launch error: " + e.message)
            }
            return
        }

        // 2.2 minutes after opening the newly installed app, launch target game.
        val targetLaunchAt = Store.targetGameLaunchAt(this)

        // 2.2 minutes ke dauran latest installed app foreground mein rakho.
        if (targetLaunchAt > 0L && now < targetLaunchAt) {
            val firstApp = Store.activeFirstInstalledApp(this)
            val foregroundPkg = rootInActiveWindow?.packageName?.toString() ?: ""

            if (firstApp.isNotEmpty() &&
                foregroundPkg != firstApp &&
                now - lastFirstAppRetryAt >= 1500L
            ) {
                lastFirstAppRetryAt = now
                try {
                    val retryIntent = packageManager.getLaunchIntentForPackage(firstApp)
                    if (retryIntent != null) {
                        retryIntent.addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                        )
                        startActivity(retryIntent)
                        Logger.add("First installed app foreground se hati; dobara open ki: $firstApp")
                    } else {
                        Logger.add("First installed app launch intent nahi mila: $firstApp")
                    }
                } catch (e: Exception) {
                    Logger.add("First installed app retry error: " + e.message)
                }
            }
        }

        if (targetLaunchAt > 0L && now >= targetLaunchAt) {
            Store.clearTargetGameLaunchAt(this)

            Store.clearActiveFirstInstalledApp(this)

            if (Store.splitScreen(this)) {
                val recentsDone = performGlobalAction(GLOBAL_ACTION_RECENTS)

                if (recentsDone) {
                    recentAppTapPending = true
                    recentAppTapDeadline = now + 10000L
                    Logger.add("2.2 minutes complete: Recent Apps opened; target TextView search started")
                } else {
                    Logger.add("2.2 minutes complete: Recent Apps open nahi hua")
                }
                return
            } else {

                try {
                    val launchIntent = packageManager.getLaunchIntentForPackage(PKG)

                    if (launchIntent != null) {
                        launchIntent.addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                        )
                        startActivity(launchIntent)
                        Logger.add("2.2 minutes complete: target game launched; normal detection resumed")
                    } else {
                        Logger.add("Target game launch intent nahi mila")
                    }
                } catch (e: Exception) {
                    Logger.add("Target game launch error: " + e.message)
                }
                return
            }
        }

        // Prefer target earning-app window, even when another split-screen pane is focused.
        // Never process Telegram or dispatch gestures to its window.
        // Split Screen: dono alag apps ke Go Back detect karo.
        if (Store.splitScreen(this)) {
            val accessibleWindows = getWindows()

            val selectedWindowIndex = Store.multiWindowWindow(this) - 1

            val goBackPackages = accessibleWindows.mapIndexedNotNull { windowIndex, window ->
                val windowRoot = window.root ?: return@mapIndexedNotNull null
                val windowPackage = windowRoot.packageName?.toString() ?: return@mapIndexedNotNull null

                // Multi-Window ON: only the selected target-app window is eligible.
                if (multiWindowEnabled &&
                    windowPackage == PKG &&
                    windowIndex != selectedWindowIndex
                ) return@mapIndexedNotNull null

                val windowNodes = ArrayList<N>()
                collect(windowRoot, windowNodes, 0)

                val hasGoBack = windowNodes.any {
                    it.text.trim().equals("Go Back", ignoreCase = true) ||
                    it.desc.trim().equals("Go Back", ignoreCase = true)
                }

                if (hasGoBack) windowPackage else null
            }.distinct()

            val selectedTargetHasGoBack = !multiWindowEnabled ||
                (selectedMultiWindowRoot != null && PKG in goBackPackages)

            if (goBackPackages.size < 2) {
                splitGoBackHandled = false
            }

            if (selectedTargetHasGoBack &&
                goBackPackages.size >= 2 &&
                !splitGoBackHandled &&
                now - lastGoBackLaunch >= 5000L
            ) {
                splitGoBackHandled = true
                lastGoBackLaunch = now

                if (Store.block(this)) {
                    Logger.add("Block ON: split-screen Double Go Back action skipped; Home text detection continues")
                } else {
                    goBackActionPending = true
                Logger.add("Split Screen: Go Back detected; 3-second delay started")
                handler.postDelayed({
                    try {
                        if (!Store.block(this@QuizService)) {
                            Logger.add("Split Screen: 3-second wait complete; Home action")

                            handler.postDelayed({
                                try {
                                    val launch = packageManager.getLaunchIntentForPackage(packageName)
                                    if (launch != null) {
                                        launch.putExtra("AUTO_OPEN_NEXT_APP_LINK", true)
                                        launch.addFlags(
                                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                                        )
                                        startActivity(launch)
                                        Logger.add("Home ke baad QuizHelper open kiya")
                                    } else {
                                        Logger.add("QuizHelper launch intent nahi mila")
                                    }
                                } catch (e: Exception) {
                                    Logger.add("QuizHelper launch error: " + e.message)
                                } finally {
                                    goBackActionPending = false
                                }
                            }, 700L)
                        } else {
                            goBackActionPending = false
                            Logger.add("Block ON: delayed split-screen Go Back action skipped")
                        }
                    } catch (e: Exception) {
                        goBackActionPending = false
                        Logger.add("Delayed split-screen Go Back error: " + e.message)
                    }
                }, 3000L)
                }
                if (!Store.block(this)) return
            }
        } else {
            splitGoBackHandled = false
        }

        // Multi-Window ON: exact Screen Dump window only, with no fallback.
        // Multi-Window OFF: preserve the original single-window behavior.
        val root = if (multiWindowEnabled) {
            selectedMultiWindowRoot ?: return
        } else {
            val targetWindow = getWindows().firstOrNull {
                it.root?.packageName?.toString() == PKG
            }
            targetWindow?.root
                ?: rootInActiveWindow?.takeIf {
                    it.packageName?.toString() != "org.telegram.messenger"
                }
                ?: return
        }
        val pkg = root.packageName?.toString() ?: ""

        // Calculate coordinates relative to the target app window.
        val windowBounds = Rect()
        root.getBoundsInScreen(windowBounds)
        if (windowBounds.width() <= 0 || windowBounds.height() <= 0) return

        val windowLeft = windowBounds.left
        val windowTop = windowBounds.top
        val sw = windowBounds.width()
        val sh = windowBounds.height()
        val sc = minOf(sw / 1080f, sh / 2392f)
        ClickText.step(this, SystemClock.elapsedRealtime())
        val isSplitWindow = sw < 900 || sh < 1800

        val numberTopMin = if (isSplitWindow) 100f * sc else 400f
        val numberBottomMax = if (isSplitWindow) 1100f * sc else 900f
        val numberLeftMin = if (isSplitWindow) 20f * sc else 200f
        val numberRightMax = if (isSplitWindow) 900f * sc else 900f

        val questionTopMin = if (isSplitWindow) 100f * sc else 430f
        val questionTopMax = if (isSplitWindow) 900f * sc else 640f
        val questionLeftMax = if (isSplitWindow) 200f * sc else 200f

        // Vivo App Store foreground mein ho to Back repeat karo.
        if (pkg == "com.vivo.appstore") {
            if (now - lastVivoBackAt >= 500L) {
                lastVivoBackAt = now
                back()
                Logger.add("Vivo App Store foreground: Back pressed")
            }
            return
        }

        if (pkg != PKG && !(pkg == "com.earn.money.online.cash.earning" && isAdClass(lastClass))) {
            wasAd = false
            stopAdBackSequence()
            // App Link 1 se khule Play Store page par Install detect karo.
            if (pkg == "com.android.vending") {
                val expectedPackage = Store.pendingInstallPackage(this)
                val pendingAt = Store.pendingInstallAt(this)
                val age = now - pendingAt

                // App Link session mein purana target timestamp use na ho.
                if (expectedPackage.isNotEmpty()) {
                    lastTargetSeenAt = 0L
                }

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

                // Exact four-window state mein Play Store Back hold.
                if (now < vivoFourWindowHoldUntil) return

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
        collect(root, nodes, 0)

        // HOME_TEXT_REPEAT_PATCH: text-only paired screen detection.
        val homeScenarios = listOf(
            listOf("Report a Problem", "Let us know if something isn't working"),
            listOf("Your Balance", "Manage your earnings"),
            listOf("Events", "Giveaways"),
            listOf("Tasks", "My Submissions")
        )

        val visibleHomeScenario = homeScenarios.firstOrNull { pair ->
            pair.all { required ->
                nodes.any { n ->
                    n.text.trim().equals(required, ignoreCase = true) &&
                    (
                        n.cls.endsWith("TextView") ||
                        (required == "My Submissions" && n.cls.endsWith("Button") && n.clickable)
                    )
                }
            }
        }?.joinToString("|") ?: ""

        if (visibleHomeScenario.isEmpty()) {
            homeTextScenario = ""
            homeTextLastTap = 0L
        } else {
            if (homeTextScenario != visibleHomeScenario) {
                homeTextScenario = visibleHomeScenario
                homeTextLastTap = 0L
            }

            val homeButton = nodes.firstOrNull {
                it.cls.endsWith("Button") &&
                it.text.trim().equals("Home", ignoreCase = true) &&
                it.clickable
            }

            if (homeButton != null &&
                (homeTextLastTap == 0L || now - homeTextLastTap >= 2000L)
            ) {
                val x = homeButton.r.centerX()
                val y = homeButton.r.centerY()

                if (tapXY(x, y)) {
                    homeTextLastTap = now
                    Logger.add("Home text scenario: center gesture tap dispatched")
                } else {
                    Logger.add("Home text scenario: gesture dispatch failed")
                }
            }

        }




        // Go Back sirf detect karna hai; button par click/tap bilkul nahi karna.
        val goBackButton = if (Store.splitScreen(this)) null else nodes.firstOrNull {
            it.text.trim().equals("Go Back", ignoreCase = true) ||
            it.desc.trim().equals("Go Back", ignoreCase = true)
        }
        if (goBackButton != null &&
            now - lastGoBackLaunch >= 5000L
        ) {
            lastGoBackLaunch = now
            goBackActionPending = true
            Logger.add("Go Back detect hua; button ko tap kiye bina 3-second delay started")
            handler.postDelayed({
                try {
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
                } catch (e: Exception) {
                    Logger.add("Delayed Go Back launch error: " + e.message)
                } finally {
                    goBackActionPending = false
                }
            }, 3000L)
            return
        }

        // Mega Offer Claim Now - CaptchaHelper jaisa behavior
        val hasMegaOfferCard = nodes.any {
            it.text.trim().equals("MEGA OFFER", ignoreCase = true) ||
            it.desc.trim().equals("MEGA OFFER", ignoreCase = true)
        }

        val megaClaimNow = nodes.firstOrNull {
            it.text.trim().equals("Claim Now", ignoreCase = true) ||
            it.desc.trim().equals("Claim Now", ignoreCase = true)
        }

        if (hasMegaOfferCard && megaClaimNow != null &&
            now - lastMegaClaimTap >= 5000L
        ) {
            lastMegaClaimTap = now
            val x = megaClaimNow.r.centerX()
            val y = megaClaimNow.r.centerY()
            Logger.add("Mega Offer Claim Now tap: x=$x y=$y")
            tapXY(x, y)
            return
        }

        // Mega Offer aur Super Offer screens ki alag scroll detection
        val megaScreen = nodes.any {
            it.text.trim().equals("Mega Offer", ignoreCase = true)
        } && nodes.any {
            it.text.trim().equals("Mega Gems Collected", ignoreCase = true)
        }

        val superScreen = nodes.any {
            it.text.trim().equals("Super Offer", ignoreCase = true)
        } && nodes.any {
            it.text.trim().equals("Gems Collected!", ignoreCase = true)
        }

        if (megaScreen || superScreen) {
            val alreadyScrolled = if (megaScreen) megaScreenScrolled else superScreenScrolled

            if (!alreadyScrolled) {
                val w = resources.displayMetrics.widthPixels
                val h = resources.displayMetrics.heightPixels
                val path = Path().apply {
                    moveTo(w * 0.5f, h * 0.75f)
                    lineTo(w * 0.5f, h * 0.30f)
                }

                val gesture = GestureDescription.Builder()
                    .addStroke(
                        GestureDescription.StrokeDescription(path, 0L, 450L)
                    )
                    .build()

                if (dispatchGesture(gesture, null, null)) {
                    if (megaScreen) megaScreenScrolled = true
                    if (superScreen) superScreenScrolled = true
                    Logger.add("Offer screen: upward scroll dispatched")
                }
                return
            }
        } else {
            megaScreenScrolled = false
            superScreenScrolled = false
        }

        val targetText = "Go to Mega Offer"
        val megaOffer = nodes.firstOrNull {
            it.text.contains(targetText, ignoreCase = true) ||
            it.desc.contains(targetText, ignoreCase = true)
        }

        if (megaOffer != null && now - lastMegaOfferTap >= 2500L) {
            lastMegaOfferTap = now

            val x = megaOffer.r.centerX()
            val y = megaOffer.r.centerY()

            Logger.add("Mega Offer direct tap: x=$x y=$y")
            tapXY(x, y)
            return
        }

        val offerRelatedScreen = nodes.any {
            it.text.contains("offer", ignoreCase = true) ||
            it.desc.contains("offer", ignoreCase = true)
        }

        if (megaOffer != null) {
            megaOfferMissingLogged = false
        } else if (offerRelatedScreen && !megaOfferMissingLogged) {
            megaOfferMissingLogged = true
            Logger.add("Mega Offer not found in accessibility nodes")
        } else if (!offerRelatedScreen) {
            megaOfferMissingLogged = false
        }

        // Start Offer: visible button ko har 500ms par repeat tap karo
        val startOffer = nodes.firstOrNull {
            it.cls.endsWith("Button") &&
            it.text.trim().equals("Start Offer", ignoreCase = true)
        }

        if (startOffer != null && now - lastStartOfferTap >= 500L) {
            lastStartOfferTap = now
            val x = startOffer.r.centerX()
            val y = startOffer.r.centerY()
            Logger.add("Start Offer repeat tap: x=$x y=$y")
            tapXY(x, y)
            return
        } else if (startOffer != null) {
            return
        }

        // Window size and scale were calculated above.
        // Collect Gem & Continue
        for (n in nodes) {
            if (n.cls.endsWith("Button") && n.text.startsWith("Collect Gem")) {
                lastClass = ""
                wasAd = false
                stopAdBackSequence()
                if (now - lastCollect >= CGUARD_MS) {
                    lastCollect = now
                    collectNoAdAt = now
                    collectNoAdAdSeen = false
                    tapXY(n.r.centerX(), n.r.centerY())
                    Logger.add("Collect Gem & Continue dabaya; 10-second no-ad timer started")
                }
                return
            }
        }

        // Number matching question (Accessibility text, no OCR)
        val numberNode = nodes.firstOrNull { n ->
            n.cls.endsWith("TextView") &&
            n.text.trim().matches(Regex("\\d{3,}")) &&
            (n.r.top - windowTop) >= numberTopMin &&
            (n.r.bottom - windowTop) <= numberBottomMax &&
            (n.r.left - windowLeft) >= numberLeftMin &&
            (n.r.right - windowLeft) <= numberRightMax &&
            n.r.width() >= 100 * sc &&
            n.r.height() >= 80 * sc
        }

        if (numberNode != null) {
            val target = numberNode.text.trim()
            val match = nodes.firstOrNull { n ->
                n.cls.endsWith("Button") &&
                n.clickable &&
                n.text.trim() == target
            }

            if (match != null) {
                if (target != lastNumber || now - lastNumberTap >= GUARD_MS) {
                    lastNumber = target
                    lastNumberTap = now
                    tapXY(match.r.centerX(), match.r.centerY())
                    Logger.add("number match: $target tap kiya")
                }
                return
            }
        }

        // Sawal + options
        var q = ""
        val opts = ArrayList<Opt>()
        val questionCandidates = ArrayList<N>()
        var firstOptionTop = Int.MAX_VALUE

        for (n in nodes) {
            if (n.cls.endsWith("Button")) {
                val t = n.text
                if (t.length >= 3 && t[0] in 'A'..'D' && t[1] == ' ') {
                    opts.add(Opt(t.substring(0, 1), t.substring(2), n.r.centerX(), n.r.centerY()))
                    if (n.r.top < firstOptionTop) {
                        firstOptionTop = n.r.top
                    }
                }
            } else if (n.cls.endsWith("TextView")) {
                if (n.text.isNotBlank() &&
                    (n.r.top - windowTop) >= questionTopMin &&
                    (n.r.top - windowTop) < questionTopMax &&
                    (n.r.left - windowLeft) < questionLeftMax
                ) {
                    questionCandidates.add(n)
                }
            }
        }

        // Heading jaise MATH ko chhodkar options se pehle wala sawal chuno.
        val questionNode = questionCandidates
            .filter { it.r.bottom < firstOptionTop }
            .maxByOrNull { it.r.top }

        q = questionNode?.text ?: ""
        if (q.isNotEmpty() && opts.isNotEmpty()) {
            lastClass = ""
            wasAd = false
            stopAdBackSequence()
            answerStep(q, opts, now)
            return
        }

        // Ad
        if (isAdClass(lastClass)) {
            lastAdTime = now
            adStep(nodes, now, sc, sw, sh)
        } else {
            wasAd = false
            stopAdBackSequence()
        }
    }

    private fun answerStep(q: String, opts: List<Opt>, now: Long) {
        if (q == lastQ && now - lastTap < GUARD_MS) return
        val raw = Store.answers(this)
        if (raw != answersRaw) {
            answersRaw = raw
            answers = Logic.parseAnswers(raw)
        }
        var ans: String? = answers[Logic.norm(q)]
        if (ans == null) ans = Logic.calc(q)
        if (ans == null) {
            Store.addUnknown(this, q)
            Logger.add("jawab nahi pata: $q")
            lastQ = q
            lastTap = now + 52000L
            return
        }
        val pick = Logic.pick(ans, opts)
        lastQ = q
        lastTap = now
        if (pick == null) {
            Logger.add("options mein jawab nahi mila: $q (jawab: $ans)")
            lastTap = now + 52000L
            return
        }
        tapXY(pick.cx, pick.cy)
        Logger.add("sawal: $q -> ${pick.letter} ($ans)")
    }

    private fun adStep(nodes: List<N>, now: Long, sc: Float, w: Int, h: Int) {
        val ox = nodes.firstOrNull()?.r?.left ?: 0
        val oy = nodes.firstOrNull()?.r?.top ?: 0
        for (n0 in nodes) n0.r.offset(-ox, -oy)
        try {
            adStepRun(nodes, now, w, h, ox, oy)
        } finally {
            for (n0 in nodes) n0.r.offset(ox, oy)
        }
    }

    // AD_BACK_90_SEQUENCE_PATCH
    private fun stopAdBackSequence() {
        adBackRunnable?.let { handler.removeCallbacks(it) }
        adBackRunnable = null
    }

    private fun startAdBackSequence() {
        if (adBackRunnable != null) return

        var count = 0
        val task = object : Runnable {
            override fun run() {
                if (!wasAd || !isAdClass(lastClass)) {
                    adBackRunnable = null
                    return
                }

                if (count >= 90) {
                    adBackRunnable = null
                    Logger.add("Ad fallback: 90 Back presses completed")
                    return
                }

                count++
                val success = back()
                Logger.add("Ad fallback Back $count/90: " +
                    if (success) "pressed" else "failed")

                if (count < 90 && wasAd && isAdClass(lastClass)) {
                    handler.postDelayed(this, 1000L)
                } else {
                    adBackRunnable = null
                    if (count >= 90) {
                        Logger.add("Ad fallback: 90 Back presses completed")
                    }
                }
            }
        }

        adBackRunnable = task
        handler.post(task)
    }

    private fun adStepRun(nodes: List<N>, now: Long, w: Int, h: Int, ox: Int, oy: Int) {
        val sc = Math.min(w, h) / 1080f
        if (!wasAd) {
            wasAd = true
            if (collectNoAdAt > 0L) {
                collectNoAdAdSeen = true
                collectNoAdAt = 0L
            }
            adSeen = now
            adTries = 0
            lastAdTry = 0L
            backs = 0
            debugSaved = false
            Logger.add("ad mila")
        }
        if (now - adSeen < AD_WAIT_MS) return

        if (adTries >= AD_MAX) return
        if (now - lastAdTry < 500L) return
        adTries++

        val ig = nodes.filter { isIgnoredIcon(it) }
        var label: N? = null
        var corner: N? = null
        for (n in nodes) {
            val bw = n.r.width()
            val bh = n.r.height()
            if (bw <= 0 || bh <= 0) continue
            if (n.r.right <= 0 || n.r.left >= w || n.r.bottom <= 0 || n.r.top >= h) continue
            if ((label == null || cornerDist(n, w) < cornerDist(label, w)) && n.r.centerY() < h / 2) {
                val t = n.text.trim().lowercase()
                val d = n.desc.trim().lowercase()
                if ((t.isNotEmpty() && AD_LABELS.contains(t)) || (d.isNotEmpty() && AD_LABELS.contains(d))) {
                    label = n
                }
            }
            if ((corner == null || cornerDist(n, w) < cornerDist(corner, w)) &&
                n.r.top < 400 * sc && !Regex("privacy|install|download|open|play|%3d|gclid").containsMatchIn((n.desc + n.text).lowercase()) && (n.desc + n.text).length <= 20 && !nearIgnored(n, ig) &&
                bw >= 40 * sc && bw <= 300 * sc && bh >= 40 * sc && bh <= 300 * sc &&
                (n.r.left < 0.324f * w || n.r.right > 0.676f * w)
            ) {
                corner = n
            }
        }
        val target = label ?: nodes.firstOrNull { lastClass.lowercase().contains("inmobi") && it.cls.endsWith("TextView") && it.text.isEmpty() && it.desc.isEmpty() && it.r.width() in (60 * sc).toInt()..(80 * sc).toInt() && it.r.height() in (60 * sc).toInt()..(80 * sc).toInt() && it.r.left in (30 * sc).toInt()..(60 * sc).toInt() && it.r.top in (90 * sc).toInt()..(140 * sc).toInt() } ?: corner ?: nodes.firstOrNull { it.desc.trim().lowercase() == "back" && it.r.width() >= 30 * sc && it.r.width() <= 300 * sc && it.r.height() >= 30 * sc && it.r.height() <= 300 * sc && it.r.left >= 0 && it.r.right <= w && it.r.top >= 0 && it.r.bottom <= h }
        if (target != null) {
            stopAdBackSequence()
            if (!isAdClass(lastClass)) return
            tapXY(target.r.centerX() + ox, target.r.centerY() + oy)
            lastAdTry = now
            val kind = if (label != null) "label" else "icon"
            Logger.add("ad: tap kiya ($adTries) ${target.r.centerX()},${target.r.centerY()} [$kind]")
            if (adTries == 6 && !debugSaved) {
                debugSaved = true
                saveDebug(nodes)
            }
        } else {
            Logger.add("ad: Close/Skip button nahi mila ($adTries)")
            startAdBackSequence()
            if (!debugSaved) {
                debugSaved = true
                saveDebug(nodes)
            }
        }
    }

    private fun saveDebug(nodes: List<N>) {
        val sb = StringBuilder()
        for (n in nodes) {
            val cls = n.cls.substringAfterLast('.')
            sb.append("[${n.r.left},${n.r.top}][${n.r.right},${n.r.bottom}] | $cls | text=${n.text} | desc=${n.desc}\n")
        }
        Store.setDebug(this, sb.toString())
    }
}
