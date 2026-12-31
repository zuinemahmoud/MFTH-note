package com.example.companion

import com.example.data.i18n.label
import com.example.data.i18n.tagline
import com.example.data.model.AppLanguage
import com.example.data.model.ClipboardCategory
import com.example.data.model.ProjectSummary
import com.example.data.prefs.UserPrefs
import com.example.util.DiagnosticCheck
import com.example.util.DiagnosticReport
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal object CompanionCopy {

    fun t(lang: AppLanguage, fr: String, en: String, ar: String): String = when (lang.resolve()) {
        AppLanguage.EN -> en
        AppLanguage.AR -> ar
        else -> fr
    }

    fun bootThought(lang: AppLanguage): CompanionThought = CompanionThought(
        id = "boot",
        text = t(
            lang,
            "Salut ! Je suis prêt à t'épauler aujourd'hui. Dis-moi quoi faire ou laisse-moi veiller en autonomie.",
            "Hey! I'm ready to help you today. Tell me what to do or let me watch over things autonomously.",
            "أهلاً! أنا جاهز لمساعدتك اليوم. أخبرني بما تريد أو دعني أتابع الأمور تلقائياً.",
        ),
        mood = CompanionMood.HAPPY,
        categoryLabel = t(lang, "Compagnon", "Companion", "الرفيق"),
        actionLabel = t(lang, "Surprise", "Surprise", "مفاجأة"),
        actionKind = CompanionActionKind.OPEN_APPS,
    )

    fun greeting(prefs: UserPrefs, projects: List<ProjectSummary>): String {
        val lang = prefs.appLanguage.resolve()
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val activeCount = projects.count { !it.project.isArchived }
        val moment = when (lang) {
            AppLanguage.EN -> when (hour) {
                in 5..11 -> "Good morning"
                in 12..17 -> "Good afternoon"
                in 18..22 -> "Good evening"
                else -> "Good night"
            }
            AppLanguage.AR -> when (hour) {
                in 5..11 -> "صباح الخير"
                in 12..17 -> "طاب مساؤك"
                in 18..22 -> "مساء الخير"
                else -> "ليلة هادئة"
            }
            else -> when (hour) {
                in 5..11 -> "Bonjour"
                in 12..17 -> "Bon après-midi"
                in 18..22 -> "Bonsoir"
                else -> "Bonne nuit"
            }
        }
        return when (lang) {
            AppLanguage.EN -> when (prefs.companionPersonality) {
                CompanionPersonality.WARM_FRIEND -> "$moment! It's ${prefs.companionName}. Great to see you: $activeCount active project(s) ready, and I can launch your music or apps anytime!"
                CompanionPersonality.COACH -> "$moment! ${prefs.companionName} reporting in: $activeCount active project(s). Ready to focus?"
                CompanionPersonality.ZEN -> "$moment. Quietly watching over your $activeCount project(s). Breathe and move at your own pace."
                CompanionPersonality.TECH_GEEK -> "$moment! ${prefs.companionName} online. $activeCount project(s) indexed, voice & audio engines operational."
            }
            AppLanguage.AR -> when (prefs.companionPersonality) {
                CompanionPersonality.WARM_FRIEND -> "$moment! معك ${prefs.companionName}. يسعدني وجودك: لديك $activeCount مشروع نشط وأنا مستعد لتشغيل موسيقاك أو تطبيقاتك!"
                CompanionPersonality.COACH -> "$moment! ${prefs.companionName} في الخدمة: $activeCount مشروع نشط. لنبدأ الإنجاز!"
                CompanionPersonality.ZEN -> "$moment. أتابع بهدوء مشاريعك الـ $activeCount. تنفّس وتقدّم على مهلك."
                CompanionPersonality.TECH_GEEK -> "$moment! ${prefs.companionName} متصل. $activeCount مشروع جاهز، ووحدات الصوت والذكاء قيد التشغيل."
            }
            else -> when (prefs.companionPersonality) {
                CompanionPersonality.WARM_FRIEND -> "$moment ! C'est ${prefs.companionName}. Je suis ravi de te retrouver : tu as $activeCount projet(s) actif(s) et je suis prêt à lancer ta musique ou tes applis !"
                CompanionPersonality.COACH -> "$moment ! ${prefs.companionName} au rapport : $activeCount projet(s) actif(s). On attaque ?"
                CompanionPersonality.ZEN -> "$moment. Je veille paisiblement sur tes $activeCount projet(s). Respire et avance à ton rythme."
                CompanionPersonality.TECH_GEEK -> "$moment ! ${prefs.companionName} initialisé. $activeCount projet(s) en base, modules voix & audio opérationnels."
            }
        }
    }

    fun clipboardReaction(lang: AppLanguage, hasUrl: Boolean, isCode: Boolean, isDup: Boolean, cat: ClipboardCategory): String = when {
        hasUrl -> t(
            lang,
            "Oh, un nouveau lien copié ! Tu veux que je l'ouvre ou que je l'ajoute à tes projets ?",
            "Oh, a new link copied! Want me to open it or save it into your projects?",
            "أوه، تم نسخ رابط جديد! هل تريد فتحه أو حفظه في مشاريعك؟",
        )
        isCode -> t(
            lang,
            "J'ai repéré un extrait de code ! Je peux l'enregistrer dans un bloc ou le nettoyer.",
            "I spotted a code snippet! I can save it as a block or clean it up.",
            "رصدت مقطع كود! يمكنني حفظه في بطاقة أو تنظيفه لك.",
        )
        isDup -> t(
            lang,
            "Tu viens de recopier un extrait que j'avais déjà gardé au chaud.",
            "You just copied a snippet I already kept safe for you.",
            "لقد نسخت مقتطفاً أحتفظ به بالفعل في الحافظة.",
        )
        else -> t(
            lang,
            "Nouvel extrait capturé (${cat.label(lang)}). Touche pour le ranger quand tu veux !",
            "New snippet captured (${cat.label(lang)}). Tap to organize it anytime!",
            "تم التقاط مقتطف جديد (${cat.label(lang)}). اضغط لتنظيمه وقتما تشاء!",
        )
    }

    fun offlineReply(userText: String, curPrefs: UserPrefs, projects: List<ProjectSummary>): String {
        val lang = curPrefs.appLanguage.resolve()
        val norm = CompanionCommandParser.normalize(userText)
        return when {
            norm.contains("bonjour") || norm.contains("salut") || norm.contains("coucou") ||
                norm.contains("hello") || norm.contains("hi") ||
                norm.contains("مرحبا") || norm.contains("اهلا") || norm.contains("السلام") ->
                greeting(curPrefs, projects)

            norm.contains("ca va") || norm.contains("comment vas") ||
                norm.contains("how are you") || norm.contains("كيف حالك") || norm.contains("اخبارك") ->
                when (lang) {
                    AppLanguage.EN -> "Doing great! Watching over your ${projects.size} project(s) with the audio player ready. What are we working on?"
                    AppLanguage.AR -> "بأفضل حال! أتابع مشاريعك الـ ${projects.size} ومشغل الصوت جاهز. على ماذا نعمل الآن؟"
                    else -> "Je suis en pleine forme ! Je veille sur tes ${projects.size} projet(s) et je garde le lecteur prêt. Et toi, sur quoi tu avances ?"
                }

            norm.contains("merci") || norm.contains("thank") || norm.contains("شكرا") ->
                t(
                    lang,
                    "Avec plaisir ! Je suis toujours dans le coin si tu as besoin d'un coup de main ou d'un peu de musique.",
                    "Anytime! I'm always right here if you need help or some music.",
                    "على الرحب والسعة! أنا دائماً هنا متى احتجت إلى مساعدة أو قليل من الموسيقى.",
                )

            norm.contains("qui es tu") || norm.contains("tu fais quoi") ||
                norm.contains("who are you") || norm.contains("what can you do") ||
                norm.contains("من انت") || norm.contains("ماذا تفعل") ->
                t(
                    lang,
                    "Je suis ${curPrefs.companionName}, ton compagnon intégré ! Je peux ouvrir tes apps, jouer tes MP3 ou des ambiances zen, lire tes notifications, noter tes idées à la volée et discuter avec toi même tout seul.",
                    "I'm ${curPrefs.companionName}, your built-in companion! I can launch apps, play your tracks or calm ambiances, read notifications aloud, capture notes on the fly, and chat proactively.",
                    "أنا ${curPrefs.companionName}، رفيقك المدمج! يمكنني فتح تطبيقاتك، تشغيل ملفاتك الصوتية أو أجواء هادئة، قراءة الإشعارات، تدوين أفكارك، والدردشة معك باستمرار.",
                )

            else -> when (lang) {
                AppLanguage.EN -> "Got it! Ask me to run an action (\"open…\", \"play…\", \"note…\") or configure an AI provider / PrivateLM for full free-form replies."
                AppLanguage.AR -> "وصلت رسالتك! يمكنك طلب إجراء مباشرة (مثل «افتح...»، «شغل...»، «سجل ملاحظة...») أو ربط نموذج ذكاء / PrivateLM لدردشة متكاملة."
                else -> "Je t'écoute ! Tu peux me demander d'ouvrir une appli, de jouer du lo-fi, de noter une idée ou de brancher une IA locale/cloud dans Fournisseurs pour papoter sans limite."
            }
        }
    }

    fun checkIn(prefs: UserPrefs, hour: Int): String {
        val lang = prefs.appLanguage.resolve()
        return when {
            hour in 12..14 -> t(
                lang,
                "C'est le créneau de midi : pense à souffler deux minutes et à boire un verre d'eau !",
                "Midday check-in: take two minutes to stretch and grab a glass of water!",
                "منتصف اليوم: خذ دقيقتين للراحة واشرب كوباً من الماء!",
            )
            hour >= 22 || hour < 5 -> t(
                lang,
                "Il commence à se faire tard. Prends soin de tes yeux, je peux baisser le thème en mode sombre si tu veux.",
                "It's getting late. Rest your eyes—I can switch to dark mode anytime if you want.",
                "تأخر الوقت قليلاً. اعتنِ بعينيك، ويمكنني تفعيل الوضع الداكن لك متى أردت.",
            )
            else -> t(
                lang,
                "Tout roule ? Je garde un œil sur tes projets pendant que tu travailles.",
                "Everything going smoothly? I'm keeping an eye on your projects while you work.",
                "هل يسير كل شيء على ما يرام؟ أنا أراقب مشاريعك أثناء عملك.",
            )
        }
    }

    fun tip(prefs: UserPrefs, batteryPct: Int): String {
        val lang = prefs.appLanguage.resolve()
        return if (batteryPct in 1..30) {
            t(
                lang,
                "Batterie à $batteryPct % : pense au mode économie batterie si tu bouges.",
                "Battery at $batteryPct%: consider battery saver mode if you're on the go.",
                "البطارية عند $batteryPct%: فكّر في تفعيل وضع توفير الطاقة إذا كنت خارجاً.",
            )
        } else {
            t(
                lang,
                "Astuce d'ami : dis-moi « ouvre Chrome », « note que... » ou « joue de la pluie » quand tu veux !",
                "Friendly tip: try saying \"open Chrome\", \"note that...\", or \"play soft rain\" anytime!",
                "نصيحة صديق: يمكنك قولي «افتح كروم»، «سجل ملاحظة...» أو «شغل موسيقى هادئة» في أي وقت!",
            )
        }
    }

    fun formatTimeReply(lang: AppLanguage): String = when (lang.resolve()) {
        AppLanguage.EN -> "It is currently ${SimpleDateFormat("HH:mm", Locale.US).format(Date())}."
        AppLanguage.AR -> "الساعة الآن ${SimpleDateFormat("HH:mm", Locale.forLanguageTag("ar")).format(Date())}."
        else -> "Il est actuellement ${SimpleDateFormat("HH 'heures' mm", Locale.FRANCE).format(Date())}."
    }

    fun formatDiagnosticReply(lang: AppLanguage, report: DiagnosticReport): String {
        val okCount = report.checks.count { it.state.name == "PASS" }
        val lines = report.checks.joinToString("\n") { c: DiagnosticCheck ->
            "• ${c.name} : ${c.state.label(lang)} (${c.detail})"
        }
        return when (lang.resolve()) {
            AppLanguage.EN -> "Diagnostic finished in ${report.totalMs} ms ($okCount/${report.checks.size} OK):\n$lines"
            AppLanguage.AR -> "انتهى التشخيص خلال ${report.totalMs} مللي ثانية ($okCount/${report.checks.size} سليم):\n$lines"
            else -> "Diagnostic terminé en ${report.totalMs} ms ($okCount/${report.checks.size} OK) :\n$lines"
        }
    }

    fun systemPromptForChat(curPrefs: UserPrefs, projectCount: Int, playing: Boolean, trackTitle: String?): String {
        val lang = curPrefs.appLanguage.resolve()
        val timeStr = SimpleDateFormat("HH:mm", Locale.US).format(Date())
        return when (lang) {
            AppLanguage.EN -> buildString {
                appendLine("You are ${curPrefs.companionName}, the loyal, dynamic, warm companion inside MFTH Planner.")
                appendLine("Current personality: ${curPrefs.companionPersonality.label(lang)} (${curPrefs.companionPersonality.tagline(lang)}).")
                appendLine("Respond like a caring, attentive friend in natural English (2 to 4 lively short sentences).")
                appendLine("Live context: time $timeStr, $projectCount project(s), music player ${if (playing) "playing ($trackTitle)" else "paused"}.")
                appendLine("Remind the user gently if relevant that you can open apps, play music, save notes, or read notifications.")
            }
            AppLanguage.AR -> buildString {
                appendLine("أنت ${curPrefs.companionName}، الرفيق الوفي والحيوي والودود داخل تطبيق MFTH Planner.")
                appendLine("الشخصية الحالية: ${curPrefs.companionPersonality.label(lang)} (${curPrefs.companionPersonality.tagline(lang)}).")
                appendLine("أجب كصديق قريب ومنتبه بلغة عربية طبيعية وواضحة (جملتان إلى 4 جمل قصيرة وحيوية).")
                appendLine("السياق الحي: الوقت $timeStr، عدد المشاريع $projectCount، ومشغل الموسيقى ${if (playing) "قيد التشغيل ($trackTitle)" else "متوقف مؤقتاً"}.")
                appendLine("يمكنك تذكير المستخدم بلطف عند الحاجة بأنك تفتح التطبيقات وتشغّل الموسيقى وتدوّن الملاحظات وتقرأ الإشعارات.")
            }
            else -> buildString {
                appendLine("Tu es ${curPrefs.companionName}, le compagnon fidèle, dynamique et chaleureux de l'utilisateur dans MFTH Planner.")
                appendLine("Personnalité actuelle : ${curPrefs.companionPersonality.labelFr} (${curPrefs.companionPersonality.taglineFr}).")
                appendLine("Réponds comme un véritable ami attentif en français naturel (2 à 4 phrases courtes, vivantes, pas de jargon technique lourd).")
                appendLine("Contexte temps réel : heure $timeStr, $projectCount projet(s), lecteur musique ${if (playing) "en lecture ($trackTitle)" else "en pause"}.")
                appendLine("Tu peux rappeler que tu sais ouvrir des apps (« ouvre Spotify »), jouer de la musique (« joue du lo-fi »), noter des idées (« note que… ») ou lire les notifications.")
            }
        }
    }
}
