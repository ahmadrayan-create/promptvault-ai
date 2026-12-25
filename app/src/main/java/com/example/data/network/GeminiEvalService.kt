package com.example.data.network

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.example.BuildConfig
import com.example.data.model.AiJudgePolicy
import com.example.data.model.EnhancementDraft
import com.example.data.model.EvalCompletion
import com.example.data.model.EvalErrorCategory
import com.example.data.model.IdeaSynthesisPolicy
import com.example.data.model.JudgeEvaluation
import com.example.data.model.SynthesisOutputFormat
import com.example.data.model.SynthesisPersona
import com.example.data.model.SynthesizedPromptDraft
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.net.UnknownHostException
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference

private const val TAG = "GeminiEvalService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
const val PRIMARY_TIMEOUT_MS = 25_000L
const val HARD_CEILING_TIMEOUT_MS = 30_000L
private const val TRANSIENT_BACKOFF_MS = 600L

const val TIMEOUT_ERROR_MESSAGE = "Request timed out — model may be under load"
const val OFFLINE_ERROR_MESSAGE = "You're offline"

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|500|502|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class GeminiEvalException(
    override val message: String,
    val isOffline: Boolean = false,
    val category: EvalErrorCategory = if (isOffline) EvalErrorCategory.OFFLINE else EvalErrorCategory.UNKNOWN,
    val canRetry: Boolean = false,
    val requiresReauth: Boolean = false,
) : Exception(message)

/**
 * Debug-only fault injection options for validating automatic primary -> fallback failover.
 * Always ignored in release builds (`BuildConfig.DEBUG == false`).
 */
enum class SimulatedPrimaryFault {
    NONE,
    HTTP_429,
    HTTP_503,
}

class SimulatedTransientFaultException(
    override val message: String,
) : Exception(message)

/**
 * Per-request idempotency guard ensuring rapid duplicate taps (e.g., 10x taps) and
 * rotation re-dispatches execute at most one in-flight evaluation request.
 */
class RequestCoalescer {
    private val activeToken = AtomicReference<String?>(null)

    fun tryAcquire(token: String = UUID.randomUUID().toString()): String? =
        if (activeToken.compareAndSet(null, token)) token else null

    fun release(token: String) {
        activeToken.compareAndSet(token, null)
    }

    fun isInFlight(): Boolean = activeToken.get() != null
}

/**
 * Pure, testable failover, timeout, and 3-way error classification policy for GeminiEvalService.
 */
object GeminiFailoverPolicy {
    fun resolveSimulatedFault(
        fault: SimulatedPrimaryFault,
        isDebugBuild: Boolean,
    ): Exception? {
        if (!isDebugBuild) return null
        return when (fault) {
            SimulatedPrimaryFault.NONE -> null
            SimulatedPrimaryFault.HTTP_429 -> SimulatedTransientFaultException("HTTP 429 Too Many Requests (simulated debug fault)")
            SimulatedPrimaryFault.HTTP_503 -> SimulatedTransientFaultException("HTTP 503 Service Unavailable (simulated debug fault)")
        }
    }

    fun buildPayload(promptText: String, testInput: String): String {
        val trimmedPrompt = promptText.trim()
        require(trimmedPrompt.isNotEmpty()) { "Prompt body cannot be empty." }
        return buildString {
            append(trimmedPrompt)
            val trimmedInput = testInput.trim()
            if (trimmedInput.isNotEmpty()) {
                append("\n\n---\nTest Input:\n")
                append(trimmedInput)
            }
        }
    }

    fun isTransientMessage(message: String?): Boolean {
        val msg = message.orEmpty().lowercase()
        if (msg.isEmpty()) return false
        if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) {
            return false
        }
        return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
            TRANSIENT_PHRASES.any { it in msg }
    }

    fun isTransientFailure(e: Exception): Boolean = when (e) {
        is RequestTimeoutException, is QuotaExceededException -> true
        is SimulatedTransientFaultException -> isTransientMessage(e.message)
        is ServerException -> isTransientMessage(e.message)
        else -> false
    }

    fun validateOutput(rawText: String?): String {
        if (rawText.isNullOrBlank()) {
            throw GeminiEvalException(
                message = "Model returned an empty response. Try refining your prompt.",
                category = EvalErrorCategory.UNKNOWN,
                canRetry = true,
            )
        }
        return rawText
    }

    fun mapToUserError(e: Exception): GeminiEvalException {
        if (e is TimeoutCancellationException || e is RequestTimeoutException) {
            return GeminiEvalException(
                message = TIMEOUT_ERROR_MESSAGE,
                isOffline = false,
                category = EvalErrorCategory.TIMEOUT,
                canRetry = true,
            )
        }

        val raw = e.message.orEmpty().lowercase()
        return when {
            e is UnknownHostException || e is IOException || "unable to resolve host" in raw || "network" in raw ->
                GeminiEvalException(
                    message = OFFLINE_ERROR_MESSAGE,
                    isOffline = true,
                    category = EvalErrorCategory.OFFLINE,
                    canRetry = true,
                )

            "app check" in raw ||
                Regex("\\b(?:401|403)\\b").containsMatchIn(raw) ||
                "unauthorized" in raw ||
                "permission denied" in raw ->
                GeminiEvalException(
                    message = "Session or App Check verification failed (401/403). Please sign in again.",
                    isOffline = false,
                    category = EvalErrorCategory.AUTH_OR_APP_CHECK,
                    canRetry = false,
                    requiresReauth = true,
                )

            e is QuotaExceededException ||
                Regex("\\b429\\b").containsMatchIn(raw) ||
                "quota" in raw ||
                "rate limit" in raw ||
                "too many requests" in raw ||
                "resource exhausted" in raw ||
                "resource_exhausted" in raw ->
                GeminiEvalException(
                    message = "Rate limit reached (429). Wait a moment and tap Retry.",
                    isOffline = false,
                    category = EvalErrorCategory.TRANSIENT_QUOTA_OR_SERVER,
                    canRetry = true,
                )

            Regex("\\b400\\b").containsMatchIn(raw) || "invalid argument" in raw ->
                GeminiEvalException(
                    message = "Request rejected (400). Check prompt wording and try again.",
                    isOffline = false,
                    category = EvalErrorCategory.BAD_REQUEST,
                    canRetry = false,
                )

            TRANSIENT_HTTP_REGEX.containsMatchIn(raw) ||
                "unavailable" in raw ||
                "overloaded" in raw ||
                "high demand" in raw ||
                "deadline exceeded" in raw ->
                GeminiEvalException(
                    message = "Gemini service is temporarily busy (5xx). Tap Retry shortly.",
                    isOffline = false,
                    category = EvalErrorCategory.TRANSIENT_QUOTA_OR_SERVER,
                    canRetry = true,
                )

            else ->
                GeminiEvalException(
                    message = "Evaluation failed. Please check connectivity and try again.",
                    isOffline = false,
                    category = EvalErrorCategory.UNKNOWN,
                    canRetry = true,
                )
        }
    }
}

/**
 * Evaluates prompts through Firebase AI Logic (zero API keys, App Check attested).
 * Uses gemini-4-hydrogen (ThinkingLevel.LOW, 25s primary timeout) with bounded failover
 * to gemini-3.5-flash-lite (ThinkingLevel.MINIMAL) inside a 30s hard ceiling.
 * Zero silent retries and zero failover on 401/403 auth/App Check errors.
 */
class GeminiEvalService(
    private val context: Context? = null,
    var debugSimulatedPrimaryFault: SimulatedPrimaryFault = SimulatedPrimaryFault.NONE,
) {
    private val primaryModel by lazy {
        createModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private val judgeResponseSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "score" to Schema.double(description = "Overall score from 1.0 to 5.0 in 0.5 increments"),
                "verdict" to Schema.enumeration(
                    values = listOf("Pass", "Needs Work", "Fail"),
                    description = "Short status verdict",
                ),
                "findings" to Schema.array(
                    items = Schema.string(description = "One concise actionable critique finding"),
                    description = "1 to 5 critical findings explaining concrete gaps",
                ),
            ),
        )
    }

    private val enhanceResponseSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "revisedPromptText" to Schema.string(description = "Complete revised prompt template addressing all findings without hardcoding ephemeral fixtures"),
                "suggestedVersionNotes" to Schema.string(description = "Short revision note summarizing the changes"),
                "addressedFindings" to Schema.array(
                    items = Schema.string(description = "Brief note showing how a finding was resolved"),
                    description = "List mapping critique points to applied fixes",
                ),
                "variableRenames" to Schema.array(
                    items = Schema.string(description = "Optional mapping like old_var -> new_var if any placeholder was renamed"),
                    description = "Empty when original {{variables}} are preserved verbatim",
                ),
            ),
        )
    }

    private val primaryJudgeModel by lazy {
        createStructuredModel(PRIMARY_MODEL, ThinkingLevel.LOW, judgeResponseSchema)
    }

    private val fallbackJudgeModel by lazy {
        createStructuredModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, judgeResponseSchema)
    }

    private val primaryEnhanceModel by lazy {
        createStructuredModel(PRIMARY_MODEL, ThinkingLevel.LOW, enhanceResponseSchema)
    }

    private val fallbackEnhanceModel by lazy {
        createStructuredModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, enhanceResponseSchema)
    }

    private val synthesisResponseSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "suggestedTitle" to Schema.string(description = "Concise prompt title strictly 3 to 80 characters"),
                "suggestedCategory" to Schema.enumeration(
                    values = listOf("Coding", "System", "Marketing"),
                    description = "Locked category enum value",
                ),
                "suggestedPromptText" to Schema.string(description = "Complete structured prompt template"),
                "suggestedVersionNotes" to Schema.string(description = "Short revision note such as v1.0 · synthesized from idea"),
                "detectedVariables" to Schema.array(
                    items = Schema.string(description = "Placeholder variable name without braces"),
                    description = "Dynamic {{placeholder}} variable names used in the template",
                ),
                "assumptions" to Schema.array(
                    items = Schema.string(description = "Short note on an ambiguity resolved"),
                    description = "Brief list of assumptions made while drafting",
                ),
            ),
        )
    }

    private val primarySynthesisModel by lazy {
        createStructuredModel(PRIMARY_MODEL, ThinkingLevel.LOW, synthesisResponseSchema)
    }

    private val fallbackSynthesisModel by lazy {
        createStructuredModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, synthesisResponseSchema)
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private fun createStructuredModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = 4096
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
    )

    private fun hasNetworkConnection(): Boolean {
        val appContext = context?.applicationContext ?: return true
        return ConnectivityMonitor.isCurrentlyOnline(appContext)
    }

    suspend fun runEvaluation(
        promptText: String,
        testInput: String,
        sessionGuard: () -> Boolean = { true },
        onChunk: (accumulatedText: String, elapsedMs: Int) -> Unit,
        onFallback: (fallbackModelName: String) -> Unit = {},
    ): EvalCompletion {
        val combinedPayload = GeminiFailoverPolicy.buildPayload(promptText, testInput)

        if (!hasNetworkConnection()) {
            throw GeminiEvalException(
                message = OFFLINE_ERROR_MESSAGE,
                isOffline = true,
                category = EvalErrorCategory.OFFLINE,
                canRetry = true,
            )
        }

        val overallStartMs = SystemClock.elapsedRealtime()

        return try {
            val (text, modelName) = withTimeout(HARD_CEILING_TIMEOUT_MS) {
                runWithFallback(
                    startMs = overallStartMs,
                    primaryBlock = {
                        val simulatedFault = GeminiFailoverPolicy.resolveSimulatedFault(
                            fault = debugSimulatedPrimaryFault,
                            isDebugBuild = BuildConfig.DEBUG,
                        )
                        if (simulatedFault != null) {
                            Log.w(TAG, "Injecting debug-only simulated primary fault: $debugSimulatedPrimaryFault")
                            throw simulatedFault
                        }
                        streamModel(
                            model = primaryModel,
                            modelName = PRIMARY_MODEL,
                            payload = combinedPayload,
                            startMs = overallStartMs,
                            sessionGuard = sessionGuard,
                            onChunk = onChunk,
                        )
                    },
                    fallbackBlock = {
                        streamModel(
                            model = fallbackModel,
                            modelName = FALLBACK_MODEL,
                            payload = combinedPayload,
                            startMs = overallStartMs,
                            sessionGuard = sessionGuard,
                            onChunk = onChunk,
                        )
                    },
                    onFallback = {
                        if (sessionGuard()) onFallback(FALLBACK_MODEL)
                    },
                )
            }
            if (!sessionGuard()) {
                throw CancellationException("Session switched before response completed.")
            }
            val totalLatency = (SystemClock.elapsedRealtime() - overallStartMs).toInt().coerceAtLeast(1)
            val validated = GeminiFailoverPolicy.validateOutput(text)
            EvalCompletion(text = validated, latencyMs = totalLatency, modelUsed = modelName)
        } catch (e: GeminiEvalException) {
            throw e
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini evaluation hit timeout ceiling", e)
            throw GeminiFailoverPolicy.mapToUserError(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini evaluation failed", e)
            throw GeminiFailoverPolicy.mapToUserError(e)
        }
    }

    /**
     * Runs a structured JSON AI Judge rubric evaluation over `(promptText, testInput, modelOutput)`.
     * Streams JSON chunks into a buffer before parsing with safe fallback so malformed output never crashes UI.
     */
    suspend fun runJudgeEvaluation(
        promptText: String,
        testInput: String,
        modelOutput: String,
        sessionGuard: () -> Boolean = { true },
        onFallback: (fallbackModelName: String) -> Unit = {},
    ): JudgeEvaluation {
        val payload = AiJudgePolicy.buildJudgeRubricPayload(promptText, testInput, modelOutput)
        val (rawJson, latencyMs, modelName) = executeStructuredCall(
            payload = payload,
            primary = primaryJudgeModel,
            fallback = fallbackJudgeModel,
            sessionGuard = sessionGuard,
            onFallback = onFallback,
            logLabel = "AI Judge",
        )
        return AiJudgePolicy.parseJudgeResponse(
            rawText = rawJson,
            latencyMs = latencyMs,
            modelUsed = modelName,
        )
    }

    /**
     * Rewrites a prompt template around the AI Judge's critical findings, returning a draft
     * intended to be saved as a **New Version** (never silently overwriting the original).
     * Separates reusable template rules from ephemeral [testInput] fixtures unless
     * [bindToTestFixture] is explicitly enabled by the user.
     */
    suspend fun runPromptEnhancement(
        promptText: String,
        latestOutput: String?,
        judgeCritique: List<String>,
        testInput: String = "",
        bindToTestFixture: Boolean = false,
        sessionGuard: () -> Boolean = { true },
        onFallback: (fallbackModelName: String) -> Unit = {},
    ): EnhancementDraft {
        val cleanCritique = AiJudgePolicy.sanitizeCritique(judgeCritique)
        val payload = AiJudgePolicy.buildEnhancementPayload(
            promptText = promptText,
            latestOutput = latestOutput,
            judgeCritique = cleanCritique,
            testInput = testInput,
            bindToTestFixture = bindToTestFixture,
        )
        val (rawJson, latencyMs, modelName) = executeStructuredCall(
            payload = payload,
            primary = primaryEnhanceModel,
            fallback = fallbackEnhanceModel,
            sessionGuard = sessionGuard,
            onFallback = onFallback,
            logLabel = "Prompt Enhancer",
        )
        return AiJudgePolicy.parseEnhancementResponse(
            rawText = rawJson,
            originalPromptText = promptText,
            originalCritique = cleanCritique,
            latencyMs = latencyMs,
            modelUsed = modelName,
            testInput = testInput,
            bindToTestFixture = bindToTestFixture,
        )
    }

    /**
     * Synthesizes a structured, vault-ready prompt draft from a rough user idea.
     * Reuses `runWithFallback`, `HARD_CEILING_TIMEOUT_MS`, `sessionGuard`, and 3-way error taxonomy.
     * Falls back cleanly to `IdeaSynthesisPolicy.buildDeterministicFallback` if JSON is malformed.
     */
    suspend fun runIdeaSynthesis(
        rawIdea: String,
        persona: SynthesisPersona?,
        outputFormat: SynthesisOutputFormat?,
        sessionGuard: () -> Boolean = { true },
        onFallback: (fallbackModelName: String) -> Unit = {},
    ): SynthesizedPromptDraft {
        val payload = IdeaSynthesisPolicy.buildSynthesisPayload(rawIdea, persona, outputFormat)
        val (rawJson, _, modelName) = executeStructuredCall(
            payload = payload,
            primary = primarySynthesisModel,
            fallback = fallbackSynthesisModel,
            sessionGuard = sessionGuard,
            onFallback = onFallback,
            logLabel = "Idea Synthesizer",
        )
        return IdeaSynthesisPolicy.parseSynthesisResponse(
            rawText = rawJson,
            rawIdea = rawIdea,
            persona = persona,
            outputFormat = outputFormat,
            modelUsed = modelName,
        )
    }

    private suspend fun executeStructuredCall(
        payload: String,
        primary: GenerativeModel,
        fallback: GenerativeModel,
        sessionGuard: () -> Boolean,
        onFallback: (String) -> Unit,
        logLabel: String,
    ): Triple<String, Int, String> {
        if (!hasNetworkConnection()) {
            throw GeminiEvalException(
                message = OFFLINE_ERROR_MESSAGE,
                isOffline = true,
                category = EvalErrorCategory.OFFLINE,
                canRetry = true,
            )
        }
        val overallStartMs = SystemClock.elapsedRealtime()
        return try {
            val (text, modelName) = withTimeout(HARD_CEILING_TIMEOUT_MS) {
                runWithFallback(
                    startMs = overallStartMs,
                    primaryBlock = {
                        streamModel(
                            model = primary,
                            modelName = PRIMARY_MODEL,
                            payload = payload,
                            startMs = overallStartMs,
                            sessionGuard = sessionGuard,
                            onChunk = { _, _ -> },
                        )
                    },
                    fallbackBlock = {
                        streamModel(
                            model = fallback,
                            modelName = FALLBACK_MODEL,
                            payload = payload,
                            startMs = overallStartMs,
                            sessionGuard = sessionGuard,
                            onChunk = { _, _ -> },
                        )
                    },
                    onFallback = {
                        if (sessionGuard()) onFallback(FALLBACK_MODEL)
                    },
                )
            }
            if (!sessionGuard()) {
                throw CancellationException("Session switched before $logLabel completed.")
            }
            val totalLatency = (SystemClock.elapsedRealtime() - overallStartMs).toInt().coerceAtLeast(1)
            Triple(text, totalLatency, modelName)
        } catch (e: GeminiEvalException) {
            throw e
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "$logLabel hit timeout ceiling", e)
            throw GeminiFailoverPolicy.mapToUserError(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "$logLabel failed", e)
            throw GeminiFailoverPolicy.mapToUserError(e)
        }
    }

    private suspend fun streamModel(
        model: GenerativeModel,
        modelName: String,
        payload: String,
        startMs: Long,
        sessionGuard: () -> Boolean,
        onChunk: (String, Int) -> Unit,
    ): Pair<String, String> {
        val buffer = StringBuilder()
        model.generateContentStream(payload).collect { chunk ->
            currentCoroutineContext().ensureActive()
            if (!sessionGuard()) {
                throw CancellationException("Session switched mid-stream.")
            }
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
                val elapsed = (SystemClock.elapsedRealtime() - startMs).toInt().coerceAtLeast(0)
                onChunk(buffer.toString(), elapsed)
            }
        }
        return buffer.toString() to modelName
    }

    private suspend fun <T> runWithFallback(
        startMs: Long,
        primaryBlock: suspend () -> T,
        fallbackBlock: suspend () -> T,
        onFallback: () -> Unit,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { primaryBlock() }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; checking remaining budget", e)
            val remaining = HARD_CEILING_TIMEOUT_MS - (SystemClock.elapsedRealtime() - startMs)
            if (remaining <= 1_000L) throw e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Never retry silently or fail over on 400/401/403 or App Check errors.
            if (!GeminiFailoverPolicy.isTransientFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; backing off ${TRANSIENT_BACKOFF_MS}ms before fallback", e)
            delay(TRANSIENT_BACKOFF_MS)
        }
        val remaining = HARD_CEILING_TIMEOUT_MS - (SystemClock.elapsedRealtime() - startMs)
        if (remaining <= 500L) {
            throw GeminiEvalException(
                message = TIMEOUT_ERROR_MESSAGE,
                category = EvalErrorCategory.TIMEOUT,
                canRetry = true,
            )
        }
        onFallback()
        return withTimeout(remaining) { fallbackBlock() }
    }
}
