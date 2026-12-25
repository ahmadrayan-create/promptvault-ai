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
) {
    fun toPromptItem(): PromptItem = PromptItem(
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
    )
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

    @Query("DELETE FROM guest_prompts WHERE id = :id")
    suspend fun deleteById(id: String): Int

    @Query("DELETE FROM guest_prompts")
    suspend fun clearAll()
}

@Database(
    entities = [GuestPromptEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class GuestPromptDatabase : RoomDatabase() {
    abstract fun guestPromptDao(): GuestPromptDao

    companion object {
        private const val DB_NAME = "promptvault_guest_local.db"

        @Volatile
        private var instance: GuestPromptDatabase? = null

        fun getInstance(context: Context): GuestPromptDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    GuestPromptDatabase::class.java,
                    DB_NAME,
                ).build().also { instance = it }
            }
    }
}
