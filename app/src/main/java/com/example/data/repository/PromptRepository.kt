package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AiJudgePolicy
import com.example.data.model.JudgeVerdict
import com.example.data.model.PromptCategory
import com.example.data.model.PromptItem
import com.example.data.model.PromptNotFoundException
import com.example.data.model.toPromptItemSafe
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private const val PROMPTS_COLLECTION = "prompts"

/**
 * Pure payload builders guaranteeing:
 * - `updatedAt` uses `FieldValue.serverTimestamp()` exclusively (never client wall clock).
 * - Edit Prompt payloads NEVER touch `lastOutput`, `lastLatencyMs`, or `userId`.
 * - Save Snapshot payloads touch ONLY `lastOutput`, `lastLatencyMs`, and `updatedAt`.
 */
object PromptPayloadBuilder {
    fun buildCreateMap(
        userId: String,
        title: String,
        category: PromptCategory,
        promptText: String,
        versionNotes: String,
        rating: Double,
    ): Map<String, Any> = mapOf(
        "userId" to userId,
        "title" to title.trim(),
        "category" to category.label,
        "promptText" to promptText.trim(),
        "versionNotes" to versionNotes.trim().take(PromptItem.MAX_VERSION_NOTES_LEN),
        "rating" to PromptItem.clampRatingToHalfStep(rating),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    fun buildEditUpdateMap(
        title: String,
        category: PromptCategory,
        promptText: String,
        versionNotes: String,
        rating: Double,
    ): Map<String, Any> = mapOf(
        "title" to title.trim(),
        "category" to category.label,
        "promptText" to promptText.trim(),
        "versionNotes" to versionNotes.trim().take(PromptItem.MAX_VERSION_NOTES_LEN),
        "rating" to PromptItem.clampRatingToHalfStep(rating),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    fun buildSnapshotUpdateMap(
        output: String,
        latencyMs: Int,
    ): Map<String, Any> = mapOf(
        "lastOutput" to output.take(PromptItem.MAX_OUTPUT_LEN),
        "lastLatencyMs" to latencyMs.coerceIn(0, PromptItem.MAX_LATENCY_MS),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    /**
     * AI Judge write-path payload: mutates ONLY judge fields + server timestamp.
     * Never touches human-authored `rating`, wording, `lastOutput`, or `lastLatencyMs`.
     */
    fun buildJudgeUpdateMap(
        score: Double,
        verdict: String,
        critique: List<String>,
        latencyMs: Int,
        modelUsed: String,
    ): Map<String, Any> {
        val safeScore = PromptItem.clampRatingToHalfStep(score)
        val safeVerdict = JudgeVerdict.fromRaw(verdict, safeScore).label
        val safeCritique = AiJudgePolicy.sanitizeCritique(critique)
        return mapOf(
            "judgeScore" to safeScore,
            "judgeVerdict" to safeVerdict,
            "judgeCritique" to safeCritique,
            "judgeLatencyMs" to latencyMs.coerceIn(0, PromptItem.MAX_LATENCY_MS),
            "judgeModel" to modelUsed.trim().take(AiJudgePolicy.MAX_MODEL_NAME_LEN),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
    }

    /**
     * Pure transactional delete-race and ownership guard shared by production and JVM unit tests.
     * Aborts before invoking [applyUpdate] if the target document was deleted mid-flight.
     */
    fun applySnapshotWithExistenceGuard(
        exists: Boolean,
        existingOwnerId: String?,
        expectedUid: String,
        output: String,
        latencyMs: Int,
        applyUpdate: (Map<String, Any>) -> Unit,
    ) {
        if (!exists) {
            throw PromptNotFoundException("This prompt no longer exists")
        }
        if (existingOwnerId != null && existingOwnerId != expectedUid) {
            throw SecurityException("Permission denied. Prompt belongs to another account.")
        }
        applyUpdate(buildSnapshotUpdateMap(output = output, latencyMs = latencyMs))
    }

    /**
     * Pure transactional guard for Edit Prompt updates so deleted docs never get recreated
     * and edits never touch snapshot fields.
     */
    fun applyEditWithExistenceGuard(
        exists: Boolean,
        existingOwnerId: String?,
        expectedUid: String,
        title: String,
        category: PromptCategory,
        promptText: String,
        versionNotes: String,
        rating: Double,
        applyUpdate: (Map<String, Any>) -> Unit,
    ) {
        if (!exists) {
            throw PromptNotFoundException("This prompt no longer exists")
        }
        if (existingOwnerId != null && existingOwnerId != expectedUid) {
            throw SecurityException("Permission denied. Prompt belongs to another account.")
        }
        applyUpdate(
            buildEditUpdateMap(
                title = title,
                category = category,
                promptText = promptText,
                versionNotes = versionNotes,
                rating = rating,
            ),
        )
    }

    /**
     * Pure transactional delete-race and ownership guard for AI Judge evaluations.
     */
    fun applyJudgeWithExistenceGuard(
        exists: Boolean,
        existingOwnerId: String?,
        expectedUid: String,
        score: Double,
        verdict: String,
        critique: List<String>,
        latencyMs: Int,
        modelUsed: String,
        applyUpdate: (Map<String, Any>) -> Unit,
    ) {
        if (!exists) {
            throw PromptNotFoundException("This prompt no longer exists")
        }
        if (existingOwnerId != null && existingOwnerId != expectedUid) {
            throw SecurityException("Permission denied. Prompt belongs to another account.")
        }
        applyUpdate(
            buildJudgeUpdateMap(
                score = score,
                verdict = verdict,
                critique = critique,
                latencyMs = latencyMs,
                modelUsed = modelUsed,
            ),
        )
    }
}

/**
 * Firestore repository bound strictly to the provisioned named database
 * (R.string.firestore_database_id) and scoped per authenticated UID.
 */
class PromptRepository(private val db: FirebaseFirestore) : PromptDataSource {

    override val isLocalOnly: Boolean = false

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id),
        ),
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please sign in with Google before accessing your prompts.")

    /**
     * Real-time stream of prompts owned by the signed-in user.
     * Query includes whereEqualTo("userId", uid) to match firestore.rules `allow list`.
     */
    override fun observePrompts(expectedUid: String): Flow<List<PromptItem>> = flow {
        val uid = expectedUid.takeIf { it.isNotBlank() } ?: requireUserId()
        emitAll(
            db.collection(PROMPTS_COLLECTION)
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents
                        .map { it.toPromptItemSafe() }
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, PROMPTS_COLLECTION)
                    }
                    throw error
                },
        )
    }

    override suspend fun createPrompt(
        title: String,
        category: PromptCategory,
        promptText: String,
        versionNotes: String,
        rating: Double,
    ): Result<String> {
        var docPath = PROMPTS_COLLECTION
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim()
            val cleanPrompt = promptText.trim()

            require(cleanTitle.length in PromptItem.MIN_TITLE_LEN..PromptItem.MAX_TITLE_LEN) {
                "Title must be between ${PromptItem.MIN_TITLE_LEN} and ${PromptItem.MAX_TITLE_LEN} characters."
            }
            require(cleanPrompt.isNotEmpty() && cleanPrompt.length <= PromptItem.MAX_PROMPT_LEN) {
                "Prompt body cannot be empty."
            }

            val docRef = db.collection(PROMPTS_COLLECTION).document()
            docPath = docRef.path
            // Never write `@DocumentId` field `id`; omit null optional snapshot fields.
            val payload = PromptPayloadBuilder.buildCreateMap(
                userId = uid,
                title = cleanTitle,
                category = category,
                promptText = cleanPrompt,
                versionNotes = versionNotes,
                rating = rating,
            )

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Edit Prompt path (transactional `.update()`): checks document existence and ownership,
     * then mutates ONLY wording/metadata fields + `FieldValue.serverTimestamp()`.
     * Never overwrites `lastOutput`, `lastLatencyMs`, or `userId`.
     */
    override suspend fun updatePrompt(
        promptId: String,
        title: String,
        category: PromptCategory,
        promptText: String,
        versionNotes: String,
        rating: Double,
    ): Result<Unit> {
        var docPath = "$PROMPTS_COLLECTION/$promptId"
        return try {
            val uid = requireUserId()
            require(promptId.isNotBlank()) { "Prompt ID is missing." }

            val cleanTitle = title.trim()
            val cleanPrompt = promptText.trim()

            require(cleanTitle.length in PromptItem.MIN_TITLE_LEN..PromptItem.MAX_TITLE_LEN) {
                "Title must be between ${PromptItem.MIN_TITLE_LEN} and ${PromptItem.MAX_TITLE_LEN} characters."
            }
            require(cleanPrompt.isNotEmpty() && cleanPrompt.length <= PromptItem.MAX_PROMPT_LEN) {
                "Prompt body cannot be empty."
            }

            val docRef = db.collection(PROMPTS_COLLECTION).document(promptId)
            docPath = docRef.path
            db.runTransaction { transaction ->
                val snapshot = transaction.get(docRef)
                PromptPayloadBuilder.applyEditWithExistenceGuard(
                    exists = snapshot.exists(),
                    existingOwnerId = snapshot.getString("userId"),
                    expectedUid = uid,
                    title = cleanTitle,
                    category = category,
                    promptText = cleanPrompt,
                    versionNotes = versionNotes,
                    rating = rating,
                    applyUpdate = { payload -> transaction.update(docRef, payload) },
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: PromptNotFoundException) {
            Result.failure(e)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Save Snapshot path (transactional atomic `.update()` — NEVER `.set()`):
     * verifies the target document still exists (aborting delete races with
     * [PromptNotFoundException]), and updates ONLY `lastOutput`, `lastLatencyMs`,
     * and `updatedAt` via `FieldValue.serverTimestamp()`.
     */
    override suspend fun saveSnapshot(
        promptId: String,
        output: String,
        latencyMs: Int,
    ): Result<Unit> {
        var docPath = "$PROMPTS_COLLECTION/$promptId"
        return try {
            val uid = requireUserId()
            require(promptId.isNotBlank()) { "Prompt ID is missing." }

            val docRef = db.collection(PROMPTS_COLLECTION).document(promptId)
            docPath = docRef.path
            db.runTransaction { transaction ->
                val snapshot = transaction.get(docRef)
                PromptPayloadBuilder.applySnapshotWithExistenceGuard(
                    exists = snapshot.exists(),
                    existingOwnerId = snapshot.getString("userId"),
                    expectedUid = uid,
                    output = output,
                    latencyMs = latencyMs,
                    applyUpdate = { payload -> transaction.update(docRef, payload) },
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: PromptNotFoundException) {
            Result.failure(e)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * AI Judge path (transactional atomic `.update()` — NEVER `.set()`):
     * writes ONLY judge metadata + `FieldValue.serverTimestamp()`.
     * Never overwrites human `rating`, prompt wording, `lastOutput`, or `lastLatencyMs`.
     */
    override suspend fun saveJudgeEvaluation(
        promptId: String,
        score: Double,
        verdict: String,
        critique: List<String>,
        latencyMs: Int,
        modelUsed: String,
    ): Result<Unit> {
        var docPath = "$PROMPTS_COLLECTION/$promptId"
        return try {
            val uid = requireUserId()
            require(promptId.isNotBlank()) { "Prompt ID is missing." }

            val docRef = db.collection(PROMPTS_COLLECTION).document(promptId)
            docPath = docRef.path
            db.runTransaction { transaction ->
                val snapshot = transaction.get(docRef)
                PromptPayloadBuilder.applyJudgeWithExistenceGuard(
                    exists = snapshot.exists(),
                    existingOwnerId = snapshot.getString("userId"),
                    expectedUid = uid,
                    score = score,
                    verdict = verdict,
                    critique = critique,
                    latencyMs = latencyMs,
                    modelUsed = modelUsed,
                    applyUpdate = { payload -> transaction.update(docRef, payload) },
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: PromptNotFoundException) {
            Result.failure(e)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deletePrompt(promptId: String): Result<Unit> {
        var docPath = "$PROMPTS_COLLECTION/$promptId"
        return try {
            requireUserId()
            require(promptId.isNotBlank()) { "Prompt ID is missing." }

            val docRef = db.collection(PROMPTS_COLLECTION).document(promptId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun documentExists(promptId: String): Result<Boolean> {
        val docPath = "$PROMPTS_COLLECTION/$promptId"
        return try {
            requireUserId()
            if (promptId.isBlank()) return Result.success(false)
            val snap = db.collection(PROMPTS_COLLECTION).document(promptId).get().await()
            Result.success(snap.exists())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }
}
