package com.example.service

import android.accessibilityservice.AccessibilityService
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.util.AppErrorLog
import com.example.util.ErrorSeverity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MfthAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isServiceBound.value = true
        AppErrorLog.record(
            "AccessibilityService",
            "Service d'accessibilité connecté (mode léger).",
            severity = ErrorSeverity.INFO,
        )
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg.isBlank() || pkg == packageName || isNoisePackage(pkg)) return

        val rawTitle = event.text.firstOrNull()?.toString()
            ?: event.contentDescription?.toString()
            ?: event.className?.toString()?.substringAfterLast('.')
        val normalizedTitle = rawTitle?.trim()?.take(48)?.takeIf { it.isNotEmpty() }

        // Évite toute allocation/émission superflue si la fenêtre active n'a pas changé
        if (_currentForegroundPackage.value != pkg) {
            _currentForegroundPackage.value = pkg
        }
        if (normalizedTitle != null && _currentWindowTitle.value != normalizedTitle) {
            _currentWindowTitle.value = normalizedTitle
        }
    }

    private fun isNoisePackage(pkg: String): Boolean {
        return pkg == "com.android.systemui" ||
            pkg.contains("inputmethod", ignoreCase = true) ||
            pkg.contains("honeyboard", ignoreCase = true) ||
            pkg.contains("gboard", ignoreCase = true)
    }

    override fun onInterrupt() {
        AppErrorLog.record(
            "AccessibilityService",
            "Service d'accessibilité interrompu par le système.",
            severity = ErrorSeverity.WARNING,
        )
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        _isServiceBound.value = false
        super.onDestroy()
    }

    companion object {
        private const val MAX_TRAVERSAL_DEPTH = 10
        private const val MAX_TRAVERSAL_NODES = 120

        @Volatile
        private var instance: MfthAccessibilityService? = null

        private val _isServiceBound = MutableStateFlow(false)
        val isServiceBound: StateFlow<Boolean> = _isServiceBound.asStateFlow()

        private val _currentForegroundPackage = MutableStateFlow<String?>(null)
        val currentForegroundPackage: StateFlow<String?> = _currentForegroundPackage.asStateFlow()

        private val _currentWindowTitle = MutableStateFlow<String?>(null)
        val currentWindowTitle: StateFlow<String?> = _currentWindowTitle.asStateFlow()

        fun isConnected(): Boolean = instance != null

        fun performRecents(): Boolean {
            val s = instance ?: return false
            return runCatching { s.performGlobalAction(GLOBAL_ACTION_RECENTS) }.getOrDefault(false)
        }

        fun performBack(): Boolean {
            val s = instance ?: return false
            return runCatching { s.performGlobalAction(GLOBAL_ACTION_BACK) }.getOrDefault(false)
        }

        fun performHome(): Boolean {
            val s = instance ?: return false
            return runCatching { s.performGlobalAction(GLOBAL_ACTION_HOME) }.getOrDefault(false)
        }

        fun performNotifications(): Boolean {
            val s = instance ?: return false
            return runCatching { s.performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS) }.getOrDefault(false)
        }

        fun injectTextIntoFocusedInput(text: String): Boolean {
            val s = instance ?: return false
            val root = runCatching { s.rootInActiveWindow }.getOrNull() ?: return false
            var targetNode: AccessibilityNodeInfo? = null
            var visitedCount = 0
            return try {
                targetNode = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                if (targetNode == null) {
                    val counter = IntArray(1)
                    targetNode = findFocusedOrEditableNode(
                        node = root,
                        depth = 0,
                        visited = counter,
                    )
                    visitedCount = counter[0]
                }

                if (targetNode == null) return false

                var done = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    val arguments = Bundle().apply {
                        putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
                    }
                    done = targetNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, arguments)
                }
                if (!done) {
                    done = targetNode.performAction(AccessibilityNodeInfo.ACTION_PASTE)
                }
                done
            } catch (e: Exception) {
                AppErrorLog.record(
                    "AccessibilityService",
                    "Erreur lors de l'injection du texte (nœuds parcourus : $visitedCount)",
                    e,
                )
                false
            } finally {
                // Protège contre le double recycle lorsque targetNode == root
                if (targetNode != null && targetNode !== root) {
                    recycleSafely(targetNode)
                }
                recycleSafely(root)
            }
        }

        private fun findFocusedOrEditableNode(
            node: AccessibilityNodeInfo?,
            depth: Int,
            visited: IntArray,
        ): AccessibilityNodeInfo? {
            if (node == null || depth > MAX_TRAVERSAL_DEPTH || visited[0] >= MAX_TRAVERSAL_NODES) {
                return null
            }
            visited[0]++

            if (node.isEditable && node.isFocused) return node

            var firstEditable: AccessibilityNodeInfo? = null
            val childCount = node.childCount.coerceAtMost(32)
            for (i in 0 until childCount) {
                if (visited[0] >= MAX_TRAVERSAL_NODES) break
                val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
                val match = findFocusedOrEditableNode(child, depth + 1, visited)
                if (match == null) {
                    recycleSafely(child)
                    continue
                }
                if (match !== child) {
                    recycleSafely(child)
                }
                if (match.isFocused) {
                    if (firstEditable != null && firstEditable !== match) {
                        recycleSafely(firstEditable)
                    }
                    return match
                }
                if (firstEditable == null) {
                    firstEditable = match
                } else if (match !== firstEditable) {
                    recycleSafely(match)
                }
            }
            return firstEditable ?: if (node.isEditable) node else null
        }

        private fun recycleSafely(node: AccessibilityNodeInfo?) {
            if (node == null || Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
            @Suppress("DEPRECATION")
            runCatching { node.recycle() }
        }
    }
}
