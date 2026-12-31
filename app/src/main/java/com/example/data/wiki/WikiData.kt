package com.example.data.wiki

import com.example.data.i18n.label
import com.example.data.model.AppLanguage

enum class WikiCategory(val labelFr: String) {
    ALL("Tout"),
    GETTING_STARTED("Démarrage"),
    ORGANIZATION("Blocs & copie"),
    AI_MODES("IA Mode A / B"),
    CUSTOMIZATION("Thèmes & confort"),
    TROUBLESHOOTING("Dépannage"),
}

enum class WikiTargetRoute {
    NONE,
    HOME,
    PROVIDERS,
    AI_ACTIONS,
    CLIPBOARD,
    TEMPLATES,
    SETTINGS,
    TRASH,
    ABOUT,
    COMPANION,
}

data class WikiArticle(
    val id: String,
    val category: WikiCategory,
    val title: String,
    val summary: String,
    val steps: List<String>,
    val keywords: List<String>,
    val targetRoute: WikiTargetRoute = WikiTargetRoute.NONE,
    val targetLabel: String? = null,
)

object WikiData {
    val articles: List<WikiArticle> = listOf(
        WikiArticle(
            id = "wiki_start",
            category = WikiCategory.GETTING_STARTED,
            title = "Créer un projet et coller ses premiers blocs",
            summary = "Organisez n'importe quel sujet en rubriques et blocs réorganisables, 100 % hors ligne.",
            steps = listOf(
                "Appuyez sur « Nouveau projet » à l'accueil et choisissez un modèle prêt à l'emploi ou libre.",
                "Dans un projet, appuyez sur le grand bouton « Coller » en bas pour déposer le contenu du presse-papiers dans la Boîte de réception.",
                "Touchez une carte pour la déplier, ou utilisez l'icône crayon pour éditer le titre, le type et les tags.",
            ),
            keywords = listOf("projet", "bloc", "coller", "rubrique", "boîte", "démarrer", "modèle"),
            targetRoute = WikiTargetRoute.TEMPLATES,
            targetLabel = "Voir les modèles de projet",
        ),
        WikiArticle(
            id = "wiki_statuses",
            category = WikiCategory.ORGANIZATION,
            title = "Comprendre les 3 statuts indépendants",
            summary = "Suivez chaque bloc d'un coup d'œil : Envoi, Validité et Avancement.",
            steps = listOf(
                "Envoi (Pas envoyé / Envoyé) : mémorise vers quel outil (Gemini Studio, ChatGPT, Claude…) vous avez envoyé ce bloc.",
                "Validité (À vérifier / Valide / Non valide) : les blocs « Non valide » sont exclus automatiquement du prompt final.",
                "Avancement (À faire / En cours / Fait) : alimente la barre de progression sur l'accueil.",
                "Appuyez longuement sur un bloc pour activer la sélection multiple : fusionner, déplacer, copier ensemble ou modifier les statuts en lot.",
            ),
            keywords = listOf("statut", "envoyé", "valide", "fait", "filtre", "sélection", "fusionner"),
        ),
        WikiArticle(
            id = "wiki_clipboard",
            category = WikiCategory.ORGANIZATION,
            title = "Gestionnaire de presse-papiers automatique",
            summary = "Récupère et classe vos copies dès que vous revenez dans MFTH Planner, sans permission sensible.",
            steps = listOf(
                "Copiez du texte, du code, un lien ou une liste dans n'importe quelle application Android.",
                "Revenez sur MFTH Planner : une bannière propose d'ouvrir ou classer l'extrait capturé.",
                "Ouvrez le presse-papiers pour filtrer par catégorie (Liens, Code, Prompts, Contact, Tâches, Données) ou envoyer vers un projet.",
                "La détection de doublons et le filtrage des données sensibles (clés API, cartes) sont activés par défaut.",
                "Exportez la vue filtrée en Markdown ou JSON depuis les options, choisissez le mode IA A/B pour le tri intelligent et annulez facilement une suppression (Undo).",
            ),
            keywords = listOf("presse-papiers", "copie", "capture", "catégorie", "doublon", "auto", "export", "annuler"),
            targetRoute = WikiTargetRoute.CLIPBOARD,
            targetLabel = "Ouvrir le presse-papiers",
        ),
        WikiArticle(
            id = "wiki_smart_popup",
            category = WikiCategory.GETTING_STARTED,
            title = "Popup intelligent (éclair ⚡) et actions rapides",
            summary = "Accédez aux alertes du projet, au dernier extrait copié et aux raccourcis en un toucher.",
            steps = listOf(
                "Touchez l'icône éclair ⚡ en haut de l'accueil ou d'un projet.",
                "Le popup inspecte automatiquement votre presse-papiers actuel et propose de l'envoyer en un geste vers un projet.",
                "Retrouvez aussi les compteurs « non envoyé(s) » / « à vérifier » cliquables et les raccourcis de thème ou d'IA.",
            ),
            keywords = listOf("popup", "éclair", "rapide", "raccourci", "alerte"),
        ),
        WikiArticle(
            id = "wiki_ai_mode_a",
            category = WikiCategory.AI_MODES,
            title = "IA Mode A — API personnalisée et sécurité des clés",
            summary = "Connectez OpenAI, Anthropic, Groq, OpenRouter ou toute API compatible OpenAI.",
            steps = listOf(
                "Allez dans Réglages > Fournisseurs IA > « Ajouter (Mode A / Mode B) ».",
                "Choisissez un modèle prédéfini ou saisissez votre URL de base, votre clé API (chiffrée via Android Keystore) et les en-têtes optionnels.",
                "Cliquez sur « Découvrir » pour charger automatiquement la liste des modèles et tester la latence en un bouton.",
                "L'application enchaîne vos modèles par priorité si l'un échoue ou dépasse son quota (429).",
            ),
            keywords = listOf("api", "mode a", "openai", "anthropic", "groq", "clé", "keystore", "fournisseur"),
            targetRoute = WikiTargetRoute.PROVIDERS,
            targetLabel = "Configurer Fournisseurs IA",
        ),
        WikiArticle(
            id = "wiki_ai_mode_b",
            category = WikiCategory.AI_MODES,
            title = "IA Mode B — Petits modèles locaux sur téléphone ou LAN",
            summary = "Détectez automatiquement Ollama, LM Studio ou llama.cpp exécutés localement, même hors ligne.",
            steps = listOf(
                "Lancez votre serveur local sur le téléphone (127.0.0.1) ou sur le réseau local (ex. Ollama port 11434, LM Studio port 1234, PrivateLM).",
                "Activez « Connexion automatique PrivateLM » dans Fournisseurs IA : l'application détecte le serveur et importe ses modèles locaux dès qu'il répond.",
                "Pour d'autres serveurs locaux, utilisez « Scanner les ports » puis touchez « Ajouter » pour importer les modèles sans clé.",
                "Réglez la stratégie de routage : « Auto (API → Local) », « Local d'abord (Mode B) », « Mode A uniquement » ou « Mode B uniquement ».",
            ),
            keywords = listOf("local", "mode b", "ollama", "lm studio", "privatel", "llama", "port", "scanner", "hors ligne"),
            targetRoute = WikiTargetRoute.PROVIDERS,
            targetLabel = "Scanner les serveurs locaux",
        ),
        WikiArticle(
            id = "wiki_prompts",
            category = WikiCategory.AI_MODES,
            title = "Prompts système modifiables, Assistant & Prompt final",
            summary = "Personnalisez le style de l'IA et assemblez un prompt final complet (avec ou sans IA).",
            steps = listOf(
                "Dans Fournisseurs IA > « Prompts système personnalisables », ajustez ou restaurez les prompts de l'Assistant, du Prompt final et du Découpage.",
                "Dans Actions IA, créez, modifiez ou dupliquez vos propres actions sur mesure.",
                "Dans un projet, appuyez sur « Prompt final » : même sans IA configurée, « Copier brut (hors ligne) » génère un prompt Markdown propre.",
            ),
            keywords = listOf("prompt", "système", "assistant", "final", "actions ia", "markdown"),
            targetRoute = WikiTargetRoute.AI_ACTIONS,
            targetLabel = "Gérer les Actions IA",
        ),
        WikiArticle(
            id = "wiki_themes",
            category = WikiCategory.CUSTOMIZATION,
            title = "Thèmes, taille du texte et économie batterie",
            summary = "24 palettes clair/sombre, 4 tailles de texte et un mode basse consommation.",
            steps = listOf(
                "Touchez la palette en haut de l'accueil ou ouvrez Réglages pour changer de thème à la volée.",
                "Choisissez votre taille de texte : Compact (90 %), Normal (100 %), Grand (115 %) ou Très grand (130 %).",
                "Activez « Mode économie batterie & mémoire » pour alléger les animations et fluidifier les appareils modestes.",
            ),
            keywords = listOf("thème", "palette", "sombre", "clair", "texte", "taille", "batterie", "animation"),
            targetRoute = WikiTargetRoute.SETTINGS,
            targetLabel = "Ouvrir les Réglages",
        ),
        WikiArticle(
            id = "wiki_backup",
            category = WikiCategory.CUSTOMIZATION,
            title = "Sauvegarde portable JSON / Markdown & Corbeille",
            summary = "Exportez et restaurez tous vos projets, modèles et historique presse-papiers sans clé API.",
            steps = listOf(
                "Dans Réglages > Sauvegarde & export, exportez un fichier JSON complet ou un document Markdown lisible.",
                "Aucune clé API secrète n'est jamais incluse dans les exports.",
                "Les blocs supprimés passent par la Corbeille et restent récupérables jusqu'à suppression définitive.",
            ),
            keywords = listOf("sauvegarde", "json", "markdown", "export", "import", "corbeille", "restaurer"),
            targetRoute = WikiTargetRoute.TRASH,
            targetLabel = "Voir la Corbeille",
        ),
        WikiArticle(
            id = "wiki_troubleshoot",
            category = WikiCategory.TROUBLESHOOTING,
            title = "Dépannage & journal d'erreurs interne",
            summary = "Diagnostiquez une erreur réseau, un modèle local muet ou un problème de clé.",
            steps = listOf(
                "Ouvrez À propos > « Console diagnostic & auto-test » puis appuyez sur « Lancer auto-diagnostic » pour contrôler en 1 geste Room, Android Keystore, réseau, voix TTS/STT, PrivateLM et bulle flottante.",
                "Si un fournisseur échoue, testez-le individuellement ou lancez « Tester toute la chaîne » dans Fournisseurs IA.",
                "Filtrez les entrées du « Journal technique » par sévérité (Tout, Erreur, Avertissement, Info) puis copiez ou partagez le rapport anonymisé.",
            ),
            keywords = listOf("erreur", "bug", "dépannage", "diagnostic", "auto-test", "journal", "rapport", "réseau", "timeout"),
            targetRoute = WikiTargetRoute.ABOUT,
            targetLabel = "Ouvrir la console diagnostic",
        ),
        WikiArticle(
            id = "wiki_quick_actions",
            category = WikiCategory.GETTING_STARTED,
            title = "Actions rapides personnalisables & raccourcis icône",
            summary = "Épinglez vos actions favorites à l'accueil et lancez-les depuis l'icône Android.",
            steps = listOf(
                "Dans Réglages > « Personnaliser les actions rapides », cochez les actions à afficher à l'accueil et réordonnez-les avec les flèches.",
                "Appuyez longuement sur l'icône de MFTH Planner sur votre écran d'accueil Android pour accéder directement au Collage rapide, Nouveau projet, Presse-papiers ou Wiki.",
                "Chaque action importante déclenche une vibration légère ou un bref retour sonore (réglables dans Confort & copie).",
            ),
            keywords = listOf("actions rapides", "raccourci", "icône", "accueil", "ordre", "personnaliser"),
            targetRoute = WikiTargetRoute.SETTINGS,
            targetLabel = "Personnaliser les actions",
        ),
        WikiArticle(
            id = "wiki_templates_presets",
            category = WikiCategory.ORGANIZATION,
            title = "Modèles de projet, presets IA et favoris",
            summary = "Réutilisez des structures prêtes à l'emploi et vos meilleurs prompts classés par catégorie.",
            steps = listOf(
                "Dans Modèles de projet, utilisez la recherche, les favoris ★ et les catégories pour retrouver un modèle ou un preset en un clin d'œil.",
                "Dupliquez, modifiez, exportez ou importez vos modèles de projet, actions IA et presets au format JSON sans créer de doublons.",
                "Tous les modèles (16 modèles, 22 actions IA et 19 presets prêts à l'emploi : Formation & atelier, Produit & roadmap, Documentation & guide, Lancement & checklist…) peuvent être adaptés librement.",
            ),
            keywords = listOf("modèle", "preset", "favori", "catégorie", "dupliquer", "json"),
            targetRoute = WikiTargetRoute.TEMPLATES,
            targetLabel = "Ouvrir Modèles & presets",
        ),
        WikiArticle(
            id = "wiki_floating_menu",
            category = WikiCategory.CUSTOMIZATION,
            title = "Bouton flottant d'accès rapide déplaçable",
            summary = "Gardez un accès discret aux écrans clés au bout du pouce, sans gêner la saisie.",
            steps = listOf(
                "Glissez la bulle éclair flottante n'importe où le long des bords gauche ou droit pour la placer au plus près de votre pouce.",
                "Touchez-la pour ouvrir instantanément l'Accueil, le Presse-papiers, les Fournisseurs IA, les Thèmes, le Wiki ou les Réglages.",
                "Elle se masque automatiquement dans l'éditeur de bloc et l'Assistant IA, et peut être désactivée dans Réglages.",
            ),
            keywords = listOf("flottant", "bulle", "menu", "pouce", "déplacer", "accès rapide"),
            targetRoute = WikiTargetRoute.SETTINGS,
            targetLabel = "Régler le bouton flottant",
        ),
        WikiArticle(
            id = "wiki_privacy_offline",
            category = WikiCategory.TROUBLESHOOTING,
            title = "Confidentialité, Android Keystore & fonctionnement hors ligne",
            summary = "Vos projets restent locaux par défaut : zéro traqueur, zéro export de clés secrètes.",
            steps = listOf(
                "Toutes vos données de planification et votre historique de presse-papiers sont stockés localement sur votre appareil.",
                "Vos clés API (Mode A) sont chiffrées via Android Keystore (AES-GCM) et jamais exportées dans les fichiers JSON ou les journaux.",
                "Même sans connexion Internet, les projets, le presse-papiers, le Wiki hors ligne et les serveurs locaux (Mode B) restent pleinement opérationnels.",
            ),
            keywords = listOf("confidentialité", "sécurité", "keystore", "hors ligne", "privé", "données"),
            targetRoute = WikiTargetRoute.ABOUT,
            targetLabel = "À propos & diagnostic",
        ),
        WikiArticle(
            id = "wiki_selective_export",
            category = WikiCategory.ORGANIZATION,
            title = "Export & import sélectif : modèles, actions et presets",
            summary = "Partagez uniquement votre bibliothèque de modèles, vos actions IA ou vos extraits filtrés sans écraser vos projets.",
            steps = listOf(
                "Dans Modèles de projet, exportez ou importez vos modèles en JSON : les doublons de nom ou de structure sont ignorés automatiquement.",
                "Dans Actions IA, sauvegardez vos actions personnalisées séparément pour les réutiliser sur un autre téléphone.",
                "Dans le Presse-papiers, exportez la vue filtrée en Markdown lisible ou en JSON structuré depuis la feuille d'options.",
            ),
            keywords = listOf("sélectif", "export", "import", "modèles", "actions", "presets", "markdown", "json", "doublon"),
            targetRoute = WikiTargetRoute.TEMPLATES,
            targetLabel = "Ouvrir Modèles & presets",
        ),
        WikiArticle(
            id = "wiki_assistant_planning",
            category = WikiCategory.AI_MODES,
            title = "Assistant de projet & planification guidée IA",
            summary = "Discutez avec un assistant qui connaît vos blocs, propose un plan structuré et n'applique rien sans validation.",
            steps = listOf(
                "Ouvrez l'onglet Assistant IA d'un projet : changez à la volée entre Mode A (API perso) et Mode B (modèles locaux).",
                "Appuyez sur « Planifier avec l'IA » pour transformer une phrase d'idée en rubriques et blocs prêts à cocher.",
                "Utilisez l'icône œil pour inspecter ou copier exactement le contexte transmis, et le bouton « Arrêter » pour interrompre une génération.",
            ),
            keywords = listOf("assistant", "planifier", "planification", "contexte", "arrêter", "valider", "mode a", "mode b"),
            targetRoute = WikiTargetRoute.PROVIDERS,
            targetLabel = "Configurer l'IA (Mode A/B)",
        ),
        WikiArticle(
            id = "wiki_final_prompt_assembly",
            category = WikiCategory.ORGANIZATION,
            title = "Assembler un Prompt final complet (IA ou hors ligne)",
            summary = "Regroupez tous vos blocs valides et à vérifier en un cahier d'instructions prêt à coller, même sans réseau.",
            steps = listOf(
                "Dans un projet, appuyez sur « Prompt final » et choisissez la longueur (Concis, Détaillé ou Titanesque) et la destination.",
                "Les blocs marqués « Non valide » sont exclus automatiquement afin d'éviter les contradictions.",
                "Sans IA configurée, utilisez « Copier brut (hors ligne) » pour générer instantanément un document Markdown propre.",
            ),
            keywords = listOf("prompt final", "assembler", "titanesque", "brut", "hors ligne", "contradiction", "markdown"),
        ),
        WikiArticle(
            id = "wiki_battery_comfort",
            category = WikiCategory.CUSTOMIZATION,
            title = "Mode économie batterie, taille du texte & retours sonores",
            summary = "Adaptez la réactivité, la lisibilité et les retours sonores/haptiques à votre téléphone et à votre confort.",
            steps = listOf(
                "Dans Réglages > Apparence, choisissez une taille de texte entre 90 % (Compact) et 130 % (Très grand).",
                "Activez « Mode économie batterie & mémoire » pour alléger les animations et soulager les téléphones modestes ou lors d'appels IA locaux (Mode B).",
                "Ajustez indépendamment la vibration à la copie et les brefs retours sonores dans Réglages > Confort & copie.",
            ),
            keywords = listOf("batterie", "mémoire", "son", "vibration", "haptique", "taille", "texte", "confort", "animation"),
            targetRoute = WikiTargetRoute.SETTINGS,
            targetLabel = "Régler le confort & thèmes",
        ),
        WikiArticle(
            id = "wiki_ai_fallback_profiles",
            category = WikiCategory.AI_MODES,
            title = "Profils API, chaîne de secours & bascule Mode A / B",
            summary = "Passez d'un fournisseur à l'autre en un geste et comprenez les retries automatiques et la limite mémoire locale.",
            steps = listOf(
                "Dans Fournisseurs IA, utilisez « Profil actif en un geste » pour isoler un seul profil ou laisser « Tous (secours auto) ».",
                "Sur erreur 429 ou surcharge 502/503/504, l'application effectue automatiquement un nouvel essai avant de passer au modèle suivant.",
                "En Mode B local, les jetons de sortie et la fenêtre d'historique sont plafonnés pour préserver la mémoire du téléphone ; un scan accepte aussi les hôtes IPv6 [::1].",
            ),
            keywords = listOf("profil", "secours", "fallback", "429", "bascule", "retry", "ipv6", "mémoire", "mode a", "mode b"),
            targetRoute = WikiTargetRoute.PROVIDERS,
            targetLabel = "Gérer les profils IA",
        ),
        WikiArticle(
            id = "wiki_error_log_diagnostics",
            category = WikiCategory.TROUBLESHOOTING,
            title = "Lire et partager le journal technique anonymisé",
            summary = "Consultez un historique circulaire des 150 derniers événements avec masquage automatique des clés et jetons.",
            steps = listOf(
                "Ouvrez À propos > « Journal d'erreurs interne » pour vérifier les alertes réseau ou système de la session.",
                "Les clés API, jetons Bearer, JWT, tokens GitHub/GitLab/AWS/Slack/HuggingFace/npm et clés privées PEM sont masqués avant toute écriture.",
                "Appuyez sur « Copier rapport » ou « Partager » pour transmettre un diagnostic propre sans jamais exposer vos secrets.",
            ),
            keywords = listOf("journal", "diagnostic", "rapport", "anonymisé", "masquage", "secret", "partager", "erreur"),
            targetRoute = WikiTargetRoute.ABOUT,
            targetLabel = "Ouvrir le diagnostic",
        ),
        WikiArticle(
            id = "wiki_system_floating_hub",
            category = WikiCategory.GETTING_STARTED,
            title = "Bouton flottant interne & Hub rapide (zéro permission spéciale)",
            summary = "Gardez un bouton interactif léger et adaptable au thème (clair/sombre) dans MFTH Planner sans demander aucune permission intrusive à Android.",
            steps = listOf(
                "Ouvrez Réglages > Bouton rapide interne pour l'activer et ajuster sa taille, son opacité et l'aimantation au bord de l'écran.",
                "Touchez la pastille éclair n'importe où hors saisie pour ouvrir Compagnon, Presse-papiers, Fournisseurs IA, Thèmes, Wiki ou Apps & Sites.",
                "Depuis une autre application, utilisez le menu Partager d'Android vers MFTH Planner pour importer instantanément du texte sans service d'accessibilité.",
            ),
            keywords = listOf("bulle", "flottant", "hub", "partager", "opacité", "ancrage", "taille", "sécurité"),
            targetRoute = WikiTargetRoute.SETTINGS,
            targetLabel = "Configurer le bouton flottant",
        ),
        WikiArticle(
            id = "wiki_prompt_presets_guide",
            category = WikiCategory.ORGANIZATION,
            title = "Presets de prompts et vérification anti-régression",
            summary = "Utilisez 22 préréglages professionnels de prompts (code, architecture, tests, migration, sécurité) pour structurer instantanément vos idées.",
            steps = listOf(
                "Ouvrez l'écran Presets IA ou sélectionnez un preset dans l'Assistant pour injecter un rôle et un format structuré.",
                "Parmi les 22 préréglages, retrouvez les nouveautés : « Vérification anti-régression » et « Plan de migration propre ».",
                "Combinez ces presets avec vos blocs valides pour générer des prompts finaux d'une précision redoutable, même hors ligne.",
            ),
            keywords = listOf("preset", "préréglage", "prompt", "régression", "migration", "code", "sécurité", "architecture"),
            targetRoute = WikiTargetRoute.AI_ACTIONS,
            targetLabel = "Explorer les presets IA",
        ),
        WikiArticle(
            id = "wiki_voice_tts_stt",
            category = WikiCategory.CUSTOMIZATION,
            title = "Voix native Android (TTS / STT) & lecture directe IA",
            summary = "Dictez vos blocs ou messages au micro et écoutez n'importe quelle réponse IA à voix haute, même hors ligne.",
            steps = listOf(
                "Dans Réglages > « Voix & accessibilité vocale », réglez langue, vitesse, tonalité, lecture automatique des réponses Assistant et nettoyage du Markdown.",
                "Dans l'Éditeur de bloc ou l'Assistant IA, appuyez sur le bouton micro pour dicter en mode continu ou avec envoi automatique, et « Écouter » / « Stop » sur toute réponse IA.",
                "Dans À propos > « Console diagnostic », utilisez « Tester voix » pour vérifier immédiatement la synthèse vocale Android.",
            ),
            keywords = listOf("voix", "tts", "stt", "micro", "dictée", "synthèse vocale", "écouter", "parler"),
            targetRoute = WikiTargetRoute.SETTINGS,
            targetLabel = "Régler la voix native",
        ),
        WikiArticle(
            id = "wiki_companion_music",
            category = WikiCategory.GETTING_STARTED,
            title = "Compagnon autonome, lanceur d'apps, notifs & lecteur audio",
            summary = "Un ami actif intégré à tous vos modules : il réagit tout seul, ouvre vos applis ou sites, parle à voix haute, annonce les alertes et joue votre musique ou 4 ambiances zen.",
            steps = listOf(
                "Depuis l'accueil ou le menu flottant, touchez la carte Compagnon pour ouvrir l'espace complet (Ami, Musique, Apps, Autonomie).",
                "Parlez ou écrivez des ordres naturels : « ouvre Spotify », « va sur github.com », « joue focus lo-fi », « piste suivante », « minuteur 15 minutes », « note que... », « lis les notifications », « mode sombre » ou « auto-diagnostic ».",
                "Dans Musique, importez vos fichiers audio locaux (MP3, FLAC, M4A, OGG) sans aucune permission intrusive ou lancez une ambiance hors ligne (Pluie douce, Focus Lo-Fi, Halo Zen, Nuit étoilée) : le volume baisse automatiquement quand le Compagnon vous parle.",
                "Dans Autonomie ou Réglages, ajustez sa personnalité (Ami chaleureux, Coach, Calme & zen, Complice tech), la prise de parole spontanée, la reconnexion automatique PrivateLM et les notifications parlées.",
            ),
            keywords = listOf("compagnon", "ami", "autonome", "musique", "lecteur", "mp3", "ambiance", "lo-fi", "application", "ouvrir", "notification", "voix", "privatelM"),
            targetRoute = WikiTargetRoute.COMPANION,
            targetLabel = "Ouvrir le Compagnon",
        ),
    )

    fun articlesFor(lang: AppLanguage = AppLanguage.FR): List<WikiArticle> = when (lang.resolve()) {
        AppLanguage.EN -> WikiDataLocalized.articlesEn()
        AppLanguage.AR -> WikiDataLocalized.articlesAr()
        else -> articles
    }

    fun filterArticles(query: String, category: WikiCategory, lang: AppLanguage = AppLanguage.FR): List<WikiArticle> {
        val pool = articlesFor(lang)
        val q = query.trim().lowercase()
        return pool.filter { article ->
            val catOk = category == WikiCategory.ALL || article.category == category
            if (!catOk) return@filter false
            if (q.isBlank()) return@filter true
            article.title.lowercase().contains(q) ||
                article.summary.lowercase().contains(q) ||
                article.keywords.any { it.lowercase().contains(q) } ||
                article.steps.any { it.lowercase().contains(q) }
        }
    }

    fun buildOfflineAssistantAnswer(question: String, lang: AppLanguage = AppLanguage.FR): String {
        val resolved = lang.resolve()
        val pool = articlesFor(resolved)
        val stopWords = setOf(
            // FR
            "comment", "pourquoi", "quand", "quel", "quelle", "quels", "quelles",
            "mes", "tes", "ses", "nos", "vos", "les", "des", "une", "mon", "ton",
            "son", "pour", "avec", "dans", "sur", "par", "est", "sont", "pas",
            "que", "qui", "quoi", "peut", "faire", "plus", "tout", "tous", "aux",
            // EN
            "how", "why", "when", "what", "which", "where", "the", "and", "for",
            "with", "from", "into", "that", "this", "are", "can", "you", "your",
            // AR
            "كيف", "لماذا", "متى", "ماذا", "أين", "هل", "في", "من", "على", "إلى", "عن", "مع", "هذا", "هذه",
        )
        val rawTokens = question.lowercase()
            .split(Regex("[^a-zàâäéèêëîïôöùûüç0-9\\u0600-\\u06FF]+"))
            .filter { it.length >= 2 && it !in stopWords }
        if (rawTokens.isEmpty()) {
            return when (resolved) {
                AppLanguage.EN -> "Ask a question with keywords (e.g. \"local model\", \"backup\", \"status\", \"clipboard\") or browse the cards below."
                AppLanguage.AR -> "اطرح سؤالاً بكلمات مفتاحية (مثل «نموذج محلي» أو «نسخ احتياطي» أو «الحافظة» أو «الرفيق») أو تصفح البطاقات أدناه."
                else -> "Posez une question avec quelques mots-clés (ex. « modèle local », « sauvegarde », « statut », « presse-papiers ») ou parcourez les fiches ci-dessous."
            }
        }
        val tokens = rawTokens.map { tok ->
            if (tok.length >= 5 && tok.endsWith("s") && tok[0] in 'a'..'z') tok.dropLast(1) else tok
        }.distinct()
        val ranked = pool.map { article ->
            val title = article.title.lowercase()
            val summary = article.summary.lowercase()
            val keywords = article.keywords.joinToString(" ").lowercase()
            val steps = article.steps.joinToString(" ").lowercase()
            val score = tokens.sumOf { tok ->
                var s = 0
                if (title.contains(tok)) s += 3
                if (keywords.contains(tok)) s += 2
                if (summary.contains(tok)) s += 2
                if (steps.contains(tok)) s += 1
                s
            }
            article to score
        }.filter { it.second > 0 }.sortedByDescending { it.second }.take(3)

        if (ranked.isEmpty()) {
            return when (resolved) {
                AppLanguage.EN -> "No exact offline match found for \"$question\". Try keywords like: project, status, clipboard, Mode A, Mode B, Ollama, theme, or backup."
                AppLanguage.AR -> "لم يتم العثور على نتيجة مطابقة دون اتصال لـ «$question». جرّب: مشروع، حالة، حافظة، وضع A، وضع B، مظهر، أو نسخ احتياطي."
                else -> "Aucune fiche exacte trouvée hors ligne pour « $question ». Essayez des mots-clés comme : projet, statut, presse-papiers, Mode A, Mode B, Ollama, thème ou sauvegarde."
            }
        }
        val header = when (resolved) {
            AppLanguage.EN -> "Offline answer from the MFTH Planner Wiki:"
            AppLanguage.AR -> "إجابة دون اتصال استناداً إلى دليل MFTH Planner:"
            else -> "Réponse hors ligne basée sur le Wiki MFTH Planner :"
        }
        return buildString {
            appendLine(header)
            ranked.forEach { (art, _) ->
                appendLine()
                appendLine("• ${art.title} — ${art.summary}")
                art.steps.take(2).forEach { s -> appendLine("  - $s") }
            }
        }.trim()
    }

    fun buildWikiContextForAi(lang: AppLanguage = AppLanguage.FR): String = buildString {
        val resolved = lang.resolve()
        val pool = articlesFor(resolved)
        when (resolved) {
            AppLanguage.EN -> {
                appendLine("You are the built-in help assistant of the Android app MFTH Planner (MFTH Studio).")
                appendLine("Always reply in clear, concise, actionable English based strictly on the documentation below.")
                appendLine("If a feature is not documented, say so honestly.")
            }
            AppLanguage.AR -> {
                appendLine("أنت مساعد الشرح المدمج في تطبيق أندرويد MFTH Planner.")
                appendLine("أجب دائماً باللغة العربية الواضحة والمختصرة والعملية اعتماداً على الوثائق أدناه فقط.")
                appendLine("إذا لم تكن الميزة موجودة في الوثائق فاذكر ذلك بوضوح.")
            }
            else -> {
                appendLine("Tu es l'assistant d'aide intégré de l'application Android MFTH Planner (label MFTH Studio).")
                appendLine("Réponds toujours en français clair, concis et actionnable en t'appuyant uniquement sur la documentation ci-dessous.")
                appendLine("Si une fonctionnalité n'existe pas dans la doc, dis-le honnêtement.")
            }
        }
        appendLine()
        pool.forEach { a ->
            val catLabel = a.category.label(resolved)
            appendLine("### ${a.title} ($catLabel)")
            appendLine(a.summary)
            a.steps.forEach { appendLine("- $it") }
            appendLine()
        }
    }
}
