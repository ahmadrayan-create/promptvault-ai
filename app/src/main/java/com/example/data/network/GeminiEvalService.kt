package com.example.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.SystemClock
import android.util.Log
import com.example.data.model.EvalCompletion
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.net.UnknownHostException

private const val TAG = "GeminiEvalService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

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
) : Exception(message)

/**
 * Pure, testable failover and error-mapping policy for GeminiEvalService.
 */
object GeminiFailoverPolicy {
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
        is ServerException -> isTransientMessage(e.message)
        else -> false
    }

    fun validateOutput(rawText: String?): String {
        if (rawText.isNullOrBlank()) {
            throw GeminiEvalException("Model returned an empty response. Try refining your prompt.")
        }
        return rawText
    }

    fun mapToUserError(e: Exception): GeminiEvalException {
        val raw = e.message.orEmpty().lowercase()
        return when {
            e is UnknownHostException || e is IOException || "unable to resolve host" in raw || "network" in raw ->
                GeminiEvalException("Network error while reaching Gemini. Check connectivity and try again.", isOffline = true)

            e is QuotaExceededException || "429" in raw || "quota" in raw || "rate limit" in raw ->
                GeminiEvalException("Rate limit reached (429). Wait a moment and try again.")

            "app check" in raw || "403" in raw || "401" in raw || "permission denied" in raw ->
                GeminiEvalException("Access denied (401/403). Verify Firebase App Check and sign-in status.")

            "400" in raw || "invalid argument" in raw ->
                GeminiEvalException("Request rejected (400). Check prompt wording and try again.")

            "500" in raw || "502" in raw || "503" in raw || "504" in raw || "unavailable" in raw || "overloaded" in raw ->
                GeminiEvalException("Gemini service is temporarily busy (5xx). Please retry shortly.")

            else ->
                GeminiEvalException("Evaluation failed. Please check connectivity and try again.")
        }
    }
}

/**
 * Evaluates prompts through Firebase AI Logic (zero API keys, App Check attested).
 * Uses gemini-4-hydrogen (ThinkingLevel.LOW) with automatic failover to
 * gemini-3.5-flash-lite (ThinkingLevel.MINIMAL) on transient availability errors.
 */
class GeminiEvalService(
    private val context: Context? = null,
) {
    private val primaryModel by lazy {
        createModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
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

    private fun hasNetworkConnection(): Boolean {
        val appContext = context?.applicationContext ?: return true
        val cm = appContext.getSystemService(ConnectivityManager::class.java) ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    suspend fun runEvaluation(
        promptText: String,
        testInput: String,
        onChunk: (accumulatedText: String, elapsedMs: Int) -> Unit,
        onFallback: (fallbackModelName: String) -> Unit = {},
    ): EvalCompletion {
        val combinedPayload = GeminiFailoverPolicy.buildPayload(promptText, testInput)

        if (!hasNetworkConnection()) {
            throw GeminiEvalException(
                message = "You appear to be offline. Reconnect to run a live evaluation.",
                isOffline = true,
            )
        }

        val overallStartMs = SystemClock.elapsedRealtime()

        return try {
            val (text, modelName) = runWithFallback(
                primaryBlock = { streamModel(primaryModel, PRIMARY_MODEL, combinedPayload, overallStartMs, onChunk) },
                fallbackBlock = { streamModel(fallbackModel, FALLBACK_MODEL, combinedPayload, overallStartMs, onChunk) },
                onFallback = { onFallback(FALLBACK_MODEL) },
            )
            val totalLatency = (SystemClock.elapsedRealtime() - overallStartMs).toInt().coerceAtLeast(1)
            val validated = GeminiFailoverPolicy.validateOutput(text)
            EvalCompletion(text = validated, latencyMs = totalLatency, modelUsed = modelName)
        } catch (e: GeminiEvalException) {
            throw e
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini evaluation timed out after fallback", e)
            throw GeminiEvalException("Request timed out after retrying. Please try again.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini evaluation failed", e)
            throw GeminiFailoverPolicy.mapToUserError(e)
        }
    }

    private suspend fun streamModel(
        model: GenerativeModel,
        modelName: String,
        payload: String,
        startMs: Long,
        onChunk: (String, Int) -> Unit,
    ): Pair<String, String> {
        val buffer = StringBuilder()
        model.generateContentStream(payload).collect { chunk ->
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
        primaryBlock: suspend () -> T,
        fallbackBlock: suspend () -> T,
        onFallback: () -> Unit,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { primaryBlock() }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; switching to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!GeminiFailoverPolicy.isTransientFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; switching to $FALLBACK_MODEL", e)
        }
        onFallback()
        return withTimeout(FALLBACK_TIMEOUT_MS) { fallbackBlock() }
    }
}
