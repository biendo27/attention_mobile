package dev.attention

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.KeyguardManager
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.PowerManager
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

internal fun endsContinuation(source: CharSequence, self: String, keyboards: Set<String>, type: Int?): Boolean {
    if (type != null) return type == AccessibilityWindowInfo.TYPE_APPLICATION
    return !source.contentEquals(self) && !source.contentEquals("android") &&
        !source.contentEquals("com.android.systemui") && keyboards.none { it.contentEquals(source) }
}

class Protection : AccessibilityService(), SharedPreferences.OnSharedPreferenceChangeListener {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var nextBudgetCheck = 0L
    private val handler = Handler(Looper.getMainLooper())
    private val manager by lazy { getSystemService(WindowManager::class.java) }
    private var selected = emptySet<String>()
    private var target: String? = null
    private var windowId = -1
    private var continued = false
    private var overlay: View? = null
    private var shown: Decision = Decision.ALLOW
    private var filtered = false
    private var connected = false
    private var keyboards = emptySet<String>()
    private val refresh = Runnable { reconcile() }

    override fun onServiceConnected() {
        connected = true
        prefs.registerOnSharedPreferenceChangeListener(this)
        configure()
    }

    override fun onSharedPreferenceChanged(prefs: SharedPreferences, key: String?) {
        if (connected && key == "snapshot") configure()
    }

    private fun configure() {
        val state = state()
        selected = state.protectedIds() - excludedApps()
        subscribe(state)
        reconcile()
    }

    private fun subscribe(state: AttentionState) {
        serviceInfo = serviceInfo.apply {
            // During one-time continuation, observe transitions without collecting content events.
            // Keep native filtering on the selected window via the existing periodic check.
            val watchingExit = continued && target?.let { it in selected } == true
            packageNames = if (watchingExit) emptyArray() else selected.ifEmpty { setOf(packageName) }.toTypedArray()
            notificationTimeout = if (watchingExit) 0L else 120L
            eventTypes = if (selected.isEmpty()) 0 else AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            flags = if (selected.isEmpty()) 0 else AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            if (state.nativeFilter && selected.any { it in supported }) {
                if (!watchingExit) eventTypes = eventTypes or AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
                flags = flags or AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (!connected || event.windowId < 0 || event.packageName == null) return
        val app = selected.firstOrNull { it.contentEquals(event.packageName) }
        if (app == null) {
            if (!continued || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
                event.windowId == windowId) return
            // A switch away and back can finish before this queued event arrives.
            // Honor the transition even if the intermediate window has already disappeared.
            val type = windows.firstOrNull { it.id == event.windowId }?.type
            if (endsContinuation(event.packageName, packageName, keyboards, type)) reset()
            return
        }
        if (app != target) {
            reset()
            target = app
        }
        windowId = event.windowId
        reconcile()
    }

    private fun foreground(): Boolean {
        if (!getSystemService(PowerManager::class.java).isInteractive ||
            getSystemService(KeyguardManager::class.java).isKeyguardLocked) return false
        // Do not cover other apps in split screen, the notification shade or system dialogs.
        val current = windows
        val visible = current.filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
        val app = visible.singleOrNull() ?: return false
        return app.id == windowId && app.isActive && app.isFocused
    }

    private fun reconcile() {
        handler.removeCallbacks(refresh)
        val app = target ?: return
        if (!connected || app !in selected || !granted(Access.PROTECTION) || !foreground()) {
            reset()
            return
        }
        val at = now()
        val state = state().tick(at)
        if (state.usage && app in state.apps[Group.BUDGET].orEmpty() &&
            SystemClock.elapsedRealtime() >= nextBudgetCheck) {
            nextBudgetCheck = SystemClock.elapsedRealtime() + 30_000
            scope.launch { checkBudget() }
        }
        val decision = state.decision(app, at, true)
        val filter = decision != Decision.BLOCK && state.nativeFilter && app in supported &&
            app in state.protectedIds() && app !in state.passes && isFeed(app)
        val action = when {
            filter -> Decision.BLOCK
            decision == Decision.PROMPT && continued -> Decision.ALLOW
            else -> decision
        }
        if (action != shown || filter != filtered) {
            hide()
            if (action != Decision.ALLOW) show(app, state, action, filter)
        }
        // Re-evaluate time-based rules even when the underlying screen stays perfectly still.
        handler.postDelayed(refresh, if (overlay == null) 1_000 else 300)
    }

    private fun isFeed(app: String): Boolean {
        // Resolve only the selected window, even if another app just took focus.
        val root = windows.firstOrNull { it.id == windowId && it.isActive && it.isFocused }?.root
            ?: return false
        if (root.windowId != windowId || root.packageName?.toString() != app) return false
        val visible = mutableSetOf<String>()
        val tabs = mutableSetOf<String>()
        val pending = ArrayDeque<AccessibilityNodeInfo>()
        pending.add(root)
        var count = 0
        while (pending.isNotEmpty()) {
            val node = pending.removeFirst()
            if (++count > 180 || node.childCount > 100 || node.isEditable) return false
            if (node.isVisibleToUser) {
                val id = node.viewIdResourceName
                if (id != null && id.startsWith("$app:id/")) {
                    visible.add(id.substringAfter('/'))
                    if (node.isSelected) tabs.add(id.substringAfter('/'))
                }
            }
            for (i in 0 until node.childCount) node.getChild(i)?.let(pending::add)
        }
        return feed(app, visible, tabs)
    }

    private fun show(app: String, state: AttentionState, action: Decision, filter: Boolean) {
        val view = prompt(state, action, filter, leave = {
            if (foreground()) performGlobalAction(GLOBAL_ACTION_HOME)
            reset()
        }, proceed = {
            if (foreground() && app == target) {
                if (action == Decision.BLOCK) change { it.pass(app, now()) }
                else {
                    keyboards = getSystemService(InputMethodManager::class.java)
                        .enabledInputMethodList.map { it.packageName }.toSet()
                    continued = true
                    subscribe(this@Protection.state())
                }
            }
            reconcile()
        })
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_SECURE,
            PixelFormat.OPAQUE
        )
        try {
            manager.addView(view, params)
            overlay = view
            shown = action
            filtered = filter
        } catch (_: WindowManager.BadTokenException) {
            reset()
        } catch (_: SecurityException) {
            reset()
        }
    }

    private fun hide() {
        overlay?.let {
            try {
                manager.removeViewImmediate(it)
            } catch (_: IllegalArgumentException) {
                // Android already removed the service's window during unbind.
            }
        }
        overlay = null
        shown = Decision.ALLOW
        filtered = false
    }

    private fun reset() {
        handler.removeCallbacks(refresh)
        target = null
        windowId = -1
        if (continued) {
            continued = false
            keyboards = emptySet()
            if (connected) subscribe(this@Protection.state())
        }
        hide()
    }

    override fun onInterrupt() = reset()

    private fun disconnect() {
        connected = false
        prefs.unregisterOnSharedPreferenceChangeListener(this)
        reset()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        disconnect()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        disconnect()
        scope.cancel()
        super.onDestroy()
    }
}
