package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.ViewKanban
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.i18n.LocalAppLanguage
import com.example.data.i18n.LocalStrings
import com.example.data.i18n.displayLabel
import com.example.data.model.AppLanguage
import com.example.data.model.ThemePalette
import kotlinx.coroutines.delay

@Composable
fun MfthSplashOverlay(
    visible: Boolean,
    batterySaverMode: Boolean,
    onFinished: () -> Unit,
) {
    var showLogo by remember { mutableStateOf(false) }
    val s = LocalStrings.current

    LaunchedEffect(visible, batterySaverMode) {
        if (!visible) return@LaunchedEffect
        showLogo = true
        delay(if (batterySaverMode) 220L else 1100L)
        showLogo = false
        delay(if (batterySaverMode) 80L else 280L)
        onFinished()
    }

    val logoScale by animateFloatAsState(
        targetValue = if (showLogo) 1f else 0.90f,
        animationSpec = tween(if (batterySaverMode) 80 else 420),
        label = "splash_logo_scale",
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(if (batterySaverMode) 80 else 280)),
        exit = fadeOut(animationSpec = tween(if (batterySaverMode) 80 else 320)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedVisibility(
                visible = showLogo,
                enter = fadeIn(animationSpec = tween(if (batterySaverMode) 80 else 360)),
                exit = fadeOut(animationSpec = tween(if (batterySaverMode) 80 else 260)),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .padding(24.dp)
                        .scale(logoScale),
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.primary,
                        shadowElevation = 6.dp,
                        modifier = Modifier.size(84.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "M",
                                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                    Text(
                        text = "MFTH Studio",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = s.common.appName,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = s.home.greetingSub,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

private data class OnboardingStep(
    val title: String,
    val badge: String,
    val icon: ImageVector,
    val summary: String,
    val bullets: List<String>,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingTutorialDialog(
    onComplete: () -> Unit,
    currentLanguage: AppLanguage? = null,
    onSelectLanguage: ((AppLanguage) -> Unit)? = null,
) {
    val s = LocalStrings.current
    val lang = LocalAppLanguage.current
    val steps = remember(lang) {
        when (lang) {
            AppLanguage.EN -> listOf(
                OnboardingStep(
                    title = "1. Projects, sections & 3 statuses",
                    badge = "10 sec overview",
                    icon = Icons.Outlined.ViewKanban,
                    summary = s.home.onboardingStep1Desc,
                    bullets = listOf(
                        "Each block has 3 tappable status pills: Sent, Validity, and Progress.",
                        "Long-press a block to enable multi-selection, merge, or batch updates.",
                        "Organize, pin, or assemble a full final prompt completely offline.",
                    ),
                ),
                OnboardingStep(
                    title = "2. Auto Clipboard & Smart Popup",
                    badge = "Fast workflow",
                    icon = Icons.Outlined.ContentPaste,
                    summary = "Snippets copied in other apps are automatically captured and classified when you return.",
                    bullets = listOf(
                        "Instant local sorting: Links, Code, Prompts, Contact, Tasks, Data.",
                        "Tap the lightning icon ⚡ or the draggable floating quick button.",
                        "${ThemePalette.entries.size} light/dark themes and sensitive secrets filtered automatically.",
                    ),
                ),
                OnboardingStep(
                    title = "3. AI Mode A/B & Living Companion",
                    badge = "Flexible & smart",
                    icon = Icons.Outlined.AutoAwesome,
                    summary = s.home.onboardingStep3Desc,
                    bullets = listOf(
                        "Mode A: OpenAI, Anthropic, Groq, OpenRouter — keys encrypted via Android Keystore.",
                        "Mode B: auto-connect PrivateLM, Ollama, LM Studio, or llama.cpp locally.",
                        "Talk to your companion, launch apps, play music, and hear notifications.",
                    ),
                ),
            )
            AppLanguage.AR -> listOf(
                OnboardingStep(
                    title = "1. المشاريع، الأقسام و3 حالات مستقلة",
                    badge = "في 10 ثوانٍ",
                    icon = Icons.Outlined.ViewKanban,
                    summary = s.home.onboardingStep1Desc,
                    bullets = listOf(
                        "كل بطاقة تعرض 3 شارات تفاعلية: الإرسال، الصلاحية، والإنجاز.",
                        "اضغط مطولاً على أي بطاقة لتفعيل التحديد المتعدد والدمج والتعديل الجماعي.",
                        "رتّب وثبّت وجمّع الأمر النهائي كاملاً حتى دون اتصال بالإنترنت.",
                    ),
                ),
                OnboardingStep(
                    title = "2. الحافظة التلقائية والنافذة الذكية",
                    badge = "إنتاجية عالية",
                    icon = Icons.Outlined.ContentPaste,
                    summary = "كل نص تنسخه من تطبيقات أخرى يتم التقاطه وتصنيفه تلقائياً عند العودة.",
                    bullets = listOf(
                        "تصنيف محلي فوري: روابط، كود، أوامر ذكية، تواصل، مهام، بيانات.",
                        "اضغط أيقونة البرق ⚡ أو استخدم زر الوصول السريع العائم داخل التطبيق.",
                        "${ThemePalette.entries.size} مظهراً فاتحاً وداكناً مع تصفية المفاتيح السرية تلقائياً.",
                    ),
                ),
                OnboardingStep(
                    title = "3. الذكاء A/B والرفيق الحي",
                    badge = "مرن وذكي",
                    icon = Icons.Outlined.AutoAwesome,
                    summary = s.home.onboardingStep3Desc,
                    bullets = listOf(
                        "الوضع A: واجهات OpenAI و Anthropic و Groq بمفاتيح مشفرة عبر Keystore.",
                        "الوضع B: اتصال تلقائي بخوادم PrivateLM و Ollama و LM Studio المحلية.",
                        "تحدّث مع رفيقك، افتح التطبيقات، شغّل الموسيقى، واستمع للإشعارات.",
                    ),
                ),
            )
            else -> listOf(
                OnboardingStep(
                    title = "1. Projets, rubriques & 3 statuts",
                    badge = "En 10 secondes",
                    icon = Icons.Outlined.ViewKanban,
                    summary = "Regroupez vos idées, notes, liens et morceaux de code sous forme de blocs réorganisables.",
                    bullets = listOf(
                        "Chaque bloc affiche 3 pastilles cliquables : Envoi, Validité, Avancement.",
                        "Appuyez longuement sur un bloc pour activer la sélection multiple.",
                        "Réorganisez, épinglez ou assemblez un prompt final complet même sans réseau.",
                    ),
                ),
                OnboardingStep(
                    title = "2. Presse-papiers auto & Popup intelligent",
                    badge = "Productivité rapide",
                    icon = Icons.Outlined.ContentPaste,
                    summary = "Vos copies réalisées dans d'autres applications sont capturées et classées automatiquement au retour.",
                    bullets = listOf(
                        "Classement local instantané : Liens, Code, Prompts, Contact, Tâches, Données.",
                        "Touchez l'éclair ⚡ en haut ou le bouton flottant déplaçable pour vos accès rapides.",
                        "${ThemePalette.entries.size} thèmes clair/sombre et données sensibles filtrées par défaut.",
                    ),
                ),
                OnboardingStep(
                    title = "3. IA Mode A, Mode B & Compagnon",
                    badge = "Selon vos besoins",
                    icon = Icons.Outlined.AutoAwesome,
                    summary = "Utilisez vos API personnalisées (Mode A), vos serveurs locaux (Mode B) et votre compagnon vocal.",
                    bullets = listOf(
                        "Mode A : OpenAI, Anthropic, Groq, OpenRouter… clés chiffrées par Android Keystore.",
                        "Mode B : connexion auto PrivateLM, Ollama, LM Studio ou llama.cpp.",
                        "Parlez au compagnon, écoutez vos notifications et pilotez la musique hors ligne.",
                    ),
                ),
            )
        }
    }

    var page by remember { mutableIntStateOf(0) }
    val step = steps[page]

    AlertDialog(
        onDismissRequest = onComplete,
        modifier = Modifier.testTag("onboarding_tutorial_dialog"),
        icon = {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(step.icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = "${step.badge} (${page + 1}/${steps.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                Text(step.title, style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (page == 0 && currentLanguage != null && onSelectLanguage != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    Icons.Outlined.Translate,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(s.home.onboardingPickLangTitle, style = MaterialTheme.typography.labelMedium)
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                AppLanguage.entries.forEach { option ->
                                    FilterChip(
                                        selected = option == currentLanguage,
                                        onClick = { onSelectLanguage(option) },
                                        label = { Text(option.displayLabel(lang)) },
                                        modifier = Modifier.testTag("onboarding_lang_${option.name.lowercase()}"),
                                    )
                                }
                            }
                        }
                    }
                }
                LinearProgressIndicator(
                    progress = { (page + 1).toFloat() / steps.size.toFloat() },
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp)),
                )
                Text(step.summary, style = MaterialTheme.typography.bodyMedium)
                step.bullets.forEach { bullet ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = bullet,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (page < steps.lastIndex) {
                Button(onClick = { page++ }, modifier = Modifier.testTag("onboarding_next_button")) {
                    Text(s.home.onboardingNext)
                }
            } else {
                Button(onClick = onComplete, modifier = Modifier.testTag("onboarding_finish_button")) {
                    Icon(Icons.Outlined.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(s.home.onboardingStart)
                }
            }
        },
        dismissButton = {
            if (page > 0) {
                OutlinedButton(
                    onClick = { page-- },
                    modifier = Modifier.testTag("onboarding_prev_button"),
                ) { Text(s.common.previous) }
            } else {
                TextButton(
                    onClick = onComplete,
                    modifier = Modifier.testTag("onboarding_skip_button"),
                ) { Text(s.home.onboardingSkip) }
            }
        },
    )
}
