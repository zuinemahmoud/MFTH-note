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
            "Service d'accessibilité connecté avec succès.",
            severity = ErrorSeverity.INFO,
        )
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                val pkg = event.packageName?.toString()
                if (!pkg.isNullOrBlank() && pkg != packageName && !pkg.contains("inputmethod")) {
                    _currentForegroundPackage.value = pkg
                    val rawTitle = event.text.firstOrNull()?.toString()
                        ?: event.contentDescription?.toString()
                        ?: event.className?.toString()?.substringAfterLast('.')
                    _currentWindowTitle.value = rawTitle?.take(48)
                }
            }
        }
    }

    override fun onInterrupt() {
        AppErrorLog.record(
            "AccessibilityService",
            "Service d'accessibilité interrompu par le système.",
            severity = ErrorSeverity.WARNING,
        )
    }

    override fun onDestroy() {
        if (instance == this) instance = null
        _isServiceBound.value = false
        super.onDestroy()
    }

    companion object {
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
            val root = s.rootInActiveWindow ?: return false
            var targetNode: AccessibilityNodeInfo? = null
            return try {
                targetNode = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                    ?: findFocusedOrEditableNode(root)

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
                AppErrorLog.record("AccessibilityService", "Erreur lors de l'injection du texte", e)
                false
            } finally {
                @Suppress("DEPRECATION")
                targetNode?.recycle()
                @Suppress("DEPRECATION")
                root.recycle()
            }
        }

        private fun findFocusedOrEditableNode(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
            if (node == null) return null
            if (node.isEditable && node.isFocused) return node
            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                val match = findFocusedOrEditableNode(child)
                if (match != null) {
                    if (match != child) {
                        @Suppress("DEPRECATION")
                        child.recycle()
                    }
                    return match
                }
                @Suppress("DEPRECATION")
                child.recycle()
            }
            if (node.isEditable) return node
            return null
        }
    }
}
