package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.AiActionEntity
import com.example.data.model.AiModelEntity
import com.example.data.model.AiProviderEntity
import com.example.data.model.BlockEntity
import com.example.data.model.BlockType
import com.example.data.model.BlockVersionEntity
import com.example.data.model.ChatMessageEntity
import com.example.data.model.ClipboardCategory
import com.example.data.model.ClipboardEntryEntity
import com.example.data.model.ProgressStatus
import com.example.data.model.ProjectEntity
import com.example.data.model.ProjectTemplateEntity
import com.example.data.model.ProviderType
import com.example.data.model.SectionEntity
import com.example.data.model.SendDestination
import com.example.data.model.SendStatus
import com.example.data.model.ValidityStatus

class MfthConverters {
    @TypeConverter fun fromBlockType(v: BlockType): String = v.name
    @TypeConverter fun toBlockType(v: String): BlockType =
        BlockType.entries.firstOrNull { it.name == v } ?: BlockType.NOTE

    @TypeConverter fun fromSendStatus(v: SendStatus): String = v.name
    @TypeConverter fun toSendStatus(v: String): SendStatus =
        SendStatus.entries.firstOrNull { it.name == v } ?: SendStatus.NOT_SENT

    @TypeConverter fun fromSendDestination(v: SendDestination?): String? = v?.name
    @TypeConverter fun toSendDestination(v: String?): SendDestination? =
        v?.let { s -> SendDestination.entries.firstOrNull { it.name == s } }

    @TypeConverter fun fromValidityStatus(v: ValidityStatus): String = v.name
    @TypeConverter fun toValidityStatus(v: String): ValidityStatus =
        ValidityStatus.entries.firstOrNull { it.name == v } ?: ValidityStatus.TO_VERIFY

    @TypeConverter fun fromProgressStatus(v: ProgressStatus): String = v.name
    @TypeConverter fun toProgressStatus(v: String): ProgressStatus =
        ProgressStatus.entries.firstOrNull { it.name == v } ?: ProgressStatus.TODO

    @TypeConverter fun fromProviderType(v: ProviderType): String = v.name
    @TypeConverter fun toProviderType(v: String): ProviderType =
        ProviderType.entries.firstOrNull { it.name == v } ?: ProviderType.OPENAI_COMPATIBLE

    @TypeConverter fun fromClipboardCategory(v: ClipboardCategory): String = v.name
    @TypeConverter fun toClipboardCategory(v: String): ClipboardCategory =
        ClipboardCategory.entries.firstOrNull { it.name == v } ?: ClipboardCategory.NOTE
}

@Database(
    entities = [
        ProjectEntity::class,
        SectionEntity::class,
        BlockEntity::class,
        BlockVersionEntity::class,
        AiProviderEntity::class,
        AiModelEntity::class,
        AiActionEntity::class,
        ProjectTemplateEntity::class,
        ChatMessageEntity::class,
        ClipboardEntryEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
@TypeConverters(MfthConverters::class)
abstract class MfthDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun sectionDao(): SectionDao
    abstract fun blockDao(): BlockDao
    abstract fun aiDao(): AiDao
    abstract fun templateDao(): TemplateDao
    abstract fun chatDao(): ChatDao
    abstract fun clipboardDao(): ClipboardDao

    companion object {
        @Volatile private var INSTANCE: MfthDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `clipboard_entries` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `autoTagsCsv` TEXT NOT NULL,
                        `sourceLabel` TEXT NOT NULL,
                        `normalizedHash` TEXT NOT NULL,
                        `isPinned` INTEGER NOT NULL,
                        `isFavorite` INTEGER NOT NULL,
                        `isArchived` INTEGER NOT NULL,
                        `copyCount` INTEGER NOT NULL,
                        `sentToProjectId` TEXT,
                        `capturedAt` INTEGER NOT NULL,
                        `lastCopiedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_clipboard_entries_normalizedHash` ON `clipboard_entries` (`normalizedHash`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_clipboard_entries_category` ON `clipboard_entries` (`category`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_clipboard_entries_isPinned` ON `clipboard_entries` (`isPinned`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_clipboard_entries_lastCopiedAt` ON `clipboard_entries` (`lastCopiedAt`)")
            }
        }

        fun getInstance(context: Context): MfthDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MfthDatabase::class.java,
                    "mfth_planner.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

