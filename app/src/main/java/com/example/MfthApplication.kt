package com.example

import android.app.Application
import android.content.ComponentCallbacks2
import com.example.data.ai.AiClient
import com.example.data.ai.AiOrchestrator
import com.example.data.ai.PrivateLmAutoConnector
import com.example.data.db.MfthDatabase
import com.example.data.db.SeedData
import com.example.data.prefs.AppPreferences
import com.example.data.repository.AiSettingsRepository
import com.example.data.repository.BackupRepository
import com.example.data.repository.PlannerRepository
import com.example.util.AppWindowHelper
import com.example.util.NativeSttController
import com.example.util.NativeTtsController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database = MfthDatabase.getInstance(application)
    val prefs = AppPreferences(application, appScope)
    val plannerRepository = PlannerRepository(
        projectDao = database.projectDao(),
        sectionDao = database.sectionDao(),
        blockDao = database.blockDao(),
        templateDao = database.templateDao(),
    )
    val aiSettingsRepository = AiSettingsRepository(
        aiDao = database.aiDao(),
        chatDao = database.chatDao(),
    )
    val backupRepository = BackupRepository(
        projectDao = database.projectDao(),
        sectionDao = database.sectionDao(),
        blockDao = database.blockDao(),
        aiDao = database.aiDao(),
        templateDao = database.templateDao(),
        chatDao = database.chatDao(),
        clipboardDao = database.clipboardDao(),
        prefs = prefs,
    )
    val clipboardRepository = com.example.data.repository.ClipboardRepository(
        clipboardDao = database.clipboardDao(),
        prefs = prefs,
    )
    val clipboardMonitor = com.example.util.ClipboardMonitor(
        context = application,
        repository = clipboardRepository,
    )
    val aiClient = AiClient(application)
    val aiOrchestrator = AiOrchestrator(aiClient, aiSettingsRepository, prefs)
    val privateLmAutoConnector = PrivateLmAutoConnector(aiClient, aiSettingsRepository, prefs)
    val ttsController = NativeTtsController(application)
    val sttController = NativeSttController(application)
    val networkMonitor = com.example.util.NetworkMonitor(application)
    val musicPlayer = com.example.companion.MusicPlayerController(
        context = application,
        prefs = prefs,
        scope = appScope,
    )
    val companionNotificationHelper = com.example.companion.CompanionNotificationHelper(application)
    val companionEngine = com.example.companion.CompanionEngine(
        context = application,
        prefs = prefs,
        plannerRepository = plannerRepository,
        clipboardMonitor = clipboardMonitor,
        networkMonitor = networkMonitor,
        privateLmAutoConnector = privateLmAutoConnector,
        aiOrchestrator = aiOrchestrator,
        ttsController = ttsController,
        musicPlayer = musicPlayer,
        notificationHelper = companionNotificationHelper,
        scope = appScope,
    )

    init {
        appScope.launch {
            val existingTplIds = database.templateDao().getAllOnce().map { it.id }.toSet()
            val missingTpls = SeedData.defaultTemplates.filter { it.id !in existingTplIds }
            if (missingTpls.isNotEmpty()) {
                database.templateDao().upsertAll(missingTpls)
            }

            val existingActionIds = database.aiDao().getActionsOnce().map { it.id }.toSet()
            val missingActions = SeedData.defaultActions.filter { it.id !in existingActionIds }
            if (missingActions.isNotEmpty()) {
                database.aiDao().upsertActions(missingActions)
            }
        }
    }
}

class MfthApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            AppWindowHelper.clearMemoryCaches()
            container.sttController.stopListening()
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        AppWindowHelper.clearMemoryCaches()
        container.sttController.stopListening()
        container.ttsController.release()
        container.musicPlayer.release()
        container.companionEngine.shutdown()
    }
}
