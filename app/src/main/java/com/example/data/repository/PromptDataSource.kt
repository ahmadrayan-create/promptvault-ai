package com.example.data.repository

import com.example.data.model.PromptCategory
import com.example.data.model.PromptItem
import kotlinx.coroutines.flow.Flow

const val GUEST_USER_ID = "guest"
const val GUEST_SESSION_KEY = "guest:local"

fun authSessionKey(uid: String): String = "auth:$uid"

/**
 * Shared CRUD contract implemented separately by [PromptRepository] (Cloud Firestore, `auth:${uid}`)
 * and [GuestPromptRepository] (local-only Room SQLite, `guest:local`).
 */
interface PromptDataSource {
    val isLocalOnly: Boolean

    fun observePrompts(expectedUid: String): Flow<List<PromptItem>>

    suspend fun createPrompt(
        title: String,
        category: PromptCategory,
        promptText: String,
        versionNotes: String,
        rating: Double,
    ): Result<String>

    /**
     * Edit Prompt path: mutates ONLY wording/metadata fields.
     * Never overwrites `lastOutput`, `lastLatencyMs`, or `userId`.
     */
    suspend fun updatePrompt(
        promptId: String,
        title: String,
        category: PromptCategory,
        promptText: String,
        versionNotes: String,
        rating: Double,
    ): Result<Unit>

    /**
     * Save Snapshot path (atomic partial update): mutates ONLY `lastOutput`, `lastLatencyMs`,
     * and `updatedAt`. Never overwrites prompt wording, category, version notes, or rating.
     */
    suspend fun saveSnapshot(
        promptId: String,
        output: String,
        latencyMs: Int,
    ): Result<Unit>

    /**
     * AI Judge path (atomic partial update): mutates ONLY `judgeScore`, `judgeVerdict`,
     * `judgeCritique`, `judgeLatencyMs`, `judgeModel`, and `updatedAt`.
     * Never overwrites manual `rating`, prompt wording, `lastOutput`, or `lastLatencyMs`.
     */
    suspend fun saveJudgeEvaluation(
        promptId: String,
        score: Double,
        verdict: String,
        critique: List<String>,
        latencyMs: Int,
        modelUsed: String,
    ): Result<Unit>

    suspend fun deletePrompt(promptId: String): Result<Unit>

    suspend fun documentExists(promptId: String): Result<Boolean>
}
