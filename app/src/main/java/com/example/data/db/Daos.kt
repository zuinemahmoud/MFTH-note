package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.AiActionEntity
import com.example.data.model.AiModelEntity
import com.example.data.model.AiProviderEntity
import com.example.data.model.BlockEntity
import com.example.data.model.BlockVersionEntity
import com.example.data.model.ChatMessageEntity
import com.example.data.model.ClipboardEntryEntity
import com.example.data.model.ProjectEntity
import com.example.data.model.ProjectTemplateEntity
import com.example.data.model.SectionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY isArchived ASC, updatedAt DESC")
    fun observeAll(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<ProjectEntity?>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ProjectEntity?

    @Query("SELECT * FROM projects")
    suspend fun getAllOnce(): List<ProjectEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(project: ProjectEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(projects: List<ProjectEntity>)

    @Update
    suspend fun update(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM projects")
    suspend fun deleteAll()
}

@Dao
interface SectionDao {
    @Query("SELECT * FROM sections WHERE projectId = :projectId ORDER BY isInbox DESC, sortOrder ASC, createdAt ASC")
    fun observeByProject(projectId: String): Flow<List<SectionEntity>>

    @Query("SELECT * FROM sections WHERE projectId = :projectId ORDER BY isInbox DESC, sortOrder ASC, createdAt ASC")
    suspend fun getByProjectOnce(projectId: String): List<SectionEntity>

    @Query("SELECT * FROM sections")
    suspend fun getAllOnce(): List<SectionEntity>

    @Query("SELECT * FROM sections WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SectionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(section: SectionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(sections: List<SectionEntity>)

    @Query("DELETE FROM sections WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface BlockDao {
    @Query("SELECT * FROM blocks WHERE isDeleted = 0 ORDER BY isPinned DESC, sortOrder ASC, updatedAt DESC")
    fun observeAllActive(): Flow<List<BlockEntity>>

    @Query("SELECT * FROM blocks WHERE projectId = :projectId AND isDeleted = 0 ORDER BY isPinned DESC, sortOrder ASC, updatedAt DESC")
    fun observeByProject(projectId: String): Flow<List<BlockEntity>>

    @Query("SELECT * FROM blocks WHERE isDeleted = 1 ORDER BY deletedAt DESC")
    fun observeTrash(): Flow<List<BlockEntity>>

    @Query("SELECT COUNT(*) FROM blocks WHERE isDeleted = 1")
    fun observeTrashCount(): Flow<Int>

    @Query("SELECT * FROM blocks WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<BlockEntity?>

    @Query("SELECT * FROM blocks WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): BlockEntity?

    @Query("SELECT * FROM blocks WHERE projectId = :projectId AND isDeleted = 0")
    suspend fun getActiveByProjectOnce(projectId: String): List<BlockEntity>

    @Query("SELECT * FROM blocks")
    suspend fun getAllOnce(): List<BlockEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(block: BlockEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(blocks: List<BlockEntity>)

    @Query("DELETE FROM blocks WHERE id = :id")
    suspend fun deleteForeverById(id: String)

    @Query("DELETE FROM blocks WHERE isDeleted = 1")
    suspend fun emptyTrash()

    @Query("SELECT * FROM block_versions WHERE blockId = :blockId ORDER BY createdAt DESC")
    fun observeVersions(blockId: String): Flow<List<BlockVersionEntity>>

    @Query("SELECT * FROM block_versions")
    suspend fun getAllVersionsOnce(): List<BlockVersionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVersion(version: BlockVersionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVersions(versions: List<BlockVersionEntity>)

    @Query("SELECT COUNT(*) FROM blocks WHERE projectId = :projectId AND isDeleted = 0 AND LOWER(TRIM(content)) = LOWER(TRIM(:content))")
    suspend fun countDuplicateContent(projectId: String, content: String): Int

    @Query("SELECT * FROM blocks WHERE projectId = :projectId AND isDeleted = 0 AND versionNumber IS NOT NULL ORDER BY versionNumber DESC LIMIT 1")
    suspend fun getLatestFinalPrompt(projectId: String): BlockEntity?
}

@Dao
interface AiDao {
    @Query("SELECT * FROM ai_providers ORDER BY createdAt ASC")
    fun observeProviders(): Flow<List<AiProviderEntity>>

    @Query("SELECT * FROM ai_providers ORDER BY createdAt ASC")
    suspend fun getProvidersOnce(): List<AiProviderEntity>

    @Query("SELECT * FROM ai_providers WHERE id = :id LIMIT 1")
    suspend fun getProviderById(id: String): AiProviderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProvider(provider: AiProviderEntity)

    @Query("DELETE FROM ai_providers WHERE id = :id")
    suspend fun deleteProviderById(id: String)

    @Query("SELECT * FROM ai_models ORDER BY priority ASC, displayName ASC")
    fun observeModels(): Flow<List<AiModelEntity>>

    @Query("SELECT * FROM ai_models ORDER BY priority ASC, displayName ASC")
    suspend fun getModelsOnce(): List<AiModelEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertModel(model: AiModelEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertModels(models: List<AiModelEntity>)

    @Query("DELETE FROM ai_models WHERE id = :id")
    suspend fun deleteModelById(id: String)

    @Query("SELECT * FROM ai_actions ORDER BY sortOrder ASC, name ASC")
    fun observeActions(): Flow<List<AiActionEntity>>

    @Query("SELECT * FROM ai_actions ORDER BY sortOrder ASC, name ASC")
    suspend fun getActionsOnce(): List<AiActionEntity>

    @Query("SELECT COUNT(*) FROM ai_actions")
    suspend fun countActions(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAction(action: AiActionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertActions(actions: List<AiActionEntity>)

    @Query("DELETE FROM ai_actions WHERE id = :id")
    suspend fun deleteActionById(id: String)
}

@Dao
interface TemplateDao {
    @Query("SELECT * FROM project_templates ORDER BY isBuiltIn DESC, sortOrder ASC, name ASC")
    fun observeAll(): Flow<List<ProjectTemplateEntity>>

    @Query("SELECT * FROM project_templates")
    suspend fun getAllOnce(): List<ProjectTemplateEntity>

    @Query("SELECT COUNT(*) FROM project_templates")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(template: ProjectTemplateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(templates: List<ProjectTemplateEntity>)

    @Query("DELETE FROM project_templates WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_messages WHERE projectId = :projectId ORDER BY createdAt ASC")
    fun observeByProject(projectId: String): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages")
    suspend fun getAllOnce(): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: ChatMessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(messages: List<ChatMessageEntity>)

    @Query("UPDATE chat_messages SET proposalsApplied = :applied WHERE id = :id")
    suspend fun markProposalsApplied(id: String, applied: Boolean)

    @Query("DELETE FROM chat_messages WHERE projectId = :projectId")
    suspend fun clearProject(projectId: String)
}

@Dao
interface ClipboardDao {
    @Query("SELECT * FROM clipboard_entries ORDER BY isPinned DESC, lastCopiedAt DESC")
    fun observeAll(): Flow<List<ClipboardEntryEntity>>

    @Query("SELECT COUNT(*) FROM clipboard_entries WHERE isArchived = 0")
    fun observeActiveCount(): Flow<Int>

    @Query("SELECT * FROM clipboard_entries ORDER BY isPinned DESC, lastCopiedAt DESC")
    suspend fun getAllOnce(): List<ClipboardEntryEntity>

    @Query("SELECT * FROM clipboard_entries WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ClipboardEntryEntity?

    @Query("SELECT * FROM clipboard_entries WHERE normalizedHash = :hash LIMIT 1")
    suspend fun findByHash(hash: String): ClipboardEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: ClipboardEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<ClipboardEntryEntity>)

    @Update
    suspend fun update(entry: ClipboardEntryEntity)

    @Query("DELETE FROM clipboard_entries WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM clipboard_entries WHERE isPinned = 0 AND isFavorite = 0")
    suspend fun clearUnpinned()

    @Query(
        """
        DELETE FROM clipboard_entries
        WHERE isPinned = 0 AND isFavorite = 0 AND isArchived = 0
        AND id NOT IN (
            SELECT id FROM clipboard_entries
            WHERE isPinned = 0 AND isFavorite = 0 AND isArchived = 0
            ORDER BY lastCopiedAt DESC
            LIMIT :keepLimit
        )
        """
    )
    suspend fun trimOldUnpinned(keepLimit: Int)
}

