package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.GuestPromptDatabase
import com.example.data.model.PromptCategory
import com.example.data.model.PromptFormValidator
import com.example.data.model.PromptItem
import com.example.data.repository.GUEST_USER_ID
import com.example.data.repository.GuestPromptRepository
import com.example.data.repository.GuestSamplePrompts
import com.example.data.repository.GuestUpgradeCoordinator
import com.example.data.repository.authSessionKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class GuestModeRobolectricTest {

    private lateinit var db: GuestPromptDatabase
    private var seededFlag = false
    private lateinit var repository: GuestPromptRepository

    @Before
    fun setup() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            GuestPromptDatabase::class.java,
        ).allowMainThreadQueries().build()
        seededFlag = false
        repository = GuestPromptRepository(
            dao = db.guestPromptDao(),
            markSeeded = { seededFlag = true },
            isSeeded = { seededFlag },
            clock = { 1_700_000_000_000L },
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun samplePrompts_areValidAndConformToContract() {
        val samples = GuestSamplePrompts.buildEntities(1_700_000_000_000L)
        assertEquals(2, samples.size)
        samples.forEach { entity ->
            val validation = PromptFormValidator.validate(entity.title, entity.promptText)
            assertTrue("Sample '${entity.title}' should pass validation", validation.isValid)
            assertEquals(GUEST_USER_ID, entity.userId)
            assertTrue(entity.rating in PromptItem.MIN_RATING..PromptItem.MAX_RATING)
        }
    }

    @Test
    fun ensureSeeded_seedsTwoSamplesOnceAndDoesNotReseedAfterDelete() = runTest {
        repository.ensureSeeded()
        val initial = repository.observePrompts(GUEST_USER_ID).first()
        assertEquals(2, initial.size)
        assertTrue(seededFlag)

        // Delete both samples; re-running ensureSeeded must NOT resurrect them.
        initial.forEach { repository.deletePrompt(it.id) }
        assertEquals(0, repository.countPrompts())
        repository.ensureSeeded()
        assertEquals(0, repository.countPrompts())
    }

    @Test
    fun localCrud_editAndSnapshotRemainStrictlyIsolated() = runTest {
        val id = repository.createPrompt(
            title = "SQL Plan Reviewer",
            category = PromptCategory.Coding,
            promptText = "Check indexes and joins.",
            versionNotes = "v1.0",
            rating = 4.0,
        ).getOrThrow()

        // Atomic snapshot update must NOT overwrite wording, category, notes, or rating.
        val snapResult = repository.saveSnapshot(
            promptId = id,
            output = "Add composite index on (user_id, updated_at).",
            latencyMs = 512,
        )
        assertTrue(snapResult.isSuccess)

        val afterSnap = repository.getAllPromptsOnce().single { it.id == id }
        assertEquals("SQL Plan Reviewer", afterSnap.title)
        assertEquals("Coding", afterSnap.category)
        assertEquals("Check indexes and joins.", afterSnap.promptText)
        assertEquals("v1.0", afterSnap.versionNotes)
        assertEquals(4.0, afterSnap.rating, 0.001)
        assertEquals("Add composite index on (user_id, updated_at).", afterSnap.lastOutput)
        assertEquals(512, afterSnap.lastLatencyMs)

        // Edit wording must NOT overwrite saved snapshot or latency.
        val editResult = repository.updatePrompt(
            promptId = id,
            title = "SQL Plan Reviewer v2",
            category = PromptCategory.System,
            promptText = "Check indexes, joins, and cardinality.",
            versionNotes = "v2.0",
            rating = 4.5,
        )
        assertTrue(editResult.isSuccess)

        val afterEdit = repository.getAllPromptsOnce().single { it.id == id }
        assertEquals("SQL Plan Reviewer v2", afterEdit.title)
        assertEquals("System", afterEdit.category)
        assertEquals("Check indexes, joins, and cardinality.", afterEdit.promptText)
        assertEquals("v2.0", afterEdit.versionNotes)
        assertEquals(4.5, afterEdit.rating, 0.001)
        assertEquals("Add composite index on (user_id, updated_at).", afterEdit.lastOutput)
        assertEquals(512, afterEdit.lastLatencyMs)
    }

    @Test
    fun upgradeDiscard_clearsLocalWithoutCloudWrites() = runTest {
        repository.ensureSeeded()
        assertEquals(2, repository.countPrompts())

        val result = GuestUpgradeCoordinator.discardGuestData {
            repository.clearAllPrompts()
        }
        assertTrue(result.isSuccess)
        assertEquals(0, repository.countPrompts())
    }

    @Test
    fun upgradeImport_assignsNewUidAndRetainsFailedItemsLocally() = runTest {
        repository.ensureSeeded()
        val extras = repository.createPrompt(
            title = "Launch Email Draft",
            category = PromptCategory.Marketing,
            promptText = "Write a crisp 2-sentence beta invite.",
            versionNotes = "v1.0",
            rating = 3.5,
        ).getOrThrow()
        assertNotEquals("", extras)

        val guestPrompts = repository.getAllPromptsOnce()
        val capturedCloudUserIds = mutableListOf<String>()
        val targetNewUid = "firebase_uid_999"

        val report = GuestUpgradeCoordinator.importGuestPrompts(
            guestPrompts = guestPrompts,
            createInCloud = { prompt ->
                // Simulate Firestore repository writing strictly under targetNewUid, never "guest".
                if (prompt.title.contains("Launch")) {
                    Result.failure(RuntimeException("Transient write failure"))
                } else {
                    val cloudRecord = prompt.copy(userId = targetNewUid)
                    capturedCloudUserIds.add(cloudRecord.userId)
                    Result.success("cloud_${prompt.id}")
                }
            },
            deleteLocalById = { id -> repository.deleteLocalQuietly(id) },
        )

        assertEquals(2, report.importedCount)
        assertEquals(1, report.failedCount)
        assertFalse(report.fullySucceeded)
        assertTrue(capturedCloudUserIds.all { it == targetNewUid && it != GUEST_USER_ID })

        // Failed item stays safely on device; succeeded items were removed.
        val remaining = repository.getAllPromptsOnce()
        assertEquals(1, remaining.size)
        assertEquals("Launch Email Draft", remaining.single().title)
        assertNull(remaining.single().lastOutput)
    }

    @Test
    fun sessionKeys_remainStrictlyDistinctAcrossModes() {
        assertNotEquals("guest:local", authSessionKey("uid_123"))
        assertNotEquals(authSessionKey("uid_a"), authSessionKey("uid_b"))
        assertEquals("auth:uid_123", authSessionKey("uid_123"))
    }
}
