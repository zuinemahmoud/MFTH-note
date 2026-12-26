package com.example.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val objective: String = "",
    val iconKey: String = "apps",
    val colorHex: Long = 0xFF2B3A67L,
    val isArchived: Boolean = false,
    val templateName: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Serializable
@Entity(
    tableName = "sections",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("projectId")],
)
data class SectionEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val name: String,
    val colorHex: Long = 0xFF0E7C7BL,
    val sortOrder: Int = 0,
    val isCollapsed: Boolean = false,
    val isInbox: Boolean = false,
    val isFinalPrompts: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Serializable
@Entity(
    tableName = "blocks",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("projectId"), Index("sectionId"), Index("isDeleted")],
)
data class BlockEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val sectionId: String?,
    val title: String,
    val content: String,
    val type: BlockType = BlockType.NOTE,
    val tagsCsv: String = "",
    val isPinned: Boolean = false,
    val sortOrder: Int = 0,
    val isCollapsed: Boolean = true,
    val sendStatus: SendStatus = SendStatus.NOT_SENT,
    val sentAt: Long? = null,
    val sentDestination: SendDestination? = null,
    val validityStatus: ValidityStatus = ValidityStatus.TO_VERIFY,
    val progressStatus: ProgressStatus = ProgressStatus.TODO,
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,
    val versionNumber: Int? = null,
    val usedBlockIdsCsv: String = "",
    val lastContentEditAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val tags: List<String>
        get() = tagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    val usedBlockIds: List<String>
        get() = usedBlockIdsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }

    val isModifiedSinceSent: Boolean
        get() = sendStatus == SendStatus.SENT && sentAt != null && lastContentEditAt > sentAt
}

@Serializable
@Entity(
    tableName = "block_versions",
    foreignKeys = [
        ForeignKey(
            entity = BlockEntity::class,
            parentColumns = ["id"],
            childColumns = ["blockId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("blockId")],
)
data class BlockVersionEntity(
    @PrimaryKey val id: String,
    val blockId: String,
    val title: String,
    val content: String,
    val reason: String = "Sauvegarde",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "ai_providers")
data class AiProviderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: ProviderType = ProviderType.OPENAI_COMPATIBLE,
    val baseUrl: String,
    val encryptedApiKey: String = "",
    val customHeadersJson: String = "{}",
    val isEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "ai_models",
    foreignKeys = [
        ForeignKey(
            entity = AiProviderEntity::class,
            parentColumns = ["id"],
            childColumns = ["providerId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("providerId")],
)
data class AiModelEntity(
    @PrimaryKey val id: String,
    val providerId: String,
    val modelId: String,
    val displayName: String,
    val priority: Int = 0,
    val isEnabled: Boolean = true,
    val lastTestSuccess: Boolean? = null,
    val lastTestLatencyMs: Long? = null,
    val lastTestMessage: String? = null,
    val lastTestAt: Long? = null,
)

@Serializable
@Entity(tableName = "ai_actions")
data class AiActionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val instruction: String,
    val iconKey: String = "auto_awesome",
    val isBuiltIn: Boolean = false,
    val preferredSlot: String = AiActionSlot.DEFAULT.key,
    val sortOrder: Int = 0,
)

@Serializable
@Entity(tableName = "project_templates")
data class ProjectTemplateEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String = "",
    val iconKey: String = "folder",
    val colorHex: Long = 0xFF2B3A67L,
    val sectionsJson: String,
    val isBuiltIn: Boolean = false,
    val sortOrder: Int = 0,
)

@Serializable
@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("projectId")],
)
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val role: String, // "user" | "assistant"
    val content: String,
    val contextSummary: String = "",
    val modelUsed: String = "",
    val proposalsJson: String = "",
    val proposalsApplied: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Serializable
@Entity(
    tableName = "clipboard_entries",
    indices = [
        Index("normalizedHash"),
        Index("category"),
        Index("isPinned"),
        Index("lastCopiedAt"),
    ],
)
data class ClipboardEntryEntity(
    @PrimaryKey val id: String,
    val title: String,
    val content: String,
    val category: ClipboardCategory = ClipboardCategory.NOTE,
    val autoTagsCsv: String = "",
    val sourceLabel: String = "",
    val normalizedHash: String,
    val isPinned: Boolean = false,
    val isFavorite: Boolean = false,
    val isArchived: Boolean = false,
    val copyCount: Int = 1,
    val sentToProjectId: String? = null,
    val capturedAt: Long = System.currentTimeMillis(),
    val lastCopiedAt: Long = System.currentTimeMillis(),
) {
    val autoTags: List<String>
        get() = autoTagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
}

