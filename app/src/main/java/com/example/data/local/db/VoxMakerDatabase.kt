package com.example.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.domain.model.DefaultStudioContent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.UUID

@Database(
    entities = [
        CachedProviderEntity::class,
        CachedModelEntity::class,
        CachedVoiceEntity::class,
        ProjectEntity::class,
        GenerationJobEntity::class,
        AudioChunkEntity::class,
        SavedPresetEntity::class,
        PronunciationRuleEntity::class,
        ScriptTemplateEntity::class,
        CustomVoiceEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class VoxMakerDatabase : RoomDatabase() {
    abstract fun dao(): VoxMakerDao

    companion object {
        @Volatile
        private var INSTANCE: VoxMakerDatabase? = null

        fun getInstance(context: Context): VoxMakerDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS custom_voices (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        providerId TEXT NOT NULL,
                        modelId TEXT,
                        language TEXT,
                        gender TEXT,
                        description TEXT,
                        referenceAudioPath TEXT,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private fun buildDatabase(context: Context): VoxMakerDatabase {
            return Room.databaseBuilder(
                context,
                VoxMakerDatabase::class.java,
                "voxmaker_local.db"
            )
                .addMigrations(MIGRATION_1_2)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            seedInitialStudioContent(getInstance(context).dao())
                        }
                    }
                })
                .build()
        }

        suspend fun seedInitialStudioContent(dao: VoxMakerDao) {
            if (dao.getTemplateCount() == 0) {
                val templates = DefaultStudioContent.DEFAULT_TEMPLATES.map { (title, category, content) ->
                    ScriptTemplateEntity(
                        id = UUID.randomUUID().toString(),
                        title = title,
                        category = category,
                        content = content
                    )
                }
                dao.insertTemplates(templates)
                dao.upsertPreset(
                    SavedPresetEntity(
                        id = "preset-default-dialogue",
                        type = "ENHANCER_INSTRUCTION",
                        name = "Natural Emotional Dialogue",
                        payloadJson = DefaultStudioContent.DEFAULT_ENHANCER_INSTRUCTION
                    )
                )
                dao.upsertPreset(
                    SavedPresetEntity(
                        id = "preset-narration-calm",
                        type = "ENHANCER_INSTRUCTION",
                        name = "Documentary & Narration",
                        payloadJson = "Add [calm], [serious], and [pause] cues for measured documentary narration. Preserve every sentence verbatim."
                    )
                )
            }
        }
    }
}
