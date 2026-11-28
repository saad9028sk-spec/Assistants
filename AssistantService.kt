package com.mera.assistant

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import org.json.JSONObject

class AssistantService : AccessibilityService() {
    companion object {
        @Volatile var instance: AssistantService? = null
    }

    override fun onServiceConnected() { instance = this }
    override fun onUnbind(intent: Intent?): Boolean { instance = null; return super.onUnbind(intent) }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    fun screenText(): String {
        val root = rootInActiveWindow ?: return "(screen empty)"
        val sb = StringBuilder()
        dump(root, sb)
        return sb.toString().take(6000)
    }

    private fun dump(n: AccessibilityNodeInfo, sb: StringBuilder) {
        val t = (n.text ?: n.contentDescription)?.toString()
        if (!t.isNullOrBlank() || n.isClickable || n.isEditable || n.isScrollable) {
            sb.append("- ").append(t ?: "")
            if (n.isClickable) sb.append(" [tap]")
            if (n.isEditable) sb.append(" [input]")
            if (n.isScrollable) sb.append(" [scroll]")
            sb.append("\n")
        }
        for (i in 0 until n.childCount) n.getChild(i)?.let { dump(it, sb) }
    }

    fun perform(a: JSONObject): String {
        return try {
            when (a.optString("action")) {
                "open_app" -> openApp(a.optString("app"))
                "tap" -> tap(a.optString("text"))
                "type" -> typeText(a.optString("text"))
                "enter" -> pressEnter()
                "scroll" -> scroll(a.optString("dir", "down"))
                "back" -> global(GLOBAL_ACTION_BACK)
                "home" -> global(GLOBAL_ACTION_HOME)
                "recents" -> global(GLOBAL_ACTION_RECENTS)
                "notifications" -> global(GLOBAL_ACTION_NOTIFICATIONS)
                "quick_settings" -> global(GLOBAL_ACTION_QUICK_SETTINGS)
                "volume" -> volume(a.optString("dir", "up"))
                "wait" -> "ok"
                else -> "unknown action"
            }
        } catch (e: Exception) {
            "error: " + e.message
        }
    }

    private fun global(id: Int) = if (performGlobalAction(id)) "ok" else "failed"

    private fun openApp(name: String): String {
        val pm = packageManager
        val match = pm.getInstalledApplications(0).firstOrNull {
            pm.getLaunchIntentForPackage(it.packageName) != null &&
                pm.getApplicationLabel(it).toString().contains(name, ignoreCase = true)
        } ?: return "app not found: $name"
        val i = pm.getLaunchIntentForPackage(match.packageName)!!
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(i)
        return "opened " + pm.getApplicationLabel(match)
    }

    private fun tap(text: String): String {
        val root = rootInActiveWindow ?: return "no screen"
        var n: AccessibilityNodeInfo? = root.findAccessibilityNodeInfosByText(text).firstOrNull()
            ?: return "not found: $text"
        while (n != null && !n.isClickable) n = n.parent
        return if (n != null && n.performAction(AccessibilityNodeInfo.ACTION_CLICK)) "tapped" else "tap failed"
    }

    private fun inputNode(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.let { return it }
        fun find(n: AccessibilityNodeInfo): AccessibilityNodeInfo? {
            if (n.isEditable) return n
            for (i in 0 until n.childCount) n.getChild(i)?.let { c -> find(c)?.let { return it } }
            return null
        }
        return find(root)
    }

    private fun typeText(text: String): String {
        val root = rootInActiveWindow ?: return "no screen"
        val n = inputNode(root) ?: return "no input field"
        val b = Bundle()
        b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        return if (n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b)) "typed" else "type failed"
    }

    private fun pressEnter(): String {
        if (Build.VERSION.SDK_INT < 30) return "enter not supported on this Android"
        val n = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return "no focused field"
        return if (n.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)) "ok" else "enter failed"
    }

    private fun scroll(dir: String): String {
        val root = rootInActiveWindow ?: return "no screen"
        fun find(n: AccessibilityNodeInfo): AccessibilityNodeInfo? {
            if (n.isScrollable) return n
            for (i in 0 until n.childCount) n.getChild(i)?.let { c -> find(c)?.let { return it } }
            return null
        }
        val s = find(root) ?: return "nothing scrollable"
        val act = if (dir == "up") AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD else AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        return if (s.performAction(act)) "scrolled" else "scroll failed"
    }

    private fun volume(dir: String): String {
        val am = getSystemService(AUDIO_SERVICE) as AudioManager
        am.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            if (dir == "down") AudioManager.ADJUST_LOWER else AudioManager.ADJUST_RAISE,
            AudioManager.FLAG_SHOW_UI
        )
        return "ok"
    }
}
