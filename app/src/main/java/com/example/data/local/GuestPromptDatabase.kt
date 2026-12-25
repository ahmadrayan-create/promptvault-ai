package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.AiJudgePolicy
import com.example.data.model.JudgeVerdict
import com.example.data.model.MinimalJsonCodec
import com.example.data.model.PromptCategory
import com.example.data.model.PromptItem
import com.example.data.repository.GUEST_USER_ID
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import java.util.Date

@Entity(tableName = "guest_prompts")
data class GuestPromptEntity(
    @PrimaryKey val id: String,
    val userId: String = GUEST_USER_ID,
    val title: String,
    val category: String,
    val promptText: String,
    val versionNotes: String = "",
    val rating: Double = PromptItem.DEFAULT_RATING,
    val lastOutput: String? = null,
    val lastLatencyMs: Int? = null,
    val updatedAtMillis: Long = System.currentTimeMillis(),
    // Separate AI Judge columns (never overwrite human-authored `rating`).
    val judgeScore: Double? = null,
    val judgeVerdict: String? = null,
    val judgeCritiqueJson: String? = null,
    val judgeLatencyMs: Int? = null,
    val judgeModel: String? = null,
) {
    fun toPromptItem(): PromptItem {
        val safeJudgeScore = judgeScore?.let { PromptItem.clampRatingToHalfStep(it) }
        val safeJudgeVerdict = judgeVerdict?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { JudgeVerdict.fromRaw(it, safeJudgeScore).label }
        val safeCritique = AiJudgePolicy.sanitizeCritique(
            MinimalJsonCodec.decodeStringList(judgeCritiqueJson),
        )
        return PromptItem(
            id = id,
            userId = GUEST_USER_ID,
            title = title.trim().ifEmpty { "Untitled Prompt" },
            category = PromptCategory.fromRaw(category).label,
            promptText = promptText.trim(),
            versionNotes = versionNotes.trim(),
            rating = PromptItem.clampRatingToHalfStep(rating),
            lastOutput = lastOutput,
            lastLatencyMs = lastLatencyMs?.takeIf { it >= 0 },
            updatedAt = Timestamp(Date(updatedAtMillis)),
            originalCategory = category.trim().takeIf { it.isNotEmpty() },
            judgeScore = safeJudgeScore,
            judgeVerdict = safeJudgeVerdict,
            judgeCritique = safeCritique,
            judgeLatencyMs = judgeLatencyMs?.takeIf { it >= 0 },
            judgeModel = judgeModel?.trim()?.take(AiJudgePolicy.MAX_MODEL_NAME_LEN)?.takeIf { it.isNotEmpty() },
        )
    }
}

@Dao
interface GuestPromptDao {
    @Query("SELECT * FROM guest_prompts ORDER BY updatedAtMillis DESC")
    fun observeAll(): Flow<List<GuestPromptEntity>>

    @Query("SELECT * FROM guest_prompts ORDER BY updatedAtMillis DESC")
    suspend fun getAll(): List<GuestPromptEntity>

    @Query("SELECT COUNT(*) FROM guest_prompts")
    suspend fun count(): Int

    @Query("SELECT EXISTS(SELECT 1 FROM guest_prompts WHERE id = :id)")
    suspend fun exists(id: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: GuestPromptEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(entities: List<GuestPromptEntity>)

    /**
     * Edit Prompt path: updates ONLY wording/metadata columns and timestamp.
     * Never overwrites `lastOutput`, `lastLatencyMs`, or `userId`.
     */
    @Query(
        """
        UPDATE guest_prompts
        SET title = :title,
            category = :category,
            promptText = :promptText,
            versionNotes = :versionNotes,
            rating = :rating,
            updatedAtMillis = :updatedAtMillis
        WHERE id = :id
        """,
    )
    suspend fun updateWordings(
        id: String,
        title: String,
        category: String,
        promptText: String,
        versionNotes: String,
        rating: Double,
        updatedAtMillis: Long,
    ): Int

    /**
     * Save Snapshot path (atomic partial update): updates ONLY `lastOutput`, `lastLatencyMs`,
     * and `updatedAtMillis`. Never overwrites prompt wording, category, notes, or rating.
     */
    @Query(
        """
        UPDATE guest_prompts
        SET lastOutput = :lastOutput,
            lastLatencyMs = :lastLatencyMs,
            updatedAtMillis = :updatedAtMillis
        WHERE id = :id
        """,
    )
    suspend fun updateSnapshot(
        id: String,
        lastOutput: String,
        lastLatencyMs: Int,
        updatedAtMillis: Long,
    ): Int

    /**
     * AI Judge evaluation path: updates ONLY judge columns and timestamp.
     * Never overwrites manual `rating`, prompt wording, `lastOutput`, or `lastLatencyMs`.
     */
    @Query(
        """
        UPDATE guest_prompts
        SET judgeScore = :judgeScore,
            judgeVerdict = :judgeVerdict,
            judgeCritiqueJson = :judgeCritiqueJson,
            judgeLatencyMs = :judgeLatencyMs,
            judgeModel = :judgeModel,
            updatedAtMillis = :updatedAtMillis
        WHERE id = :id
        """,
    )
    suspend fun updateJudgeEvaluation(
        id: String,
        judgeScore: Double,
        judgeVerdict: String,
        judgeCritiqueJson: String,
        judgeLatencyMs: Int,
        judgeModel: String,
        updatedAtMillis: Long,
    ): Int

    @Query("DELETE FROM guest_prompts WHERE id = :id")
    suspend fun deleteById(id: String): Int

    @Query("DELETE FROM guest_prompts")
    suspend fun clearAll()
}

@Database(
    entities = [GuestPromptEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class GuestPromptDatabase : RoomDatabase() {
    abstract fun guestPromptDao(): GuestPromptDao

    companion object {
        private const val DB_NAME = "promptvault_guest_local.db"

        /**
         * Explicit non-destructive migration from v1 to v2 adding nullable AI Judge columns.
         * Never uses fallbackToDestructiveMigration so local Guest prompts stay intact.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE guest_prompts ADD COLUMN judgeScore REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE guest_prompts ADD COLUMN judgeVerdict TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE guest_prompts ADD COLUMN judgeCritiqueJson TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE guest_prompts ADD COLUMN judgeLatencyMs INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE guest_prompts ADD COLUMN judgeModel TEXT DEFAULT NULL")
            }
        }

        @Volatile
        private var instance: GuestPromptDatabase? = null

        fun getInstance(context: Context): GuestPromptDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    GuestPromptDatabase::class.java,
                    DB_NAME,
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
    }
}
