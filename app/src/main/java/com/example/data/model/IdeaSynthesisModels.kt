package com.example.data.model

/**
 * Optional target-persona chips offered inside the collapsible "Draft from Idea" card.
 */
enum class SynthesisPersona(val label: String, val instruction: String) {
    SeniorEngineer("Senior Engineer", "a pragmatic senior software engineer"),
    SystemArchitect("System Architect", "a careful distributed systems architect"),
    ProductWriter("Product Writer", "a crisp, audience-focused product copywriter"),
    Analyst("Research Analyst", "a methodical, evidence-driven technical analyst"),
}

/**
 * Optional output-format chips offered inside the collapsible "Draft from Idea" card.
 */
enum class SynthesisOutputFormat(val label: String, val instruction: String) {
    StructuredJson("JSON Schema", "strict valid JSON with explicit keys and no markdown code fences"),
    BulletSummary("Bullet List", "concise numbered or bulleted takeaways with short rationales"),
    MarkdownGuide("Markdown Guide", "structured Markdown sections with concise headings"),
    StepByStep("Step-by-Step", "ordered, verifiable step-by-step instructions"),
}

/**
 * Structured output returned by the Idea-to-Prompt Synthesizer (either live Gemini JSON
 * or the deterministic local fallback builder). Always loaded as an editable draft.
 */
data class SynthesizedPromptDraft(
    val suggestedTitle: String,
    val suggestedCategory: PromptCategory,
    val suggestedPromptText: String,
    val suggestedVersionNotes: String,
    val detectedVariables: List<String>,
    val assumptions: List<String>,
    val completenessHints: List<String>,
    val sourceModel: String,
    val isLocalFallback: Boolean,
)

/**
 * Pure, dependency-free policy helpers for the Idea-to-Prompt Synthesizer:
 * - Strict JSON parsing with safe title clamping (`3..80`) and enum normalization
 * - `{{placeholder}}` extraction and completeness hint checks
 * - Deterministic local/offline fallback template builder
 */
object IdeaSynthesisPolicy {
    const val MAX_IDEA_LEN = 2_000
    const val MAX_VARIABLES = 12
    const val MAX_ASSUMPTIONS = 5
    const val LOCAL_FALLBACK_MODEL = "local-deterministic"
    private const val DEFAULT_SYNTH_NOTES = "v1.0 · synthesized from idea"

    private val PLACEHOLDER_REGEX = Regex("\\{\\{\\s*([a-zA-Z0-9_.\\-]+)\\s*\\}\\}")
    private val FORMAT_KEYWORDS = listOf(
        "json", "markdown", "bullet", "table", "csv", "yaml",
        "format", "output only", "return only", "numbered list", "step-by-step",
        "heading", "schema", "plain text", "one sentence",
    )
    private val EDGE_CASE_KEYWORDS = listOf(
        "empty", "blank", "missing", "invalid", "error", "unknown",
        "fallback", "edge case", "edge-case", "ambiguous", "insufficient",
        "if no ", "if none", "never fabricate", "do not invent", "unsure", "cannot",
    )
    private val MARKETING_KEYWORDS = listOf(
        "campaign", "copy", "launch", "email", "headline", "tagline", "landing page",
        "social", "ad ", "ads", "marketing", "brand", "newsletter", "announcement",
    )
    private val SYSTEM_KEYWORDS = listOf(
        "you are", "system prompt", "policy", "rubric", "guardrail", "moderator",
        "assistant", "persona", "classifier", "evaluator", "json only", "never reveal",
    )

    /**
     * Extracts unique `{{variable}}` names preserving order of first appearance.
     */
    fun extractVariables(text: String): List<String> =
        PLACEHOLDER_REGEX.findAll(text)
            .map { it.groupValues[1].trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(MAX_VARIABLES)
            .toList()

    /**
     * Returns non-blocking hints when a prompt template omits format or edge-case constraints.
     */
    fun analyzeCompleteness(promptText: String): List<String> {
        val lower = promptText.trim().lowercase()
        if (lower.isEmpty()) return emptyList()
        val hints = mutableListOf<String>()
        if (FORMAT_KEYWORDS.none { it in lower }) {
            hints.add("No explicit output format specified (e.g., JSON, bullets, or word limit).")
        }
        if (EDGE_CASE_KEYWORDS.none { it in lower }) {
            hints.add("Consider adding edge-case guidance (e.g., empty, invalid, or missing input).")
        }
        return hints
    }

    fun buildSynthesisPayload(
        rawIdea: String,
        persona: SynthesisPersona?,
        outputFormat: SynthesisOutputFormat?,
    ): String {
        val cleanIdea = rawIdea.trim()
        require(cleanIdea.isNotEmpty()) { "Enter a rough idea first." }

        return buildString {
            appendLine("You are a senior prompt engineer creating a reusable prompt template.")
            appendLine("Turn the rough idea below into a clean, vault-ready prompt template.")
            appendLine("Preserve any existing {{placeholder}} tokens and introduce clear {{variable}} placeholders for dynamic inputs where helpful.")
            appendLine("Return strict JSON matching the schema:")
            appendLine("- suggestedTitle: concise title strictly 3 to 80 characters")
            appendLine("- suggestedCategory: exactly one of Coding, System, Marketing")
            appendLine("- suggestedPromptText: complete instruction template with explicit role, output format, and edge-case rules")
            appendLine("- suggestedVersionNotes: short tag (e.g., \"v1.0 · synthesized from idea\")")
            appendLine("- detectedVariables: list of placeholder names without braces")
            appendLine("- assumptions: 1 to 4 brief notes describing ambiguities you resolved")
            if (persona != null) {
                appendLine()
                appendLine("TARGET PERSONA: ${persona.label} (${persona.instruction})")
            }
            if (outputFormat != null) {
                appendLine("PREFERRED OUTPUT FORMAT: ${outputFormat.label} (${outputFormat.instruction})")
            }
            appendLine()
            appendLine("RAW IDEA:")
            appendLine(cleanIdea.take(MAX_IDEA_LEN))
        }
    }

    /**
     * Parses structured Gemini synthesis JSON with safe clamping and enum normalization.
     * Falls back cleanly to [buildDeterministicFallback] if JSON is malformed or missing body text.
     */
    fun parseSynthesisResponse(
        rawText: String?,
        rawIdea: String,
        persona: SynthesisPersona?,
        outputFormat: SynthesisOutputFormat?,
        modelUsed: String,
    ): SynthesizedPromptDraft {
        val obj = MinimalJsonCodec.parseObjectOrNull(rawText)
            ?: return buildDeterministicFallback(rawIdea, persona, outputFormat)

        val promptBody = (obj["suggestedPromptText"] as? String)
            ?.trim()
            ?.take(PromptItem.MAX_PROMPT_LEN)
            .orEmpty()
        if (promptBody.isEmpty()) {
            return buildDeterministicFallback(rawIdea, persona, outputFormat)
        }

        val rawTitle = (obj["suggestedTitle"] as? String)?.trim().orEmpty()
        val safeTitle = clampTitle(rawTitle, rawIdea)
        val safeCategory = PromptCategory.fromRaw(obj["suggestedCategory"] as? String)
        val notes = (obj["suggestedVersionNotes"] as? String)
            ?.trim()
            ?.take(PromptItem.MAX_VERSION_NOTES_LEN)
            ?.takeIf { it.isNotEmpty() }
            ?: DEFAULT_SYNTH_NOTES

        val jsonVars = (obj["detectedVariables"] as? List<*>)
            ?.mapNotNull { item ->
                (item as? String)
                    ?.trim()
                    ?.removePrefix("{{")
                    ?.removeSuffix("}}")
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
            }
            .orEmpty()
        val mergedVars = (extractVariables(promptBody) + extractVariables(rawIdea) + jsonVars)
            .distinct()
            .take(MAX_VARIABLES)

        val assumptions = (obj["assumptions"] as? List<*>)
            ?.mapNotNull { item ->
                (item as? String)
                    ?.trim()
                    ?.replace(Regex("\\s+"), " ")
                    ?.take(200)
                    ?.takeIf { it.isNotEmpty() }
            }
            ?.distinct()
            ?.take(MAX_ASSUMPTIONS)
            .orEmpty()

        return SynthesizedPromptDraft(
            suggestedTitle = safeTitle,
            suggestedCategory = safeCategory,
            suggestedPromptText = promptBody,
            suggestedVersionNotes = notes,
            detectedVariables = mergedVars,
            assumptions = assumptions,
            completenessHints = analyzeCompleteness(promptBody),
            sourceModel = modelUsed.trim().take(AiJudgePolicy.MAX_MODEL_NAME_LEN),
            isLocalFallback = false,
        )
    }

    /**
     * Deterministic offline/fallback synthesizer used when no live AI service is available
     * (e.g., Guest Mode local drafting) or when the model returns unreadable JSON.
     */
    fun buildDeterministicFallback(
        rawIdea: String,
        persona: SynthesisPersona? = null,
        outputFormat: SynthesisOutputFormat? = null,
    ): SynthesizedPromptDraft {
        val cleanIdea = rawIdea.trim()
        val safeIdea = cleanIdea.ifEmpty { "Summarize the provided {{input}} clearly." }
        val extractedVars = extractVariables(safeIdea)
        val effectiveVars = extractedVars.ifEmpty { listOf("input") }
        val category = inferCategory(safeIdea, persona)
        val roleLine = persona?.instruction ?: when (category) {
            PromptCategory.Coding -> "a senior software engineer focused on correctness and maintainability"
            PromptCategory.System -> "a precise, policy-compliant AI assistant"
            PromptCategory.Marketing -> "a clear, concise product copywriter"
        }
        val formatLine = outputFormat?.instruction
            ?: "concise structured bullet points with clear headings"

        val template = buildString {
            appendLine("Role: You are $roleLine.")
            appendLine()
            appendLine("Task:")
            appendLine(safeIdea)
            appendLine()
            appendLine("Inputs:")
            effectiveVars.forEach { token ->
                appendLine("- $token: {{$token}}")
            }
            appendLine()
            appendLine("Output Format:")
            appendLine("Return $formatLine.")
            appendLine()
            appendLine("Constraints & Edge Cases:")
            appendLine("- If required input is empty, missing, or ambiguous, state what is missing instead of inventing facts.")
            appendLine("- Keep the response concise and directly actionable.")
        }.trim().take(PromptItem.MAX_PROMPT_LEN)

        val assumptions = buildList {
            if (persona == null) add("Defaulted target persona based on detected category (${category.label}).")
            if (outputFormat == null) add("Added a concise bulleted output format — adjust as needed.")
            if (extractedVars.isEmpty()) add("Added a generic {{input}} placeholder for dynamic test text.")
            add("Generated locally without calling Gemini; review wording before saving.")
        }.take(MAX_ASSUMPTIONS)

        return SynthesizedPromptDraft(
            suggestedTitle = clampTitle("", safeIdea),
            suggestedCategory = category,
            suggestedPromptText = template,
            suggestedVersionNotes = "v1.0 · local draft from idea",
            detectedVariables = effectiveVars,
            assumptions = assumptions,
            completenessHints = analyzeCompleteness(template),
            sourceModel = LOCAL_FALLBACK_MODEL,
            isLocalFallback = true,
        )
    }

    fun clampTitle(candidate: String, rawIdea: String): String {
        val base = candidate.trim().ifEmpty {
            rawIdea.trim()
                .replace(PLACEHOLDER_REGEX) { it.groupValues[1] }
                .replace(Regex("\\s+"), " ")
                .split(Regex("[.!?\\n]"))
                .firstOrNull()
                .orEmpty()
                .trim()
                .take(48)
        }
        val cleaned = base.replace(Regex("\\s+"), " ").trim()
        return when {
            cleaned.length >= PromptItem.MIN_TITLE_LEN -> cleaned.take(PromptItem.MAX_TITLE_LEN).trimEnd()
            else -> "Synthesized Prompt"
        }
    }

    private fun inferCategory(rawIdea: String, persona: SynthesisPersona?): PromptCategory {
        if (persona == SynthesisPersona.ProductWriter) return PromptCategory.Marketing
        if (persona == SynthesisPersona.SystemArchitect) return PromptCategory.System
        val lower = rawIdea.lowercase()
        return when {
            MARKETING_KEYWORDS.any { it in lower } -> PromptCategory.Marketing
            SYSTEM_KEYWORDS.any { it in lower } -> PromptCategory.System
            else -> PromptCategory.Coding
        }
    }
}
