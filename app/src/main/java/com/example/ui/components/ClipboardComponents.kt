package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContactMail
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Numbers
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.companion.CompanionCopy
import com.example.data.i18n.LocalAppLanguage
import com.example.data.i18n.LocalStrings
import com.example.data.i18n.label
import com.example.data.model.AiRoutingMode
import com.example.data.model.ClipboardCategory
import com.example.data.model.ClipboardEntryEntity
import com.example.data.model.ProjectSummary
import com.example.data.model.SectionEntity
import com.example.data.prefs.UserPrefs
import com.example.ui.theme.MonoFontFamily
import com.example.util.ClipboardCaptureEvent
import com.example.util.DateFormatHelper
import com.example.util.TokenEstimator

fun iconForClipboardCategory(category: ClipboardCategory): ImageVector = when (category) {
    ClipboardCategory.LINK -> Icons.Outlined.Link
    ClipboardCategory.CODE -> Icons.Outlined.Code
    ClipboardCategory.PROMPT -> Icons.Outlined.AutoAwesome
    ClipboardCategory.CONTACT -> Icons.Outlined.ContactMail
    ClipboardCategory.TASK -> Icons.Outlined.Checklist
    ClipboardCategory.DATA -> Icons.Outlined.Numbers
    ClipboardCategory.NOTE -> Icons.AutoMirrored.Outlined.Notes
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun ClipboardEntryCard(
    entry: ClipboardEntryEntity,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    isExpanded: Boolean,
    projectNameIfSent: String?,
    onToggleExpand: () -> Unit,
    onToggleSelect: () -> Unit,
    onCopy: () -> Unit,
    onSendToProject: () -> Unit,
    onChangeCategory: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleArchive: () -> Unit,
    onEdit: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    val lang = LocalAppLanguage.current
    val s = LocalStrings.current
    val accent = Color(entry.category.colorHex)
    val tokenEstimate = remember(entry.content) { TokenEstimator.estimateTokens(entry.content) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = { if (isSelectionMode) onToggleSelect() else onToggleExpand() },
                onLongClick = onToggleSelect,
            )
            .testTag("clipboard_entry_${entry.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
        border = BorderStroke(
            if (isSelected) 2.dp else 0.75.dp,
            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isExpanded) 2.dp else 0.5.dp),
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(accent),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accent.copy(alpha = 0.14f),
                    ) {
                        Icon(
                            imageVector = iconForClipboardCategory(entry.category),
                            contentDescription = entry.category.label(lang),
                            tint = accent,
                            modifier = Modifier
                                .padding(5.dp)
                                .size(16.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.title,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "${entry.category.label(lang)} · ${DateFormatHelper.formatRelative(entry.lastCopiedAt, lang)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (entry.copyCount > 1) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                ) {
                                    Text(
                                        text = "×${entry.copyCount}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                    )
                                }
                            }
                        }
                    }
                    if (!isSelectionMode) {
                        IconButton(onClick = onCopy) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = s.common.copy,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(onClick = onToggleExpand) {
                            Icon(
                                imageVector = if (isExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = if (isExpanded) {
                                    CompanionCopy.t(lang, "Réduire", "Collapse", "طي")
                                } else {
                                    CompanionCopy.t(lang, "Agrandir", "Expand", "توسيع")
                                },
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    } else if (isSelected) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = CompanionCopy.t(lang, "Sélectionné", "Selected", "محدد"),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(end = 8.dp),
                        )
                    }
                }

                if (isExpanded) {
                    SelectionContainer {
                        Text(
                            text = entry.content,
                            style = if (entry.category == ClipboardCategory.CODE) {
                                MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily)
                            } else {
                                MaterialTheme.typography.bodyMedium
                            },
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(end = 6.dp),
                        )
                    }
                } else {
                    Text(
                        text = entry.content.trim(),
                        style = if (entry.category == ClipboardCategory.CODE) {
                            MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily)
                        } else {
                            MaterialTheme.typography.bodySmall
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(end = 6.dp),
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(end = 4.dp),
                ) {
                    if (entry.isPinned) {
                        MiniBadge(
                            label = CompanionCopy.t(lang, "Épinglé", "Pinned", "مثبّت"),
                            icon = Icons.Rounded.PushPin,
                            contentColor = accent,
                            containerColor = accent.copy(alpha = 0.14f),
                        )
                    }
                    if (entry.isFavorite) {
                        MiniBadge(
                            label = s.common.favorite,
                            icon = Icons.Outlined.Star,
                            contentColor = MaterialTheme.colorScheme.tertiary,
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                        )
                    }
                    if (projectNameIfSent != null) {
                        MiniBadge(
                            label = CompanionCopy.t(
                                lang,
                                "Dans $projectNameIfSent",
                                "In $projectNameIfSent",
                                "في $projectNameIfSent",
                            ),
                            icon = Icons.AutoMirrored.Outlined.DriveFileMove,
                            contentColor = MaterialTheme.colorScheme.secondary,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        )
                    }
                    entry.autoTags.forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Text(
                                text = "#$tag",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (isExpanded) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Text(
                                text = CompanionCopy.t(
                                    lang,
                                    "${entry.content.length} car. · ~$tokenEstimate tok.",
                                    "${entry.content.length} ch. · ~$tokenEstimate tok.",
                                    "${entry.content.length} حرف · ~$tokenEstimate رمز",
                                ),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                }

                if (isExpanded && !isSelectionMode) {
                    HorizontalDivider(modifier = Modifier.padding(end = 4.dp, top = 2.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        IconButton(onClick = onSendToProject) {
                            Icon(
                                Icons.AutoMirrored.Outlined.DriveFileMove,
                                contentDescription = s.clipboard.sendToProject,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        IconButton(onClick = onChangeCategory) {
                            Icon(
                                Icons.Outlined.Category,
                                contentDescription = CompanionCopy.t(lang, "Changer de catégorie", "Change category", "تغيير الفئة"),
                            )
                        }
                        IconButton(onClick = onTogglePin) {
                            Icon(
                                if (entry.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                                contentDescription = if (entry.isPinned) {
                                    CompanionCopy.t(lang, "Désépingler", "Unpin", "إلغاء التثبيت")
                                } else {
                                    CompanionCopy.t(lang, "Épingler", "Pin", "تثبيت")
                                },
                                tint = if (entry.isPinned) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = onToggleFavorite) {
                            Icon(
                                if (entry.isFavorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                                contentDescription = if (entry.isFavorite) {
                                    CompanionCopy.t(lang, "Retirer des favoris", "Remove favorite", "إزالة من المفضلة")
                                } else {
                                    CompanionCopy.t(lang, "Ajouter aux favoris", "Add to favorites", "إضافة للمفضلة")
                                },
                                tint = if (entry.isFavorite) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = onEdit) {
                            Icon(Icons.Outlined.Edit, contentDescription = s.common.edit)
                        }
                        IconButton(onClick = onShare) {
                            Icon(Icons.Outlined.Share, contentDescription = s.common.share)
                        }
                        IconButton(onClick = onToggleArchive) {
                            Icon(
                                if (entry.isArchived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                                contentDescription = if (entry.isArchived) {
                                    CompanionCopy.t(lang, "Désarchiver", "Unarchive", "إلغاء الأرشفة")
                                } else {
                                    CompanionCopy.t(lang, "Archiver", "Archive", "أرشفة")
                                },
                            )
                        }
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = s.common.delete, tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniBadge(
    label: String,
    icon: ImageVector,
    contentColor: Color,
    containerColor: Color,
) {
    Surface(shape = RoundedCornerShape(8.dp), color = containerColor) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(12.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = contentColor, maxLines = 1)
        }
    }
}

@Composable
fun ClipboardAutoCapturedBanner(
    event: ClipboardCaptureEvent?,
    onOpenClipboard: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lang = LocalAppLanguage.current
    val s = LocalStrings.current
    AnimatedVisibility(
        visible = event != null,
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
        modifier = modifier,
    ) {
        event?.let { ev ->
            val accent = Color(ev.entry.category.colorHex)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onDismiss()
                        onOpenClipboard()
                    },
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(shape = RoundedCornerShape(10.dp), color = accent.copy(alpha = 0.16f)) {
                        Icon(
                            iconForClipboardCategory(ev.entry.category),
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.padding(7.dp).size(18.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (ev.isDuplicate) {
                                CompanionCopy.t(
                                    lang,
                                    "Copie retrouvée · ${ev.entry.category.label(lang)} (×${ev.entry.copyCount})",
                                    "Duplicate found · ${ev.entry.category.label(lang)} (×${ev.entry.copyCount})",
                                    "نسخة مكررة · ${ev.entry.category.label(lang)} (×${ev.entry.copyCount})",
                                )
                            } else {
                                CompanionCopy.t(
                                    lang,
                                    "Capturé & classé · ${ev.entry.category.label(lang)}",
                                    "Captured & sorted · ${ev.entry.category.label(lang)}",
                                    "تم الالتقاط والتصنيف · ${ev.entry.category.label(lang)}",
                                )
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                        )
                        Text(
                            text = ev.entry.title,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TextButton(
                        onClick = {
                            onDismiss()
                            onOpenClipboard()
                        },
                    ) { Text(CompanionCopy.t(lang, "Voir", "View", "عرض")) }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = s.common.close, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClipboardCategoryPickerDialog(
    title: String? = null,
    current: ClipboardCategory?,
    onSelect: (ClipboardCategory) -> Unit,
    onDismiss: () -> Unit,
) {
    val lang = LocalAppLanguage.current
    val s = LocalStrings.current
    val resolvedTitle = title ?: CompanionCopy.t(lang, "Choisir une catégorie", "Choose a category", "اختر فئة")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(resolvedTitle) },
        text = {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ClipboardCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = cat == current,
                        onClick = { onSelect(cat) },
                        label = { Text(cat.label(lang)) },
                        leadingIcon = {
                            Icon(
                                iconForClipboardCategory(cat),
                                contentDescription = null,
                                tint = Color(cat.colorHex),
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(s.common.close) } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClipboardEditDialog(
    existing: ClipboardEntryEntity?,
    initialPasteText: String = "",
    onSave: (title: String, content: String, category: ClipboardCategory, tagsCsv: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val lang = LocalAppLanguage.current
    val s = LocalStrings.current
    var title by remember(existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
    var content by remember(existing?.id, initialPasteText) {
        mutableStateOf(existing?.content ?: initialPasteText)
    }
    var category by remember(existing?.id) { mutableStateOf(existing?.category ?: ClipboardCategory.NOTE) }
    var tags by remember(existing?.id) { mutableStateOf(existing?.autoTagsCsv.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (existing == null) {
                    CompanionCopy.t(lang, "Ajouter au presse-papiers", "Add to clipboard", "إضافة إلى الحافظة")
                } else {
                    CompanionCopy.t(lang, "Modifier l'élément", "Edit entry", "تعديل العنصر")
                },
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(CompanionCopy.t(lang, "Titre (auto si vide)", "Title (auto if blank)", "العنوان (تلقائي إذا فارغ)")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text(CompanionCopy.t(lang, "Contenu", "Content", "المحتوى")) },
                    minLines = 3,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (existing != null) {
                    Text(s.clipboard.categoryLabel, style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ClipboardCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = cat == category,
                                onClick = { category = cat },
                                label = { Text(cat.label(lang)) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = tags,
                        onValueChange = { tags = it },
                        label = { Text(CompanionCopy.t(lang, "Tags (séparés par des virgules)", "Tags (comma-separated)", "وسوم (مفصولة بفواصل)")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = content.isNotBlank(),
                onClick = { onSave(title, content, category, tags) },
            ) { Text(s.common.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.common.cancel) }
        },
    )
}

@Composable
fun SendToProjectDialog(
    entryCount: Int,
    projects: List<ProjectSummary>,
    sectionsByProject: Map<String, List<SectionEntity>>,
    onLoadSections: (String) -> Unit,
    onConfirm: (projectId: String, sectionId: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val lang = LocalAppLanguage.current
    val s = LocalStrings.current
    var selectedProjectId by remember(projects) { mutableStateOf(projects.firstOrNull()?.project?.id) }
    var selectedSectionId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(selectedProjectId) {
        selectedProjectId?.let {
            onLoadSections(it)
            selectedSectionId = null
        }
    }

    val sections = selectedProjectId?.let { sectionsByProject[it] }.orEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (entryCount == 1) {
                    s.clipboard.sendToProject
                } else {
                    CompanionCopy.t(
                        lang,
                        "Envoyer $entryCount éléments vers un projet",
                        "Send $entryCount items to a project",
                        "إرسال $entryCount عناصر إلى مشروع",
                    )
                },
            )
        },
        text = {
            if (projects.isEmpty()) {
                Text(
                    CompanionCopy.t(
                        lang,
                        "Aucun projet actif. Créez d'abord un projet depuis l'accueil.",
                        "No active project. Create one from Home first.",
                        "لا يوجد مشروع نشط. أنشئ مشروعاً من الرئيسية أولاً.",
                    ),
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(CompanionCopy.t(lang, "Projet", "Project", "المشروع"), style = MaterialTheme.typography.labelLarge)
                    projects.forEach { summary ->
                        val p = summary.project
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedProjectId = p.id }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = selectedProjectId == p.id,
                                onClick = { selectedProjectId = p.id },
                            )
                            Text(p.name, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (sections.isNotEmpty()) {
                        HorizontalDivider()
                        Text(
                            CompanionCopy.t(lang, "Rubrique de destination", "Target section", "القسم الهدف"),
                            style = MaterialTheme.typography.labelLarge,
                        )
                        sections.forEach { sec ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedSectionId = sec.id }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = (selectedSectionId ?: sections.firstOrNull { it.isInbox }?.id) == sec.id,
                                    onClick = { selectedSectionId = sec.id },
                                )
                                Text(sec.name, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedProjectId != null,
                onClick = {
                    val pid = selectedProjectId ?: return@Button
                    val secId = selectedSectionId ?: sections.firstOrNull { it.isInbox }?.id
                    onConfirm(pid, secId)
                },
            ) { Text(CompanionCopy.t(lang, "Envoyer", "Send", "إرسال")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.common.cancel) }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ClipboardOptionsSheet(
    prefs: UserPrefs,
    activeModelCount: Int,
    onToggleAutoCapture: (Boolean) -> Unit,
    onToggleIgnoreSensitive: (Boolean) -> Unit,
    onToggleDedupe: (Boolean) -> Unit,
    onChangeMaxHistory: (Int) -> Unit,
    onSelectAiRoutingMode: (AiRoutingMode) -> Unit = {},
    onReorganizeLocal: () -> Unit,
    onOrganizeAi: () -> Unit,
    onExportMarkdown: () -> Unit = {},
    onExportJson: () -> Unit = {},
    onRequestClearUnpinned: () -> Unit,
    onDismiss: () -> Unit,
) {
    val lang = LocalAppLanguage.current
    val s = LocalStrings.current
    var limitDraft by remember(prefs.clipboardMaxHistory) {
        mutableFloatStateOf(prefs.clipboardMaxHistory.toFloat())
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                CompanionCopy.t(lang, "Options du presse-papiers", "Clipboard options", "خيارات الحافظة"),
                style = MaterialTheme.typography.titleLarge,
            )

            OptionSwitchRow(
                title = s.clipboard.autoCaptureToggle,
                subtitle = CompanionCopy.t(
                    lang,
                    "Récupère automatiquement chaque nouveau texte copié à l'ouverture ou pendant l'utilisation (conforme Android 10+).",
                    "Automatically captures copied text on open or during use (Android 10+ compliant).",
                    "يلتقط كل نص جديد منسوخ تلقائياً عند الفتح أو أثناء الاستخدام (متوافق مع أندرويد 10+).",
                ),
                checked = prefs.clipboardAutoCapture,
                onCheckedChange = onToggleAutoCapture,
            )
            OptionSwitchRow(
                title = s.clipboard.ignoreSensitiveToggle,
                subtitle = CompanionCopy.t(
                    lang,
                    "Écarte les mots de passe marqués par le système et les clés API détectées localement.",
                    "Skips system-marked passwords and locally detected API keys.",
                    "يتجاهل كلمات المرور المحمية من النظام ومفاتيح API المكتشفة محلياً.",
                ),
                checked = prefs.clipboardIgnoreSensitive,
                onCheckedChange = onToggleIgnoreSensitive,
            )
            OptionSwitchRow(
                title = s.clipboard.dedupeToggle,
                subtitle = CompanionCopy.t(
                    lang,
                    "Met à jour l'heure et incrémente le compteur ×N au lieu de dupliquer.",
                    "Updates timestamp and increments ×N counter instead of duplicating.",
                    "يحدّث التوقيت ويزيد العداد ×N بدلاً من التكرار.",
                ),
                checked = prefs.clipboardDedupe,
                onCheckedChange = onToggleDedupe,
            )

            HorizontalDivider()
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val cap = (limitDraft / 10).toInt() * 10
                Text(
                    text = CompanionCopy.t(
                        lang,
                        "Limite d'historique : $cap éléments",
                        "History limit: $cap items",
                        "حد السجل: $cap عنصر",
                    ),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = CompanionCopy.t(
                        lang,
                        "Les éléments épinglés et favoris ne sont jamais supprimés automatiquement.",
                        "Pinned and favorite items are never auto-deleted.",
                        "العناصر المثبتة والمفضلة لا تُحذف تلقائياً أبداً.",
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Slider(
                    value = limitDraft,
                    onValueChange = { limitDraft = it },
                    onValueChangeFinished = { onChangeMaxHistory(((limitDraft / 10).toInt() * 10).coerceIn(30, 1000)) },
                    valueRange = 30f..500f,
                )
            }

            HorizontalDivider()
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    CompanionCopy.t(lang, "Mode IA pour « ${s.clipboard.smartSortAi} »", "AI mode for “${s.clipboard.smartSortAi}”", "وضع الذكاء لـ «${s.clipboard.smartSortAi}»"),
                    style = MaterialTheme.typography.titleSmall,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AiRoutingMode.entries.forEach { mode ->
                        FilterChip(
                            selected = prefs.aiRoutingMode == mode,
                            onClick = { onSelectAiRoutingMode(mode) },
                            label = { Text(mode.label(lang)) },
                        )
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onReorganizeLocal()
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.Category, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(CompanionCopy.t(lang, "Reclasser", "Reclassify", "إعادة تصنيف"))
                }
                Button(
                    onClick = {
                        onDismiss()
                        onOrganizeAi()
                    },
                    enabled = activeModelCount > 0,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(s.clipboard.smartSortAi)
                }
            }

            HorizontalDivider()
            Text(
                CompanionCopy.t(lang, "Export de la liste affichée", "Export current list", "تصدير القائمة المعروضة"),
                style = MaterialTheme.typography.titleSmall,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onExportMarkdown()
                    },
                    modifier = Modifier.weight(1f).testTag("clipboard_export_md_button"),
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Markdown")
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onExportJson()
                    },
                    modifier = Modifier.weight(1f).testTag("clipboard_export_json_button"),
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(s.clipboard.exportJson)
                }
            }

            OutlinedButton(
                onClick = {
                    onDismiss()
                    onRequestClearUnpinned()
                },
                modifier = Modifier.fillMaxWidth().testTag("clipboard_clear_unpinned_button"),
            ) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(s.clipboard.clearUnpinned, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun OptionSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
