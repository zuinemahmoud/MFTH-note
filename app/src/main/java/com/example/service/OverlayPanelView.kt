package com.example.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.example.data.model.ClipboardEntryEntity
import com.example.data.model.SavedWebsite
import com.example.util.ClipboardHelper
import com.example.util.LaunchableAppInfo

data class OverlayPanelCallbacks(
    val onCopyText: (String, Boolean) -> Unit,
    val onSaveClip: (String) -> Unit,
    val onSendToMfth: (String) -> Unit,
    val onReadSystemClipboard: ((String) -> Unit) -> Unit,
    val onOpenWebsite: (SavedWebsite) -> Unit,
    val onAddWebsite: (String, Boolean) -> Unit,
    val onToggleWebsiteFavorite: (String) -> Unit,
    val onRemoveWebsite: (String) -> Unit,
    val onLaunchApp: (String) -> Unit,
    val onSwitchPreviousWindow: () -> Unit,
    val onToggleAppFavorite: (String) -> Unit,
    val onToggleHiddenBubbleApp: (String) -> Unit,
    val onToggleInjectMode: (Boolean) -> Unit,
    val onRequestAppsLoad: () -> Unit,
    val onLoadAppIcon: (String, (Bitmap) -> Unit) -> Unit,
    val onRequestKeyboardFocus: (Boolean) -> Unit,
    val onOpenMfthHome: () -> Unit,
    val onCollapse: () -> Unit,
    val onStopService: () -> Unit,
    val onInjectText: (String, Boolean) -> Unit,
    val onTriggerRecents: () -> Unit,
    val onTriggerBack: () -> Unit,
    val onTriggerHome: () -> Unit,
    val onOpenAccessibilitySettings: () -> Unit,
)

private data class OverlayPalette(
    val bg: Int,
    val card: Int,
    val neutralChip: Int,
    val primary: Int,
    val accent: Int,
    val inject: Int,
    val text: Int,
    val muted: Int,
    val border: Int,
    val danger: Int,
    val dangerBg: Int,
    val star: Int,
    val starBg: Int,
    val activeWinBg: Int,
    val activeWinBorder: Int,
    val activeWinText: Int,
    val hintBg: Int,
    val hintBorder: Int,
    val hintText: Int,
)

private fun overlayPalette(isDark: Boolean): OverlayPalette = if (isDark) {
    OverlayPalette(
        bg = Color.parseColor("#0F172A"),
        card = Color.parseColor("#1E293B"),
        neutralChip = Color.parseColor("#334155"),
        primary = Color.parseColor("#4F6AC7"),
        accent = Color.parseColor("#149694"),
        inject = Color.parseColor("#15803D"),
        text = Color.parseColor("#F1F5F9"),
        muted = Color.parseColor("#94A3B8"),
        border = Color.parseColor("#334155"),
        danger = Color.parseColor("#FCA5A5"),
        dangerBg = Color.parseColor("#450A0A"),
        star = Color.parseColor("#FBBF24"),
        starBg = Color.parseColor("#451A03"),
        activeWinBg = Color.parseColor("#064E3B"),
        activeWinBorder = Color.parseColor("#047857"),
        activeWinText = Color.parseColor("#A7F3D0"),
        hintBg = Color.parseColor("#451A03"),
        hintBorder = Color.parseColor("#92400E"),
        hintText = Color.parseColor("#FDE68A"),
    )
} else {
    OverlayPalette(
        bg = Color.parseColor("#F8FAFC"),
        card = Color.parseColor("#FFFFFF"),
        neutralChip = Color.parseColor("#E2E8F0"),
        primary = Color.parseColor("#2B3A67"),
        accent = Color.parseColor("#0E7C7B"),
        inject = Color.parseColor("#15803D"),
        text = Color.parseColor("#18202A"),
        muted = Color.parseColor("#5B6777"),
        border = Color.parseColor("#CBD5E1"),
        danger = Color.parseColor("#B91C1C"),
        dangerBg = Color.parseColor("#FEE2E2"),
        star = Color.parseColor("#D97706"),
        starBg = Color.parseColor("#FEF3C7"),
        activeWinBg = Color.parseColor("#ECFDF5"),
        activeWinBorder = Color.parseColor("#A7F3D0"),
        activeWinText = Color.parseColor("#065F46"),
        hintBg = Color.parseColor("#FEF3C7"),
        hintBorder = Color.parseColor("#FDE68A"),
        hintText = Color.parseColor("#92400E"),
    )
}

@SuppressLint("ViewConstructor")
class OverlayPanelView(
    context: Context,
    private var maxHeightPx: Int,
    initialDarkMode: Boolean,
    private val cb: OverlayPanelCallbacks,
) : LinearLayout(context) {

    private enum class Tab { CLIPBOARD, SITES, WINDOWS }

    private var isDarkMode = initialDarkMode
    private var palette = overlayPalette(initialDarkMode)

    private var activeTab = Tab.CLIPBOARD
    private var clips: List<ClipboardEntryEntity> = emptyList()
    private var sites: List<SavedWebsite> = emptyList()
    private var allApps: List<LaunchableAppInfo> = emptyList()
    private var favoriteApps: Set<String> = emptySet()
    private var recentApps: List<String> = emptyList()
    private var hiddenBubbleApps: Set<String> = emptySet()
    private var injectAppendMode: Boolean = false
    private var appSearchQuery: String = ""
    private var showAllApps = false
    private var isAccessibilityActive: Boolean = false
    private var activeForegroundPackage: String? = null
    private var activeWindowTitle: String? = null
    private var previousForegroundPackage: String? = null

    private var statusBannerView: TextView? = null
    private val titleView: TextView
    private val closeHeaderBtn: TextView
    private val injectLabelView: TextView
    private val readBtn: TextView
    private val copyBtn: TextView
    private val sendBtn: TextView
    private val cleanTextBtn: TextView
    private val codeBlockBtn: TextView
    private val addSiteBtn: TextView
    private val footerOpenBtn: TextView
    private val footerCollapseBtn: TextView
    private val footerStopBtn: TextView
    private var injectModeReplaceBtn: TextView? = null
    private var injectModeAppendBtn: TextView? = null
    private var injectActionBtn: TextView? = null

    private var lastRenderedClipKey: Int = 0
    private var lastRenderedSiteKey: Int = 0
    private var lastRenderedAppsKey: Int = 0

    private var pendingSearchRunnable: Runnable? = null
    private var pendingKeyboardRunnable: Runnable? = null

    private val tabButtons = mutableMapOf<Tab, TextView>()
    private val listContainer = LinearLayout(context).apply {
        orientation = VERTICAL
    }
    private val listScrollView: ScrollView
    private val editorBox: EditText
    private val urlInput: EditText
    private val appSearchInput: EditText
    private val editorSection = LinearLayout(context).apply { orientation = VERTICAL }
    private val siteInputSection = LinearLayout(context).apply { orientation = VERTICAL }
    private val appSearchSection = LinearLayout(context).apply { orientation = VERTICAL }

    init {
        orientation = VERTICAL
        background = roundedBg(palette.bg, dp(18), palette.border, dp(1))
        elevation = dp(4).toFloat()
        setPadding(dp(12), dp(10), dp(12), dp(10))

        // En-tête
        val header = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), 0, dp(2), dp(8))
        }
        titleView = TextView(context).apply {
            text = "⚡ Hub Flottant MFTH"
            setTextColor(if (isDarkMode) palette.text else palette.primary)
            setTypeface(typeface, Typeface.BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
        }
        closeHeaderBtn = chipButton("✕", palette.neutralChip, palette.text, "Fermer le panneau") {
            cb.onCollapse()
        }
        header.addView(titleView)
        header.addView(closeHeaderBtn)
        addView(header)

        // Onglets
        val tabRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(8)
            }
        }
        listOf(
            Tab.CLIPBOARD to "Copier",
            Tab.SITES to "Sites",
            Tab.WINDOWS to "Fenêtres",
        ).forEachIndexed { idx, (tab, label) ->
            val btn = TextView(context).apply {
                text = label
                gravity = Gravity.CENTER
                minHeight = dp(44)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setTypeface(typeface, Typeface.BOLD)
                setPadding(dp(8), dp(8), dp(8), dp(8))
                layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx < 2) marginEnd = dp(6)
                }
                setOnClickListener {
                    if (activeTab == tab) return@setOnClickListener
                    activeTab = tab
                    cb.onRequestKeyboardFocus(false)
                    if (tab == Tab.WINDOWS && allApps.isEmpty()) {
                        cb.onRequestAppsLoad()
                    }
                    refreshTabsAndContent(forceRender = true)
                }
            }
            tabButtons[tab] = btn
            tabRow.addView(btn)
        }
        addView(tabRow)

        // Zone retouche rapide presse-papiers
        editorBox = EditText(context).apply {
            hint = "Choisissez un extrait ou retapez ici…"
            setTextColor(palette.text)
            setHintTextColor(palette.muted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            minLines = 2
            maxLines = 4
            gravity = Gravity.TOP or Gravity.START
            background = roundedBg(palette.card, dp(10), palette.border, dp(1))
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setOnFocusChangeListener { _, hasFocus ->
                if (hasFocus) cb.onRequestKeyboardFocus(true)
            }
            setOnClickListener {
                cb.onRequestKeyboardFocus(true)
                requestFocus()
                showKeyboard(this)
            }
        }
        editorSection.addView(
            editorBox,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) },
        )

        // Outils rapides de formatage (Nettoyer / Bloc de code) + sélecteur Remplacer/Ajouter
        val formatRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(5) }
        }
        cleanTextBtn = actionPill("Nettoyer", palette.neutralChip, palette.text, 1f) {
            val current = editorBox.text?.toString().orEmpty()
            val cleaned = ClipboardHelper.cleanClipText(current)
            if (cleaned != current) {
                editorBox.setText(cleaned)
                editorBox.setSelection(cleaned.length)
            }
        }
        codeBlockBtn = actionPill("``` Code", palette.neutralChip, palette.text, 1f, marginStart = dp(5)) {
            val current = editorBox.text?.toString().orEmpty()
            if (current.isNotBlank()) {
                val toggled = ClipboardHelper.toggleCodeBlock(current)
                editorBox.setText(toggled)
                editorBox.setSelection(toggled.length)
            }
        }
        formatRow.addView(cleanTextBtn)
        formatRow.addView(codeBlockBtn)
        editorSection.addView(formatRow)

        val injectModeRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) }
        }
        injectLabelView = TextView(context).apply {
            text = "Injection :"
            setTextColor(palette.muted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            setTypeface(typeface, Typeface.BOLD)
            layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
        }
        injectModeRow.addView(injectLabelView)
        val replaceBtn = actionPill("Remplacer", palette.inject, Color.WHITE, 1f) {
            if (injectAppendMode) {
                injectAppendMode = false
                refreshInjectModeUi()
                cb.onToggleInjectMode(false)
            }
        }
        val appendBtn = actionPill("+ Ajouter", palette.neutralChip, palette.text, 1f, marginStart = dp(5)) {
            if (!injectAppendMode) {
                injectAppendMode = true
                refreshInjectModeUi()
                cb.onToggleInjectMode(true)
            }
        }
        injectModeReplaceBtn = replaceBtn
        injectModeAppendBtn = appendBtn
        injectModeRow.addView(replaceBtn)
        injectModeRow.addView(appendBtn)
        editorSection.addView(injectModeRow)

        val editorActions = LinearLayout(context).apply {
            orientation = HORIZONTAL
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
        }
        readBtn = actionPill("Lire", palette.neutralChip, palette.text, 0.72f) {
            cb.onReadSystemClipboard { text ->
                editorBox.setText(text)
                editorBox.setSelection(text.length)
            }
        }
        val injectBtn = actionPill("⚡ Remplacer", palette.inject, Color.WHITE, 1.25f, marginStart = dp(4)) {
            val txt = editorBox.text?.toString().orEmpty()
            if (txt.isNotBlank()) cb.onInjectText(txt, injectAppendMode)
        }
        injectActionBtn = injectBtn
        copyBtn = actionPill("Copier", palette.primary, Color.WHITE, 0.9f, marginStart = dp(4)) {
            val txt = editorBox.text?.toString().orEmpty()
            if (txt.isNotBlank()) cb.onCopyText(txt, true)
        }
        sendBtn = actionPill("→ MFTH", palette.accent, Color.WHITE, 0.85f, marginStart = dp(4)) {
            val txt = editorBox.text?.toString().orEmpty()
            if (txt.isNotBlank()) {
                cb.onSaveClip(txt)
                cb.onSendToMfth(txt)
            }
        }
        editorActions.addView(readBtn)
        editorActions.addView(injectBtn)
        editorActions.addView(copyBtn)
        editorActions.addView(sendBtn)
        editorSection.addView(editorActions)
        addView(editorSection)

        // Zone ajout URL rapide (onglet Sites)
        urlInput = EditText(context).apply {
            hint = "Ajouter un site (https://…)"
            inputType = InputType.TYPE_TEXT_VARIATION_URI
            isSingleLine = true
            setTextColor(palette.text)
            setHintTextColor(palette.muted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            background = roundedBg(palette.card, dp(10), palette.border, dp(1))
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setOnClickListener {
                cb.onRequestKeyboardFocus(true)
                requestFocus()
                showKeyboard(this)
            }
        }
        val urlRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
        }
        urlRow.addView(urlInput, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) })
        addSiteBtn = chipButton("★+", palette.primary, Color.WHITE, "Ajouter aux favoris") {
            val raw = urlInput.text?.toString().orEmpty().trim()
            if (raw.isNotEmpty()) {
                cb.onAddWebsite(raw, true)
                urlInput.setText("")
            }
        }
        urlRow.addView(addSiteBtn)
        siteInputSection.addView(urlRow)
        addView(siteInputSection)

        // Zone recherche apps (onglet Fenêtres) avec anti-rebond (debounce 140 ms)
        appSearchInput = EditText(context).apply {
            hint = "Rechercher une application / fenêtre…"
            isSingleLine = true
            setTextColor(palette.text)
            setHintTextColor(palette.muted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            background = roundedBg(palette.card, dp(10), palette.border, dp(1))
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setOnClickListener {
                cb.onRequestKeyboardFocus(true)
                requestFocus()
                showKeyboard(this)
            }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    val nextQuery = s?.toString().orEmpty().trim().lowercase()
                    if (nextQuery == appSearchQuery) return
                    pendingSearchRunnable?.let { removeCallbacks(it) }
                    val task = Runnable {
                        pendingSearchRunnable = null
                        appSearchQuery = nextQuery
                        if (activeTab == Tab.WINDOWS) renderWindowsList(force = true)
                    }
                    pendingSearchRunnable = task
                    postDelayed(task, SEARCH_DEBOUNCE_MS)
                }
                override fun afterTextChanged(s: Editable?) = Unit
            })
        }
        appSearchSection.addView(
            appSearchInput,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) },
        )
        addView(appSearchSection)

        // Liste scrollable
        listScrollView = ScrollView(context).apply {
            isVerticalScrollBarEnabled = true
            addView(
                listContainer,
                ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
            )
        }
        addView(listScrollView, LayoutParams(LayoutParams.MATCH_PARENT, computeListHeight()))

        // Barre inférieure
        val footer = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, 0)
        }
        footerOpenBtn = actionPill("Ouvrir MFTH", palette.neutralChip, palette.text, 1f) { cb.onOpenMfthHome() }
        footerCollapseBtn = actionPill("Réduire", palette.neutralChip, palette.text, 0.9f, marginStart = dp(6)) { cb.onCollapse() }
        footerStopBtn = actionPill("Arrêter", palette.dangerBg, palette.danger, 0.85f, marginStart = dp(6)) { cb.onStopService() }
        footer.addView(footerOpenBtn)
        footer.addView(footerCollapseBtn)
        footer.addView(footerStopBtn)
        addView(footer)

        refreshInjectModeUi()
        refreshTabsAndContent(forceRender = true)
    }

    /**
     * Bascule immédiatement le panneau entre clair et sombre sans perdre le texte en cours de saisie.
     */
    fun applySystemTheme(isDark: Boolean) {
        if (isDarkMode == isDark) return
        isDarkMode = isDark
        palette = overlayPalette(isDark)

        background = roundedBg(palette.bg, dp(18), palette.border, dp(1))
        titleView.setTextColor(if (isDark) palette.text else palette.primary)
        closeHeaderBtn.background = roundedBg(palette.neutralChip, dp(8))
        closeHeaderBtn.setTextColor(palette.text)

        listOf(editorBox, urlInput, appSearchInput).forEach { input ->
            input.setTextColor(palette.text)
            input.setHintTextColor(palette.muted)
            input.background = roundedBg(palette.card, dp(10), palette.border, dp(1))
        }
        injectLabelView.setTextColor(palette.muted)
        listOf(cleanTextBtn, codeBlockBtn, readBtn, footerOpenBtn, footerCollapseBtn).forEach { btn ->
            btn.background = roundedBg(palette.neutralChip, dp(10))
            btn.setTextColor(palette.text)
        }
        copyBtn.background = roundedBg(palette.primary, dp(10))
        sendBtn.background = roundedBg(palette.accent, dp(10))
        addSiteBtn.background = roundedBg(palette.primary, dp(8))
        footerStopBtn.background = roundedBg(palette.dangerBg, dp(10))
        footerStopBtn.setTextColor(palette.danger)

        refreshInjectModeUi()
        refreshTabsAndContent(forceRender = true)
    }

    private fun refreshInjectModeUi() {
        val rep = injectModeReplaceBtn
        val app = injectModeAppendBtn
        val act = injectActionBtn
        if (injectAppendMode) {
            rep?.background = roundedBg(palette.neutralChip, dp(10))
            rep?.setTextColor(palette.text)
            app?.background = roundedBg(palette.inject, dp(10))
            app?.setTextColor(Color.WHITE)
            act?.background = roundedBg(palette.inject, dp(10))
            act?.text = "⚡ + Ajouter"
        } else {
            rep?.background = roundedBg(palette.inject, dp(10))
            rep?.setTextColor(Color.WHITE)
            app?.background = roundedBg(palette.neutralChip, dp(10))
            app?.setTextColor(palette.text)
            act?.background = roundedBg(palette.inject, dp(10))
            act?.text = "⚡ Remplacer"
        }
    }

    private fun computeListHeight(): Int = (maxHeightPx * 0.50f).toInt().coerceAtLeast(dp(160))

    fun updateMaxHeight(newMaxHeightPx: Int) {
        if (maxHeightPx == newMaxHeightPx) return
        maxHeightPx = newMaxHeightPx
        val lp = listScrollView.layoutParams ?: return
        lp.height = computeListHeight()
        listScrollView.layoutParams = lp
    }

    fun clearTransientState() {
        pendingSearchRunnable?.let { removeCallbacks(it) }
        pendingSearchRunnable = null
        pendingKeyboardRunnable?.let { removeCallbacks(it) }
        pendingKeyboardRunnable = null
        statusBannerView = null
        listContainer.removeAllViews()
    }

    override fun onDetachedFromWindow() {
        clearTransientState()
        super.onDetachedFromWindow()
    }

    fun updateInjectAppendMode(append: Boolean) {
        if (injectAppendMode == append) return
        injectAppendMode = append
        refreshInjectModeUi()
    }

    fun updateClips(next: List<ClipboardEntryEntity>) {
        clips = next
        if (activeTab == Tab.CLIPBOARD) renderClipsList(force = false)
    }

    fun updateWebsites(next: List<SavedWebsite>) {
        sites = next
        if (activeTab == Tab.SITES) renderSitesList(force = false)
    }

    fun updateApps(
        apps: List<LaunchableAppInfo>,
        favorites: Set<String>,
        recents: List<String>,
        hiddenApps: Set<String>,
    ) {
        allApps = apps
        favoriteApps = favorites
        recentApps = recents
        hiddenBubbleApps = hiddenApps
        if (activeTab == Tab.WINDOWS) renderWindowsList(force = false)
    }

    /**
     * Met à jour uniquement le bandeau de fenêtre active sans détruire ni recréer
     * la liste complète des applications à chaque changement d'écran.
     */
    fun updateAccessibilityState(
        isActive: Boolean,
        foregroundPkg: String?,
        windowTitle: String?,
        previousPkg: String?,
    ) {
        val stateChanged = isAccessibilityActive != isActive || previousForegroundPackage != previousPkg
        isAccessibilityActive = isActive
        activeForegroundPackage = foregroundPkg
        activeWindowTitle = windowTitle
        previousForegroundPackage = previousPkg
        if (activeTab != Tab.WINDOWS) return
        if (stateChanged || statusBannerView == null) {
            renderWindowsList(force = true)
        } else {
            val activeWin = activeWindowTitle ?: activeForegroundPackage
            if (!activeWin.isNullOrBlank()) {
                statusBannerView?.text = "🟢 Fenêtre active : $activeWin"
            }
        }
    }

    private fun refreshTabsAndContent(forceRender: Boolean) {
        tabButtons.forEach { (tab, btn) ->
            val selected = tab == activeTab
            btn.background = roundedBg(
                fillColor = if (selected) palette.primary else palette.neutralChip,
                radiusPx = dp(10),
            )
            btn.setTextColor(if (selected) Color.WHITE else palette.text)
        }
        editorSection.visibility = if (activeTab == Tab.CLIPBOARD) VISIBLE else GONE
        siteInputSection.visibility = if (activeTab == Tab.SITES) VISIBLE else GONE
        appSearchSection.visibility = if (activeTab == Tab.WINDOWS) VISIBLE else GONE

        when (activeTab) {
            Tab.CLIPBOARD -> renderClipsList(force = forceRender)
            Tab.SITES -> renderSitesList(force = forceRender)
            Tab.WINDOWS -> renderWindowsList(force = forceRender)
        }
    }

    private fun renderClipsList(force: Boolean) {
        val key = listOf(clips, isDarkMode).hashCode()
        if (!force && key == lastRenderedClipKey && listContainer.childCount > 0) return
        lastRenderedClipKey = key
        statusBannerView = null
        listContainer.removeAllViews()

        if (clips.isEmpty()) {
            listContainer.addView(emptyLabel("Aucun extrait enregistré. Appuyez sur « Lire » ou copiez du texte."))
            return
        }
        clips.forEach { entry ->
            val card = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = roundedBg(palette.card, dp(10), palette.border, dp(1))
                setPadding(dp(10), dp(8), dp(8), dp(8))
                layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(6)
                }
                setOnClickListener {
                    editorBox.setText(entry.content)
                    editorBox.setSelection(entry.content.length)
                }
            }
            val textCol = LinearLayout(context).apply {
                orientation = VERTICAL
                layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
            }
            val badgePrefix = buildString {
                if (entry.isPinned) append("📌 ")
                if (entry.isFavorite) append("★ ")
                append(entry.category.labelFr)
            }
            textCol.addView(TextView(context).apply {
                text = badgePrefix
                setTextColor(palette.accent)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                setTypeface(typeface, Typeface.BOLD)
            })
            textCol.addView(TextView(context).apply {
                text = entry.content.replace('\n', ' ').trim()
                setTextColor(palette.text)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
            })
            card.addView(textCol)
            card.addView(chipButton("Éditer", palette.neutralChip, palette.text, "Éditer l'extrait") {
                editorBox.setText(entry.content)
                editorBox.setSelection(entry.content.length)
                cb.onRequestKeyboardFocus(true)
                editorBox.requestFocus()
                showKeyboard(editorBox)
            })
            val rowCopyBtn = chipButton("Copier", palette.primary, Color.WHITE, "Copier l'extrait") {
                cb.onCopyText(entry.content, true)
            }.apply {
                layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                    marginStart = dp(4)
                }
            }
            card.addView(rowCopyBtn)
            listContainer.addView(card)
        }
    }

    private fun renderSitesList(force: Boolean) {
        val key = listOf(sites, isDarkMode).hashCode()
        if (!force && key == lastRenderedSiteKey && listContainer.childCount > 0) return
        lastRenderedSiteKey = key
        statusBannerView = null
        listContainer.removeAllViews()

        if (sites.isEmpty()) {
            listContainer.addView(emptyLabel("Aucun site enregistré. Ajoutez une URL ci-dessus ou copiez un lien."))
            return
        }
        val favorites = sites.filter { it.isFavorite }
        val recents = sites.filterNot { it.isFavorite }
        if (favorites.isNotEmpty()) {
            listContainer.addView(sectionHeader("★ Sites favoris (${favorites.size})"))
            favorites.forEach { listContainer.addView(buildSiteRow(it)) }
        }
        if (recents.isNotEmpty()) {
            listContainer.addView(sectionHeader("Récents (${recents.size})"))
            recents.forEach { listContainer.addView(buildSiteRow(it)) }
        }
    }

    private fun buildSiteRow(site: SavedWebsite): View {
        val card = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundedBg(palette.card, dp(10), palette.border, dp(1))
            setPadding(dp(10), dp(8), dp(6), dp(8))
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(6)
            }
            setOnClickListener { cb.onOpenWebsite(site) }
        }
        val col = LinearLayout(context).apply {
            orientation = VERTICAL
            layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(4) }
        }
        col.addView(TextView(context).apply {
            text = site.title
            setTextColor(palette.text)
            setTypeface(typeface, Typeface.BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        })
        col.addView(TextView(context).apply {
            text = "${site.url} · ${site.visitCount}×"
            setTextColor(palette.muted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        })
        card.addView(col)
        card.addView(
            chipButton(
                if (site.isFavorite) "★" else "☆",
                palette.starBg,
                palette.star,
                if (site.isFavorite) "Retirer des favoris" else "Ajouter aux favoris",
            ) {
                cb.onToggleWebsiteFavorite(site.id)
            }
        )
        val delBtn = chipButton("✕", palette.dangerBg, palette.danger, "Supprimer le site") {
            cb.onRemoveWebsite(site.id)
        }.apply {
            layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { marginStart = dp(4) }
        }
        card.addView(delBtn)
        return card
    }

    private fun renderWindowsList(force: Boolean) {
        val key = listOf(
            allApps.size,
            favoriteApps,
            recentApps,
            hiddenBubbleApps,
            appSearchQuery,
            showAllApps,
            isAccessibilityActive,
            previousForegroundPackage,
            isDarkMode,
        ).hashCode()
        if (!force && key == lastRenderedAppsKey && listContainer.childCount > 0) return
        lastRenderedAppsKey = key
        statusBannerView = null
        listContainer.removeAllViews()

        // Barre d'actions système + bascule instantanée vers la fenêtre précédente
        val sysBar = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) }
        }
        sysBar.addView(actionPill("⇄ Préc.", palette.accent, Color.WHITE, 1.0f) { cb.onSwitchPreviousWindow() })
        sysBar.addView(actionPill("🗂️ Récents", palette.primary, Color.WHITE, 1.1f, marginStart = dp(4)) { cb.onTriggerRecents() })
        sysBar.addView(actionPill("◀ Ret.", palette.neutralChip, palette.text, 0.85f, marginStart = dp(4)) { cb.onTriggerBack() })
        sysBar.addView(actionPill("🏠 Acc.", palette.neutralChip, palette.text, 0.85f, marginStart = dp(4)) { cb.onTriggerHome() })
        listContainer.addView(sysBar)

        val activeWin = activeWindowTitle ?: activeForegroundPackage
        if (!activeWin.isNullOrBlank()) {
            val statusCard = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = roundedBg(palette.activeWinBg, dp(8), palette.activeWinBorder, dp(1))
                setPadding(dp(10), dp(6), dp(10), dp(6))
                layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) }
            }
            val bannerTv = TextView(context).apply {
                text = "🟢 Fenêtre active : $activeWin"
                setTextColor(palette.activeWinText)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                setTypeface(typeface, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }
            statusBannerView = bannerTv
            statusCard.addView(bannerTv)
            listContainer.addView(statusCard)
        } else if (!isAccessibilityActive) {
            val hintCard = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = roundedBg(palette.hintBg, dp(8), palette.hintBorder, dp(1))
                setPadding(dp(10), dp(6), dp(10), dp(6))
                layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) }
                setOnClickListener { cb.onOpenAccessibilitySettings() }
            }
            hintCard.addView(TextView(context).apply {
                text = "💡 Activez l'accessibilité pour suivre les dernières fenêtres et masquer auto la bulle"
                setTextColor(palette.hintText)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                setTypeface(typeface, Typeface.BOLD)
            })
            listContainer.addView(hintCard)
        }

        if (allApps.isEmpty()) {
            listContainer.addView(emptyLabel("Chargement des applications…"))
            cb.onRequestAppsLoad()
            return
        }

        val filtered = if (appSearchQuery.isBlank()) allApps
        else allApps.filter {
            it.label.lowercase().contains(appSearchQuery) || it.packageName.lowercase().contains(appSearchQuery)
        }

        val recentList = recentApps.mapNotNull { pkg -> filtered.firstOrNull { it.packageName == pkg } }
        val recentPkgSet = recentList.map { it.packageName }.toSet()
        val favList = filtered.filter { it.packageName in favoriteApps && it.packageName !in recentPkgSet }
        val hiddenList = filtered.filter { it.packageName in hiddenBubbleApps }
        val others = filtered.filter {
            it.packageName !in favoriteApps &&
                it.packageName !in recentPkgSet &&
                it.packageName !in hiddenBubbleApps
        }

        if (recentList.isNotEmpty()) {
            listContainer.addView(sectionHeader("🕒 Dernières fenêtres (${recentList.size})"))
            recentList.forEach { listContainer.addView(buildAppRow(it)) }
        }
        if (favList.isNotEmpty()) {
            listContainer.addView(sectionHeader("★ Fenêtres favorites (${favList.size})"))
            favList.forEach { listContainer.addView(buildAppRow(it)) }
        }
        if (hiddenList.isNotEmpty()) {
            listContainer.addView(sectionHeader("🚫 Bulle masquée ici (${hiddenList.size})"))
            hiddenList.forEach { listContainer.addView(buildAppRow(it)) }
        }
        if (others.isNotEmpty()) {
            val shouldCap = appSearchQuery.isBlank() && !showAllApps && others.size > INITIAL_OTHER_APPS_LIMIT
            val displayedOthers = if (shouldCap) others.take(INITIAL_OTHER_APPS_LIMIT) else others
            listContainer.addView(sectionHeader("Applications installées (${others.size})"))
            displayedOthers.forEach { listContainer.addView(buildAppRow(it)) }
            if (shouldCap) {
                val remaining = others.size - displayedOthers.size
                val expandBtn = TextView(context).apply {
                    text = "Afficher les $remaining autres applications"
                    gravity = Gravity.CENTER
                    minHeight = dp(44)
                    setTextColor(if (isDarkMode) palette.text else palette.primary)
                    setTypeface(typeface, Typeface.BOLD)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    background = roundedBg(palette.neutralChip, dp(10))
                    layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                        topMargin = dp(4)
                        bottomMargin = dp(4)
                    }
                    setOnClickListener {
                        showAllApps = true
                        renderWindowsList(force = true)
                    }
                }
                listContainer.addView(expandBtn)
            }
        }
        if (filtered.isEmpty()) {
            listContainer.addView(emptyLabel("Aucune application trouvée pour « $appSearchQuery »."))
        }
        listContainer.addView(TextView(context).apply {
            text = "★ favori · 🚫 masquer la bulle dans cette app · ⇄ bascule vers la dernière fenêtre."
            setTextColor(palette.muted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            setPadding(dp(4), dp(6), dp(4), dp(4))
        })
    }

    private fun buildAppRow(app: LaunchableAppInfo): View {
        val isFav = app.packageName in favoriteApps
        val isHidden = app.packageName in hiddenBubbleApps
        val card = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundedBg(palette.card, dp(10), palette.border, dp(1))
            setPadding(dp(8), dp(7), dp(6), dp(7))
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(5)
            }
            setOnClickListener { cb.onLaunchApp(app.packageName) }
        }
        val iconView = ImageView(context).apply {
            layoutParams = LayoutParams(dp(28), dp(28)).apply { marginEnd = dp(8) }
            contentDescription = app.label
            tag = app.packageName
            background = roundedBg(palette.neutralChip, dp(6))
        }
        cb.onLoadAppIcon(app.packageName) { bmp ->
            if (iconView.tag == app.packageName) {
                iconView.background = null
                iconView.setImageBitmap(bmp)
            }
        }
        card.addView(iconView)
        val label = TextView(context).apply {
            text = app.label
            setTextColor(palette.text)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(4) }
        }
        card.addView(label)
        val hideBtn = chipButton(
            if (isHidden) "🚫" else "👁",
            if (isHidden) palette.dangerBg else palette.neutralChip,
            if (isHidden) palette.danger else palette.muted,
            if (isHidden) "Réafficher la bulle dans ${app.label}" else "Masquer la bulle dans ${app.label}",
        ) {
            cb.onToggleHiddenBubbleApp(app.packageName)
        }.apply {
            layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(4) }
        }
        card.addView(hideBtn)
        card.addView(
            chipButton(
                if (isFav) "★" else "☆",
                palette.starBg,
                palette.star,
                if (isFav) "Retirer des favoris" else "Ajouter aux favoris",
            ) {
                cb.onToggleAppFavorite(app.packageName)
            }
        )
        return card
    }

    private fun sectionHeader(text: String) = TextView(context).apply {
        this.text = text
        setTextColor(palette.muted)
        setTypeface(typeface, Typeface.BOLD)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
        setPadding(dp(2), dp(6), dp(2), dp(4))
    }

    private fun emptyLabel(text: String) = TextView(context).apply {
        this.text = text
        setTextColor(palette.muted)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
        gravity = Gravity.CENTER
        setPadding(dp(12), dp(20), dp(12), dp(20))
    }

    private fun chipButton(
        label: String,
        bgColor: Int,
        fgColor: Int,
        accessibilityLabel: String,
        onClick: () -> Unit,
    ) = TextView(context).apply {
        text = label
        contentDescription = accessibilityLabel
        setTextColor(fgColor)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        setTypeface(typeface, Typeface.BOLD)
        gravity = Gravity.CENTER
        minWidth = dp(44)
        minHeight = dp(44)
        setPadding(dp(8), dp(7), dp(8), dp(7))
        background = roundedBg(bgColor, dp(8))
        setOnClickListener { onClick() }
    }

    private fun actionPill(
        label: String,
        bgColor: Int,
        fgColor: Int,
        weight: Float,
        marginStart: Int = 0,
        onClick: () -> Unit,
    ) = TextView(context).apply {
        text = label
        setTextColor(fgColor)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
        setTypeface(typeface, Typeface.BOLD)
        gravity = Gravity.CENTER
        minHeight = dp(40)
        setPadding(dp(6), dp(6), dp(6), dp(6))
        background = roundedBg(bgColor, dp(10))
        layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, weight).apply {
            this.marginStart = marginStart
        }
        setOnClickListener { onClick() }
    }

    private fun roundedBg(fillColor: Int, radiusPx: Int, strokeColor: Int = Color.TRANSPARENT, strokePx: Int = 0) =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx.toFloat()
            setColor(fillColor)
            if (strokePx > 0) setStroke(strokePx, strokeColor)
        }

    private fun showKeyboard(target: EditText) {
        pendingKeyboardRunnable?.let { removeCallbacks(it) }
        val task = Runnable {
            pendingKeyboardRunnable = null
            if (isAttachedToWindow) {
                val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.showSoftInput(target, InputMethodManager.SHOW_IMPLICIT)
            }
        }
        pendingKeyboardRunnable = task
        postDelayed(task, 60L)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent?): Boolean {
        if (event?.actionMasked == MotionEvent.ACTION_OUTSIDE) {
            cb.onCollapse()
            return true
        }
        return super.onTouchEvent(event)
    }

    override fun dispatchKeyEvent(event: KeyEvent?): Boolean {
        if (event?.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
            cb.onCollapse()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

    private companion object {
        const val SEARCH_DEBOUNCE_MS = 140L
        const val INITIAL_OTHER_APPS_LIMIT = 36
    }
}
