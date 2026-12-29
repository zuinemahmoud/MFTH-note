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
        val previous = _currentForegroundPackage.value
        if (previous != pkg) {
            if (!previous.isNullOrBlank()) {
                _previousForegroundPackage.value = previous
            }
            _currentForegroundPackage.value = pkg
            val updatedRecents = buildList {
                add(pkg)
                _recentForegroundPackages.value.forEach { existing ->
                    if (existing != pkg && size < MAX_RECENT_WINDOWS) add(existing)
                }
            }
            _recentForegroundPackages.value = updatedRecents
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
        private const val MAX_RECENT_WINDOWS = 8

        @Volatile
        private var instance: MfthAccessibilityService? = null

        private val _isServiceBound = MutableStateFlow(false)
        val isServiceBound: StateFlow<Boolean> = _isServiceBound.asStateFlow()

        private val _currentForegroundPackage = MutableStateFlow<String?>(null)
        val currentForegroundPackage: StateFlow<String?> = _currentForegroundPackage.asStateFlow()

        private val _previousForegroundPackage = MutableStateFlow<String?>(null)
        val previousForegroundPackage: StateFlow<String?> = _previousForegroundPackage.asStateFlow()

        private val _recentForegroundPackages = MutableStateFlow<List<String>>(emptyList())
        val recentForegroundPackages: StateFlow<List<String>> = _recentForegroundPackages.asStateFlow()

        private val _currentWindowTitle = MutableStateFlow<String?>(null)
        val currentWindowTitle: StateFlow<String?> = _currentWindowTitle.asStateFlow()

        fun isConnected(): Boolean = instance != null

        /**
         * Combine proprement le texte existant et le texte à injecter selon le mode choisi.
         */
        fun combineTextForInjection(existing: String, incoming: String, append: Boolean): String {
            if (!append || existing.isEmpty()) return incoming
            if (incoming.isEmpty()) return existing
            val needsSpace = !existing.last().isWhitespace() && !incoming.first().isWhitespace()
            return if (needsSpace) "$existing $incoming" else "$existing$incoming"
        }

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

        fun injectTextIntoFocusedInput(text: String, append: Boolean = false): Boolean {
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

                // Protège les champs mot de passe en mode ajout (ne lit jamais leur contenu)
                val existingText = if (append && !targetNode.isPassword) {
                    val isHint = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && targetNode.isShowingHintText
                    if (isHint) "" else targetNode.text?.toString().orEmpty()
                } else {
                    ""
                }
                val finalPayload = if (append && targetNode.isPassword) {
                    // En champ mot de passe, préfère le collage standard sans lecture du contenu
                    return targetNode.performAction(AccessibilityNodeInfo.ACTION_PASTE)
                } else {
                    combineTextForInjection(existingText, text, append = append)
                }

                var done = false
                val arguments = Bundle().apply {
                    putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, finalPayload)
                }
                done = targetNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, arguments)
                if (done) {
                    // Place le curseur à la fin pour permettre de continuer à écrire directement
                    val selectionArgs = Bundle().apply {
                        putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, finalPayload.length)
                        putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, finalPayload.length)
                    }
                    runCatching { targetNode.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, selectionArgs) }
                } else {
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
