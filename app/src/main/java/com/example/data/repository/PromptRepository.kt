package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.PromptCategory
import com.example.data.model.PromptItem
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
            val cleanNotes = versionNotes.trim().take(PromptItem.MAX_VERSION_NOTES_LEN)
            val safeRating = PromptItem.clampRatingToHalfStep(rating)

            require(cleanTitle.length in PromptItem.MIN_TITLE_LEN..PromptItem.MAX_TITLE_LEN) {
                "Title must be between ${PromptItem.MIN_TITLE_LEN} and ${PromptItem.MAX_TITLE_LEN} characters."
            }
            require(cleanPrompt.isNotEmpty() && cleanPrompt.length <= PromptItem.MAX_PROMPT_LEN) {
                "Prompt body cannot be empty."
            }

            val docRef = db.collection(PROMPTS_COLLECTION).document()
            docPath = docRef.path
            // Never write `@DocumentId` field `id`; omit null optional snapshot fields.
            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "title" to cleanTitle,
                "category" to category.label,
                "promptText" to cleanPrompt,
                "versionNotes" to cleanNotes,
                "rating" to safeRating,
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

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
     * Edit Prompt path: mutates ONLY wording/metadata fields.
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
            requireUserId()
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

            val docRef = db.collection(PROMPTS_COLLECTION).document(promptId)
            docPath = docRef.path
            val payload = mapOf<String, Any>(
                "title" to cleanTitle,
                "category" to category.label,
                "promptText" to cleanPrompt,
                "versionNotes" to cleanNotes,
                "rating" to safeRating,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Save Snapshot path (atomic partial update): mutates ONLY `lastOutput`, `lastLatencyMs`,
     * and `updatedAt`. Never overwrites prompt wording, category, version notes, or rating.
     */
    override suspend fun saveSnapshot(
        promptId: String,
        output: String,
        latencyMs: Int,
    ): Result<Unit> {
        var docPath = "$PROMPTS_COLLECTION/$promptId"
        return try {
            requireUserId()
            require(promptId.isNotBlank()) { "Prompt ID is missing." }

            val safeOutput = output.take(PromptItem.MAX_OUTPUT_LEN)
            val safeLatency = latencyMs.coerceIn(0, PromptItem.MAX_LATENCY_MS)

            val docRef = db.collection(PROMPTS_COLLECTION).document(promptId)
            docPath = docRef.path
            val payload = mapOf<String, Any>(
                "lastOutput" to safeOutput,
                "lastLatencyMs" to safeLatency,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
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
}
