package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.Upcoming
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.companion.CompanionCopy
import com.example.data.i18n.LocalAppLanguage
import com.example.data.i18n.LocalStrings
import com.example.data.i18n.label
import com.example.data.model.ProgressStatus
import com.example.data.model.SendDestination
import com.example.data.model.SendStatus
import com.example.data.model.ValidityStatus
import com.example.ui.theme.MfthThemeTokens
import com.example.util.DateFormatHelper

@Composable
fun StatusPill(
    label: String,
    icon: ImageVector,
    contentColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    testTag: String? = null,
) {
    val baseMod = modifier
        .let { if (onClick != null) it.minimumInteractiveComponentSize() else it }
        .let { if (testTag != null) it.testTag(testTag) else it }

    Surface(
        modifier = if (onClick != null) baseMod.clickable(onClick = onClick) else baseMod,
        shape = RoundedCornerShape(8.dp),
        color = containerColor,
        border = BorderStroke(0.5.dp, contentColor.copy(alpha = 0.25f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun SendStatusPill(
    status: SendStatus,
    destination: SendDestination? = null,
    sentAt: Long? = null,
    compact: Boolean = true,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val lang = LocalAppLanguage.current
    val colors = MfthThemeTokens.status
    val pair = if (status == SendStatus.SENT) colors.sent else colors.neutral
    val icon = if (status == SendStatus.SENT) Icons.AutoMirrored.Outlined.Send else Icons.Outlined.Upcoming
    val label = if (status == SendStatus.SENT && !compact) {
        buildString {
            append(status.label(lang))
            destination?.let { append(" · ${it.label(lang)}") }
            sentAt?.let { append(" (${DateFormatHelper.formatShort(it, lang)})") }
        }
    } else {
        status.label(lang)
    }
    StatusPill(
        label = label,
        icon = icon,
        contentColor = pair.content,
        containerColor = pair.container,
        onClick = onClick,
        modifier = modifier,
        testTag = "pill_send_status",
    )
}

@Composable
fun ValidityStatusPill(
    status: ValidityStatus,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val lang = LocalAppLanguage.current
    val colors = MfthThemeTokens.status
    val (pair, icon) = when (status) {
        ValidityStatus.VALID -> colors.valid to Icons.Outlined.CheckCircle
        ValidityStatus.INVALID -> colors.invalid to Icons.Outlined.Cancel
        ValidityStatus.TO_VERIFY -> colors.toVerify to Icons.AutoMirrored.Outlined.HelpOutline
    }
    StatusPill(
        label = status.label(lang),
        icon = icon,
        contentColor = pair.content,
        containerColor = pair.container,
        onClick = onClick,
        modifier = modifier,
        testTag = "pill_validity_status",
    )
}

@Composable
fun ProgressStatusPill(
    status: ProgressStatus,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val lang = LocalAppLanguage.current
    val colors = MfthThemeTokens.status
    val (pair, icon) = when (status) {
        ProgressStatus.TODO -> colors.neutral to Icons.Outlined.RadioButtonUnchecked
        ProgressStatus.IN_PROGRESS -> colors.inProgress to Icons.Outlined.HourglassTop
        ProgressStatus.DONE -> colors.valid to Icons.Outlined.TaskAlt
    }
    StatusPill(
        label = status.label(lang),
        icon = icon,
        contentColor = pair.content,
        containerColor = pair.container,
        onClick = onClick,
        modifier = modifier,
        testTag = "pill_progress_status",
    )
}

@Composable
fun ModifiedSinceSentBadge(modifier: Modifier = Modifier) {
    val s = LocalStrings.current
    val colors = MfthThemeTokens.status.toVerify
    StatusPill(
        label = s.project.modifiedSinceSent,
        icon = Icons.Outlined.EditNote,
        contentColor = colors.content,
        containerColor = colors.container,
        modifier = modifier,
        testTag = "badge_modified_since_sent",
    )
}
