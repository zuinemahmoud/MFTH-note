package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FileCopy
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.companion.CompanionCopy
import com.example.data.i18n.LocalAppLanguage
import com.example.data.i18n.LocalStrings
import com.example.data.i18n.label
import com.example.data.model.BlockEntity
import com.example.data.model.BlockType
import com.example.ui.theme.MonoFontFamily
import com.example.util.TokenEstimator

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun BlockCard(
    block: BlockEntity,
    accentColor: Color,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onAi: () -> Unit,
    onDuplicate: () -> Unit,
    onMove: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onCycleSend: () -> Unit,
    onCycleValidity: () -> Unit,
    onCycleProgress: () -> Unit,
    onTogglePin: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    reduceAnimations: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val lang = LocalAppLanguage.current
    val s = LocalStrings.current
    val borderColor = when {
        isSelected -> MaterialTheme.colorScheme.primary
        block.isPinned -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.65f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    val containerColor = when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.surface
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onTap, onLongClick = onLongPress)
            .testTag("block_card_${block.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (block.isCollapsed) 0.5.dp else 2.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            // Liseré couleur latéral style post-it intelligent (hauteur complète fluide)
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(accentColor.copy(alpha = 0.88f)),
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            ) {
                // En-tête : titre, type, sélection/copie rapide
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isSelectionMode && isSelected) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = CompanionCopy.t(lang, "Sélectionné", "Selected", "محدد"),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(20.dp)
                                .padding(end = 4.dp),
                        )
                    }
                    if (block.isPinned) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = CompanionCopy.t(lang, "Épinglé", "Pinned", "مثبت"),
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier
                                .size(16.dp)
                                .padding(end = 4.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = block.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = if (block.isCollapsed) 1 else 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = block.type.label(lang),
                                style = MaterialTheme.typography.labelSmall,
                                color = accentColor,
                            )
                            if (block.versionNumber != null) {
                                Text(
                                    text = "v${block.versionNumber}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = MonoFontFamily,
                                    color = MaterialTheme.colorScheme.tertiary,
                                )
                            }
                            val approxTokens = remember(block.content) { TokenEstimator.estimateTokens(block.content) }
                            Text(
                                text = "~$approxTokens tok",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = MonoFontFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    IconButton(
                        onClick = onCopy,
                        modifier = Modifier.testTag("copy_block_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = s.common.copy,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = onTap,
                        modifier = Modifier.testTag("toggle_expand_block_button"),
                    ) {
                        Icon(
                            imageVector = if (block.isCollapsed) Icons.Outlined.ExpandMore else Icons.Outlined.ExpandLess,
                            contentDescription = if (block.isCollapsed) {
                                CompanionCopy.t(lang, "Agrandir", "Expand", "توسيع")
                            } else {
                                CompanionCopy.t(lang, "Réduire", "Collapse", "طي")
                            },
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                // Aperçu réduit (2 lignes)
                if (block.isCollapsed) {
                    Text(
                        text = block.content.ifBlank { CompanionCopy.t(lang, "(Bloc vide)", "(Empty block)", "(بطاقة فارغة)") },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(end = 8.dp, top = 2.dp),
                    )
                }

                // Statuts indépendants (toujours accessibles en 1 toucher)
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, end = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    SendStatusPill(
                        status = block.sendStatus,
                        destination = block.sentDestination,
                        sentAt = block.sentAt,
                        compact = block.isCollapsed,
                        onClick = onCycleSend,
                    )
                    ValidityStatusPill(
                        status = block.validityStatus,
                        onClick = onCycleValidity,
                    )
                    ProgressStatusPill(
                        status = block.progressStatus,
                        onClick = onCycleProgress,
                    )
                    if (block.isModifiedSinceSent) {
                        ModifiedSinceSentBadge()
                    }
                }

                // Mode agrandi : texte sélectionnable complet + tags + barre d'actions
                if (reduceAnimations) {
                    if (!block.isCollapsed) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp),
                        ) {
                            BlockExpandedContent(
                                block = block,
                                onEdit = onEdit,
                                onAi = onAi,
                                onDuplicate = onDuplicate,
                                onMove = onMove,
                                onShare = onShare,
                                onTogglePin = onTogglePin,
                                onMoveUp = onMoveUp,
                                onMoveDown = onMoveDown,
                                canMoveUp = canMoveUp,
                                canMoveDown = canMoveDown,
                                onDelete = onDelete,
                            )
                        }
                    }
                } else {
                    AnimatedVisibility(visible = !block.isCollapsed) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp),
                        ) {
                            BlockExpandedContent(
                                block = block,
                                onEdit = onEdit,
                                onAi = onAi,
                                onDuplicate = onDuplicate,
                                onMove = onMove,
                                onShare = onShare,
                                onTogglePin = onTogglePin,
                                onMoveUp = onMoveUp,
                                onMoveDown = onMoveDown,
                                canMoveUp = canMoveUp,
                                canMoveDown = canMoveDown,
                                onDelete = onDelete,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BlockExpandedContent(
    block: BlockEntity,
    onEdit: () -> Unit,
    onAi: () -> Unit,
    onDuplicate: () -> Unit,
    onMove: () -> Unit,
    onShare: () -> Unit,
    onTogglePin: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onDelete: () -> Unit,
) {
                        val lang = LocalAppLanguage.current
                        val s = LocalStrings.current
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(modifier = Modifier.height(10.dp))

                        SelectionContainer {
                            Text(
                                text = block.content.ifBlank { CompanionCopy.t(lang, "(Bloc vide)", "(Empty block)", "(بطاقة فارغة)") },
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = if (block.type == BlockType.CODE) MonoFontFamily
                                    else MaterialTheme.typography.bodyLarge.fontFamily,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(end = 8.dp),
                            )
                        }

                        if (block.tags.isNotEmpty()) {
                            FlowRow(
                                modifier = Modifier.padding(top = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                block.tags.forEach { tag ->
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                    ) {
                                        Text(
                                            text = "#$tag",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                            }
                        }

                        if (block.usedBlockIds.isNotEmpty()) {
                            Text(
                                text = CompanionCopy.t(
                                    lang,
                                    "Sources utilisées : ${block.usedBlockIds.size} bloc(s)",
                                    "Used sources: ${block.usedBlockIds.size} block(s)",
                                    "المصادر المستخدمة: ${block.usedBlockIds.size} بطاقة",
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Barre d'actions complète (48dp touch targets, retour à la ligne fluide sur petits écrans)
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(0.dp),
                            verticalArrangement = Arrangement.spacedBy(0.dp),
                        ) {
                            IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_block_button")) {
                                Icon(Icons.Outlined.Edit, contentDescription = s.common.edit, modifier = Modifier.size(20.dp))
                            }
                            IconButton(onClick = onAi, modifier = Modifier.testTag("ai_block_button")) {
                                Icon(
                                    Icons.Outlined.AutoAwesome,
                                    contentDescription = CompanionCopy.t(lang, "Action IA", "AI Action", "إجراء ذكي"),
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            IconButton(onClick = onDuplicate) {
                                Icon(Icons.Outlined.FileCopy, contentDescription = s.common.duplicate, modifier = Modifier.size(19.dp))
                            }
                            IconButton(onClick = onMove) {
                                Icon(Icons.AutoMirrored.Outlined.DriveFileMove, contentDescription = s.project.moveBlocks, modifier = Modifier.size(20.dp))
                            }
                            IconButton(onClick = onShare) {
                                Icon(Icons.Outlined.Share, contentDescription = s.common.share, modifier = Modifier.size(19.dp))
                            }
                            IconButton(onClick = onTogglePin) {
                                Icon(
                                    imageVector = if (block.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                                    contentDescription = if (block.isPinned) s.home.unpinProject else s.home.pinProject,
                                    tint = if (block.isPinned) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                            if (canMoveUp) {
                                IconButton(onClick = onMoveUp) {
                                    Icon(Icons.Outlined.ArrowUpward, contentDescription = CompanionCopy.t(lang, "Monter", "Move up", "للأعلى"), modifier = Modifier.size(18.dp))
                                }
                            }
                            if (canMoveDown) {
                                IconButton(onClick = onMoveDown) {
                                    Icon(Icons.Outlined.ArrowDownward, contentDescription = CompanionCopy.t(lang, "Descendre", "Move down", "للأسفل"), modifier = Modifier.size(18.dp))
                                }
                            }
                            IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_block_button")) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = s.common.delete,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
}
