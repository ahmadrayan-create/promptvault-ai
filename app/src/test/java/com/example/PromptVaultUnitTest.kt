package com.example

import com.example.data.model.PromptCategory
import com.example.data.model.PromptFormValidator
import com.example.data.model.PromptItem
import com.example.data.model.mapRawPromptFields
import com.example.data.network.GeminiEvalException
import com.example.data.network.GeminiFailoverPolicy
import com.example.data.network.SimulatedPrimaryFault
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class PromptVaultUnitTest {

    // --- PromptItem Deserialization & Resilience ---

    @Test
    fun deserialization_missingOptionalFields_usesSafeDefaults() {
        val item = mapRawPromptFields(
            id = "doc_1",
            fields = mapOf(
                "userId" to "uid_abc",
                "title" to "  Clean Code Review  ",
                "category" to "System",
                "promptText" to "Review Kotlin code for cancellation bugs.",
                "rating" to 4.5,
            ),
        )
        assertEquals("doc_1", item.id)
        assertEquals("Clean Code Review", item.title)
        assertEquals("System", item.category)
        assertEquals("", item.versionNotes)
        assertEquals(4.5, item.rating, 0.001)
        assertNull(item.lastOutput)
        assertNull(item.lastLatencyMs)
    }

    @Test
    fun deserialization_malformedCategoryAndRating_fallsBackSafely() {
        val item = mapRawPromptFields(
            id = "doc_2",
            fields = mapOf(
                "title" to "",
                "category" to "UnknownCategory",
                "promptText" to "Say hi",
                "rating" to "not-a-number",
                "lastLatencyMs" to -25,
                "versionNotes" to null,
                "lastOutput" to 12345,
            ),
        )
        assertEquals("Untitled Prompt", item.title)
        assertEquals(PromptCategory.Coding.label, item.category)
        assertEquals(PromptItem.DEFAULT_RATING, item.rating, 0.001)
        assertEquals("", item.versionNotes)
        assertNull(item.lastOutput)
        assertNull(item.lastLatencyMs)
    }

    @Test
    fun ratingClamping_snapsToHalfStepWithinBounds() {
        assertEquals(1.0, PromptItem.clampRatingToHalfStep(-3.0), 0.001)
        assertEquals(1.0, PromptItem.clampRatingToHalfStep(0.2), 0.001)
        assertEquals(5.0, PromptItem.clampRatingToHalfStep(9.8), 0.001)
        assertEquals(3.5, PromptItem.clampRatingToHalfStep(3.3), 0.001)
        assertEquals(3.0, PromptItem.clampRatingToHalfStep(Double.NaN), 0.001)
        assertEquals(3.0, PromptItem.clampRatingToHalfStep(Double.POSITIVE_INFINITY), 0.001)
    }

    @Test
    fun deserialization_longUnicodeAndEmojiPrompt_preservedIntact() {
        val longPrompt = ("Explain coroutines 🚀 中文 العربية\n").repeat(200).take(5_000)
        val item = mapRawPromptFields(
            id = "doc_long",
            fields = mapOf(
                "userId" to "uid_1",
                "title" to "Unicode Stress ✨",
                "category" to "Marketing",
                "promptText" to longPrompt,
                "rating" to 5L,
                "lastLatencyMs" to 842.0,
            ),
        )
        assertEquals(5_000, item.promptText.length)
        assertEquals("Unicode Stress ✨", item.title)
        assertEquals(5.0, item.rating, 0.001)
        assertEquals(842, item.lastLatencyMs)
    }

    // --- PromptForm Validation ---

    @Test
    fun formValidation_rejectsShortAndLongTitlesAndBlankBody() {
        val tooShort = PromptFormValidator.validate("  ab  ", "Valid prompt")
        assertFalse(tooShort.isValid)
        assertEquals("Title must be at least 3 characters.", tooShort.titleError)

        val emptyTitle = PromptFormValidator.validate("   ", "Valid prompt")
        assertFalse(emptyTitle.isValid)
        assertEquals("Title is required.", emptyTitle.titleError)

        val tooLong = PromptFormValidator.validate("a".repeat(81), "Valid prompt")
        assertFalse(tooLong.isValid)
        assertEquals("Title must be at most 80 characters.", tooLong.titleError)

        val whitespaceBody = PromptFormValidator.validate("Good Title", "   \n\t  ")
        assertFalse(whitespaceBody.isValid)
        assertEquals("Prompt body cannot be empty.", whitespaceBody.promptError)
    }

    @Test
    fun formValidation_acceptsValidBoundaryInputs() {
        val minValid = PromptFormValidator.validate("  SQL  ", "  Optimize query  ")
        assertTrue(minValid.isValid)
        assertEquals("SQL", minValid.cleanTitle)
        assertEquals("Optimize query", minValid.cleanPrompt)

        val maxValid = PromptFormValidator.validate("x".repeat(80), "Prompt ".repeat(800))
        assertTrue(maxValid.isValid)
        assertEquals(80, maxValid.cleanTitle.length)
    }

    // --- GeminiEvalService Failover Policy & Error Hygiene ---

    @Test
    fun payloadBuilder_handlesBlankAndNonBlankTestInput() {
        assertEquals(
            "Summarize this text.",
            GeminiFailoverPolicy.buildPayload("  Summarize this text.  ", "   "),
        )
        val combined = GeminiFailoverPolicy.buildPayload("Summarize:", "Line 1\nLine 2")
        assertTrue(combined.startsWith("Summarize:"))
        assertTrue(combined.contains("Test Input:\nLine 1\nLine 2"))
    }

    @Test
    fun failoverPolicy_retriesTransientErrorsAndFailsFastOnClientErrors() {
        assertTrue(GeminiFailoverPolicy.isTransientMessage("HTTP 429 Too Many Requests"))
        assertTrue(GeminiFailoverPolicy.isTransientMessage("HTTP 503 Service Unavailable"))
        assertTrue(GeminiFailoverPolicy.isTransientMessage("504 Deadline Exceeded"))
        assertTrue(GeminiFailoverPolicy.isTransientMessage("500 Internal error"))
        assertTrue(GeminiFailoverPolicy.isTransientMessage("Model overloaded"))

        assertFalse(GeminiFailoverPolicy.isTransientMessage("HTTP 400 Invalid argument"))
        assertFalse(GeminiFailoverPolicy.isTransientMessage("HTTP 401 Unauthorized"))
        assertFalse(GeminiFailoverPolicy.isTransientMessage("HTTP 403 Forbidden"))
        assertFalse(GeminiFailoverPolicy.isTransientMessage("App Check attestation failed (403)"))
        assertFalse(GeminiFailoverPolicy.isTransientMessage("HTTP 403 App Check token unavailable"))
    }

    @Test(expected = GeminiEvalException::class)
    fun outputValidation_blankResponseThrowsCleanError() {
        GeminiFailoverPolicy.validateOutput("   \n  ")
    }

    @Test
    fun errorMapper_neverLeaksRawSecretsOrStackTraces() {
        val secret = "AIzaSyFAKE_SECRET_TOKEN_999"
        val mappedUnknown = GeminiFailoverPolicy.mapToUserError(
            RuntimeException("Internal failure with token=$secret at Foo.kt:42"),
        )
        assertFalse(mappedUnknown.message.contains(secret))
        assertFalse(mappedUnknown.message.contains("Foo.kt"))

        val mappedOffline = GeminiFailoverPolicy.mapToUserError(IOException("Unable to resolve host"))
        assertTrue(mappedOffline.isOffline)
    }

    @Test
    fun simulatedPrimaryFault_triggersTransientFailoverOnlyInDebug() {
        val fault429 = GeminiFailoverPolicy.resolveSimulatedFault(SimulatedPrimaryFault.HTTP_429, isDebugBuild = true)
        val fault503 = GeminiFailoverPolicy.resolveSimulatedFault(SimulatedPrimaryFault.HTTP_503, isDebugBuild = true)
        val faultNone = GeminiFailoverPolicy.resolveSimulatedFault(SimulatedPrimaryFault.NONE, isDebugBuild = true)

        assertTrue(fault429 != null && GeminiFailoverPolicy.isTransientFailure(fault429))
        assertTrue(fault503 != null && GeminiFailoverPolicy.isTransientFailure(fault503))
        assertNull(faultNone)

        // Release builds must always ignore simulation flags.
        assertNull(GeminiFailoverPolicy.resolveSimulatedFault(SimulatedPrimaryFault.HTTP_429, isDebugBuild = false))
        assertNull(GeminiFailoverPolicy.resolveSimulatedFault(SimulatedPrimaryFault.HTTP_503, isDebugBuild = false))
    }
}
