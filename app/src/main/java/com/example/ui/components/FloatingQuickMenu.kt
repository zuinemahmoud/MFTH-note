package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewKanban
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.companion.CompanionCopy
import com.example.data.i18n.LocalAppLanguage
import com.example.data.i18n.LocalStrings
import kotlin.math.roundToInt

/**
 * Menu flottant discret et déplaçable au doigt pour accéder rapidement
 * aux principaux services de MFTH Planner depuis n'importe quel écran de lecture.
 */
@Composable
fun FloatingQuickMenu(
    batterySaverMode: Boolean,
    bubbleSizeDp: Int = 50,
    bubbleOpacity: Float = 0.95f,
    edgeDockEnabled: Boolean = true,
    onOpenHome: () -> Unit,
    onOpenClipboard: () -> Unit,
    onOpenProviders: () -> Unit,
    onOpenThemes: () -> Unit,
    onOpenWiki: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenApps: () -> Unit = {},
    onOpenCompanion: () -> Unit = {},
    onOpenTemplates: () -> Unit = {},
    onOpenAiActions: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    onVoiceListen: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val s = LocalStrings.current
    val lang = LocalAppLanguage.current
    var expanded by remember { mutableStateOf(false) }
    val clampedSizeDp = bubbleSizeDp.coerceIn(42, 64)
    val clampedOpacity = bubbleOpacity.coerceIn(0.45f, 1.0f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        val density = LocalDensity.current
        val bubbleSizePx = with(density) { clampedSizeDp.dp.toPx() }
        val marginPx = with(density) { 12.dp.toPx() }
        val maxX = (constraints.maxWidth - bubbleSizePx - marginPx).coerceAtLeast(marginPx)
        val maxY = (constraints.maxHeight - bubbleSizePx - with(density) { 78.dp.toPx() }).coerceAtLeast(marginPx)

        var offsetX by remember { mutableFloatStateOf(-1f) }
        var offsetY by remember { mutableFloatStateOf(-1f) }
        val resolvedX = (if (offsetX < 0f) maxX else offsetX).coerceIn(marginPx, maxX)
        val resolvedY = (if (offsetY < 0f) (maxY * 0.72f) else offsetY).coerceIn(marginPx, maxY)

        val micOffsetPx = with(density) { (clampedSizeDp + 10).dp.toPx() }
        val micY = (if (resolvedY - micOffsetPx >= marginPx) resolvedY - micOffsetPx else (resolvedY + micOffsetPx)).coerceIn(marginPx, maxY)

        // Bouton vocal flottant Dove — 1 appui ouvre le pop-up et écoute directement
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary.copy(alpha = clampedOpacity.coerceAtLeast(0.88f)),
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.28f)),
            modifier = Modifier
                .offset { IntOffset(resolvedX.roundToInt(), micY.roundToInt()) }
                .minimumInteractiveComponentSize()
                .size(clampedSizeDp.dp)
                .clickable {
                    expanded = false
                    onVoiceListen()
                }
                .testTag("floating_dove_voice_button"),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.Mic,
                    contentDescription = CompanionCopy.t(
                        lang,
                        "Parler à Dove",
                        "Talk to Dove",
                        "تحدث مع Dove",
                    ),
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size((clampedSizeDp * 0.46f).dp),
                )
            }
        }

        Box(
            modifier = Modifier
                .offset { IntOffset(resolvedX.roundToInt(), resolvedY.roundToInt()) },
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (expanded) 0.98f else clampedOpacity),
                shadowElevation = 6.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(clampedSizeDp.dp)
                    .pointerInput(maxX, maxY, edgeDockEnabled) {
                        detectDragGestures(
                            onDragEnd = {
                                if (edgeDockEnabled) {
                                    val mid = (marginPx + maxX) / 2f
                                    offsetX = if (resolvedX < mid) marginPx else maxX
                                }
                            },
                        ) { change, dragAmount ->
                            change.consume()
                            val curX = if (offsetX < 0f) maxX else offsetX
                            val curY = if (offsetY < 0f) (maxY * 0.72f) else offsetY
                            offsetX = (curX + dragAmount.x).coerceIn(marginPx, maxX)
                            offsetY = (curY + dragAmount.y).coerceIn(marginPx, maxY)
                        }
                    }
                    .clickable { expanded = !expanded }
                    .testTag("floating_quick_menu_button"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (expanded) Icons.Outlined.Close else Icons.Outlined.Bolt,
                        contentDescription = if (expanded) s.common.close else s.home.quickMenuTooltip,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size((clampedSizeDp * 0.44f).dp),
                    )
                }
            }
        }

        val bubbleOnLeft = resolvedX < ((marginPx + maxX) / 2f)
        val panelAlignment = if (bubbleOnLeft) Alignment.BottomStart else Alignment.BottomEnd
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(if (batterySaverMode) 60 else 180)) +
                scaleIn(tween(if (batterySaverMode) 60 else 180), initialScale = 0.92f),
            exit = fadeOut(tween(if (batterySaverMode) 50 else 140)) +
                scaleOut(tween(if (batterySaverMode) 50 else 140), targetScale = 0.92f),
            modifier = Modifier
                .align(panelAlignment)
                .padding(horizontal = 16.dp, vertical = 16.dp)
                .padding(bottom = 68.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 10.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .widthIn(min = 215.dp, max = 268.dp)
                    .heightIn(max = 420.dp),
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = s.home.quickMenuTooltip,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                    FloatingMenuRow(Icons.Outlined.Face, s.companion.title) {
                        expanded = false
                        onOpenCompanion()
                    }
                    FloatingMenuRow(Icons.Outlined.Home, s.home.projectsTitle) {
                        expanded = false
                        onOpenHome()
                    }
                    FloatingMenuRow(Icons.Outlined.ContentPaste, s.clipboard.title) {
                        expanded = false
                        onOpenClipboard()
                    }
                    FloatingMenuRow(Icons.Outlined.ViewKanban, s.providers.templatesTitle) {
                        expanded = false
                        onOpenTemplates()
                    }
                    FloatingMenuRow(Icons.Outlined.Tune, s.providers.aiActionsTitle) {
                        expanded = false
                        onOpenAiActions()
                    }
                    FloatingMenuRow(Icons.Outlined.AutoAwesome, s.providers.title) {
                        expanded = false
                        onOpenProviders()
                    }
                    FloatingMenuRow(Icons.Outlined.Palette, s.home.quickThemeTitle) {
                        expanded = false
                        onOpenThemes()
                    }
                    FloatingMenuRow(Icons.AutoMirrored.Outlined.MenuBook, s.wiki.title) {
                        expanded = false
                        onOpenWiki()
                    }
                    FloatingMenuRow(
                        Icons.Outlined.Bolt,
                        CompanionCopy.t(lang, "Apps & Sites web", "Apps & Web", "التطبيقات والمواقع"),
                    ) {
                        expanded = false
                        onOpenApps()
                    }
                    FloatingMenuRow(
                        Icons.Outlined.Info,
                        CompanionCopy.t(lang, "Diagnostic & Aide", "Diagnostic & Help", "التشخيص والمساعدة"),
                    ) {
                        expanded = false
                        onOpenAbout()
                    }
                    FloatingMenuRow(Icons.Outlined.Settings, s.settings.title) {
                        expanded = false
                        onOpenSettings()
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingMenuRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}
