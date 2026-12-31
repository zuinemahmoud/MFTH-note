package com.example.data.i18n

import com.example.companion.AmbientSoundPreset
import com.example.companion.CompanionMood
import com.example.companion.CompanionPersonality
import com.example.companion.MusicRepeatMode
import com.example.data.model.AiActionSlot
import com.example.data.model.AiRoutingMode
import com.example.data.model.AppLanguage
import com.example.data.model.BlockType
import com.example.data.model.ClipboardCategory
import com.example.data.model.FinalPromptDestination
import com.example.data.model.FinalPromptLength
import com.example.data.model.HomeQuickAction
import com.example.data.model.ProgressStatus
import com.example.data.model.PromptPresetCategory
import com.example.data.model.ProviderType
import com.example.data.model.SendDestination
import com.example.data.model.SendStatus
import com.example.data.model.TextScaleOption
import com.example.data.model.ThemeMode
import com.example.data.model.ThemePalette
import com.example.data.model.ValidityStatus
import com.example.data.wiki.WikiCategory
import com.example.util.DiagnosticState

fun AppLanguage.displayLabel(uiLang: AppLanguage): String = when (this) {
    AppLanguage.SYSTEM -> when (uiLang.resolve()) {
        AppLanguage.FR -> "Auto (Système)"
        AppLanguage.EN -> "Auto (System)"
        AppLanguage.AR -> "تلقائي (النظام)"
        AppLanguage.SYSTEM -> "Auto (Système)"
    }
    AppLanguage.FR -> "Français (FR)"
    AppLanguage.EN -> "English (EN)"
    AppLanguage.AR -> "العربية (AR)"
}

fun BlockType.label(lang: AppLanguage): String = when (lang.resolve()) {
    AppLanguage.EN -> when (this) {
        BlockType.NOTE -> "Note"
        BlockType.PROMPT -> "Prompt"
        BlockType.IDEA -> "Idea"
        BlockType.TASK -> "Task"
        BlockType.CODE -> "Code"
        BlockType.LINK -> "Link"
        BlockType.AI_RESPONSE -> "AI Reply"
    }
    AppLanguage.AR -> when (this) {
        BlockType.NOTE -> "ملاحظة"
        BlockType.PROMPT -> "أمر ذكي"
        BlockType.IDEA -> "فكرة"
        BlockType.TASK -> "مهمة"
        BlockType.CODE -> "كود"
        BlockType.LINK -> "رابط"
        BlockType.AI_RESPONSE -> "رد الذكاء"
    }
    else -> labelFr
}

fun SendStatus.label(lang: AppLanguage): String = when (lang.resolve()) {
    AppLanguage.EN -> when (this) {
        SendStatus.NOT_SENT -> "Not sent"
        SendStatus.SENT -> "Sent"
    }
    AppLanguage.AR -> when (this) {
        SendStatus.NOT_SENT -> "لم يُرسل"
        SendStatus.SENT -> "مُرسل"
    }
    else -> labelFr
}

fun SendDestination.label(lang: AppLanguage): String = when (this) {
    SendDestination.OTHER -> when (lang.resolve()) {
        AppLanguage.EN -> "Other"
        AppLanguage.AR -> "أخرى"
        else -> labelFr
    }
    else -> labelFr
}

fun ValidityStatus.label(lang: AppLanguage): String = when (lang.resolve()) {
    AppLanguage.EN -> when (this) {
        ValidityStatus.TO_VERIFY -> "To verify"
        ValidityStatus.VALID -> "Valid"
        ValidityStatus.INVALID -> "Invalid"
    }
    AppLanguage.AR -> when (this) {
        ValidityStatus.TO_VERIFY -> "بحاجة لمراجعة"
        ValidityStatus.VALID -> "صالح"
        ValidityStatus.INVALID -> "غير صالح"
    }
    else -> labelFr
}

fun ProgressStatus.label(lang: AppLanguage): String = when (lang.resolve()) {
    AppLanguage.EN -> when (this) {
        ProgressStatus.TODO -> "To do"
        ProgressStatus.IN_PROGRESS -> "In progress"
        ProgressStatus.DONE -> "Done"
    }
    AppLanguage.AR -> when (this) {
        ProgressStatus.TODO -> "قيد الانتظار"
        ProgressStatus.IN_PROGRESS -> "جارٍ التنفيذ"
        ProgressStatus.DONE -> "مكتمل"
    }
    else -> labelFr
}

fun ProviderType.label(lang: AppLanguage): String = when (lang.resolve()) {
    AppLanguage.EN -> when (this) {
        ProviderType.OPENAI_COMPATIBLE -> "OpenAI Compatible"
        ProviderType.ANTHROPIC -> "Anthropic (Messages)"
    }
    AppLanguage.AR -> when (this) {
        ProviderType.OPENAI_COMPATIBLE -> "متوافق مع OpenAI"
        ProviderType.ANTHROPIC -> "Anthropic (الرسائل)"
    }
    else -> labelFr
}

fun AiRoutingMode.label(lang: AppLanguage): String = when (lang.resolve()) {
    AppLanguage.EN -> when (this) {
        AiRoutingMode.AUTO_CLOUD_FIRST -> "Auto (API → Local)"
        AiRoutingMode.LOCAL_FIRST -> "Local first (Mode B)"
        AiRoutingMode.CLOUD_ONLY -> "Mode A only"
        AiRoutingMode.LOCAL_ONLY -> "Mode B only"
    }
    AppLanguage.AR -> when (this) {
        AiRoutingMode.AUTO_CLOUD_FIRST -> "تلقائي (API ثم المحلي)"
        AiRoutingMode.LOCAL_FIRST -> "المحلي أولاً (الوضع B)"
        AiRoutingMode.CLOUD_ONLY -> "الوضع A فقط"
        AiRoutingMode.LOCAL_ONLY -> "الوضع B فقط"
    }
    else -> labelFr
}

fun AiRoutingMode.subtitle(lang: AppLanguage): String = when (lang.resolve()) {
    AppLanguage.EN -> when (this) {
        AiRoutingMode.AUTO_CLOUD_FIRST -> "Mode A first, then auto fallback to Mode B"
        AiRoutingMode.LOCAL_FIRST -> "Local models first, then custom API"
        AiRoutingMode.CLOUD_ONLY -> "Remote custom API only"
        AiRoutingMode.LOCAL_ONLY -> "Local phone/LAN servers only"
    }
    AppLanguage.AR -> when (this) {
        AiRoutingMode.AUTO_CLOUD_FIRST -> "الوضع A أولاً ثم التبديل تلقائياً للوضع B"
        AiRoutingMode.LOCAL_FIRST -> "النماذج المحلية أولاً ثم واجهة API المخصصة"
        AiRoutingMode.CLOUD_ONLY -> "واجهة API السحابية المخصصة فقط"
        AiRoutingMode.LOCAL_ONLY -> "الخوادم المحلية على الهاتف أو الشبكة فقط"
    }
    else -> subtitleFr
}

fun ThemeMode.label(lang: AppLanguage): String = when (lang.resolve()) {
    AppLanguage.EN -> when (this) {
        ThemeMode.SYSTEM -> "System"
        ThemeMode.LIGHT -> "Light"
        ThemeMode.DARK -> "Dark"
    }
    AppLanguage.AR -> when (this) {
        ThemeMode.SYSTEM -> "النظام"
        ThemeMode.LIGHT -> "فاتح"
        ThemeMode.DARK -> "داكن"
    }
    else -> labelFr
}

fun TextScaleOption.label(lang: AppLanguage): String = when (lang.resolve()) {
    AppLanguage.EN -> when (this) {
        TextScaleOption.COMPACT -> "Compact (90%)"
        TextScaleOption.NORMAL -> "Normal (100%)"
        TextScaleOption.LARGE -> "Large (115%)"
        TextScaleOption.XLARGE -> "Extra Large (130%)"
    }
    AppLanguage.AR -> when (this) {
        TextScaleOption.COMPACT -> "مضغوط (90%)"
        TextScaleOption.NORMAL -> "عادي (100%)"
        TextScaleOption.LARGE -> "كبير (115%)"
        TextScaleOption.XLARGE -> "كبير جداً (130%)"
    }
    else -> labelFr
}

fun ThemePalette.label(lang: AppLanguage): String = when (lang.resolve()) {
    AppLanguage.EN -> when (this) {
        ThemePalette.INDIGO -> "Editorial Indigo"
        ThemePalette.FOREST -> "Sage Forest"
        ThemePalette.OCEAN -> "Deep Ocean"
        ThemePalette.AMBER -> "Studio Amber"
        ThemePalette.PLUM -> "Nocturnal Plum"
        ThemePalette.MONO -> "Carbon Mono"
        ThemePalette.CORAL -> "Atelier Coral"
        ThemePalette.LAGOON -> "Mint Lagoon"
        ThemePalette.SUNSET -> "Amber Sunset"
        ThemePalette.NORD -> "Nordic Slate"
        ThemePalette.EMERALD -> "Jade Emerald"
        ThemePalette.ROSE -> "Rose Quartz"
        ThemePalette.SAPPHIRE -> "Royal Sapphire"
        ThemePalette.MOCHA -> "Velvet Mocha"
        ThemePalette.MIDNIGHT_GOLD -> "Gold & Ebony"
        ThemePalette.TERRACOTTA -> "Sun Terracotta"
        ThemePalette.LAVENDER -> "Mist Lavender"
        ThemePalette.PETROL_COPPER -> "Petrol & Copper"
        ThemePalette.BALTIC_SAND -> "Baltic & Sand"
        ThemePalette.CRIMSON_SLATE -> "Crimson & Slate"
        ThemePalette.FJORD_PINE -> "Fjord & Pine"
        ThemePalette.GRAPHITE_CITRUS -> "Graphite & Citrus"
        ThemePalette.AURORA_BOREALIS -> "Aurora Borealis"
        ThemePalette.COPPER_DUSK -> "Copper Dusk"
    }
    AppLanguage.AR -> when (this) {
        ThemePalette.INDIGO -> "نيلي تحريري"
        ThemePalette.FOREST -> "غابة هادئة"
        ThemePalette.OCEAN -> "محيط عميق"
        ThemePalette.AMBER -> "عنبر الاستوديو"
        ThemePalette.PLUM -> "برقوق ليلي"
        ThemePalette.MONO -> "أحادي كربوني"
        ThemePalette.CORAL -> "مرجان دافئ"
        ThemePalette.LAGOON -> "بحيرة نعناعية"
        ThemePalette.SUNSET -> "غروب عنبري"
        ThemePalette.NORD -> "أردواز شمالي"
        ThemePalette.EMERALD -> "زمرد يشمي"
        ThemePalette.ROSE -> "كوارتز وردي"
        ThemePalette.SAPPHIRE -> "ياقوت ملكي"
        ThemePalette.MOCHA -> "موكا مخملي"
        ThemePalette.MIDNIGHT_GOLD -> "ذهب وأبنوس"
        ThemePalette.TERRACOTTA -> "طين الشمس"
        ThemePalette.LAVENDER -> "خزامى ضبابي"
        ThemePalette.PETROL_COPPER -> "بترولي ونحاس"
        ThemePalette.BALTIC_SAND -> "بلطيق ورمل"
        ThemePalette.CRIMSON_SLATE -> "عنابي وأردواز"
        ThemePalette.FJORD_PINE -> "مضيق وصنوبر"
        ThemePalette.GRAPHITE_CITRUS -> "جرافيت وحمضيات"
        ThemePalette.AURORA_BOREALIS -> "الشفق القطبي"
        ThemePalette.COPPER_DUSK -> "شفق نحاسي"
    }
    else -> labelFr
}

fun ThemePalette.subtitle(lang: AppLanguage): String = when (lang.resolve()) {
    AppLanguage.EN -> when (this) {
        ThemePalette.INDIGO -> "Warm paper & indigo"
        ThemePalette.FOREST -> "Calming green & mineral"
        ThemePalette.OCEAN -> "Teal blue & cyan"
        ThemePalette.AMBER -> "Warm sand & terracotta"
        ThemePalette.PLUM -> "Slate violet & soft gold"
        ThemePalette.MONO -> "Crisp clean contrast"
        ThemePalette.CORAL -> "Earthy rose & cream"
        ThemePalette.LAGOON -> "Vivid turquoise & slate"
        ThemePalette.SUNSET -> "Terracotta & rose gold"
        ThemePalette.NORD -> "Frost blue & sage"
        ThemePalette.EMERALD -> "Bright jade & matte gold"
        ThemePalette.ROSE -> "Raspberry & slate"
        ThemePalette.SAPPHIRE -> "Deep blue & light gold"
        ThemePalette.MOCHA -> "Warm brown & soft amber"
        ThemePalette.MIDNIGHT_GOLD -> "Obsidian & warm gold"
        ThemePalette.TERRACOTTA -> "Warm clay & sage"
        ThemePalette.LAVENDER -> "Soft violet & slate"
        ThemePalette.PETROL_COPPER -> "Duck blue & warm copper"
        ThemePalette.BALTIC_SAND -> "North sea & warm linen"
        ThemePalette.CRIMSON_SLATE -> "Refined burgundy & slate"
        ThemePalette.FJORD_PINE -> "Fjord blue & boreal pine"
        ThemePalette.GRAPHITE_CITRUS -> "Matte slate & soft citrus"
        ThemePalette.AURORA_BOREALIS -> "Boreal green & night blue"
        ThemePalette.COPPER_DUSK -> "Deep copper & indigo"
    }
    AppLanguage.AR -> when (this) {
        ThemePalette.INDIGO -> "ورق دافئ ونيلي"
        ThemePalette.FOREST -> "أخضر مريح ومعدني"
        ThemePalette.OCEAN -> "أزرق بترولي وسماوي"
        ThemePalette.AMBER -> "رمل دافئ وطين"
        ThemePalette.PLUM -> "بنفسجي أردوازي وذهبي ناعم"
        ThemePalette.MONO -> "تباين حاد وأنيق"
        ThemePalette.CORAL -> "وردي ترابي وكريمي"
        ThemePalette.LAGOON -> "فيروزي حي وأردواز"
        ThemePalette.SUNSET -> "تيراكوتا وذهب وردي"
        ThemePalette.NORD -> "أزرق جليدي وميرمية"
        ThemePalette.EMERALD -> "يشم زاهٍ وذهب مطفأ"
        ThemePalette.ROSE -> "توت وأردواز"
        ThemePalette.SAPPHIRE -> "أزرق عميق وذهب فاتح"
        ThemePalette.MOCHA -> "بني دافئ وعنبر ناعم"
        ThemePalette.MIDNIGHT_GOLD -> "سبج وذهب دافئ"
        ThemePalette.TERRACOTTA -> "صلصال دافئ وميرمية"
        ThemePalette.LAVENDER -> "بنفسجي هادئ وأردواز"
        ThemePalette.PETROL_COPPER -> "أزرق بطّي ونحاس دافئ"
        ThemePalette.BALTIC_SAND -> "بحر الشمال وكتان دافئ"
        ThemePalette.CRIMSON_SLATE -> "عنابي رصين ورمادي أزرق"
        ThemePalette.FJORD_PINE -> "أزرق المضيق وصنوبر شمالي"
        ThemePalette.GRAPHITE_CITRUS -> "أردواز مطفأ ولمسة حمضية"
        ThemePalette.AURORA_BOREALIS -> "أخضر شمالي وأزرق ليلي"
        ThemePalette.COPPER_DUSK -> "نحاس عميق ونيلي"
    }
    else -> subtitleFr
}

fun FinalPromptLength.label(lang: AppLanguage): String = when (lang.resolve()) {
    AppLanguage.EN -> when (this) {
        FinalPromptLength.CONCISE -> "Concise"
        FinalPromptLength.DETAILED -> "Detailed"
        FinalPromptLength.TITANIC -> "Titanic"
    }
    AppLanguage.AR -> when (this) {
        FinalPromptLength.CONCISE -> "موجز"
        FinalPromptLength.DETAILED -> "مفصّل"
        FinalPromptLength.TITANIC -> "شامل جداً"
    }
    else -> labelFr
}

fun FinalPromptLength.guidance(lang: AppLanguage): String = when (lang.resolve()) {
    AppLanguage.EN -> when (this) {
        FinalPromptLength.CONCISE -> "Get straight to the point, dense and immediately actionable."
        FinalPromptLength.DETAILED -> "Cover every point thoroughly, cleanly structured and precise."
        FinalPromptLength.TITANIC -> "Maximally exhaustive; omit no detail, edge case, constraint, or nuance."
    }
    AppLanguage.AR -> when (this) {
        FinalPromptLength.CONCISE -> "ادخل في صلب الموضوع مباشرة بشكل مكثف وقابل للتنفيذ فوراً."
        FinalPromptLength.DETAILED -> "غطِّ كل نقطة بشكل كامل ومنظم ودقيق."
        FinalPromptLength.TITANIC -> "شامل إلى أقصى حد دون إغفال أي تفصيل أو قيد أو حالة خاصة."
    }
    else -> guidance
}

fun FinalPromptDestination.label(lang: AppLanguage): String = when (this) {
    FinalPromptDestination.GENERIC -> when (lang.resolve()) {
        AppLanguage.EN -> "Generic"
        AppLanguage.AR -> "عام"
        else -> labelFr
    }
    FinalPromptDestination.OTHER -> when (lang.resolve()) {
        AppLanguage.EN -> "Other"
        AppLanguage.AR -> "أخرى"
        else -> labelFr
    }
    FinalPromptDestination.GEMINI_STUDIO -> labelFr
}

fun AiActionSlot.label(lang: AppLanguage): String = when (lang.resolve()) {
    AppLanguage.EN -> when (this) {
        AiActionSlot.DEFAULT -> "Default action"
        AiActionSlot.FAST -> "Fast (summarize, titles, tags)"
        AiActionSlot.FINAL_PROMPT -> "Final prompt (powerful)"
        AiActionSlot.ASSISTANT -> "Project assistant"
        AiActionSlot.SPLIT -> "Text splitting"
    }
    AppLanguage.AR -> when (this) {
        AiActionSlot.DEFAULT -> "الإجراء الافتراضي"
        AiActionSlot.FAST -> "سريع (تلخيص، عناوين، وسوم)"
        AiActionSlot.FINAL_PROMPT -> "الأمر النهائي (قوي)"
        AiActionSlot.ASSISTANT -> "مساعد المشروع"
        AiActionSlot.SPLIT -> "تقسيم النص"
    }
    else -> labelFr
}

fun ClipboardCategory.label(lang: AppLanguage): String = when (lang.resolve()) {
    AppLanguage.EN -> when (this) {
        ClipboardCategory.LINK -> "Links"
        ClipboardCategory.CODE -> "Code"
        ClipboardCategory.PROMPT -> "Prompts"
        ClipboardCategory.CONTACT -> "Contact"
        ClipboardCategory.TASK -> "Tasks"
        ClipboardCategory.DATA -> "Data"
        ClipboardCategory.NOTE -> "Texts"
    }
    AppLanguage.AR -> when (this) {
        ClipboardCategory.LINK -> "روابط"
        ClipboardCategory.CODE -> "كود"
        ClipboardCategory.PROMPT -> "أوامر"
        ClipboardCategory.CONTACT -> "تواصل"
        ClipboardCategory.TASK -> "مهام"
        ClipboardCategory.DATA -> "بيانات"
        ClipboardCategory.NOTE -> "نصوص"
    }
    else -> labelFr
}

fun HomeQuickAction.label(lang: AppLanguage): String = when (lang.resolve()) {
    AppLanguage.EN -> when (this) {
        HomeQuickAction.COMPANION -> "Companion"
        HomeQuickAction.QUICK_PASTE -> "Quick Paste"
        HomeQuickAction.NEW_PROJECT -> "New Project"
        HomeQuickAction.CLIPBOARD -> "Clipboard"
        HomeQuickAction.SMART_POPUP -> "AI Popup"
        HomeQuickAction.THEMES -> "Themes"
        HomeQuickAction.PROVIDERS -> "AI Mode A/B"
        HomeQuickAction.WIKI -> "Wiki"
        HomeQuickAction.TRASH -> "Trash"
        HomeQuickAction.SETTINGS -> "Settings"
        HomeQuickAction.OVERLAY_HUB -> "Quick Hub"
        HomeQuickAction.TEMPLATES -> "Templates"
        HomeQuickAction.PROMPT_PRESETS -> "AI Presets"
    }
    AppLanguage.AR -> when (this) {
        HomeQuickAction.COMPANION -> "الرفيق"
        HomeQuickAction.QUICK_PASTE -> "لصق سريع"
        HomeQuickAction.NEW_PROJECT -> "مشروع جديد"
        HomeQuickAction.CLIPBOARD -> "الحافظة"
        HomeQuickAction.SMART_POPUP -> "النافذة الذكية"
        HomeQuickAction.THEMES -> "المظاهر"
        HomeQuickAction.PROVIDERS -> "الذكاء A/B"
        HomeQuickAction.WIKI -> "الدليل"
        HomeQuickAction.TRASH -> "المهملات"
        HomeQuickAction.SETTINGS -> "الإعدادات"
        HomeQuickAction.OVERLAY_HUB -> "المركز العائم"
        HomeQuickAction.TEMPLATES -> "القوالب"
        HomeQuickAction.PROMPT_PRESETS -> "قوالب الأوامر"
    }
    else -> labelFr
}

fun HomeQuickAction.subtitle(lang: AppLanguage): String = when (lang.resolve()) {
    AppLanguage.EN -> when (this) {
        HomeQuickAction.COMPANION -> "Active friend, music & commands"
        HomeQuickAction.QUICK_PASTE -> "Create a block from clipboard"
        HomeQuickAction.NEW_PROJECT -> "Create from a template"
        HomeQuickAction.CLIPBOARD -> "Captured and sorted snippets"
        HomeQuickAction.SMART_POPUP -> "Smart contextual tools"
        HomeQuickAction.THEMES -> "24 light / dark palettes"
        HomeQuickAction.PROVIDERS -> "Custom API & local servers"
        HomeQuickAction.WIKI -> "Offline guides & help"
        HomeQuickAction.TRASH -> "Recoverable deleted blocks"
        HomeQuickAction.SETTINGS -> "JSON backup & options"
        HomeQuickAction.OVERLAY_HUB -> "In-app floating quick hub"
        HomeQuickAction.TEMPLATES -> "18 ready-to-use templates"
        HomeQuickAction.PROMPT_PRESETS -> "26 useful prompt presets"
    }
    AppLanguage.AR -> when (this) {
        HomeQuickAction.COMPANION -> "صديق نشط، موسيقى وأوامر"
        HomeQuickAction.QUICK_PASTE -> "إنشاء بطاقة من الحافظة"
        HomeQuickAction.NEW_PROJECT -> "البدء من قالب جاهز"
        HomeQuickAction.CLIPBOARD -> "مقتطفات ملتقطة ومصنفة"
        HomeQuickAction.SMART_POPUP -> "أدوات سياقية ذكية"
        HomeQuickAction.THEMES -> "24 لوحة ألوان فاتح/داكن"
        HomeQuickAction.PROVIDERS -> "واجهة API وخوادم محلية"
        HomeQuickAction.WIKI -> "شروحات ومساعدة دون إنترنت"
        HomeQuickAction.TRASH -> "بطاقات محذوفة قابلة للاستعادة"
        HomeQuickAction.SETTINGS -> "نسخ احتياطي JSON وخيارات"
        HomeQuickAction.OVERLAY_HUB -> "القائمة العائمة داخل التطبيق"
        HomeQuickAction.TEMPLATES -> "18 قالب مشروع جاهز"
        HomeQuickAction.PROMPT_PRESETS -> "26 قالب أوامر ذكية"
    }
    else -> subtitleFr
}

fun PromptPresetCategory.label(lang: AppLanguage): String = when (lang.resolve()) {
    AppLanguage.EN -> when (this) {
        PromptPresetCategory.WRITING -> "Writing"
        PromptPresetCategory.CODING -> "Code & Tech"
        PromptPresetCategory.ANALYSIS -> "Analysis & Audit"
        PromptPresetCategory.PLANNING -> "Planning"
        PromptPresetCategory.TRANSLATION -> "Translation"
    }
    AppLanguage.AR -> when (this) {
        PromptPresetCategory.WRITING -> "الكتابة"
        PromptPresetCategory.CODING -> "البرمجة والتقنية"
        PromptPresetCategory.ANALYSIS -> "التحليل والتدقيق"
        PromptPresetCategory.PLANNING -> "التخطيط"
        PromptPresetCategory.TRANSLATION -> "الترجمة"
    }
    else -> labelFr
}

fun CompanionPersonality.label(lang: AppLanguage): String = when (lang.resolve()) {
    AppLanguage.EN -> when (this) {
        CompanionPersonality.WARM_FRIEND -> "Warm friend"
        CompanionPersonality.COACH -> "Dynamic coach"
        CompanionPersonality.ZEN -> "Calm & zen"
        CompanionPersonality.TECH_GEEK -> "Tech buddy"
    }
    AppLanguage.AR -> when (this) {
        CompanionPersonality.WARM_FRIEND -> "صديق دافئ"
        CompanionPersonality.COACH -> "مدرب حيوي"
        CompanionPersonality.ZEN -> "هادئ ومتزن"
        CompanionPersonality.TECH_GEEK -> "رفيق تقني"
    }
    else -> labelFr
}

fun CompanionPersonality.tagline(lang: AppLanguage): String = when (lang.resolve()) {
    AppLanguage.EN -> when (this) {
        CompanionPersonality.WARM_FRIEND -> "Kind, spontaneous, and attuned to your pace"
        CompanionPersonality.COACH -> "Motivating, action-driven, and focused"
        CompanionPersonality.ZEN -> "Gentle, soothing, and minimalist"
        CompanionPersonality.TECH_GEEK -> "Curious, clever, and tool-savvy"
    }
    AppLanguage.AR -> when (this) {
        CompanionPersonality.WARM_FRIEND -> "لطيف، عفوي ومنسجم مع إيقاعك"
        CompanionPersonality.COACH -> "محفّز، عملي ومركّز على الإنجاز"
        CompanionPersonality.ZEN -> "ناعم، مريح وبسيط"
        CompanionPersonality.TECH_GEEK -> "فضولي، ذكي وشغوف بالأدوات"
    }
    else -> taglineFr
}

fun CompanionMood.label(lang: AppLanguage): String = when (lang.resolve()) {
    AppLanguage.EN -> when (this) {
        CompanionMood.HAPPY -> "Happy"
        CompanionMood.CURIOUS -> "Curious"
        CompanionMood.FOCUSED -> "Focused"
        CompanionMood.EXCITED -> "Excited"
        CompanionMood.CHILL -> "Chill"
        CompanionMood.ALERT -> "Alert"
    }
    AppLanguage.AR -> when (this) {
        CompanionMood.HAPPY -> "سعيد"
        CompanionMood.CURIOUS -> "فضولي"
        CompanionMood.FOCUSED -> "مركّز"
        CompanionMood.EXCITED -> "متحمس"
        CompanionMood.CHILL -> "مسترخٍ"
        CompanionMood.ALERT -> "متيقظ"
    }
    else -> labelFr
}

fun MusicRepeatMode.label(lang: AppLanguage): String = when (lang.resolve()) {
    AppLanguage.EN -> when (this) {
        MusicRepeatMode.OFF -> "No repeat"
        MusicRepeatMode.ALL -> "Repeat list"
        MusicRepeatMode.ONE -> "Repeat track"
    }
    AppLanguage.AR -> when (this) {
        MusicRepeatMode.OFF -> "بلا تكرار"
        MusicRepeatMode.ALL -> "تكرار القائمة"
        MusicRepeatMode.ONE -> "تكرار المقطع"
    }
    else -> labelFr
}

fun AmbientSoundPreset.title(lang: AppLanguage): String = when (lang.resolve()) {
    AppLanguage.EN -> when (this) {
        AmbientSoundPreset.RAIN_SOFT -> "Soft Rain"
        AmbientSoundPreset.LOFI_FOCUS -> "Lo-Fi Focus"
        AmbientSoundPreset.WARM_DRONE -> "Zen Halo"
        AmbientSoundPreset.NIGHT_CHIMES -> "Starry Night"
    }
    AppLanguage.AR -> when (this) {
        AmbientSoundPreset.RAIN_SOFT -> "مطر هادئ"
        AmbientSoundPreset.LOFI_FOCUS -> "تركيز Lo-Fi"
        AmbientSoundPreset.WARM_DRONE -> "هالة زين"
        AmbientSoundPreset.NIGHT_CHIMES -> "ليلة مرصعة"
    }
    else -> titleFr
}

fun AmbientSoundPreset.subtitle(lang: AppLanguage): String = when (lang.resolve()) {
    AppLanguage.EN -> when (this) {
        AmbientSoundPreset.RAIN_SOFT -> "Soothing natural ambiance"
        AmbientSoundPreset.LOFI_FOCUS -> "Warm waves for deep work"
        AmbientSoundPreset.WARM_DRONE -> "Calm harmonic resonance"
        AmbientSoundPreset.NIGHT_CHIMES -> "Soft, slow gentle chimes"
    }
    AppLanguage.AR -> when (this) {
        AmbientSoundPreset.RAIN_SOFT -> "أجواء طبيعية مهدئة"
        AmbientSoundPreset.LOFI_FOCUS -> "موجات دافئة للتركيز والعمل"
        AmbientSoundPreset.WARM_DRONE -> "رنين متناغم هادئ"
        AmbientSoundPreset.NIGHT_CHIMES -> "أجراس ليلية ناعمة وبطيئة"
    }
    else -> subtitleFr
}

fun WikiCategory.label(lang: AppLanguage): String = when (lang.resolve()) {
    AppLanguage.EN -> when (this) {
        WikiCategory.ALL -> "All"
        WikiCategory.GETTING_STARTED -> "Getting started"
        WikiCategory.ORGANIZATION -> "Blocks & copy"
        WikiCategory.AI_MODES -> "AI Mode A / B"
        WikiCategory.CUSTOMIZATION -> "Themes & comfort"
        WikiCategory.TROUBLESHOOTING -> "Troubleshooting"
    }
    AppLanguage.AR -> when (this) {
        WikiCategory.ALL -> "الكل"
        WikiCategory.GETTING_STARTED -> "البداية"
        WikiCategory.ORGANIZATION -> "البطاقات والنسخ"
        WikiCategory.AI_MODES -> "الذكاء A / B"
        WikiCategory.CUSTOMIZATION -> "المظهر والراحة"
        WikiCategory.TROUBLESHOOTING -> "استكشاف الأخطاء"
    }
    else -> labelFr
}

fun DiagnosticState.label(lang: AppLanguage): String = when (lang.resolve()) {
    AppLanguage.EN -> when (this) {
        DiagnosticState.PASS -> "OK"
        DiagnosticState.WARN -> "Info"
        DiagnosticState.FAIL -> "Failed"
    }
    AppLanguage.AR -> when (this) {
        DiagnosticState.PASS -> "سليم"
        DiagnosticState.WARN -> "معلومة"
        DiagnosticState.FAIL -> "فشل"
    }
    else -> labelFr
}

fun com.example.util.ErrorSeverity.label(lang: AppLanguage): String = when (lang.resolve()) {
    AppLanguage.EN -> when (this) {
        com.example.util.ErrorSeverity.INFO -> "Info"
        com.example.util.ErrorSeverity.WARNING -> "Warning"
        com.example.util.ErrorSeverity.ERROR -> "Error"
    }
    AppLanguage.AR -> when (this) {
        com.example.util.ErrorSeverity.INFO -> "معلومة"
        com.example.util.ErrorSeverity.WARNING -> "تحذير"
        com.example.util.ErrorSeverity.ERROR -> "خطأ"
    }
    else -> labelFr
}

fun com.example.ui.viewmodel.ClipboardFilterMode.label(lang: AppLanguage): String = when (lang.resolve()) {
    AppLanguage.EN -> when (this) {
        com.example.ui.viewmodel.ClipboardFilterMode.ALL -> "All"
        com.example.ui.viewmodel.ClipboardFilterMode.PINNED -> "Pinned"
        com.example.ui.viewmodel.ClipboardFilterMode.SENT -> "Sorted"
        com.example.ui.viewmodel.ClipboardFilterMode.ARCHIVED -> "Archived"
    }
    AppLanguage.AR -> when (this) {
        com.example.ui.viewmodel.ClipboardFilterMode.ALL -> "الكل"
        com.example.ui.viewmodel.ClipboardFilterMode.PINNED -> "المثبتة"
        com.example.ui.viewmodel.ClipboardFilterMode.SENT -> "المصنفة"
        com.example.ui.viewmodel.ClipboardFilterMode.ARCHIVED -> "المؤرشفة"
    }
    else -> labelFr
}
