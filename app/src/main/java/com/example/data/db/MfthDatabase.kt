package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.example.data.model.AiActionEntity
import com.example.data.model.AiModelEntity
import com.example.data.model.AiProviderEntity
import com.example.data.model.BlockEntity
import com.example.data.model.BlockType
import com.example.data.model.BlockVersionEntity
import com.example.data.model.ChatMessageEntity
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
    ],
    version = 1,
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

    companion object {
        @Volatile private var INSTANCE: MfthDatabase? = null

        fun getInstance(context: Context): MfthDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MfthDatabase::class.java,
                    "mfth_planner.db",
                ).build().also { INSTANCE = it }
            }
        }
    }
}
