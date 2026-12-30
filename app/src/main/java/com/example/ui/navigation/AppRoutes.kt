package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute

@Serializable
data class ProjectRoute(val projectId: String)

@Serializable
data class BlockEditorRoute(val projectId: String, val blockId: String)

@Serializable
data class AssistantRoute(val projectId: String)

@Serializable
data object SettingsRoute

@Serializable
data object ProvidersRoute

@Serializable
data object AiActionsRoute

@Serializable
data object TrashRoute

@Serializable
data object TemplatesRoute

@Serializable
data object ClipboardRoute

@Serializable
data object WikiRoute

@Serializable
data object AboutRoute

@Serializable
data class CompanionRoute(val initialTab: Int = 0)
