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

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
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
    ): EvalCompletion {
        val trimmedPrompt = promptText.trim()
        require(trimmedPrompt.isNotEmpty()) { "Prompt body cannot be empty." }

        if (!hasNetworkConnection()) {
            throw GeminiEvalException(
                message = "You appear to be offline. Reconnect to run a live evaluation.",
                isOffline = true,
            )
        }

        val combinedPayload = buildString {
            append(trimmedPrompt)
            val trimmedInput = testInput.trim()
            if (trimmedInput.isNotEmpty()) {
                append("\n\n---\nTest Input:\n")
                append(trimmedInput)
            }
        }

        val overallStartMs = SystemClock.elapsedRealtime()

        return try {
            val (text, modelName) = runWithFallback(
                primaryBlock = { streamModel(primaryModel, PRIMARY_MODEL, combinedPayload, overallStartMs, onChunk) },
                fallbackBlock = { streamModel(fallbackModel, FALLBACK_MODEL, combinedPayload, overallStartMs, onChunk) },
            )
            val totalLatency = (SystemClock.elapsedRealtime() - overallStartMs).toInt().coerceAtLeast(1)
            if (text.isBlank()) {
                throw GeminiEvalException("Model returned an empty response. Try refining your prompt.")
            }
            EvalCompletion(text = text, latencyMs = totalLatency, modelUsed = modelName)
        } catch (e: GeminiEvalException) {
            throw e
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini evaluation timed out after fallback", e)
            throw GeminiEvalException("Request timed out after retrying. Please try again.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini evaluation failed", e)
            throw mapToUserFriendlyException(e)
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
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { primaryBlock() }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; switching to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; switching to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { fallbackBlock() }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private fun mapToUserFriendlyException(e: Exception): GeminiEvalException {
        val raw = e.message.orEmpty().lowercase()
        return when {
            e is UnknownHostException || e is IOException || "unable to resolve host" in raw || "network" in raw ->
                GeminiEvalException("Network error while reaching Gemini. Check connectivity and try again.", isOffline = true)

            e is QuotaExceededException || "429" in raw || "quota" in raw || "rate limit" in raw ->
                GeminiEvalException("Rate limit reached (429). Wait a moment and try again.")

            "app check" in raw || "403" in raw || "401" in raw || "permission denied" in raw ->
                GeminiEvalException("Access denied (401/403). Verify Firebase App Check and sign-in status.")

            "503" in raw || "500" in raw || "504" in raw || "unavailable" in raw || "overloaded" in raw ->
                GeminiEvalException("Gemini service is temporarily busy (5xx). Please retry shortly.")

            else ->
                GeminiEvalException(e.localizedMessage?.take(180) ?: "Evaluation failed. Please try again.")
        }
    }
}
