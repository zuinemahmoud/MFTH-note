package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.unit.dp
import com.example.companion.CompanionActionKind
import com.example.companion.CompanionCopy
import com.example.companion.CompanionMood
import com.example.companion.CompanionThought
import com.example.companion.MusicPlayerState
import com.example.data.i18n.LocalAppLanguage
import com.example.data.i18n.LocalStrings
import com.example.data.i18n.label

@Composable
fun CompanionLivingOrb(
    mood: CompanionMood,
    isSpeaking: Boolean,
    isPlayingMusic: Boolean,
    batterySaverMode: Boolean,
    size: Dp = 52.dp,
    modifier: Modifier = Modifier,
) {
    val basePrimary = when (mood) {
        CompanionMood.HAPPY -> MaterialTheme.colorScheme.primary
        CompanionMood.CURIOUS -> MaterialTheme.colorScheme.tertiary
        CompanionMood.FOCUSED -> MaterialTheme.colorScheme.secondary
        CompanionMood.EXCITED -> Color(0xFFD97706)
        CompanionMood.CHILL -> Color(0xFF0E7C7B)
        CompanionMood.ALERT -> MaterialTheme.colorScheme.error
    }
    val secondaryGlow = MaterialTheme.colorScheme.secondary

    val pulse = if (batterySaverMode) {
        1f
    } else {
        val transition = rememberInfiniteTransition(label = "companion_orb_pulse")
        val target = when {
            isSpeaking -> 1.16f
            isPlayingMusic -> 1.10f
            else -> 1.05f
        }
        val duration = when {
            isSpeaking -> 550
            isPlayingMusic -> 900
            else -> 2200
        }
        val animated by transition.animateFloat(
            initialValue = 0.92f,
            targetValue = target,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = duration, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "orb_scale",
        )
        animated
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(size),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val radius = this.size.minDimension / 2f
            val center = Offset(this.size.width / 2f, this.size.height / 2f)

            // Halo respirant
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        basePrimary.copy(alpha = if (isSpeaking) 0.42f else 0.24f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = radius * pulse,
                ),
                radius = radius * pulse,
                center = center,
            )

            // Corps principal dégradé
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(basePrimary, secondaryGlow),
                    start = Offset(0f, 0f),
                    end = Offset(this.size.width, this.size.height),
                ),
                radius = radius * 0.72f,
                center = center,
            )

            // Reflet vivant intérieur
            drawCircle(
                color = Color.White.copy(alpha = if (isSpeaking) 0.34f else 0.20f),
                radius = radius * 0.22f * pulse.coerceAtMost(1.1f),
                center = Offset(center.x - radius * 0.20f, center.y - radius * 0.20f),
            )
        }
        if (isSpeaking || isPlayingMusic) {
            Icon(
                imageVector = if (isSpeaking) Icons.Outlined.GraphicEq else Icons.Outlined.MusicNote,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(size * 0.38f),
            )
        }
    }
}

@Composable
fun CompanionHomeCard(
    companionName: String,
    thought: CompanionThought,
    mood: CompanionMood,
    isSpeaking: Boolean,
    isListening: Boolean,
    musicState: MusicPlayerState,
    batterySaverMode: Boolean,
    onOpenCompanion: () -> Unit,
    onTriggerMic: () -> Unit,
    onSpeakOrSilence: () -> Unit,
    onSurprise: () -> Unit,
    onToggleMusic: () -> Unit,
    onNextTrack: () -> Unit,
    onActionClick: (CompanionActionKind) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lang = LocalAppLanguage.current
    val s = LocalStrings.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.32f),
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenCompanion)
            .testTag("home_companion_card"),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CompanionLivingOrb(
                    mood = mood,
                    isSpeaking = isSpeaking,
                    isPlayingMusic = musicState.isPlaying,
                    batterySaverMode = batterySaverMode,
                    size = 44.dp,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = companionName,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f),
                        ) {
                            Text(
                                text = mood.label(lang),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Text(
                        text = thought.text,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = onSpeakOrSilence,
                    modifier = Modifier.testTag("home_companion_tts_button"),
                ) {
                    Icon(
                        imageVector = if (isSpeaking) Icons.Outlined.StopCircle else Icons.AutoMirrored.Outlined.VolumeUp,
                        contentDescription = if (isSpeaking) s.voice.stopReadingBtn else s.voice.readAloudBtn,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                FilledTonalIconButton(
                    onClick = onTriggerMic,
                    modifier = Modifier.testTag("home_companion_mic_button"),
                ) {
                    Icon(
                        imageVector = if (isListening) Icons.Outlined.StopCircle else Icons.Outlined.Mic,
                        contentDescription = s.voice.dictateBtn,
                        tint = if (isListening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onSurprise)
                        .testTag("home_companion_surprise_chip"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Outlined.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(14.dp))
                        Text(s.companion.surpriseBtn, style = MaterialTheme.typography.labelSmall)
                    }
                }
                val actionLabel = thought.actionLabel
                if (!actionLabel.isNullOrBlank() && thought.actionKind != CompanionActionKind.NONE) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { onActionClick(thought.actionKind) },
                    ) {
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = s.common.open,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            if (musicState.isPlaying || musicState.currentTrack != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Outlined.MusicNote,
                        contentDescription = null,
                        tint = if (musicState.isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = musicState.currentTrack?.let { "${it.title} · ${it.artist}" }
                            ?: CompanionCopy.t(lang, "Lecteur prêt", "Player ready", "المشغل جاهز"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = onToggleMusic,
                        modifier = Modifier.testTag("home_mini_music_play"),
                    ) {
                        Icon(
                            if (musicState.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = CompanionCopy.t(lang, "Lecture / Pause", "Play / Pause", "تشغيل / إيقاف"),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = onNextTrack,
                        modifier = Modifier.testTag("home_mini_music_next"),
                    ) {
                        Icon(
                            Icons.Outlined.SkipNext,
                            contentDescription = s.common.next,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
