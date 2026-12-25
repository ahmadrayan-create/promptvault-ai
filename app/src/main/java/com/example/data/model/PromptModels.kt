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
        fun fromRawExact(raw: String?): PromptCategory? {
            if (raw.isNullOrBlank()) return null
            return entries.firstOrNull { it.label.equals(raw.trim(), ignoreCase = true) }
        }

        fun fromRaw(raw: String?): PromptCategory = fromRawExact(raw) ?: Coding
    }
}

enum class LibraryFilter(val label: String) {
    All("All"),
    Coding("Coding"),
    System("System"),
    Marketing("Marketing"),
    Uncategorized("Uncategorized");

    fun matches(category: PromptCategory): Boolean = when (this) {
        All -> true
        Coding -> category == PromptCategory.Coding
        System -> category == PromptCategory.System
        Marketing -> category == PromptCategory.Marketing
        Uncategorized -> false
    }

    fun matches(item: PromptItem): Boolean = when (this) {
        All -> true
        Coding -> !item.isUncategorized && item.resolvedCategory() == PromptCategory.Coding
        System -> !item.isUncategorized && item.resolvedCategory() == PromptCategory.System
        Marketing -> !item.isUncategorized && item.resolvedCategory() == PromptCategory.Marketing
        Uncategorized -> item.isUncategorized
    }
}

class PromptNotFoundException(
    override val message: String = "This prompt no longer exists",
) : Exception(message)

enum class EvalErrorCategory {
    OFFLINE,
    AUTH_OR_APP_CHECK,
    TRANSIENT_QUOTA_OR_SERVER,
    TIMEOUT,
    BAD_REQUEST,
    UNKNOWN,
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
    val originalCategory: String? = null,
    // Separate AI Judge evaluation fields — NEVER overwrite human-authored `rating`.
    val judgeScore: Double? = null,
    val judgeVerdict: String? = null,
    val judgeCritique: List<String> = emptyList(),
    val judgeLatencyMs: Int? = null,
    val judgeModel: String? = null,
) {
    val isUncategorized: Boolean
        get() = !originalCategory.isNullOrBlank() && PromptCategory.fromRawExact(originalCategory) == null

    fun resolvedCategory(): PromptCategory = PromptCategory.fromRaw(category)

    fun displayCategoryLabel(): String =
        if (isUncategorized) LibraryFilter.Uncategorized.label else resolvedCategory().label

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

data class PromptFormValidationResult(
    val titleError: String? = null,
    val promptError: String? = null,
    val cleanTitle: String = "",
    val cleanPrompt: String = "",
) {
    val isValid: Boolean get() = titleError == null && promptError == null
}

object PromptFormValidator {
    fun validate(title: String, promptText: String): PromptFormValidationResult {
        val cleanTitle = title.trim()
        val cleanPrompt = promptText.trim()
        val titleError = when {
            cleanTitle.isEmpty() -> "Title is required."
            cleanTitle.length < PromptItem.MIN_TITLE_LEN ->
                "Title must be at least ${PromptItem.MIN_TITLE_LEN} characters."
            cleanTitle.length > PromptItem.MAX_TITLE_LEN ->
                "Title must be at most ${PromptItem.MAX_TITLE_LEN} characters."
            else -> null
        }
        val promptError = if (cleanPrompt.isEmpty()) "Prompt body cannot be empty." else null
        return PromptFormValidationResult(
            titleError = titleError,
            promptError = promptError,
            cleanTitle = cleanTitle,
            cleanPrompt = cleanPrompt,
        )
    }
}

/**
 * Pure map-to-domain deserialization tolerant to missing, null, or type-drifted optional fields.
 * Preserves out-of-enum category values in [PromptItem.originalCategory] so they route to the
 * visible "Uncategorized" bucket instead of being hidden.
 */
fun mapRawPromptFields(
    id: String,
    fields: Map<String, Any?>,
    updatedAt: Timestamp? = null,
): PromptItem {
    val rawTitle = (fields["title"] as? String)?.trim().orEmpty()
    val rawCategoryStr = (fields["category"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
    val rawCategory = PromptCategory.fromRaw(rawCategoryStr).label
    val rawPrompt = (fields["promptText"] as? String)?.trim().orEmpty()
    val rawVersion = (fields["versionNotes"] as? String)?.trim().orEmpty()
    val rawRating = when (val value = fields["rating"]) {
        is Number -> PromptItem.clampRatingToHalfStep(value.toDouble())
        is String -> PromptItem.clampRatingToHalfStep(value.toDoubleOrNull() ?: PromptItem.DEFAULT_RATING)
        else -> PromptItem.DEFAULT_RATING
    }
    val rawOutput = fields["lastOutput"] as? String
    val rawLatency = (fields["lastLatencyMs"] as? Number)?.toInt()?.takeIf { it >= 0 }
    val rawJudgeScore = when (val value = fields["judgeScore"]) {
        is Number -> PromptItem.clampRatingToHalfStep(value.toDouble())
        is String -> value.toDoubleOrNull()?.let { PromptItem.clampRatingToHalfStep(it) }
        else -> null
    }
    val rawJudgeVerdict = (fields["judgeVerdict"] as? String)
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?.let { JudgeVerdict.fromRaw(it, rawJudgeScore).label }
    val rawJudgeCritique = AiJudgePolicy.sanitizeCritique(fields["judgeCritique"] as? List<*>)
    val rawJudgeLatency = (fields["judgeLatencyMs"] as? Number)?.toInt()?.takeIf { it >= 0 }
    val rawJudgeModel = (fields["judgeModel"] as? String)
        ?.trim()
        ?.take(AiJudgePolicy.MAX_MODEL_NAME_LEN)
        ?.takeIf { it.isNotEmpty() }

    return PromptItem(
        id = id,
        userId = (fields["userId"] as? String).orEmpty(),
        title = rawTitle.ifEmpty { "Untitled Prompt" },
        category = rawCategory,
        promptText = rawPrompt,
        versionNotes = rawVersion,
        rating = rawRating,
        lastOutput = rawOutput,
        lastLatencyMs = rawLatency,
        updatedAt = updatedAt,
        originalCategory = rawCategoryStr,
        judgeScore = rawJudgeScore,
        judgeVerdict = rawJudgeVerdict,
        judgeCritique = rawJudgeCritique,
        judgeLatencyMs = rawJudgeLatency,
        judgeModel = rawJudgeModel,
    )
}

/**
 * Defensive Firestore DocumentSnapshot deserialization delegating to [mapRawPromptFields].
 */
fun DocumentSnapshot.toPromptItemSafe(): PromptItem = mapRawPromptFields(
    id = id,
    fields = data ?: emptyMap(),
    updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
)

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
    data class Error(
        val message: String,
        val isOffline: Boolean = false,
        val category: EvalErrorCategory = if (isOffline) EvalErrorCategory.OFFLINE else EvalErrorCategory.UNKNOWN,
        val canRetry: Boolean = false,
        val requiresReauth: Boolean = false,
    ) : EvalRunState
}

data class EvalCompletion(
    val text: String,
    val latencyMs: Int,
    val modelUsed: String,
)
