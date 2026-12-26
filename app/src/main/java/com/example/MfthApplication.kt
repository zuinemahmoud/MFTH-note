package com.example

import android.app.Application
import com.example.data.ai.AiClient
import com.example.data.ai.AiOrchestrator
import com.example.data.db.MfthDatabase
import com.example.data.db.SeedData
import com.example.data.prefs.AppPreferences
import com.example.data.repository.AiSettingsRepository
import com.example.data.repository.BackupRepository
import com.example.data.repository.PlannerRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    val database = MfthDatabase.getInstance(application)
    val prefs = AppPreferences(application)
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
    val networkMonitor = com.example.util.NetworkMonitor(application)

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        appScope.launch {
            if (database.templateDao().count() == 0) {
                database.templateDao().upsertAll(SeedData.defaultTemplates)
            }
            if (database.aiDao().countActions() == 0) {
                database.aiDao().upsertActions(SeedData.defaultActions)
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
}
