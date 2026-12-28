package com.example.service

import android.annotation.SuppressLint
import android.content.Context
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
    val onToggleAppFavorite: (String) -> Unit,
    val onRequestKeyboardFocus: (Boolean) -> Unit,
    val onOpenMfthHome: () -> Unit,
    val onCollapse: () -> Unit,
    val onStopService: () -> Unit,
    val onInjectText: (String) -> Unit,
    val onTriggerRecents: () -> Unit,
    val onTriggerBack: () -> Unit,
    val onTriggerHome: () -> Unit,
    val onOpenAccessibilitySettings: () -> Unit,
)

@SuppressLint("ViewConstructor")
class OverlayPanelView(
    context: Context,
    private val maxHeightPx: Int,
    private val cb: OverlayPanelCallbacks,
) : LinearLayout(context) {

    private enum class Tab { CLIPBOARD, SITES, WINDOWS }

    private var activeTab = Tab.CLIPBOARD
    private var clips: List<ClipboardEntryEntity> = emptyList()
    private var sites: List<SavedWebsite> = emptyList()
    private var allApps: List<LaunchableAppInfo> = emptyList()
    private var favoriteApps: Set<String> = emptySet()
    private var recentApps: List<String> = emptyList()
    private var appSearchQuery: String = ""
    private var isAccessibilityActive: Boolean = false
    private var activeForegroundPackage: String? = null
    private var activeWindowTitle: String? = null

    private val colorBg = Color.parseColor("#F8FAFC")
    private val colorCard = Color.parseColor("#FFFFFF")
    private val colorPrimary = Color.parseColor("#2B3A67")
    private val colorAccent = Color.parseColor("#0E7C7B")
    private val colorText = Color.parseColor("#18202A")
    private val colorMuted = Color.parseColor("#5B6777")
    private val colorBorder = Color.parseColor("#CBD5E1")
    private val colorDanger = Color.parseColor("#B91C1C")
    private val colorStar = Color.parseColor("#D97706")

    private val tabButtons = mutableMapOf<Tab, TextView>()
    private val listContainer = LinearLayout(context).apply {
        orientation = VERTICAL
    }
    private val editorBox: EditText
    private val editorSection = LinearLayout(context).apply { orientation = VERTICAL }
    private val siteInputSection = LinearLayout(context).apply { orientation = VERTICAL }
    private val appSearchSection = LinearLayout(context).apply { orientation = VERTICAL }

    init {
        orientation = VERTICAL
        background = roundedBg(colorBg, dp(18), colorBorder, dp(1))
        elevation = dp(12).toFloat()
        setPadding(dp(12), dp(10), dp(12), dp(10))

        // En-tête
        val header = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), 0, dp(2), dp(8))
        }
        val title = TextView(context).apply {
            text = "⚡ Hub Flottant MFTH"
            setTextColor(colorPrimary)
            setTypeface(typeface, Typeface.BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
        }
        val closeBtn = chipButton("✕", Color.parseColor("#E2E8F0"), colorText) { cb.onCollapse() }
        header.addView(title)
        header.addView(closeBtn)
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
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setTypeface(typeface, Typeface.BOLD)
                setPadding(dp(8), dp(9), dp(8), dp(9))
                layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx < 2) marginEnd = dp(6)
                }
                setOnClickListener {
                    activeTab = tab
                    cb.onRequestKeyboardFocus(false)
                    refreshTabsAndContent()
                }
            }
            tabButtons[tab] = btn
            tabRow.addView(btn)
        }
        addView(tabRow)

        // Zone retouche rapide presse-papiers
        editorBox = EditText(context).apply {
            hint = "Choisissez un extrait ou retapez ici…"
            setTextColor(colorText)
            setHintTextColor(colorMuted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            minLines = 2
            maxLines = 4
            gravity = Gravity.TOP or Gravity.START
            background = roundedBg(colorCard, dp(10), colorBorder, dp(1))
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
        val editorActions = LinearLayout(context).apply {
            orientation = HORIZONTAL
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
        }
        editorActions.addView(
            actionPill("Lire", Color.parseColor("#E2E8F0"), colorText, 0.75f) {
                cb.onReadSystemClipboard { text ->
                    editorBox.setText(text)
                    editorBox.setSelection(text.length)
                }
            }
        )
        editorActions.addView(
            actionPill("⚡ Injecter", Color.parseColor("#15803D"), Color.WHITE, 1.15f, marginStart = dp(4)) {
                val txt = editorBox.text?.toString().orEmpty()
                if (txt.isNotBlank()) cb.onInjectText(txt)
            }
        )
        editorActions.addView(
            actionPill("Copier", colorPrimary, Color.WHITE, 0.95f, marginStart = dp(4)) {
                val txt = editorBox.text?.toString().orEmpty()
                if (txt.isNotBlank()) cb.onCopyText(txt, true)
            }
        )
        editorActions.addView(
            actionPill("→ MFTH", colorAccent, Color.WHITE, 0.85f, marginStart = dp(4)) {
                val txt = editorBox.text?.toString().orEmpty()
                if (txt.isNotBlank()) {
                    cb.onSaveClip(txt)
                    cb.onSendToMfth(txt)
                }
            }
        )
        editorSection.addView(editorActions)
        addView(editorSection)

        // Zone ajout URL rapide (onglet Sites)
        val urlInput = EditText(context).apply {
            hint = "Ajouter un site (https://…)"
            inputType = InputType.TYPE_TEXT_VARIATION_URI
            isSingleLine = true
            setTextColor(colorText)
            setHintTextColor(colorMuted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            background = roundedBg(colorCard, dp(10), colorBorder, dp(1))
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
        urlRow.addView(
            chipButton("★+", colorPrimary, Color.WHITE) {
                val raw = urlInput.text?.toString().orEmpty().trim()
                if (raw.isNotEmpty()) {
                    cb.onAddWebsite(raw, true)
                    urlInput.setText("")
                }
            }
        )
        siteInputSection.addView(urlRow)
        addView(siteInputSection)

        // Zone recherche apps (onglet Fenêtres)
        val appSearchInput = EditText(context).apply {
            hint = "Rechercher une application / fenêtre…"
            isSingleLine = true
            setTextColor(colorText)
            setHintTextColor(colorMuted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            background = roundedBg(colorCard, dp(10), colorBorder, dp(1))
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setOnClickListener {
                cb.onRequestKeyboardFocus(true)
                requestFocus()
                showKeyboard(this)
            }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    appSearchQuery = s?.toString().orEmpty().trim().lowercase()
                    if (activeTab == Tab.WINDOWS) renderWindowsList()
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
        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = true
            addView(
                listContainer,
                ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
            )
        }
        val listHeight = (maxHeightPx * 0.56f).toInt().coerceAtLeast(dp(180))
        addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, listHeight))

        // Barre inférieure
        val footer = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, 0)
        }
        footer.addView(actionPill("Ouvrir MFTH", Color.parseColor("#E2E8F0"), colorText, 1f) { cb.onOpenMfthHome() })
        footer.addView(actionPill("Réduire", Color.parseColor("#E2E8F0"), colorText, 0.9f, marginStart = dp(6)) { cb.onCollapse() })
        footer.addView(actionPill("Arrêter", Color.parseColor("#FEE2E2"), colorDanger, 0.85f, marginStart = dp(6)) { cb.onStopService() })
        addView(footer)

        refreshTabsAndContent()
    }

    fun updateClips(next: List<ClipboardEntryEntity>) {
        clips = next
        if (activeTab == Tab.CLIPBOARD) renderClipsList()
    }

    fun updateWebsites(next: List<SavedWebsite>) {
        sites = next
        if (activeTab == Tab.SITES) renderSitesList()
    }

    fun updateApps(apps: List<LaunchableAppInfo>, favorites: Set<String>, recents: List<String>) {
        allApps = apps
        favoriteApps = favorites
        recentApps = recents
        if (activeTab == Tab.WINDOWS) renderWindowsList()
    }

    fun updateAccessibilityState(isActive: Boolean, foregroundPkg: String?, windowTitle: String?) {
        isAccessibilityActive = isActive
        activeForegroundPackage = foregroundPkg
        activeWindowTitle = windowTitle
        if (activeTab == Tab.WINDOWS) renderWindowsList()
    }

    private fun refreshTabsAndContent() {
        tabButtons.forEach { (tab, btn) ->
            val selected = tab == activeTab
            btn.background = roundedBg(
                fillColor = if (selected) colorPrimary else Color.parseColor("#E2E8F0"),
                radiusPx = dp(10),
            )
            btn.setTextColor(if (selected) Color.WHITE else colorText)
        }
        editorSection.visibility = if (activeTab == Tab.CLIPBOARD) VISIBLE else GONE
        siteInputSection.visibility = if (activeTab == Tab.SITES) VISIBLE else GONE
        appSearchSection.visibility = if (activeTab == Tab.WINDOWS) VISIBLE else GONE

        when (activeTab) {
            Tab.CLIPBOARD -> renderClipsList()
            Tab.SITES -> renderSitesList()
            Tab.WINDOWS -> renderWindowsList()
        }
    }

    private fun renderClipsList() {
        listContainer.removeAllViews()
        if (clips.isEmpty()) {
            listContainer.addView(emptyLabel("Aucun extrait enregistré. Appuyez sur « Lire » ou copiez du texte."))
            return
        }
        clips.forEach { entry ->
            val card = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = roundedBg(colorCard, dp(10), colorBorder, dp(1))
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
                setTextColor(colorAccent)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                setTypeface(typeface, Typeface.BOLD)
            })
            textCol.addView(TextView(context).apply {
                text = entry.content.replace('\n', ' ').trim()
                setTextColor(colorText)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
            })
            card.addView(textCol)
            card.addView(chipButton("Éditer", Color.parseColor("#E2E8F0"), colorText) {
                editorBox.setText(entry.content)
                editorBox.setSelection(entry.content.length)
                cb.onRequestKeyboardFocus(true)
                editorBox.requestFocus()
                showKeyboard(editorBox)
            })
            val copyBtn = chipButton("Copier", colorPrimary, Color.WHITE) {
                cb.onCopyText(entry.content, true)
            }.apply {
                layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                    marginStart = dp(4)
                }
            }
            card.addView(copyBtn)
            listContainer.addView(card)
        }
    }

    private fun renderSitesList() {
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
            background = roundedBg(colorCard, dp(10), colorBorder, dp(1))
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
            setTextColor(colorText)
            setTypeface(typeface, Typeface.BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        })
        col.addView(TextView(context).apply {
            text = "${site.url} · ${site.visitCount}×"
            setTextColor(colorMuted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        })
        card.addView(col)
        card.addView(chipButton(if (site.isFavorite) "★" else "☆", Color.parseColor("#FEF3C7"), colorStar) {
            cb.onToggleWebsiteFavorite(site.id)
        })
        val delBtn = chipButton("✕", Color.parseColor("#FEE2E2"), colorDanger) {
            cb.onRemoveWebsite(site.id)
        }.apply {
            layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { marginStart = dp(4) }
        }
        card.addView(delBtn)
        return card
    }

    private fun renderWindowsList() {
        listContainer.removeAllViews()

        // Barre d'actions système
        val sysBar = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
        }
        sysBar.addView(actionPill("🗂️ Récents", colorPrimary, Color.WHITE, 1.1f) { cb.onTriggerRecents() })
        sysBar.addView(actionPill("◀ Retour", Color.parseColor("#E2E8F0"), colorText, 0.95f, marginStart = dp(5)) { cb.onTriggerBack() })
        sysBar.addView(actionPill("🏠 Accueil", Color.parseColor("#E2E8F0"), colorText, 0.95f, marginStart = dp(5)) { cb.onTriggerHome() })
        listContainer.addView(sysBar)

        val activeWin = activeWindowTitle ?: activeForegroundPackage
        if (!activeWin.isNullOrBlank()) {
            val statusCard = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = roundedBg(Color.parseColor("#ECFDF5"), dp(8), Color.parseColor("#A7F3D0"), dp(1))
                setPadding(dp(10), dp(6), dp(10), dp(6))
                layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) }
            }
            statusCard.addView(TextView(context).apply {
                text = "🟢 Fenêtre active : $activeWin"
                setTextColor(Color.parseColor("#065F46"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                setTypeface(typeface, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            listContainer.addView(statusCard)
        } else if (!isAccessibilityActive) {
            val hintCard = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = roundedBg(Color.parseColor("#FEF3C7"), dp(8), Color.parseColor("#FDE68A"), dp(1))
                setPadding(dp(10), dp(6), dp(10), dp(6))
                layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) }
                setOnClickListener { cb.onOpenAccessibilitySettings() }
            }
            hintCard.addView(TextView(context).apply {
                text = "💡 Touchez ici pour activer le service d'accessibilité (fenêtres & injection)"
                setTextColor(Color.parseColor("#92400E"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                setTypeface(typeface, Typeface.BOLD)
            })
            listContainer.addView(hintCard)
        }

        val filtered = if (appSearchQuery.isBlank()) allApps
        else allApps.filter {
            it.label.lowercase().contains(appSearchQuery) || it.packageName.lowercase().contains(appSearchQuery)
        }
        val favList = filtered.filter { it.packageName in favoriteApps }
        val recentList = recentApps.mapNotNull { pkg -> filtered.firstOrNull { it.packageName == pkg && pkg !in favoriteApps } }
        val others = filtered.filter { it.packageName !in favoriteApps && it.packageName !in recentApps }

        if (favList.isNotEmpty()) {
            listContainer.addView(sectionHeader("★ Fenêtres favorites (${favList.size})"))
            favList.forEach { listContainer.addView(buildAppRow(it)) }
        }
        if (recentList.isNotEmpty()) {
            listContainer.addView(sectionHeader("Récentes (${recentList.size})"))
            recentList.forEach { listContainer.addView(buildAppRow(it)) }
        }
        if (others.isNotEmpty()) {
            listContainer.addView(sectionHeader("Applications installées (${others.size})"))
            others.forEach { listContainer.addView(buildAppRow(it)) }
        }
        if (filtered.isEmpty()) {
            listContainer.addView(emptyLabel("Aucune application trouvée pour « $appSearchQuery »."))
        }
        listContainer.addView(TextView(context).apply {
            text = "Touchez une app pour la mettre au premier plan ou utilisez 🗂️ Récents pour basculer rapidement."
            setTextColor(colorMuted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            setPadding(dp(4), dp(6), dp(4), dp(4))
        })
    }

    private fun buildAppRow(app: LaunchableAppInfo): View {
        val isFav = app.packageName in favoriteApps
        val card = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundedBg(colorCard, dp(10), colorBorder, dp(1))
            setPadding(dp(8), dp(7), dp(6), dp(7))
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(5)
            }
            setOnClickListener { cb.onLaunchApp(app.packageName) }
        }
        val iconView = ImageView(context).apply {
            layoutParams = LayoutParams(dp(28), dp(28)).apply { marginEnd = dp(8) }
            app.icon?.let { setImageDrawable(it) }
            contentDescription = app.label
        }
        card.addView(iconView)
        val label = TextView(context).apply {
            text = app.label
            setTextColor(colorText)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
        }
        card.addView(label)
        card.addView(chipButton(if (isFav) "★" else "☆", Color.parseColor("#FEF3C7"), colorStar) {
            cb.onToggleAppFavorite(app.packageName)
        })
        return card
    }

    private fun sectionHeader(text: String) = TextView(context).apply {
        this.text = text
        setTextColor(colorMuted)
        setTypeface(typeface, Typeface.BOLD)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
        setPadding(dp(2), dp(6), dp(2), dp(4))
    }

    private fun emptyLabel(text: String) = TextView(context).apply {
        this.text = text
        setTextColor(colorMuted)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
        gravity = Gravity.CENTER
        setPadding(dp(12), dp(20), dp(12), dp(20))
    }

    private fun chipButton(label: String, bgColor: Int, fgColor: Int, onClick: () -> Unit) = TextView(context).apply {
        text = label
        setTextColor(fgColor)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        setTypeface(typeface, Typeface.BOLD)
        gravity = Gravity.CENTER
        minWidth = dp(40)
        minHeight = dp(40)
        setPadding(dp(10), dp(7), dp(10), dp(7))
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
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        setTypeface(typeface, Typeface.BOLD)
        gravity = Gravity.CENTER
        setPadding(dp(8), dp(9), dp(8), dp(9))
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
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        target.postDelayed({ imm?.showSoftInput(target, InputMethodManager.SHOW_IMPLICIT) }, 60L)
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
}
