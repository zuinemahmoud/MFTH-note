package com.example.data.i18n

import com.example.data.model.AiActionEntity
import com.example.data.model.AppLanguage
import com.example.data.model.ProjectTemplateEntity
import com.example.data.model.PromptPreset

/**
 * Full FR / EN / AR localization layer for built-in templates, AI actions, and prompt presets.
 * User-created or customized entries retain their exact saved text.
 */
object SeedDataLocalized {

    private data class PairText(val en: String, val ar: String)
    private data class TripleText(val titleEn: String, val descEn: String, val titleAr: String, val descAr: String, val contentEn: String? = null, val contentAr: String? = null)

    private val templateMap: Map<String, PairText> = mapOf(
        "tpl_app" to PairText(
            "App / APK",
            "تطبيق / APK",
        ),
        "tpl_web" to PairText(
            "Website",
            "موقع ويب",
        ),
        "tpl_event" to PairText(
            "Event",
            "فعالية",
        ),
        "tpl_trip" to PairText(
            "Trip",
            "رحلة",
        ),
        "tpl_content" to PairText(
            "Content",
            "محتوى",
        ),
        "tpl_business" to PairText(
            "Business",
            "أعمال",
        ),
        "tpl_study" to PairText(
            "Study & learning",
            "دراسة وتعلّم",
        ),
        "tpl_debug" to PairText(
            "Audit & debugging",
            "تدقيق وتصحيح",
        ),
        "tpl_ai_workflow" to PairText(
            "AI workflow & prompts",
            "سير عمل الذكاء والأوامر",
        ),
        "tpl_free" to PairText(
            "Blank project",
            "مشروع حر",
        ),
        "tpl_meeting" to PairText(
            "Meeting & decisions",
            "اجتماع وقرارات",
        ),
        "tpl_research" to PairText(
            "Research & watch",
            "بحث ومتابعة",
        ),
        "tpl_docs" to PairText(
            "Docs & guide",
            "توثيق ودليل",
        ),
        "tpl_launch" to PairText(
            "Launch & checklist",
            "إطلاق وقائمة تحقق",
        ),
        "tpl_course_plan" to PairText(
            "Training & workshop",
            "تدريب وورشة عمل",
        ),
        "tpl_product_spec" to PairText(
            "Product & roadmap",
            "منتج وخارطة طريق",
        ),
        "tpl_marketing_campaign" to PairText(
            "Marketing campaign",
            "حملة وتسويق",
        ),
        "tpl_architecture_adr" to PairText(
            "Architecture & ADR",
            "معمارية وقرارات ADR",
        ),
    )

    private val templateDescMap: Map<String, PairText> = mapOf(
        "tpl_app" to PairText(
            "Design a complete mobile app from idea to release.",
            "تصميم تطبيق جوال متكامل من الفكرة حتى النشر.",
        ),
        "tpl_web" to PairText(
            "Architecture, pages, content, SEO, and website launch.",
            "الهيكلة والصفحات والمحتوى وتحسين البحث وإطلاق الموقع.",
        ),
        "tpl_event" to PairText(
            "Schedule, logistics, guests, communications, and budget.",
            "البرنامج واللوجستيات والضيوف والتواصل والميزانية.",
        ),
        "tpl_trip" to PairText(
            "Itinerary, stays, transport, bookings, and packing list.",
            "مسار الرحلة والإقامة والمواصلات والحجوزات وقائمة الأمتعة.",
        ),
        "tpl_content" to PairText(
            "Videos, articles, scripts, editorial calendar, and publishing.",
            "الفيديوهات والمقالات والنصوص والتقويم التحريري والنشر.",
        ),
        "tpl_business" to PairText(
            "Offer, market, sales strategy, finance, and operations.",
            "العرض والسوق واستراتيجية المبيعات والمالية والعمليات.",
        ),
        "tpl_study" to PairText(
            "Courses, summary sheets, exercises, revision, and key questions.",
            "الدروس والملخصات والتمارين والمراجعة والأسئلة الأساسية.",
        ),
        "tpl_debug" to PairText(
            "Symptoms, logs, hypotheses, fixes, and regression tests.",
            "الأعراض والسجلات والفرضيات والإصلاحات واختبارات التحقق.",
        ),
        "tpl_ai_workflow" to PairText(
            "System roles, examples, prompt chains, evaluation, and iterations.",
            "أدوار النظام والأمثلة وسلاسل الأوامر والتقييم والتحسين.",
        ),
        "tpl_free" to PairText(
            "Minimal structure ready to customize freely.",
            "بنية بسيطة جاهزة للتخصيص بحرية.",
        ),
        "tpl_meeting" to PairText(
            "Agenda, live notes, agreed decisions, and action owners.",
            "جدول الأعمال والملاحظات والقرارات المعتمدة والمهام.",
        ),
        "tpl_research" to PairText(
            "Sources, quotes, comparisons, and structured synthesis.",
            "المصادر والاقتباسات والمقارنات والملخصات المنظمة.",
        ),
        "tpl_docs" to PairText(
            "Overview, getting started, tutorials, FAQ, and changelog.",
            "نظرة عامة والبدء السريع والشروحات والأسئلة الشائعة والتغييرات.",
        ),
        "tpl_launch" to PairText(
            "Full pre-launch prep, announcements, and day-7 follow-up.",
            "التحضير الكامل قبل الإطلاق والإعلانات ومتابعة اليوم السابع.",
        ),
        "tpl_course_plan" to PairText(
            "Learning goals, module outline, hands-on exercises, and evaluation.",
            "الأهداف التعليمية وخطة الوحدات والتمارين العملية والتقييم.",
        ),
        "tpl_product_spec" to PairText(
            "Product vision, user feedback, roadmap, and key metrics.",
            "رؤية المنتج وملاحظات المستخدمين وخارطة الطريق والمؤشرات.",
        ),
        "tpl_marketing_campaign" to PairText(
            "Target audience, key message, channels, timeline, budget, and KPIs.",
            "الجمهور المستهدف والرسالة والقنوات والجدول والميزانية والنتائج.",
        ),
        "tpl_architecture_adr" to PairText(
            "Technical context, compared options, decision, impacts, and rollback.",
            "السياق التقني والخيارات المقارنة والقرار والتأثيرات وخطة التراجع.",
        ),
    )

    private val actionMap: Map<String, PairText> = mapOf(
        "act_improve" to PairText("Improve", "تحسين"),
        "act_rephrase" to PairText("Rephrase", "إعادة صياغة"),
        "act_explain" to PairText("Explain", "شرح"),
        "act_continue" to PairText("Continue", "متابعة"),
        "act_shorten" to PairText("Shorten", "اختصار"),
        "act_summarize" to PairText("Summarize", "تلخيص"),
        "act_expand" to PairText("Expand", "توسيع"),
        "act_fix" to PairText("Fix grammar", "تصحيح لغوي"),
        "act_prepare_prompt" to PairText("Turn into prompt", "تحويل لأمر ذكي"),
        "act_translate_fr" to PairText("Translate → French", "ترجمة ← فرنسية"),
        "act_translate_en" to PairText("Translate → English", "ترجمة ← إنجليزية"),
        "act_translate_ar" to PairText("Translate → Arabic", "ترجمة ← عربية"),
        "act_to_tasks" to PairText("Task list", "قائمة مهام"),
        "act_title_tags" to PairText("Title & tags", "عنوان ووسوم"),
        "act_audit" to PairText("Duplicates / gaps", "تكرار / تناقضات / نواقص"),
        "act_questions" to PairText("Ask me questions", "اطرح عليّ أسئلة"),
        "act_risks_mitigations" to PairText("Risks & fixes", "المخاطر والحلول"),
        "act_exec_brief" to PairText("Executive brief", "ملخص تنفيذي"),
        "act_to_table" to PairText("Format as table", "تحويل إلى جدول"),
        "act_changelog" to PairText("Release notes", "ملاحظات الإصدار"),
        "act_simplify_eli5" to PairText("Simplify", "تبسيط"),
        "act_accept_criteria" to PairText("Acceptance criteria", "معايير القبول"),
        "act_security_check" to PairText("Security audit", "تدقيق أمني"),
        "act_extract_json" to PairText("Extract JSON", "استخراج JSON"),
        "act_pros_cons" to PairText("Pros & cons", "مزايا وعيوب"),
        "act_test_cases" to PairText("Test cases", "حالات اختبار"),
    )

    private val actionInstructionMap: Map<String, PairText> = mapOf(
        "act_improve" to PairText(
            "Improve the clarity, structure, and precision of this text in English without losing any important information. Return only the improved text.",
            "حسّن وضوح هذا النص وبنيته ودقته باللغة العربية دون فقدان أي معلومة أو فكرة مهمة. أعد النص المحسّن فقط.",
        ),
        "act_rephrase" to PairText(
            "Rephrase this text into natural, clear, professional English while preserving the exact meaning and constraints. Return only the rewritten text.",
            "أعد صياغة هذا النص بلغة عربية طبيعية وواضحة ومهنية مع الحفاظ الكامل على المعنى والقيود. أعد النسخة المعادة فقط.",
        ),
        "act_explain" to PairText(
            "Explain this text clearly step by step in accessible English, with a concrete example if helpful and key takeaways.",
            "اشرح هذا النص بوضوح خطوة بخطوة بعربية مبسطة مع مثال عملي عند الحاجة والنقاط الأساسية.",
        ),
        "act_continue" to PairText(
            "Continue this text logically in the same tone, detail level, and format without repeating what is already written.",
            "واصل هذا النص منطقياً بنفس الأسلوب ومستوى التفاصيل والتنسيق دون تكرار ما كُتب مسبقاً.",
        ),
        "act_shorten" to PairText(
            "Condense this text to be much shorter and punchier while keeping every essential fact and constraint. Reply in English.",
            "اختصر هذا النص ليصبح أقصر وأكثر تركيزاً مع الاحتفاظ بكل الحقائق والقيود الأساسية. أجب بالعربية.",
        ),
        "act_summarize" to PairText(
            "Write a clear summary with concise bullet points in English.",
            "قدّم ملخصاً واضحاً في نقاط مختصرة باللغة العربية.",
        ),
        "act_expand" to PairText(
            "Expand and enrich this text with structured ideas, edge cases, practical details, and relevant examples in English.",
            "وسّع هذا النص وأثرِه بأفكار منظمة وحالات خاصة وتفاصيل عملية وأمثلة مناسبة بالعربية.",
        ),
        "act_fix" to PairText(
            "Fix spelling, grammar, punctuation, and awkward phrasing without changing the meaning. Return only the corrected text.",
            "صحح الإملاء والنحو وعلامات الترقيم والصياغة دون تغيير المعنى. أعد النص المصحح فقط.",
        ),
        "act_prepare_prompt" to PairText(
            "Turn this text into a clear, structured AI prompt ready to paste (role, goal, context, constraints, expected output format). Reply in English.",
            "حوّل هذا النص إلى أمر ذكي واضح ومنظم جاهز للصق (الدور، الهدف، السياق، القيود، صيغة المخرجات). أجب بالعربية.",
        ),
        "act_to_tasks" to PairText(
            "Convert this text into concrete, ordered Markdown tasks (- [ ] ...). Reply in English.",
            "حوّل هذا النص إلى قائمة مهام عملية مرتبة بصيغة Markdown (- [ ] ...). أجب بالعربية.",
        ),
        "act_title_tags" to PairText(
            "Output exactly:\nTitle: <short precise title (max 60 chars)>\nTags: <3 to 5 comma-separated short tags>\nBased only on this text, in English.",
            "اقترح بدقة:\nالعنوان: <عنوان قصير ودقيق>\nالوسوم: <3 إلى 5 وسوم قصيرة مفصولة بفواصل>\nاعتماداً على هذا النص فقط.",
        ),
        "act_audit" to PairText(
            "Carefully analyze these notes and list clearly in English:\n1. Duplicates found\n2. Contradictions\n3. Missing details or ambiguities\n4. Priority recommendations.",
            "حلّل هذه الملاحظات بدقة واذكر بوضوح بالعربية:\n1. التكرارات\n2. التناقضات المحتملة\n3. المعلومات الناقصة\n4. التوصيات ذات الأولوية.",
        ),
        "act_questions" to PairText(
            "Read this text and ask me 5 to 8 sharp, numbered questions to clarify ambiguities, missing decisions, and priorities. Reply in English.",
            "اقرأ هذا النص واطرح عليّ من 5 إلى 8 أسئلة دقيقة ومرقمة لتوضيح الغموض والقرارات الناقصة والأولويات.",
        ),
        "act_risks_mitigations" to PairText(
            "Identify the top 5 risks or blind spots in this text and propose a concrete, prioritized mitigation for each in English.",
            "حدد أهم 5 مخاطر أو نقاط عمياء في هذا النص واقترح لكل منها حلاً عملياً ومرتباً حسب الأولوية.",
        ),
        "act_exec_brief" to PairText(
            "Condense this text into a 5-line decision brief: context, key facts, blockers, and immediate next action. Reply in English.",
            "لخّص هذا النص في موجز تنفيذي من 5 أسطر كحد أقصى: السياق، الحقائق، العوائق، والخطوة التالية.",
        ),
        "act_to_table" to PairText(
            "Organize the key details of this text into a clean, readable Markdown table with fitting columns. Reply in English.",
            "نظّم المعلومات الأساسية من هذا النص في جدول Markdown واضح ومنسق بأعمدة مناسبة.",
        ),
        "act_changelog" to PairText(
            "Turn these technical changes into clear user-facing release notes (New, Improved, Fixed) without internal jargon. Reply in English.",
            "حوّل هذه التغييرات التقنية إلى ملاحظات إصدار واضحة للمستخدم (جديد، تحسينات، إصلاحات) دون مصطلحات داخلية.",
        ),
        "act_simplify_eli5" to PairText(
            "Explain this text in very simple words with no technical jargon and an everyday analogy in clear English.",
            "اشرح هذا النص بكلمات بسيطة جداً دون تعقيد تقني مع تشبيه من الحياة اليومية.",
        ),
        "act_accept_criteria" to PairText(
            "Turn this requirement into 5 to 7 verifiable acceptance criteria (Given / When / Then), including error cases. Reply in English.",
            "حوّل هذا المتطلب إلى 5–7 معايير قبول قابلة للتحقق (بافتراض / عندما / عندها) تشمل حالات الخطأ.",
        ),
        "act_security_check" to PairText(
            "Audit this text or code for exposed keys/secrets, excessive permissions, injection risks, missing validation, and leaks. Rank by severity in English.",
            "افحص هذا النص أو الكود بحثاً عن مفاتيح مكشوفة أو صلاحيات زائدة أو مخاطر حقن أو تحقق مفقود. رتبها حسب الخطورة.",
        ),
        "act_extract_json" to PairText(
            "Extract the structured data from this text and return ONLY valid JSON (snake_case keys, no extra commentary).",
            "استخرج البيانات المنظمة من هذا النص وأعد فقط كائن JSON صالحاً (مفاتيح snake_case دون أي نص إضافي).",
        ),
        "act_pros_cons" to PairText(
            "Present the pros, cons, blind spots, and a balanced recommendation from this text in English.",
            "اعرض المزايا والعيوب والنقاط الغامضة وتوصية متوازنة بالعربية اعتماداً على هذا النص.",
        ),
        "act_test_cases" to PairText(
            "Generate a structured list of verifiable test cases (happy path, edge cases, errors, regression) for this requirement in English.",
            "أنشئ قائمة منظمة من حالات الاختبار القابلة للتحقق (المسار الطبيعي، الحالات الحدية، الأخطاء، عدم التراجع).",
        ),
    )

    private val presetMap: Map<String, TripleText> = mapOf(
        "pre_spec_complete" to TripleText(
            "Express specification", "Turns a raw idea into an actionable spec.",
            "مواصفات سريعة", "يحوّل فكرة خام إلى مواصفات جاهزة للتنفيذ.",
            contentEn = "ROLE: Senior product architect.\nGOAL: Turn the notes below into a clear specification.\nINCLUDE:\n1. Problem & target users\n2. Priority MVP features\n3. Edge cases & technical constraints\n4. Step-by-step plan & validation criteria.",
            contentAr = "الدور: مهندس منتج أول.\nالهدف: تحويل الملاحظات التالية إلى مواصفات واضحة.\nالمطلوب:\n1. المشكلة والمستخدمون المستهدفون\n2. ميزات MVP الأساسية\n3. الحالات الخاصة والقيود التقنية\n4. خطة خطوات عملية ومعايير التحقق.",
        ),
        "pre_code_review" to TripleText(
            "Code review & bugs", "Finds bugs, leaks, edge cases, and ready fixes.",
            "مراجعة كود وأخطاء", "يكشف الأخطاء وتسرب الذاكرة والحالات الحدية مع الحل.",
            contentEn = "Act as a principal Android/Kotlin engineer. Review this code across 4 axes:\n1. Critical bugs & crashes (null, concurrency, lifecycle)\n2. Memory leaks or UI jank\n3. Unhandled edge cases\n4. Complete, minimal fix without breaking existing behavior.",
            contentAr = "تصرّف كمهندس Android/Kotlin خبير. راجع الكود وفق 4 محاور:\n1. الأخطاء الحرجة والانهيارات\n2. تسرب الذاكرة أو بطء الواجهة\n3. الحالات الحدية غير المعالجة\n4. إصلاح كامل وموجز دون كسر السلوك الحالي.",
        ),
        "pre_clarity_mail" to TripleText(
            "Clear pro message", "Structures a draft into a crisp, polite, action-oriented message.",
            "رسالة مهنية واضحة", "ينظم مسودة إلى رسالة مهذبة ومباشرة.",
        ),
        "pre_contradictions" to TripleText(
            "Consistency & gap audit", "Spots contradictions, ambiguities, and missing pieces.",
            "تدقيق التناسق والنواقص", "يكشف التناقضات والغموض والمعلومات الناقصة.",
        ),
        "pre_json_extract" to TripleText(
            "Clean JSON extraction", "Converts free text into strictly valid structured JSON.",
            "استخراج JSON نظيف", "يحوّل النص الحر إلى JSON منظم وصالح.",
        ),
        "pre_tech_translate" to TripleText(
            "Technical translation", "Translates accurately while keeping code and tech terms intact.",
            "ترجمة تقنية دقيقة", "يترجم مع الحفاظ على الكود والمصطلحات التقنية.",
        ),
        "pre_prioritize_moscow" to TripleText(
            "MoSCoW prioritization", "Sorts ideas into Must / Should / Could / Won't.",
            "ترتيب أولويات MoSCoW", "يصنف الأفكار إلى ضروري ومهم وممكن ومؤجل.",
        ),
        "pre_synthesis_exec" to TripleText(
            "60s executive brief", "Condenses a long dossier into 5 key decision points.",
            "ملخص تنفيذي سريع", "يكثّف ملفاً طويلاً في 5 نقاط قرار رئيسية.",
        ),
        "pre_bug_repro" to TripleText(
            "Reproducible bug report", "Turns a vague symptom into clear repro steps.",
            "تقرير خطأ قابل للتكرار", "يحوّل عرضاً غامضاً إلى خطوات إعادة إنتاج واضحة.",
        ),
        "pre_user_story" to TripleText(
            "User story & criteria", "Formalizes a feature into a story and acceptance criteria.",
            "قصة مستخدم ومعايير", "يصوغ ميزة كقصة مستخدم مع معايير قبول.",
        ),
        "pre_meeting_minutes" to TripleText(
            "Meeting minutes", "Organizes rough notes into decisions and action owners.",
            "محضر اجتماع", "ينظم الملاحظات إلى قرارات وجدول مهام.",
        ),
        "pre_compare_options" to TripleText(
            "Decision matrix", "Compares options by value, effort, cost, and risks.",
            "جدول مقارنة قرارات", "يقارن الخيارات من حيث القيمة والجهد والتكلفة والمخاطر.",
        ),
        "pre_release_notes" to TripleText(
            "User release notes", "Turns technical diffs into a friendly changelog.",
            "ملاحظات إصدار للمستخدم", "يحوّل التغييرات التقنية إلى سجل إصدار سهل القراءة.",
        ),
        "pre_test_plan" to TripleText(
            "Test plan & edge cases", "Generates happy-path, error, and regression scenarios.",
            "خطة اختبارات وحالات حدية", "يولّد سيناريوهات طبيعية وحدية واختبارات عدم تراجع.",
        ),
        "pre_faq_builder" to TripleText(
            "Clear user FAQ", "Turns raw docs into short, actionable Q&As.",
            "أسئلة شائعة واضحة", "يحوّل التوثيق الخام إلى أسئلة وأجوبة مختصرة.",
        ),
        "pre_localize_ui" to TripleText(
            "Multilingual UI strings", "Localizes short interface labels preserving placeholders.",
            "توطين نصوص الواجهة", "يوطّن عناصر الواجهة القصيرة مع حفظ المتغيرات.",
        ),
        "pre_retrospective" to TripleText(
            "Sprint retrospective", "Summarizes wins, blockers, and concrete improvements.",
            "مراجعة دورة العمل", "يلخص النجاحات والعوائق وإجراءات التحسين.",
        ),
        "pre_security_audit" to TripleText(
            "Security & permissions audit", "Checks leaked keys, excess permissions, and input validation.",
            "تدقيق الأمان والصلاحيات", "يفحص المفاتيح المكشوفة والصلاحيات الزائدة والمدخلات.",
        ),
        "pre_microcopy_ux" to TripleText(
            "UX microcopy", "Writes crisp buttons, empty states, and reassuring errors.",
            "نصوص واجهة مصغّرة", "يصوغ أزراراً وحالات فارغة ورسائل خطأ واضحة.",
        ),
        "pre_regression_check" to TripleText(
            "Anti-regression check", "Reviews a change for side effects and missing tests.",
            "فحص منع التراجع", "يحلّل التعديلات لكشف الآثار الجانبية والاختبارات المطلوبة.",
        ),
        "pre_code_migration" to TripleText(
            "Clean migration plan", "Structures a safe upgrade path with rollback.",
            "خطة ترقية آمنة", "ينظم الانتقال التقني خطوة بخطوة مع خطة تراجع.",
        ),
        "pre_adr_decision" to TripleText(
            "Decision record (ADR)", "Documents context, options, trade-offs, and impacts.",
            "سجل قرار معماري (ADR)", "يوثّق السياق والخيارات والقرار والتأثيرات.",
            contentEn = "Write a concise ADR:\n- Status & context\n- Evaluated options (pros / cons)\n- Decision and rationale\n- Consequences, risks, and review trigger.",
            contentAr = "اكتب سجل قرار معماري موجزاً:\n- الحالة والسياق\n- الخيارات المدروسة (المزايا والعيوب)\n- القرار المعتمد وسببه\n- التأثيرات والمخاطر ومعيار المراجعة.",
        ),
        "pre_performance_audit" to TripleText(
            "Performance & fluidity audit", "Finds jank, allocations, recompositions, and battery drain.",
            "تدقيق الأداء والسلاسة", "يكشف البطء وإعادة الرسم غير الضرورية واستهلاك البطارية.",
            contentEn = "Analyze this mobile code or flow for performance:\n1. Main-thread blockers (I/O, parsing, heavy work)\n2. Unnecessary UI recompositions or unoptimized lists\n3. Memory and battery usage\n4. 3 high-impact, low-risk optimizations.",
            contentAr = "حلّل هذا الكود أو التدفق من ناحية الأداء:\n1. عمليات تعطل الخيط الرئيسي\n2. إعادة رسم الواجهة غير الضرورية\n3. استهلاك الذاكرة والبطارية\n4. 3 تحسينات سريعة وعالية الأثر.",
        ),
        "pre_ar_fr_editorial" to TripleText(
            "FR ↔ AR editorial adaptation", "Adapts copy naturally between French and Arabic with RTL awareness.",
            "تكييف تحريري فرنسي ↔ عربي", "يكيف النص طبيعياً بين الفرنسية والعربية مع مراعاة RTL.",
            contentEn = "Adapt the text below naturally between French and clear Modern Standard Arabic:\n- Preserve exact meaning, tone, and readability\n- Adapt punctuation and RTL structure for Arabic output\n- Keep numbers, code, and placeholders intact.",
            contentAr = "كيّف النص التالي بشكل طبيعي بين الفرنسية والعربية الفصحى السلسة:\n- حافظ على المعنى الدقيق والنبرة والوضوح\n- اضبط علامات الترقيم واتجاه RTL في العربية\n- أبقِ الأرقام والأكواد والمتغيرات كما هي.",
        ),
        "pre_incident_postmortem" to TripleText(
            "Incident post-mortem", "Blameless root-cause analysis and durable guardrails.",
            "تحليل ما بعد الحادث", "تحليل السبب الجذري دون لوم مع إجراءات وقائية.",
            contentEn = "Write a structured post-mortem from these notes:\n- Summary & user impact\n- Timeline of events\n- Root cause (5 Whys)\n- Immediate fixes and preventive guardrails (owner + due date).",
            contentAr = "أعدّ تقريراً منظماً لما بعد الحادث من هذه الملاحظات:\n- الملخص وأثر المستخدم\n- التسلسل الزمني\n- السبب الجذري\n- الإصلاحات الفورية والضوابط الوقائية.",
        ),
        "pre_onboarding_guide" to TripleText(
            "Quick-start guide", "Turns an app or workflow into a 5-step onboarding guide.",
            "دليل البدء السريع", "يحوّل تطبيقاً أو مسار عمل إلى 5 خطوات سريعة.",
            contentEn = "Write a super clear quick-start guide for a newcomer:\n- What the tool does in 1 sentence\n- 5 concrete steps to succeed on the first try\n- 3 time-saving tips\n- 1 common mistake to avoid.",
            contentAr = "اكتب دليلاً واضحاً جداً لمستخدم جديد:\n- فائدة الأداة في جملة واحدة\n- 5 خطوات عملية للنجاح من أول تجربة\n- 3 نصائح لتوفير الوقت\n- خطأ شائع يجب تجنبه.",
        ),
    )

    fun ProjectTemplateEntity.localizedName(lang: AppLanguage): String {
        if (!isBuiltIn) return name
        val entry = templateMap[id] ?: return name
        return when (lang.resolve()) {
            AppLanguage.EN -> entry.en
            AppLanguage.AR -> entry.ar
            else -> name
        }
    }

    fun ProjectTemplateEntity.localizedDescription(lang: AppLanguage): String {
        if (!isBuiltIn) return description
        val entry = templateDescMap[id] ?: return description
        return when (lang.resolve()) {
            AppLanguage.EN -> entry.en
            AppLanguage.AR -> entry.ar
            else -> description
        }
    }

    fun AiActionEntity.localizedName(lang: AppLanguage): String {
        if (!isBuiltIn) return name
        val entry = actionMap[id] ?: return name
        return when (lang.resolve()) {
            AppLanguage.EN -> entry.en
            AppLanguage.AR -> entry.ar
            else -> name
        }
    }

    fun AiActionEntity.localizedInstruction(lang: AppLanguage): String {
        if (!isBuiltIn) return instruction
        val entry = actionInstructionMap[id] ?: return instruction
        return when (lang.resolve()) {
            AppLanguage.EN -> entry.en
            AppLanguage.AR -> entry.ar
            else -> instruction
        }
    }

    fun PromptPreset.localizedTitle(lang: AppLanguage): String {
        if (!isBuiltIn) return title
        val entry = presetMap[id] ?: return title
        return when (lang.resolve()) {
            AppLanguage.EN -> entry.titleEn
            AppLanguage.AR -> entry.titleAr
            else -> title
        }
    }

    fun PromptPreset.localizedDescription(lang: AppLanguage): String {
        if (!isBuiltIn) return description
        val entry = presetMap[id] ?: return description
        return when (lang.resolve()) {
            AppLanguage.EN -> entry.descEn
            AppLanguage.AR -> entry.descAr
            else -> description
        }
    }

    fun PromptPreset.localizedContent(lang: AppLanguage): String {
        if (!isBuiltIn) return content
        val entry = presetMap[id] ?: return content
        return when (lang.resolve()) {
            AppLanguage.EN -> entry.contentEn ?: content
            AppLanguage.AR -> entry.contentAr ?: content
            else -> content
        }
    }
}
