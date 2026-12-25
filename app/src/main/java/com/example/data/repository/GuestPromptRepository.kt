package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.data.local.GuestPromptDao
import com.example.data.local.GuestPromptDatabase
import com.example.data.local.GuestPromptEntity
import com.example.data.model.AiJudgePolicy
import com.example.data.model.JudgeVerdict
import com.example.data.model.MinimalJsonCodec
import com.example.data.model.PromptCategory
import com.example.data.model.PromptItem
import com.example.data.model.PromptNotFoundException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID

data class GuestImportReport(
    val importedCount: Int,
    val failedCount: Int,
) {
    val fullySucceeded: Boolean get() = failedCount == 0
}

/**
 * Pure, unit-testable Guest-to-Authenticated upgrade helper.
 *
 * - Discard wipes local Guest rows and NEVER calls the cloud repository.
 * - Import copies each valid local prompt via [targetCloud.createPrompt], which enforces
 *   `userId = authenticatedUid` and server timestamps on the cloud side (never writing `"guest"`).
 *   Successfully copied rows are deleted individually; failed rows remain safe on device.
 */
object GuestUpgradeCoordinator {
    suspend fun discardGuestData(
        clearLocal: suspend () -> Unit,
    ): Result<Unit> = try {
        clearLocal()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun importGuestPrompts(
        guestPrompts: List<PromptItem>,
        createInCloud: suspend (PromptItem) -> Result<String>,
        deleteLocalById: suspend (String) -> Unit,
    ): GuestImportReport {
        var imported = 0
        var failed = 0
        for (prompt in guestPrompts) {
            val cleanTitle = prompt.title.trim()
            val cleanPrompt = prompt.promptText.trim()
            if (cleanTitle.length !in PromptItem.MIN_TITLE_LEN..PromptItem.MAX_TITLE_LEN || cleanPrompt.isEmpty()) {
                failed += 1
                continue
            }
            val result = createInCloud(prompt.copy(title = cleanTitle, promptText = cleanPrompt))
            if (result.isSuccess) {
                imported += 1
                deleteLocalById(prompt.id)
            } else {
                failed += 1
            }
        }
        return GuestImportReport(importedCount = imported, failedCount = failed)
    }
}

/**
 * Pre-seeded sandbox templates loaded once on first Guest Mode entry.
 * Every sample complies with PromptFormValidator and the locked PromptItem contract.
 */
object GuestSamplePrompts {
    fun buildEntities(nowMillis: Long = System.currentTimeMillis()): List<GuestPromptEntity> = listOf(
        GuestPromptEntity(
            id = "sample_coding_review",
            userId = GUEST_USER_ID,
            title = "Kotlin Coroutine Safety Audit",
            category = PromptCategory.Coding.label,
            promptText = "Review the provided Kotlin ViewModel snippet for coroutine leaks, " +
                "swallowed CancellationException blocks, and blocking main-thread I/O. " +
                "Return concise numbered fixes with one short code example per issue.",
            versionNotes = "v1.0 · sample template",
            rating = 4.5,
            lastOutput = "1. Rethrow CancellationException before catching generic Exception.\n" +
                "2. Launch database writes inside viewModelScope on Dispatchers.IO.\n" +
                "3. Guard submit actions with an in-flight Boolean flag.",
            lastLatencyMs = 640,
            updatedAtMillis = nowMillis,
        ),
        GuestPromptEntity(
            id = "sample_system_json",
            userId = GUEST_USER_ID,
            title = "Strict JSON Release Summarizer",
            category = PromptCategory.System.label,
            promptText = "You are a concise engineering release-note assistant. " +
                "Given raw commit messages, output ONLY valid JSON with keys: " +
                "summary (1 sentence), highlights (max 3 bullets), and breakingChanges (boolean). " +
                "Do not include markdown code fences.",
            versionNotes = "v1.1 · zero-fence schema",
            rating = 4.0,
            lastOutput = null,
            lastLatencyMs = null,
            updatedAtMillis = nowMillis - 60_000L,
        ),
    )
}

/**
 * Local-only Room repository for the `guest:local` session.
 * NEVER imports or invokes FirebaseFirestore or FirebaseAuth APIs.
 */
class GuestPromptRepository(
    private val dao: GuestPromptDao,
    private val markSeeded: () -> Unit,
    private val isSeeded: () -> Boolean,
    private val clock: () -> Long = { System.currentTimeMillis() },
) : PromptDataSource {

    constructor(context: Context) : this(
        dao = GuestPromptDatabase.getInstance(context).guestPromptDao(),
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
    )

    private constructor(dao: GuestPromptDao, prefs: SharedPreferences) : this(
        dao = dao,
        markSeeded = { prefs.edit().putBoolean(KEY_SEEDED_V1, true).apply() },
        isSeeded = { prefs.getBoolean(KEY_SEEDED_V1, false) },
    )

    override val isLocalOnly: Boolean = true

    /**
     * Inserts the 2 sample prompts exactly once on initial Guest entry.
     * Once seeded, deleting all prompts leaves the empty vault empty until wiped on upgrade.
     */
    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        if (!isSeeded() && dao.count() == 0) {
            dao.insertAllIgnore(GuestSamplePrompts.buildEntities(clock()))
            markSeeded()
        }
    }

    override fun observePrompts(expectedUid: String): Flow<List<PromptItem>> =
        dao.observeAll()
            .map { rows -> rows.map(GuestPromptEntity::toPromptItem) }
            .flowOn(Dispatchers.IO)

    suspend fun getAllPromptsOnce(): List<PromptItem> = withContext(Dispatchers.IO) {
        dao.getAll().map(GuestPromptEntity::toPromptItem)
    }

    suspend fun countPrompts(): Int = withContext(Dispatchers.IO) {
        dao.count()
    }

    suspend fun clearAllPrompts() = withContext(Dispatchers.IO) {
        dao.clearAll()
        markSeeded()
    }

    suspend fun deleteLocalQuietly(promptId: String) = withContext(Dispatchers.IO) {
        dao.deleteById(promptId)
    }

    override suspend fun createPrompt(
        title: String,
        category: PromptCategory,
        promptText: String,
        versionNotes: String,
        rating: Double,
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val cleanTitle = title.trim()
            val cleanPrompt = promptText.trim()
            val cleanNotes = versionNotes.trim().take(PromptItem.MAX_VERSION_NOTES_LEN)
            val safeRating = PromptItem.clampRatingToHalfStep(rating)

            require(cleanTitle.length in PromptItem.MIN_TITLE_LEN..PromptItem.MAX_TITLE_LEN) {
                "Title must be between ${PromptItem.MIN_TITLE_LEN} and ${PromptItem.MAX_TITLE_LEN} characters."
            }
            require(cleanPrompt.isNotEmpty() && cleanPrompt.length <= PromptItem.MAX_PROMPT_LEN) {
                "Prompt body cannot be empty."
            }

            val id = UUID.randomUUID().toString()
            dao.insert(
                GuestPromptEntity(
                    id = id,
                    userId = GUEST_USER_ID,
                    title = cleanTitle,
                    category = category.label,
                    promptText = cleanPrompt,
                    versionNotes = cleanNotes,
                    rating = safeRating,
                    lastOutput = null,
                    lastLatencyMs = null,
                    updatedAtMillis = clock(),
                ),
            )
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updatePrompt(
        promptId: String,
        title: String,
        category: PromptCategory,
        promptText: String,
        versionNotes: String,
        rating: Double,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            require(promptId.isNotBlank()) { "Prompt ID is missing." }
            val cleanTitle = title.trim()
            val cleanPrompt = promptText.trim()
            val cleanNotes = versionNotes.trim().take(PromptItem.MAX_VERSION_NOTES_LEN)
            val safeRating = PromptItem.clampRatingToHalfStep(rating)

            require(cleanTitle.length in PromptItem.MIN_TITLE_LEN..PromptItem.MAX_TITLE_LEN) {
                "Title must be between ${PromptItem.MIN_TITLE_LEN} and ${PromptItem.MAX_TITLE_LEN} characters."
            }
            require(cleanPrompt.isNotEmpty() && cleanPrompt.length <= PromptItem.MAX_PROMPT_LEN) {
                "Prompt body cannot be empty."
            }

            val updated = dao.updateWordings(
                id = promptId,
                title = cleanTitle,
                category = category.label,
                promptText = cleanPrompt,
                versionNotes = cleanNotes,
                rating = safeRating,
                updatedAtMillis = clock(),
            )
            if (updated == 0) {
                Result.failure(PromptNotFoundException("This prompt no longer exists"))
            } else {
                Result.success(Unit)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun saveSnapshot(
        promptId: String,
        output: String,
        latencyMs: Int,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            require(promptId.isNotBlank()) { "Prompt ID is missing." }
            val safeOutput = output.take(PromptItem.MAX_OUTPUT_LEN)
            val safeLatency = latencyMs.coerceIn(0, PromptItem.MAX_LATENCY_MS)

            val updated = dao.updateSnapshot(
                id = promptId,
                lastOutput = safeOutput,
                lastLatencyMs = safeLatency,
                updatedAtMillis = clock(),
            )
            if (updated == 0) {
                Result.failure(PromptNotFoundException("This prompt no longer exists"))
            } else {
                Result.success(Unit)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun saveJudgeEvaluation(
        promptId: String,
        score: Double,
        verdict: String,
        critique: List<String>,
        latencyMs: Int,
        modelUsed: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            require(promptId.isNotBlank()) { "Prompt ID is missing." }
            val safeScore = PromptItem.clampRatingToHalfStep(score)
            val safeVerdict = JudgeVerdict.fromRaw(verdict, safeScore).label
            val safeCritiqueJson = MinimalJsonCodec.encodeStringList(
                AiJudgePolicy.sanitizeCritique(critique),
            )
            val safeLatency = latencyMs.coerceIn(0, PromptItem.MAX_LATENCY_MS)
            val safeModel = modelUsed.trim().take(AiJudgePolicy.MAX_MODEL_NAME_LEN)

            val updated = dao.updateJudgeEvaluation(
                id = promptId,
                judgeScore = safeScore,
                judgeVerdict = safeVerdict,
                judgeCritiqueJson = safeCritiqueJson,
                judgeLatencyMs = safeLatency,
                judgeModel = safeModel,
                updatedAtMillis = clock(),
            )
            if (updated == 0) {
                Result.failure(PromptNotFoundException("This prompt no longer exists"))
            } else {
                Result.success(Unit)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deletePrompt(promptId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            require(promptId.isNotBlank()) { "Prompt ID is missing." }
            dao.deleteById(promptId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun documentExists(promptId: String): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            if (promptId.isBlank()) return@withContext Result.success(false)
            Result.success(dao.exists(promptId))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        private const val PREFS_NAME = "promptvault_guest_prefs"
        private const val KEY_SEEDED_V1 = "guest_seeded_v1"
    }
}
