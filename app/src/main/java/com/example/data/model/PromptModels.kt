package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.roundToInt

enum class PromptCategory(val label: String) {
    Coding("Coding"),
    System("System"),
    Marketing("Marketing");

    companion object {
        fun fromRaw(raw: String?): PromptCategory {
            if (raw.isNullOrBlank()) return Coding
            return entries.firstOrNull { it.label.equals(raw.trim(), ignoreCase = true) } ?: Coding
        }
    }
}

enum class LibraryFilter(val label: String) {
    All("All"),
    Coding("Coding"),
    System("System"),
    Marketing("Marketing");

    fun matches(category: PromptCategory): Boolean = when (this) {
        All -> true
        Coding -> category == PromptCategory.Coding
        System -> category == PromptCategory.System
        Marketing -> category == PromptCategory.Marketing
    }
}

@Keep
@IgnoreExtraProperties
data class PromptItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = PromptCategory.Coding.label,
    val promptText: String = "",
    val versionNotes: String = "",
    val rating: Double = DEFAULT_RATING,
    val lastOutput: String? = null,
    val lastLatencyMs: Int? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun resolvedCategory(): PromptCategory = PromptCategory.fromRaw(category)

    fun safeRating(): Double = clampRatingToHalfStep(rating)

    companion object {
        const val MIN_TITLE_LEN = 3
        const val MAX_TITLE_LEN = 80
        const val MAX_PROMPT_LEN = 20_000
        const val MAX_VERSION_NOTES_LEN = 500
        const val MAX_OUTPUT_LEN = 100_000
        const val MAX_LATENCY_MS = 600_000
        const val MIN_RATING = 1.0
        const val MAX_RATING = 5.0
        const val DEFAULT_RATING = 3.0

        fun clampRatingToHalfStep(value: Double): Double {
            if (value.isNaN() || value.isInfinite()) return DEFAULT_RATING
            val clamped = value.coerceIn(MIN_RATING, MAX_RATING)
            return (clamped * 2.0).roundToInt() / 2.0
        }
    }
}

/**
 * Defensive manual deserialization tolerant to missing, null, or type-drifted optional fields
 * (e.g. legacy or manually edited Firestore documents).
 */
fun DocumentSnapshot.toPromptItemSafe(): PromptItem {
    val rawTitle = (get("title") as? String)?.trim().orEmpty()
    val rawCategory = PromptCategory.fromRaw(get("category") as? String).label
    val rawPrompt = (get("promptText") as? String)?.trim().orEmpty()
    val rawVersion = (get("versionNotes") as? String)?.trim().orEmpty()
    val rawRating = when (val value = get("rating")) {
        is Number -> PromptItem.clampRatingToHalfStep(value.toDouble())
        is String -> PromptItem.clampRatingToHalfStep(value.toDoubleOrNull() ?: PromptItem.DEFAULT_RATING)
        else -> PromptItem.DEFAULT_RATING
    }
    val rawOutput = get("lastOutput") as? String
    val rawLatency = (get("lastLatencyMs") as? Number)?.toInt()?.takeIf { it >= 0 }
    val rawUpdatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

    return PromptItem(
        id = id,
        userId = (get("userId") as? String).orEmpty(),
        title = rawTitle.ifEmpty { "Untitled Prompt" },
        category = rawCategory,
        promptText = rawPrompt,
        versionNotes = rawVersion,
        rating = rawRating,
        lastOutput = rawOutput,
        lastLatencyMs = rawLatency,
        updatedAt = rawUpdatedAt,
    )
}

sealed interface PromptLibraryState {
    data object Loading : PromptLibraryState
    data class Success(val prompts: List<PromptItem>) : PromptLibraryState
    data class Error(val message: String) : PromptLibraryState
}

sealed interface EvalRunState {
    data object Idle : EvalRunState
    data object Loading : EvalRunState
    data class Streaming(val text: String, val elapsedMs: Int) : EvalRunState
    data class Success(val text: String, val latencyMs: Int, val modelUsed: String) : EvalRunState
    data class Error(val message: String, val isOffline: Boolean = false) : EvalRunState
}

data class EvalCompletion(
    val text: String,
    val latencyMs: Int,
    val modelUsed: String,
)
