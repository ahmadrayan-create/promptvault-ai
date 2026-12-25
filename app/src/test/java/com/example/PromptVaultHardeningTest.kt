package com.example

import com.example.data.model.EvalErrorCategory
import com.example.data.model.LibraryFilter
import com.example.data.model.PromptCategory
import com.example.data.model.PromptNotFoundException
import com.example.data.model.mapRawPromptFields
import com.example.data.network.GeminiFailoverPolicy
import com.example.data.network.OFFLINE_ERROR_MESSAGE
import com.example.data.network.RequestCoalescer
import com.example.data.network.TIMEOUT_ERROR_MESSAGE
import com.example.data.repository.PromptPayloadBuilder
import com.example.data.repository.SessionScopeHolder
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class PromptVaultHardeningTest {

    // 1. Server-only updatedAt sentinel & strict edit vs snapshot payload isolation
    @Test
    fun payloadBuilders_useServerTimestampSentinelAndIsolatePaths() {
        val sentinel = FieldValue.serverTimestamp()

        val createMap = PromptPayloadBuilder.buildCreateMap(
            userId = "uid_alpha",
            title = "  Code Audit  ",
            category = PromptCategory.Coding,
            promptText = "  Audit coroutines  ",
            versionNotes = "v1.0",
            rating = 4.3,
        )
        assertEquals(sentinel, createMap["updatedAt"])
        assertEquals("Code Audit", createMap["title"])
        assertEquals(4.5, createMap["rating"])
        assertFalse(createMap.containsKey("id"))

        val editMap = PromptPayloadBuilder.buildEditUpdateMap(
            title = "  Updated Audit  ",
            category = PromptCategory.System,
            promptText = "  Audit rules  ",
            versionNotes = "v1.1",
            rating = 5.0,
        )
        assertEquals(sentinel, editMap["updatedAt"])
        assertFalse(editMap.containsKey("lastOutput"))
        assertFalse(editMap.containsKey("lastLatencyMs"))
        assertFalse(editMap.containsKey("userId"))

        val snapshotMap = PromptPayloadBuilder.buildSnapshotUpdateMap(
            output = "All checks passed.",
            latencyMs = 742,
        )
        assertEquals(setOf("lastOutput", "lastLatencyMs", "updatedAt"), snapshotMap.keys)
        assertEquals(sentinel, snapshotMap["updatedAt"])
        assertEquals(742, snapshotMap["lastLatencyMs"])
    }

    // 2. Out-of-enum category visibility ("Uncategorized" bucket & chip fallback)
    @Test
    fun outOfEnumCategory_routesToVisibleUncategorizedBucket() {
        val researchItem = mapRawPromptFields(
            id = "doc_research",
            fields = mapOf(
                "userId" to "uid_1",
                "title" to "Literature Synthesizer",
                "category" to "Research",
                "promptText" to "Summarize key findings.",
                "rating" to 4.0,
            ),
        )
        assertTrue(researchItem.isUncategorized)
        assertEquals("Uncategorized", researchItem.displayCategoryLabel())
        assertTrue(LibraryFilter.All.matches(researchItem))
        assertTrue(LibraryFilter.Uncategorized.matches(researchItem))
        assertFalse(LibraryFilter.Coding.matches(researchItem))
        assertFalse(LibraryFilter.System.matches(researchItem))
        assertFalse(LibraryFilter.Marketing.matches(researchItem))

        val codingItem = mapRawPromptFields(
            id = "doc_coding",
            fields = mapOf(
                "userId" to "uid_1",
                "title" to "Kotlin Helper",
                "category" to "Coding",
                "promptText" to "Explain Flow.",
                "rating" to 4.5,
            ),
        )
        assertFalse(codingItem.isUncategorized)
        assertEquals("Coding", codingItem.displayCategoryLabel())
        assertTrue(LibraryFilter.Coding.matches(codingItem))
        assertFalse(LibraryFilter.Uncategorized.matches(codingItem))
    }

    // 3. Rotation-safe request token coalescing (rapid 10x taps -> exactly 1 acquisition)
    @Test
    fun requestCoalescer_coalescesTenConcurrentDispatchesToExactlyOne() = runBlocking {
        val coalescer = RequestCoalescer()
        val acquired = (1..10).map { idx ->
            async(Dispatchers.Default) {
                coalescer.tryAcquire("req_$idx")
            }
        }.awaitAll().filterNotNull()

        assertEquals(1, acquired.size)
        assertTrue(coalescer.isInFlight())

        // Wrong token cannot release active lock.
        coalescer.release("wrong_token")
        assertTrue(coalescer.isInFlight())

        // Right token releases cleanly for the next request.
        coalescer.release(acquired.single())
        assertFalse(coalescer.isInFlight())
        val next = coalescer.tryAcquire("req_next")
        assertNotNull(next)
        assertSame(next, "req_next")
    }

    // 4. Delete-race snapshot abort (never recreates orphan doc)
    @Test
    fun snapshotExistenceGuard_abortsWithoutWriteWhenDocDeletedMidFlight() {
        var writeAttempted = false
        var caught: PromptNotFoundException? = null

        try {
            PromptPayloadBuilder.applySnapshotWithExistenceGuard(
                exists = false,
                existingOwnerId = null,
                expectedUid = "uid_alpha",
                output = "Orphan output",
                latencyMs = 500,
                applyUpdate = { writeAttempted = true },
            )
        } catch (e: PromptNotFoundException) {
            caught = e
        }

        assertFalse(writeAttempted)
        assertNotNull(caught)
        assertEquals("This prompt no longer exists", caught?.message)
    }

    @Test
    fun editExistenceGuard_abortsWithoutWriteWhenDocDeletedMidFlight() {
        var writeAttempted = false
        var caught: PromptNotFoundException? = null

        try {
            PromptPayloadBuilder.applyEditWithExistenceGuard(
                exists = false,
                existingOwnerId = null,
                expectedUid = "uid_alpha",
                title = "Valid Title",
                category = PromptCategory.Coding,
                promptText = "Body",
                versionNotes = "v1",
                rating = 3.5,
                applyUpdate = { writeAttempted = true },
            )
        } catch (e: PromptNotFoundException) {
            caught = e
        }

        assertFalse(writeAttempted)
        assertNotNull(caught)
        assertEquals("This prompt no longer exists", caught?.message)
    }

    // 5. Three-way error matrix + distinct timeout classification
    @Test
    fun errorMatrix_classifiesOfflineAuthTransientAndTimeoutDistinctly() {
        val offlineErr = GeminiFailoverPolicy.mapToUserError(IOException("Unable to resolve host"))
        assertEquals(EvalErrorCategory.OFFLINE, offlineErr.category)
        assertTrue(offlineErr.isOffline)
        assertEquals(OFFLINE_ERROR_MESSAGE, offlineErr.message)
        assertFalse(offlineErr.requiresReauth)

        val auth401 = GeminiFailoverPolicy.mapToUserError(RuntimeException("HTTP 401 Unauthorized"))
        assertEquals(EvalErrorCategory.AUTH_OR_APP_CHECK, auth401.category)
        assertTrue(auth401.requiresReauth)
        assertFalse(auth401.canRetry)
        assertFalse(GeminiFailoverPolicy.isTransientMessage("HTTP 401 Unauthorized"))

        val auth403 = GeminiFailoverPolicy.mapToUserError(RuntimeException("HTTP 403 App Check token rejected"))
        assertEquals(EvalErrorCategory.AUTH_OR_APP_CHECK, auth403.category)
        assertTrue(auth403.requiresReauth)
        assertFalse(auth403.canRetry)
        assertFalse(GeminiFailoverPolicy.isTransientMessage("HTTP 403 App Check token rejected"))

        val rate429 = GeminiFailoverPolicy.mapToUserError(RuntimeException("HTTP 429 Quota exceeded"))
        assertEquals(EvalErrorCategory.TRANSIENT_QUOTA_OR_SERVER, rate429.category)
        assertTrue(rate429.canRetry)
        assertFalse(rate429.requiresReauth)

        val server503 = GeminiFailoverPolicy.mapToUserError(RuntimeException("HTTP 503 Service Unavailable"))
        assertEquals(EvalErrorCategory.TRANSIENT_QUOTA_OR_SERVER, server503.category)
        assertTrue(server503.canRetry)
        assertFalse(server503.requiresReauth)

        val timeoutException = runCatching {
            runBlocking {
                withTimeout(1L) { delay(500L) }
            }
        }.exceptionOrNull() as Exception
        val timeoutErr = GeminiFailoverPolicy.mapToUserError(timeoutException)
        assertEquals(EvalErrorCategory.TIMEOUT, timeoutErr.category)
        assertEquals(TIMEOUT_ERROR_MESSAGE, timeoutErr.message)
        assertTrue(timeoutErr.canRetry)
        assertFalse(timeoutErr.isOffline)
    }

    // 6. UID-scoped coroutine cancellation prevents stale work completing across account switch
    @Test
    fun sessionScopeHolder_cancelsInFlightWorkSynchronously() = runBlocking {
        val holder = SessionScopeHolder(sessionKey = "auth:user_a", ownerId = "user_a", dispatcher = Dispatchers.Default)
        var cancelledCleanly = false
        var completedStaleWrite = false

        val job = holder.scope.launch {
            try {
                delay(5_000L)
                completedStaleWrite = true
            } catch (e: CancellationException) {
                cancelledCleanly = true
                throw e
            }
        }

        delay(30L)
        assertTrue(holder.isSessionActive)
        holder.cancelSynchronously()
        job.join()

        assertFalse(holder.isSessionActive)
        assertTrue(cancelledCleanly)
        assertFalse(completedStaleWrite)
        assertNull(runCatching { assertTrue(holder.isSessionActive) }.getOrNull())
    }
}
