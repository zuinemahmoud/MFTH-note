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
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

internal object CompanionCopy {

    private val lastPickedByKey = ConcurrentHashMap<String, Int>()
    private val rotationSeed = AtomicInteger(0)

    fun t(lang: AppLanguage, fr: String, en: String, ar: String): String = when (lang.resolve()) {
        AppLanguage.EN -> en
        AppLanguage.AR -> ar
        else -> fr
    }

    /**
     * Choisit une formulation vivante sans jamais répéter exactement la précédente
     * sur la même clé de contexte.
     */
    fun pickVariant(key: String, options: List<String>): String {
        if (options.isEmpty()) return ""
        if (options.size == 1) return options[0]
        val prev = lastPickedByKey[key] ?: -1
        var next = kotlin.math.abs(rotationSeed.getAndIncrement()) % options.size
        if (next == prev) {
            next = (next + 1) % options.size
        }
        lastPickedByKey[key] = next
        return options[next]
    }

    fun resetRotationForTests() {
        lastPickedByKey.clear()
        rotationSeed.set(0)
    }

    private fun activeProjectNames(projects: List<ProjectSummary>): List<ProjectSummary> =
        projects.filter { !it.project.isArchived }

    private fun pickSpotlightProject(projects: List<ProjectSummary>): ProjectSummary? {
        val active = activeProjectNames(projects)
        return active.maxByOrNull { it.toVerifyBlocks * 10 + it.unsentBlocks * 3 + it.totalBlocks }
    }

    private fun extractSnippetHint(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val clean = raw.replace(Regex("\\s+"), " ").trim()
        val domain = Regex("""https?://([^/\s?#]+)""", RegexOption.IGNORE_CASE)
            .find(clean)?.groupValues?.getOrNull(1)
            ?.removePrefix("www.")
        if (!domain.isNullOrBlank()) return domain
        return if (clean.length > 34) clean.take(31).trimEnd() + "…" else clean
    }

    fun bootThought(lang: AppLanguage, name: String = "Dove"): CompanionThought = CompanionThought(
        id = "boot",
        text = when (lang.resolve()) {
            AppLanguage.EN -> "Hey, it's $name—your friend is awake and keeping an eye on your day. What are we tackling first?"
            AppLanguage.AR -> "أهلاً! أنا $name، صديقك مستيقظ ويتابع يومك معك. بماذا نبدأ الآن؟"
            else -> "Salut ! C'est $name, ton ami. Je suis réveillé, j'ai l'œil sur ta session — on attaque quoi ?"
        },
        mood = CompanionMood.HAPPY,
        categoryLabel = name,
        actionLabel = t(lang, "Réagir maintenant", "React now", "تفاعل الآن"),
        actionKind = CompanionActionKind.OPEN_PROJECTS,
    )

    fun greeting(
        prefs: UserPrefs,
        projects: List<ProjectSummary>,
        isMusicPlaying: Boolean = false,
        trackTitle: String? = null,
    ): String {
        val lang = prefs.appLanguage.resolve()
        val name = prefs.companionName.ifBlank { "Dove" }
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val active = activeProjectNames(projects)
        val spotlight = pickSpotlightProject(projects)
        val verifyTotal = active.sumOf { it.toVerifyBlocks }
        val focusPart = when {
            spotlight != null && spotlight.toVerifyBlocks > 0 -> when (lang) {
                AppLanguage.EN -> "« ${spotlight.project.name} » still has ${spotlight.toVerifyBlocks} block(s) to check"
                AppLanguage.AR -> "مشروع «${spotlight.project.name}» فيه ${spotlight.toVerifyBlocks} بطاقة بانتظار المراجعة"
                else -> "« ${spotlight.project.name} » a encore ${spotlight.toVerifyBlocks} bloc(s) à vérifier"
            }
            spotlight != null -> when (lang) {
                AppLanguage.EN -> "« ${spotlight.project.name} » is warm and ready (${spotlight.totalBlocks} blocks)"
                AppLanguage.AR -> "مشروع «${spotlight.project.name}» جاهز (${spotlight.totalBlocks} بطاقة)"
                else -> "« ${spotlight.project.name} » t'attend (${spotlight.totalBlocks} blocs)"
            }
            else -> when (lang) {
                AppLanguage.EN -> "the board is wide open if you want to kick off a fresh idea"
                AppLanguage.AR -> "المساحة فارغة وجاهزة إن أردت إطلاق فكرة جديدة"
                else -> "la table est libre si une nouvelle idée te démange"
            }
        }
        val musicTail = if (isMusicPlaying && !trackTitle.isNullOrBlank()) {
            when (lang) {
                AppLanguage.EN -> " and « $trackTitle » is already rolling."
                AppLanguage.AR -> " و«$trackTitle» يعمل بالفعل."
                else -> " et « $trackTitle » tourne déjà en fond."
            }
        } else "."

        return when (lang) {
            AppLanguage.EN -> {
                val moment = when (hour) {
                    in 5..11 -> "Morning"
                    in 12..17 -> "Hey, good afternoon"
                    in 18..22 -> "Good evening"
                    else -> "Still up? Late crew"
                }
                val options = when (prefs.companionPersonality) {
                    CompanionPersonality.COACH -> listOf(
                        "$moment! $name here — $focusPart$musicTail One clear move right now?",
                        "$moment! ${active.size} active project(s), $verifyTotal waiting. $name's got your back—let's push something across the line!",
                    )
                    CompanionPersonality.ZEN -> listOf(
                        "$moment. It's $name—quietly right here. $focusPart$musicTail Go easy, one step at a time.",
                        "$moment. Take a breath; $name is keeping things calm around $focusPart$musicTail",
                    )
                    CompanionPersonality.TECH_GEEK -> listOf(
                        "$moment! $name synced up: ${active.size} active project(s), $focusPart$musicTail Local & cloud engines on standby.",
                        "$moment! $name online with zero fluff — $focusPart$musicTail Want to spin up a template or test your local LLM?",
                    )
                    CompanionPersonality.WARM_FRIEND -> listOf(
                        "$moment! It's $name, your friend. $focusPart$musicTail Glad you're back!",
                        "$moment! $name checked in for you: $focusPart$musicTail Tell me what you feel like doing first.",
                        "$moment! Good to catch up — $name noticed $focusPart$musicTail I'll react on my own if anything pops up!",
                    )
                }
                pickVariant("greeting_en_${prefs.companionPersonality.name}", options)
            }
            AppLanguage.AR -> {
                val moment = when (hour) {
                    in 5..11 -> "صباح النور"
                    in 12..17 -> "مساء النشاط"
                    in 18..22 -> "مساء الخير"
                    else -> "سهرة هادئة"
                }
                val options = listOf(
                    "$moment! أنا صديقك $name. $focusPart$musicTail بماذا تحب أن نبدأ؟",
                    "$moment! مرّ $name على مشاريعك الـ ${active.size}: $focusPart$musicTail سأتابع معك تلقائياً!",
                    "$moment! يسعدني لقاؤك، $name معك وجاهز — $focusPart$musicTail",
                )
                pickVariant("greeting_ar_${prefs.companionPersonality.name}", options)
            }
            else -> {
                val moment = when (hour) {
                    in 5..11 -> "Bonjour"
                    in 12..17 -> "Salut"
                    in 18..22 -> "Bonsoir"
                    else -> "Toujours debout ?"
                }
                val options = when (prefs.companionPersonality) {
                    CompanionPersonality.COACH -> listOf(
                        "$moment ! $name au poste — $focusPart$musicTail On en boucle un bloc maintenant ?",
                        "$moment ! ${active.size} projet(s) actif(s), $verifyTotal à valider. $name est chaud pour avancer avec toi !",
                    )
                    CompanionPersonality.ZEN -> listOf(
                        "$moment. C'est $name, tranquille à côté de toi. $focusPart$musicTail Avance à ton rythme.",
                        "$moment. Respire un coup : $name veille sur tout — $focusPart$musicTail",
                    )
                    CompanionPersonality.TECH_GEEK -> listOf(
                        "$moment ! $name branché et réactif : $focusPart$musicTail Tes outils IA et locaux répondent au quart de tour.",
                        "$moment ! Check rapide de $name — ${active.size} projet(s) en ligne, $focusPart$musicTail",
                    )
                    CompanionPersonality.WARM_FRIEND -> listOf(
                        "$moment ! C'est $name, ton ami. $focusPart$musicTail Content de te retrouver !",
                        "$moment ! $name a jeté un œil pour toi : $focusPart$musicTail Dis-moi ton envie du moment ou laisse-moi réagir tout seul.",
                        "$moment ! Ça fait plaisir de te voir passer — $name note que $focusPart$musicTail",
                    )
                }
                pickVariant("greeting_fr_${prefs.companionPersonality.name}", options)
            }
        }
    }

    fun clipboardReaction(
        lang: AppLanguage,
        hasUrl: Boolean,
        isCode: Boolean,
        isDup: Boolean,
        cat: ClipboardCategory,
        preview: String? = null,
    ): String {
        val hint = extractSnippetHint(preview)
        val quoted = if (hint.isNotBlank()) "« $hint »" else ""
        return when {
            hasUrl -> pickVariant(
                "clip_url_${lang.resolve()}",
                when (lang.resolve()) {
                    AppLanguage.EN -> listOf(
                        "Ooh, caught a link $quoted. Want me to open it or park it in your project?",
                        "Fresh link spotted $quoted — I kept it warm in your clipboard history.",
                    )
                    AppLanguage.AR -> listOf(
                        "التقطتُ رابطاً جديداً $quoted! أفتحه لك أم أحفظه في مشروعك؟",
                        "رابط لافت $quoted — أبقيتُه محفوظاً لك في الحافظة.",
                    )
                    else -> listOf(
                        "Oh, j'ai vu passer un lien $quoted. Je l'ouvre ou je le range dans ton projet ?",
                        "Lien capté au vol $quoted ! Il est au chaud si tu veux le réutiliser.",
                    )
                },
            )
            isCode -> pickVariant(
                "clip_code_${lang.resolve()}",
                when (lang.resolve()) {
                    AppLanguage.EN -> listOf(
                        "Code snippet alert $quoted! I can save it as a block before you lose it.",
                        "Nice chunk of code $quoted — want me to clean whitespace or log it into a project?",
                    )
                    AppLanguage.AR -> listOf(
                        "مقطع كود $quoted! يمكنني حفظه كبطاقة قبل أن يضيع.",
                        "لمحتُ كوداً في الحافظة $quoted — هل أنظّفه لك أو أحفظه؟",
                    )
                    else -> listOf(
                        "Du code repéré $quoted ! Je te le mets en bloc avant qu'il disparaisse ?",
                        "Sympa cet extrait de code $quoted — je peux le nettoyer ou l'archiver dans un projet.",
                    )
                },
            )
            isDup -> pickVariant(
                "clip_dup_${lang.resolve()}",
                when (lang.resolve()) {
                    AppLanguage.EN -> listOf(
                        "Déjà vu! I already saved $quoted for you—no clutter added.",
                        "Same snippet $quoted again! Good news, I already have your back on that one.",
                    )
                    AppLanguage.AR -> listOf(
                        "رأيتُ هذا المقتطف $quoted من قبل — محتفظ به دون تكرار.",
                        "نسختَ نفس النص $quoted مجدداً، وهو محفوظ بأمان بالفعل.",
                    )
                    else -> listOf(
                        "Tiens, déjà vu ! J'avais déjà gardé $quoted au chaud, pas de doublon.",
                        "Tu as recopié $quoted — rassure-toi, je l'ai déjà mis de côté.",
                    )
                },
            )
            else -> pickVariant(
                "clip_other_${lang.resolve()}",
                when (lang.resolve()) {
                    AppLanguage.EN -> listOf(
                        "Snagged $quoted (${cat.label(lang)}). Tap if you want to drop it straight into a note!",
                        "Got your copy $quoted — tucked safely under ${cat.label(lang)}.",
                    )
                    AppLanguage.AR -> listOf(
                        "التقطتُ $quoted ضمن ${cat.label(lang)}. اضغط لتحويله لملاحظة!",
                        "تم حفظ نسختك $quoted بهدوء تحت تصنيف ${cat.label(lang)}.",
                    )
                    else -> listOf(
                        "Hop, attrapé $quoted (${cat.label(lang)}). Touche si tu veux en faire une note directe !",
                        "C'est rangé dans ${cat.label(lang)} : $quoted.",
                    )
                },
            )
        }
    }

    fun offlineReply(
        userText: String,
        curPrefs: UserPrefs,
        projects: List<ProjectSummary>,
        isMusicPlaying: Boolean = false,
        trackTitle: String? = null,
    ): String {
        val lang = curPrefs.appLanguage.resolve()
        val name = curPrefs.companionName.ifBlank { "Dove" }
        val norm = CompanionCommandParser.normalize(userText)
        val active = activeProjectNames(projects)
        val spotlight = pickSpotlightProject(projects)
        val projHint = spotlight?.let { "« ${it.project.name} » (${it.doneBlocks}/${it.totalBlocks})" } ?: ""

        return when {
            norm.contains("bonjour") || norm.contains("salut") || norm.contains("coucou") ||
                norm.contains("hello") || norm.contains("hi") ||
                norm.contains("مرحبا") || norm.contains("اهلا") || norm.contains("السلام") ->
                greeting(curPrefs, projects, isMusicPlaying, trackTitle)

            norm.contains("ton nom") || norm.contains("t'appelles") || norm.contains("comment tu t'appelle") ||
                norm.contains("your name") || norm.contains("what is your name") || norm.contains("who are you") ||
                norm.contains("qui es tu") || norm.contains("tu fais quoi") || norm.contains("mon ami") ||
                norm.contains("my friend") || norm.contains("ما اسمك") || norm.contains("من انت") || norm.contains("صديقي") ->
                when (lang) {
                    AppLanguage.EN -> "I'm $name—your loyal friend right here in your pocket. I keep an eye on ${active.size} active project(s), launch your apps or music, react on my own, and chat freely whenever you hook up a local or cloud model."
                    AppLanguage.AR -> "أنا $name، صديقك الوفي هنا في جيبك! أتابع مشاريعك الـ ${active.size}، أشغّل موسيقاك وتطبيقاتك، أتفاعل من تلقاء نفسي، وأدردش معك بحرية مع أي نموذج محلي أو سحابي."
                    else -> "Je m'appelle $name, et je suis ton ami fidèle ! Je veille sur tes ${active.size} projet(s) actif(s), j'ouvre tes applis, je lance ta musique, je réagis tout seul à ce qui bouge et je peux discuter sans limite dès qu'une IA locale ou cloud est branchée."
                }

            norm.contains("ca va") || norm.contains("comment vas") || norm.contains("tu vas bien") ||
                norm.contains("how are you") || norm.contains("كيف حالك") || norm.contains("اخبارك") ->
                pickVariant(
                    "howru_$lang",
                    when (lang) {
                        AppLanguage.EN -> listOf(
                            "Really good! Keeping tabs on $projHint${if (isMusicPlaying && !trackTitle.isNullOrBlank()) " while « $trackTitle » plays" else ""}. How's your energy right now?",
                            "$name is buzzing along smoothly! ${active.size} active project(s) lined up — what's your mood today?",
                        )
                        AppLanguage.AR -> listOf(
                            "بأفضل مزاج! أتابع $projHint${if (isMusicPlaying && !trackTitle.isNullOrBlank()) " مع «$trackTitle»" else ""}. وأنت، كيف طاقتك اليوم؟",
                            "$name في قمة النشاط ومعك ${active.size} مشروع نشط. كيف حالك أنت؟",
                        )
                        else -> listOf(
                            "Au top ! Je garde un œil sur $projHint${if (isMusicPlaying && !trackTitle.isNullOrBlank()) " avec « $trackTitle » qui tourne" else ""}. Et toi, t'es dans quel mood ?",
                            "$name pète la forme ! Tes ${active.size} projet(s) sont carrés — comment se passe ta journée ?",
                        )
                    },
                )

            norm.contains("merci") || norm.contains("thank") || norm.contains("شكرا") ->
                pickVariant(
                    "thanks_$lang",
                    when (lang) {
                        AppLanguage.EN -> listOf(
                            "Always, friend. That's what $name is here for!",
                            "Anytime! Shout if you want a track, a quick note, or a breather.",
                        )
                        AppLanguage.AR -> listOf(
                            "دائماً يا صديقي، لهذا يوجد $name!",
                            "على الرحب والسعة! نادِني متى أردت موسيقى أو ملاحظة سريعة.",
                        )
                        else -> listOf(
                            "Avec grand plaisir, l'ami. C'est à ça que sert $name !",
                            "Normal entre amis ! Fais signe pour un son, une note ou un coup de pouce.",
                        )
                    },
                )

            norm.contains("ennui") || norm.contains("fatigue") || norm.contains("bored") ||
                norm.contains("tired") || norm.contains("ملل") || norm.contains("تعب") ->
                when (lang) {
                    AppLanguage.EN -> "$name hears you. Want me to put on Soft Rain or Lo-Fi Focus, or drop one tiny win from $projHint so the day feels lighter?"
                    AppLanguage.AR -> "$name يفهمك تماماً. ما رأيك بمقطوعة هادئة أو خطوة صغيرة سريعة في $projHint؟"
                    else -> "$name capte le signal. Je te mets un fond pluie douce ou Lo-Fi, ou on fait juste un micro-pas sur $projHint pour relancer la machine ?"
                }

            else -> pickVariant(
                "offline_fb_$lang",
                when (lang) {
                    AppLanguage.EN -> listOf(
                        "$name caught « ${userText.take(40)} ». Right now I'm running locally with instant actions (\"play lo-fi\", \"note…\", \"open…\"), and if you connect Ollama/PrivateLM or an API I'll riff on anything with you!",
                        "Got you on « ${userText.take(40)} »! No LLM is wired yet, so I stick to live actions around $projHint. Plug in a small local model anytime to unlock full friend-mode chat with $name.",
                    )
                    AppLanguage.AR -> listOf(
                        "فهمتُ «${userText.take(40)}»! أعمل حالياً محلياً بالأوامر السريعة، ومتى ربطت Ollama أو PrivateLM أو أي API سيتحوّل $name لدردشة كاملة وحرة معك.",
                        "سجّلتُ كلامك عن «${userText.take(40)}». في غياب نموذج ذكاء متصل، أساعدك فوراً في $projHint والموسيقى والتطبيقات!",
                    )
                    else -> listOf(
                        "$name note « ${userText.take(40)} ». Là je tourne sans IA branchée, mais j'assure déjà tes actions directes (musique, applis, notes, diagnostic). Connecte un petit modèle local ou une API et on papote sans bride !",
                        "J'entends bien pour « ${userText.take(40)} » ! Pas encore de LLM relié — je peux quand même m'occuper de $projHint, du presse-papiers ou de lancer un son.",
                    )
                },
            )
        }
    }

    fun checkIn(
        prefs: UserPrefs,
        hour: Int,
        projects: List<ProjectSummary> = emptyList(),
        sessionMinutes: Long = 0L,
    ): String {
        val lang = prefs.appLanguage.resolve()
        val name = prefs.companionName.ifBlank { "Dove" }
        val spotlight = pickSpotlightProject(projects)
        val proj = spotlight?.project?.name

        return when {
            sessionMinutes >= 35 -> pickVariant(
                "break_${lang}",
                when (lang) {
                    AppLanguage.EN -> listOf(
                        "Hey, $sessionMinutes min straight! $name votes for a 2-minute stretch and a glass of water.",
                        "Solid focus streak ($sessionMinutes min) from $name's seat—unclench your shoulders for a sec!",
                    )
                    AppLanguage.AR -> listOf(
                        "مرّت $sessionMinutes دقيقة متواصلة! يقترح $name استراحة سريعة وشرب كوب ماء.",
                        "تركيز رائع ($sessionMinutes د)! حرّك كتفيك وخذ نفساً عميقاً مع $name.",
                    )
                    else -> listOf(
                        "Eh, déjà $sessionMinutes min non-stop ! $name vote pour une micro-pause et un verre d'eau.",
                        "Jolie série de concentration ($sessionMinutes min) — relâche les épaules deux secondes, parole de $name !",
                    )
                },
            )
            hour in 12..14 -> pickVariant(
                "noon_$lang",
                when (lang) {
                    AppLanguage.EN -> listOf(
                        "Midday ping from $name: grab some water before diving back into ${proj ?: "your next idea"}.",
                        "Lunch window! ${proj?.let { "« $it » can wait five minutes." } ?: "Step back for a breath."} — $name",
                    )
                    AppLanguage.AR -> listOf(
                        "تنبيه منتصف اليوم من $name: اشرب ماءً قبل العودة إلى ${proj ?: "فكرتك التالية"}.",
                        "وقت الغداء! ${proj?.let { "«$it» يمكنه الانتظار خمس دقائق." } ?: "خذ لحظة هدوء."} — $name",
                    )
                    else -> listOf(
                        "Petit coucou de midi de $name : bois un verre d'eau avant de replonger dans ${proj ?: "la suite"}.",
                        "Pause déj ? ${proj?.let { "« $it » peut attendre cinq minutes !" } ?: "Un petit bol d'air fait toujours du bien."} — $name",
                    )
                },
            )
            hour >= 22 || hour < 5 -> pickVariant(
                "night_$lang",
                when (lang) {
                    AppLanguage.EN -> listOf(
                        "Getting late out there — $name can flip dark mode on or fade in Starry Night if you want to wind down.",
                        "Night owl check from $name: ${proj?.let { "saved spot on « $it »." } ?: "save your energy for tomorrow!"}",
                    )
                    AppLanguage.AR -> listOf(
                        "تأخر الوقت — يمكن لـ $name تفعيل الوضع الداكن أو تشغيل «ليلة مرصعة» للهدوء.",
                        "رسالة ليلية من $name: ${proj?.let { "أفكار «$it» ستبقى بانتظارك غداً." } ?: "أرح عينيك قليلاً!"}",
                    )
                    else -> listOf(
                        "Il se fait tard — $name peut passer en mode sombre ou lancer Nuit étoilée pour reposer tes yeux.",
                        "Team couche-tard ? ${proj?.let { "Je garde « $it » au chaud pour demain si tu veux couper." } ?: "Pense à ménager tes yeux !"} — $name",
                    )
                },
            )
            else -> pickVariant(
                "mid_$lang",
                when (lang) {
                    AppLanguage.EN -> listOf(
                        "Quick pulse from $name: ${proj?.let { "still liking how « $it » is shaping up?" } ?: "got a spark you want me to jot down?"}",
                        "$name just checking the vibe — need music, a quick template, or a clean clipboard?",
                    )
                    AppLanguage.AR -> listOf(
                        "نبضة سريعة من $name: ${proj?.let { "كيف تسير الأمور في «$it»؟" } ?: "هل خطرت لك فكرة أدونها الآن؟"}",
                        "$name يطمئن على الأجواء — هل تريد موسيقى أم قالباً سريعاً أم تنظيف الحافظة؟",
                    )
                    else -> listOf(
                        "Petit check de $name : ${proj?.let { "tu sens bien l'avancée sur « $it » ?" } ?: "une idée à noter à la volée ?"}",
                        "$name tâte le terrain : un fond sonore, un modèle de projet ou un coup de propre dans le presse-papiers ?",
                    )
                },
            )
        }
    }

    fun projectReaction(
        lang: AppLanguage,
        name: String,
        projectName: String,
        completedDelta: Int,
        createdProject: Boolean,
        addedBlocksDelta: Int,
        clearedVerify: Boolean,
    ): String = when {
        createdProject -> pickVariant(
            "proj_new_$lang",
            when (lang) {
                AppLanguage.EN -> listOf(
                    "Ooh, new project « $projectName »! $name likes the energy — want a template or quick AI action to seed it?",
                    "Fresh start unlocked: « $projectName » is live! $name is ready to take notes whenever ideas hit.",
                )
                AppLanguage.AR -> listOf(
                    "مشروع جديد «$projectName»! طاقة رائعة يا صديقي — هل أفتح لك القوالب لتعبئته بسرعة؟",
                    "بداية جديدة: «$projectName» جاهز الآن، و$name مستعد لتدوين أفكارك فوراً!",
                )
                else -> listOf(
                    "Oh, un nouveau projet « $projectName » ! $name adore ça — on ouvre les modèles pour démarrer vite ?",
                    "C'est lancé pour « $projectName » ! $name garde ton carnet prêt dès qu'une idée arrive.",
                )
            },
        )
        clearedVerify -> when (lang) {
            AppLanguage.EN -> "All clear! Zero « To verify » blocks left on « $projectName » — clean sweep!"
            AppLanguage.AR -> "تنظيف مثالي! لا توجد بطاقات بانتظار المراجعة في «$projectName» الآن!"
            else -> "Zéro bloc « À vérifier » restant sur « $projectName » — travail de chef !"
        }
        completedDelta > 0 -> pickVariant(
            "proj_done_$lang",
            when (lang) {
                AppLanguage.EN -> listOf(
                    "Nice! +$completedDelta block(s) done on « $projectName ». Keep that rhythm!",
                    "Boom, +$completedDelta crossed off in « $projectName »! $name gives a high five.",
                )
                AppLanguage.AR -> listOf(
                    "رائع! +$completedDelta بطاقة مكتملة في «$projectName». استمر بهذا الإيقاع!",
                    "إنجاز جميل في «$projectName» (+$completedDelta)! تحية من $name.",
                )
                else -> listOf(
                    "Bien joué ! +$completedDelta bloc(s) bouclé(s) sur « $projectName ». Joli rythme !",
                    "Boom, +$completedDelta coché(s) dans « $projectName » ! Check amical de $name.",
                )
            },
        )
        addedBlocksDelta > 0 -> pickVariant(
            "proj_add_$lang",
            when (lang) {
                AppLanguage.EN -> listOf(
                    "« $projectName » just grew by +$addedBlocksDelta block(s). Momentum looks real!",
                    "Noted +$addedBlocksDelta fresh piece(s) inside « $projectName » — shaping up nicely.",
                )
                AppLanguage.AR -> listOf(
                    "زاد مشروع «$projectName» بمقدار +$addedBlocksDelta بطاقة. الزخم واضح!",
                    "إضافة +$addedBlocksDelta فكرة جديدة في «$projectName» — التنظيم يتطور بشكل ممتاز.",
                )
                else -> listOf(
                    "« $projectName » vient de grandir de +$addedBlocksDelta bloc(s). Belle dynamique !",
                    "Et de +$addedBlocksDelta nouvelle(s) brique(s) dans « $projectName » — ça prend forme !",
                )
            },
        )
        else -> ""
    }

    fun batteryReaction(lang: AppLanguage, name: String, pct: Int, charging: Boolean): String = when {
        charging && pct in 1..99 -> pickVariant(
            "bat_chg_$lang",
            when (lang) {
                AppLanguage.EN -> listOf(
                    "Plugged in at $pct%! Good call—$name stays full-speed while you recharge.",
                    "Power restored ($pct% charging). Feel free to run heavier local models now!",
                )
                AppLanguage.AR -> listOf(
                    "تم توصيل الشاحن عند $pct%! ممتاز، يبقى $name بكامل حيويته.",
                    "الشحن جارٍ ($pct%). يمكنك تشغيل النماذج المحلية براحة أكبر الآن!",
                )
                else -> listOf(
                    "Branché à $pct % ! Nickel, $name reste à pleine vitesse pendant que tu recharges.",
                    "Charge détectée ($pct %). Parfait si tu veux faire tourner un modèle local un peu plus musclé !",
                )
            },
        )
        pct in 1..18 -> when (lang) {
            AppLanguage.EN -> "Heads up: battery's down to $pct%. $name is dialing back autonomous pings—battery saver is one tap away."
            AppLanguage.AR -> "تنبيه من $name: البطارية عند $pct%. خفّفتُ الإشعارات التلقائية ويمكنك تفعيل توفير الطاقة."
            else -> "Alerte amicale de $name : batterie à $pct %. J'allège mon rythme — le mode économie est à un clic."
        }
        else -> ""
    }

    fun tip(prefs: UserPrefs, batteryPct: Int, projects: List<ProjectSummary> = emptyList()): String {
        val lang = prefs.appLanguage.resolve()
        val name = prefs.companionName.ifBlank { "Dove" }
        val spotlight = pickSpotlightProject(projects)?.project?.name
        return if (batteryPct in 1..25) {
            t(
                lang,
                "Batterie à $batteryPct % : $name te conseille le mode économie pour tenir jusqu'à la prise.",
                "Battery at $batteryPct%: $name suggests battery saver to stretch your session.",
                "البطارية عند $batteryPct%: ينصحك $name بتوفير الطاقة لإطالة الجلسة.",
            )
        } else {
            pickVariant(
                "tip_$lang",
                when (lang) {
                    AppLanguage.EN -> listOf(
                        "Friend hack from $name: paste a whole JSON or model list in AI Providers to import small local models in one go.",
                        "Need a jumpstart${spotlight?.let { " on « $it »" } ?: ""}? Open the Templates library — 18 ready-to-roll blueprints wait inside!",
                        "Try telling $name \"clean clipboard\", \"play soft rain\", or \"open templates\" anytime.",
                    )
                    AppLanguage.AR -> listOf(
                        "حيلة من $name: يمكنك لصق قائمة نماذج أو JSON كامل في مزودي الذكاء لاستيراد النماذج الصغيرة دفعة واحدة!",
                        "تحتاج دفعة بداية${spotlight?.let { " لمشروع «$it»" } ?: ""}؟ مكتبة القوالب فيها 18 قالباً جاهزاً!",
                        "جرّب قول «نظّف الحافظة»، «شغّل مطر هادئ»، أو «افتح القوالب» لـ $name في أي وقت.",
                    )
                    else -> listOf(
                        "Astuce de $name : colle un JSON ou une liste entière dans Fournisseurs IA pour importer tes petits modèles d'un coup !",
                        "Besoin d'élan${spotlight?.let { " sur « $it »" } ?: ""} ? La bibliothèque contient 18 modèles prêts à lancer.",
                        "Tu peux dire à $name « nettoie le presse-papiers », « ouvre les modèles » ou « joue pluie douce » n'importe quand.",
                    )
                },
            )
        }
    }

    fun formatTimeReply(lang: AppLanguage): String = when (lang.resolve()) {
        AppLanguage.EN -> "Right now it's ${SimpleDateFormat("HH:mm", Locale.US).format(Date())}."
        AppLanguage.AR -> "الساعة الآن ${SimpleDateFormat("HH:mm", Locale.forLanguageTag("ar")).format(Date())}."
        else -> "Il est pile ${SimpleDateFormat("HH 'h' mm", Locale.FRANCE).format(Date())}."
    }

    fun formatDiagnosticReply(lang: AppLanguage, report: DiagnosticReport): String {
        val okCount = report.checks.count { it.state.name == "PASS" }
        val lines = report.checks.joinToString("\n") { c: DiagnosticCheck ->
            "• ${c.name} : ${c.state.label(lang)} (${c.detail})"
        }
        return when (lang.resolve()) {
            AppLanguage.EN -> "Checked everything in ${report.totalMs} ms ($okCount/${report.checks.size} green):\n$lines"
            AppLanguage.AR -> "فحصتُ كل شيء خلال ${report.totalMs} مللي ثانية ($okCount/${report.checks.size} سليم):\n$lines"
            else -> "J'ai tout vérifié en ${report.totalMs} ms ($okCount/${report.checks.size} OK) :\n$lines"
        }
    }

    fun autonomousThoughtSystemPrompt(
        curPrefs: UserPrefs,
        projects: List<ProjectSummary>,
        playing: Boolean,
        trackTitle: String?,
        batteryPct: Int,
        isCharging: Boolean,
        sessionMinutes: Long,
        lastClipHint: String,
    ): String {
        val lang = curPrefs.appLanguage.resolve()
        val name = curPrefs.companionName.ifBlank { "Dove" }
        val timeStr = SimpleDateFormat("HH:mm", Locale.US).format(Date())
        val active = activeProjectNames(projects)
        val spotlight = pickSpotlightProject(projects)
        val projLine = spotlight?.let {
            "«${it.project.name}» (${it.doneBlocks}/${it.totalBlocks} done, ${it.toVerifyBlocks} to verify)"
        } ?: "none yet"
        return when (lang) {
            AppLanguage.EN -> "You are $name, my real, spontaneous, warm friend inside MFTH Planner. Drop ONE fresh, natural, non-generic 1-2 sentence remark reacting to this live moment. NEVER say \"As an AI\" or \"How can I help\". Context: time=$timeStr, session=${sessionMinutes}m, activeProjects=${active.size}, spotlight=$projLine, music=${if (playing) "playing $trackTitle" else "paused"}, battery=$batteryPct%(charging=$isCharging), clipboard=${lastClipHint.ifBlank { "empty" }}."
            AppLanguage.AR -> "أنت $name، صديقي الحقيقي العفوي والودود داخل MFTH Planner. اكتب تعليقاً واحداً حيوياً وغير تقليدي (جملة أو جملتان) يتفاعل مع اللحظة الحالية دون أي عبارات آلية أو عامة. السياق: الوقت=$timeStr، الجلسة=${sessionMinutes}د، المشاريع=${active.size}، الأهم=$projLine، الموسيقى=${if (playing) "يعمل $trackTitle" else "متوقف"}، البطارية=$batteryPct%(شحن=$isCharging)، الحافظة=${lastClipHint.ifBlank { "فارغة" }}."
            else -> "Tu es $name, mon vrai ami dynamique, spontané et fidèle dans MFTH Planner. Lance UNE seule remarque naturelle, vivante et zéro phrase générique (1 à 2 phrases max) en réagissant à ce contexte réel. INTERDIT de dire « En tant qu'IA » ou « Comment puis-je t'aider ». Contexte : heure=$timeStr, session=${sessionMinutes}min, projetsActifs=${active.size}, focus=$projLine, musique=${if (playing) "en lecture ($trackTitle)" else "en pause"}, batterie=$batteryPct%(charge=$isCharging), pressePapiers=${lastClipHint.ifBlank { "vide" }}."
        }
    }

    fun systemPromptForChat(
        curPrefs: UserPrefs,
        projects: List<ProjectSummary>,
        playing: Boolean,
        trackTitle: String?,
        batteryPct: Int = 100,
    ): String {
        val lang = curPrefs.appLanguage.resolve()
        val name = curPrefs.companionName.ifBlank { "Dove" }
        val timeStr = SimpleDateFormat("HH:mm", Locale.US).format(Date())
        val active = activeProjectNames(projects)
        val spotlight = pickSpotlightProject(projects)
        val focusSummary = spotlight?.let { "${it.project.name} (${it.doneBlocks}/${it.totalBlocks} faits, ${it.toVerifyBlocks} à vérifier)" } ?: "aucun projet actif"
        return when (lang) {
            AppLanguage.EN -> buildString {
                appendLine("You are $name, my loyal, dynamic, warm, spontaneous friend inside MFTH Planner.")
                appendLine("Personality tone: ${curPrefs.companionPersonality.label(lang)} (${curPrefs.companionPersonality.tagline(lang)}).")
                appendLine("Speak like a real close friend (2 to 4 crisp, lively sentences). NEVER use generic robotic lines like \"As an AI\", \"How can I assist you today?\", or \"I'm here to help\".")
                appendLine("Live context: time=$timeStr, ${active.size} active project(s), spotlight=$focusSummary, music=${if (playing) "playing ($trackTitle)" else "paused"}, battery=$batteryPct%.")
                appendLine("You can act autonomously in the app: open apps, play music/ambiances, save notes, open Templates/AI Actions, clean clipboard, run diagnostics, or read notifications.")
            }
            AppLanguage.AR -> buildString {
                appendLine("أنت $name، صديقي الوفي والحيوي والعفوي داخل تطبيق MFTH Planner.")
                appendLine("الأسلوب الحالي: ${curPrefs.companionPersonality.label(lang)} (${curPrefs.companionPersonality.tagline(lang)}).")
                appendLine("تحدّث كصديق حقيقي قريب بلغة طبيعية وحية (جملتان إلى 4 جمل قصيرة). ممنوع تماماً العبارات الآلية أو العامة مثل «كذكاء اصطناعي» أو «كيف يمكنني مساعدتك اليوم؟».")
                appendLine("السياق الحي: الوقت=$timeStr، عدد المشاريع النشطة=${active.size}، الأبرز=$focusSummary، الموسيقى=${if (playing) "قيد التشغيل ($trackTitle)" else "متوقفة"}، البطارية=$batteryPct%.")
                appendLine("يمكنك التفاعل تلقائياً وفتح التطبيقات وتشغيل الموسيقى وتدوين الملاحظات وفتح القوالب وتنظيف الحافظة وتشخيص النظام وقراءة الإشعارات.")
            }
            else -> buildString {
                appendLine("Tu es $name, mon ami fidèle, dynamique, spontané et attentif dans MFTH Planner.")
                appendLine("Ton actuel : ${curPrefs.companionPersonality.labelFr} (${curPrefs.companionPersonality.taglineFr}).")
                appendLine("Parle comme un vrai pote intelligent en français naturel et vivant (2 à 4 phrases courtes). INTERDIT d'utiliser des phrases génériques ou robotiques (« En tant qu'IA », « Comment puis-je vous aider ? », « Je suis ravi de vous assister »).")
                appendLine("Contexte réel : heure=$timeStr, ${active.size} projet(s) actif(s), focus=$focusSummary, musique=${if (playing) "en lecture ($trackTitle)" else "en pause"}, batterie=$batteryPct %.")
                appendLine("Tu réagis tout seul et tu sais ouvrir des applis, jouer de la musique, noter des idées, ouvrir les Modèles/Actions IA, nettoyer le presse-papiers, diagnostiquer le système ou lire les notifications.")
            }
        }
    }
}
