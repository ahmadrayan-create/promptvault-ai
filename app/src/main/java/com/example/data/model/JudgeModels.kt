package com.example.data.model

/**
 * Short evaluation verdict assigned independently by the AI Judge.
 * Stored separately from the human-authored [PromptItem.rating].
 */
enum class JudgeVerdict(val label: String) {
    Pass("Pass"),
    NeedsWork("Needs Work"),
    Fail("Fail");

    companion object {
        fun fromRaw(raw: String?, score: Double? = null): JudgeVerdict {
            val normalized = raw?.trim()?.lowercase().orEmpty()
            return when {
                normalized == "pass" || normalized == "strong" || normalized == "good" -> Pass
                normalized == "needs work" || normalized == "needs_work" || normalized == "partial" || normalized == "revise" -> NeedsWork
                normalized == "fail" || normalized == "poor" || normalized == "weak" -> Fail
                score != null && score >= 4.0 -> Pass
                score != null && score >= 2.5 -> NeedsWork
                score != null -> Fail
                else -> NeedsWork
            }
        }
    }
}

data class JudgeEvaluation(
    val score: Double,
    val verdict: String,
    val critique: List<String>,
    val latencyMs: Int,
    val modelUsed: String,
)

data class EnhancementDraft(
    val revisedPromptText: String,
    val suggestedVersionNotes: String,
    val addressedFindings: List<String>,
    val latencyMs: Int,
    val modelUsed: String,
)

/**
 * Passed to `PromptFormScreen` so critique-driven enhancements always open as a
 * **Save as New Version** draft instead of overwriting the original prompt in place.
 */
data class PromptEnhancementPrefill(
    val sourcePrompt: PromptItem,
    val revisedPromptText: String,
    val suggestedVersionNotes: String,
    val addressedFindings: List<String>,
    val originalCritique: List<String>,
)

sealed interface JudgeRunState {
    data object Idle : JudgeRunState
    data object Running : JudgeRunState
    data class Success(val evaluation: JudgeEvaluation) : JudgeRunState
    data class Error(
        val message: String,
        val isOffline: Boolean = false,
        val category: EvalErrorCategory = if (isOffline) EvalErrorCategory.OFFLINE else EvalErrorCategory.UNKNOWN,
        val canRetry: Boolean = false,
        val requiresReauth: Boolean = false,
    ) : JudgeRunState
}

/**
 * Pure, dependency-free JSON reader/writer so AI Judge & Enhancer parsing and Room
 * `judgeCritiqueJson` serialization work identically on Android and plain JVM unit tests.
 */
object MinimalJsonCodec {
    fun encodeStringList(items: List<String>): String = buildString {
        append('[')
        items.forEachIndexed { idx, item ->
            if (idx > 0) append(',')
            append('"')
            append(escapeJson(item))
            append('"')
        }
        append(']')
    }

    fun decodeStringList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        val parsed = runCatching { Parser(raw).parseValue() }.getOrNull() ?: return emptyList()
        return (parsed as? List<*>)
            ?.mapNotNull { (it as? String)?.trim()?.takeIf(String::isNotEmpty) }
            .orEmpty()
    }

    fun parseObjectOrNull(raw: String?): Map<String, Any?>? {
        if (raw.isNullOrBlank()) return null
        val candidate = extractFirstJsonObject(raw) ?: return null
        return runCatching { Parser(candidate).parseValue() as? Map<*, *> }
            .getOrNull()
            ?.entries
            ?.mapNotNull { (k, v) -> if (k is String) k to v else null }
            ?.toMap()
    }

    private fun extractFirstJsonObject(raw: String): String? {
        val trimmed = raw.trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return trimmed.substring(start, end + 1)
    }

    private fun escapeJson(value: String): String = buildString(value.length) {
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(ch)
            }
        }
    }

    private class Parser(private val src: String) {
        private var pos = 0

        fun parseValue(): Any? {
            skipWhitespace()
            if (pos >= src.length) error("Unexpected EOF")
            return when (val ch = src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> parseLiteral("true", true)
                'f' -> parseLiteral("false", false)
                'n' -> parseLiteral("null", null)
                '-', in '0'..'9' -> parseNumber()
                else -> error("Unexpected char: $ch")
            }
        }

        private fun parseObject(): Map<String, Any?> {
            expect('{')
            val map = linkedMapOf<String, Any?>()
            skipWhitespace()
            if (peek() == '}') {
                pos += 1
                return map
            }
            while (true) {
                skipWhitespace()
                val key = parseString()
                skipWhitespace()
                expect(':')
                val value = parseValue()
                map[key] = value
                skipWhitespace()
                when (peek()) {
                    ',' -> pos += 1
                    '}' -> {
                        pos += 1
                        return map
                    }
                    else -> error("Expected , or } in object")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            expect('[')
            val list = mutableListOf<Any?>()
            skipWhitespace()
            if (peek() == ']') {
                pos += 1
                return list
            }
            while (true) {
                list.add(parseValue())
                skipWhitespace()
                when (peek()) {
                    ',' -> pos += 1
                    ']' -> {
                        pos += 1
                        return list
                    }
                    else -> error("Expected , or ] in array")
                }
            }
        }

        private fun parseString(): String {
            expect('"')
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= src.length) error("Unterminated escape")
                        when (val esc = src[pos++]) {
                            '"', '\\', '/' -> sb.append(esc)
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > src.length) error("Short unicode escape")
                                val hex = src.substring(pos, pos + 4)
                                pos += 4
                                sb.append(hex.toInt(16).toChar())
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            error("Unterminated string")
        }

        private fun parseNumber(): Number {
            val start = pos
            if (peek() == '-') pos += 1
            while (pos < src.length && src[pos].isDigit()) pos += 1
            if (pos < src.length && src[pos] == '.') {
                pos += 1
                while (pos < src.length && src[pos].isDigit()) pos += 1
            }
            if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
                pos += 1
                if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) pos += 1
                while (pos < src.length && src[pos].isDigit()) pos += 1
            }
            val token = src.substring(start, pos)
            return token.toDoubleOrNull() ?: error("Invalid number: $token")
        }

        private fun parseLiteral(literal: String, value: Any?): Any? {
            if (!src.startsWith(literal, pos)) error("Expected $literal")
            pos += literal.length
            return value
        }

        private fun skipWhitespace() {
            while (pos < src.length && src[pos].isWhitespace()) pos += 1
        }

        private fun expect(expected: Char) {
            if (pos >= src.length || src[pos] != expected) error("Expected $expected")
            pos += 1
        }

        private fun peek(): Char? = if (pos < src.length) src[pos] else null
    }
}

/**
 * Pure policy helpers for AI Judge rubric evaluation and critique-driven enhancement.
 * Keeps prompts, JSON parsing, clamping, and safe fallbacks fully JVM-testable.
 */
object AiJudgePolicy {
    const val MAX_CRITIQUE_ITEMS = 6
    const val MAX_CRITIQUE_ITEM_LEN = 240
    const val MAX_MODEL_NAME_LEN = 100

    fun sanitizeCritique(rawItems: List<*>?): List<String> = rawItems
        ?.mapNotNull { item ->
            (item as? String)
                ?.trim()
                ?.replace(Regex("\\s+"), " ")
                ?.take(MAX_CRITIQUE_ITEM_LEN)
                ?.takeIf { it.isNotEmpty() }
        }
        ?.distinct()
        ?.take(MAX_CRITIQUE_ITEMS)
        .orEmpty()

    fun buildJudgeRubricPayload(
        promptText: String,
        testInput: String,
        modelOutput: String,
    ): String {
        val cleanPrompt = promptText.trim()
        val cleanOutput = modelOutput.trim()
        require(cleanPrompt.isNotEmpty()) { "Prompt body cannot be empty." }
        require(cleanOutput.isNotEmpty()) { "Run the prompt first before rating with AI Judge." }
        val cleanInput = testInput.trim()

        return buildString {
            appendLine("You are an impartial LLM evaluation judge.")
            appendLine("Evaluate how well the model output satisfies the prompt template and test input.")
            appendLine("Score strictly from 1.0 to 5.0 in 0.5 increments (1.0=critical failure, 3.0=partial/needs work, 5.0=excellent).")
            appendLine("Set verdict to exactly one of: Pass, Needs Work, Fail.")
            appendLine("Return 1 to 5 concise, actionable findings describing concrete weaknesses (missing format constraints, ambiguity, hallucination risk, edge-case gaps). Do NOT rewrite the prompt.")
            appendLine()
            appendLine("PROMPT TEMPLATE:")
            appendLine(cleanPrompt.take(PromptItem.MAX_PROMPT_LEN))
            if (cleanInput.isNotEmpty()) {
                appendLine()
                appendLine("TEST INPUT:")
                appendLine(cleanInput.take(4_000))
            }
            appendLine()
            appendLine("MODEL OUTPUT:")
            appendLine(cleanOutput.take(8_000))
        }
    }

    fun buildEnhancementPayload(
        promptText: String,
        latestOutput: String?,
        judgeCritique: List<String>,
    ): String {
        val cleanPrompt = promptText.trim()
        val cleanFindings = sanitizeCritique(judgeCritique)
        require(cleanPrompt.isNotEmpty()) { "Prompt body cannot be empty." }
        require(cleanFindings.isNotEmpty()) { "At least one critique finding is required to enhance." }

        return buildString {
            appendLine("You are a senior prompt engineer.")
            appendLine("Rewrite the prompt template so it directly resolves every critical finding below while preserving the original intent.")
            appendLine("Return JSON with:")
            appendLine("- revisedPromptText: complete, ready-to-use revised prompt template")
            appendLine("- suggestedVersionNotes: short revision tag under 120 chars summarizing the fix")
            appendLine("- addressedFindings: concise list mapping each critique point to how it was fixed")
            appendLine()
            appendLine("ORIGINAL PROMPT TEMPLATE:")
            appendLine(cleanPrompt.take(PromptItem.MAX_PROMPT_LEN))
            if (!latestOutput.isNullOrBlank()) {
                appendLine()
                appendLine("LATEST MODEL OUTPUT:")
                appendLine(latestOutput.trim().take(6_000))
            }
            appendLine()
            appendLine("CRITICAL FINDINGS TO FIX:")
            cleanFindings.forEachIndexed { idx, finding ->
                appendLine("${idx + 1}. $finding")
            }
        }
    }

    /**
     * Parses structured AI Judge JSON strictly, with safe clamping and non-crashing fallback
     * if the model ever returns malformed or incomplete text.
     */
    fun parseJudgeResponse(
        rawText: String?,
        latencyMs: Int,
        modelUsed: String,
    ): JudgeEvaluation {
        val safeLatency = latencyMs.coerceIn(0, PromptItem.MAX_LATENCY_MS)
        val safeModel = modelUsed.trim().take(MAX_MODEL_NAME_LEN)
        val obj = MinimalJsonCodec.parseObjectOrNull(rawText)

        if (obj != null) {
            val scoreRaw = when (val s = obj["score"]) {
                is Number -> s.toDouble()
                is String -> s.trim().toDoubleOrNull()
                else -> null
            }
            val score = PromptItem.clampRatingToHalfStep(scoreRaw ?: PromptItem.DEFAULT_RATING)
            val verdictRaw = obj["verdict"] as? String
            val verdict = JudgeVerdict.fromRaw(verdictRaw, score).label
            val findings = sanitizeCritique(obj["findings"] as? List<*>)
                .ifEmpty {
                    listOf("Output parsed without detailed findings; review constraints manually.")
                }
            return JudgeEvaluation(
                score = score,
                verdict = verdict,
                critique = findings,
                latencyMs = safeLatency,
                modelUsed = safeModel,
            )
        }

        // Safe fallback for malformed JSON so the UI never crashes.
        val extractedScore = rawText?.let {
            Regex("([1-5](?:\\.[05])?)\\s*/\\s*5|score[\"']?\\s*[:=]\\s*([0-9]+(?:\\.[0-9]+)?)", RegexOption.IGNORE_CASE)
                .find(it)
                ?.let { m -> m.groupValues[1].ifEmpty { m.groupValues[2] }.toDoubleOrNull() }
        }
        val fallbackScore = PromptItem.clampRatingToHalfStep(extractedScore ?: PromptItem.DEFAULT_RATING)
        val fallbackVerdict = JudgeVerdict.fromRaw(rawText, fallbackScore).label
        val fallbackSnippet = rawText
            ?.trim()
            ?.replace(Regex("\\s+"), " ")
            ?.take(MAX_CRITIQUE_ITEM_LEN)
            ?.takeIf { it.isNotEmpty() }
            ?: "Judge returned an unreadable format; try running again."
        return JudgeEvaluation(
            score = fallbackScore,
            verdict = fallbackVerdict,
            critique = listOf(fallbackSnippet),
            latencyMs = safeLatency,
            modelUsed = safeModel,
        )
    }

    /**
     * Parses structured enhancement JSON safely without crashing on malformed responses.
     */
    fun parseEnhancementResponse(
        rawText: String?,
        originalPromptText: String,
        originalCritique: List<String>,
        latencyMs: Int,
        modelUsed: String,
    ): EnhancementDraft {
        val safeLatency = latencyMs.coerceIn(0, PromptItem.MAX_LATENCY_MS)
        val safeModel = modelUsed.trim().take(MAX_MODEL_NAME_LEN)
        val obj = MinimalJsonCodec.parseObjectOrNull(rawText)

        if (obj != null) {
            val revised = (obj["revisedPromptText"] as? String)?.trim().orEmpty()
                .ifEmpty { originalPromptText.trim() }
                .take(PromptItem.MAX_PROMPT_LEN)
            val notes = (obj["suggestedVersionNotes"] as? String)?.trim().orEmpty()
                .ifEmpty { "AI-enhanced from ${originalCritique.size} judge finding(s)" }
                .take(PromptItem.MAX_VERSION_NOTES_LEN)
            val addressed = sanitizeCritique(obj["addressedFindings"] as? List<*>)
                .ifEmpty { sanitizeCritique(originalCritique) }
            return EnhancementDraft(
                revisedPromptText = revised,
                suggestedVersionNotes = notes,
                addressedFindings = addressed,
                latencyMs = safeLatency,
                modelUsed = safeModel,
            )
        }

        // Safe fallback when JSON parsing fails: preserve raw revised text if usable.
        val fallbackText = rawText?.trim().orEmpty()
            .ifEmpty { originalPromptText.trim() }
            .take(PromptItem.MAX_PROMPT_LEN)
        return EnhancementDraft(
            revisedPromptText = fallbackText,
            suggestedVersionNotes = "Draft enhanced from critique — review before saving",
            addressedFindings = sanitizeCritique(originalCritique),
            latencyMs = safeLatency,
            modelUsed = safeModel,
        )
    }

    /**
     * Derives a non-colliding new-version title guaranteed to stay within 3..80 chars.
     */
    fun suggestNextVersionTitle(originalTitle: String): String {
        val trimmed = originalTitle.trim().ifEmpty { "Enhanced Prompt" }
        val versionRegex = Regex("\\s+v(\\d+)$", RegexOption.IGNORE_CASE)
        val match = versionRegex.find(trimmed)
        val candidate = if (match != null) {
            val nextNum = (match.groupValues[1].toIntOrNull() ?: 1) + 1
            trimmed.substring(0, match.range.first) + " v$nextNum"
        } else {
            val suffix = " v2"
            trimmed.take((PromptItem.MAX_TITLE_LEN - suffix.length).coerceAtLeast(1)).trimEnd() + suffix
        }
        return candidate.trim().take(PromptItem.MAX_TITLE_LEN)
    }
}
