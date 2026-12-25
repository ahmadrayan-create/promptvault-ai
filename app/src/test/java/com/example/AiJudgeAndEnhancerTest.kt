package com.example

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.GuestPromptDatabase
import com.example.data.model.AiJudgePolicy
import com.example.data.model.JudgeVerdict
import com.example.data.model.MinimalJsonCodec
import com.example.data.model.PromptCategory
import com.example.data.model.PromptItem
import com.example.data.model.PromptNotFoundException
import com.example.data.model.mapRawPromptFields
import com.example.data.repository.GUEST_USER_ID
import com.example.data.repository.GuestPromptRepository
import com.example.data.repository.PromptPayloadBuilder
import com.example.ui.screens.PromptFormViewModel
import com.example.ui.screens.TestBenchViewModel
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AiJudgeAndEnhancerTest {

    // 1. Strict JSON judge response parsing, clamping (1.0..5.0, 0.5 step), and malformed fallback
    @Test
    fun parseJudgeResponse_validAndClampedAndMalformedJson_neverCrashes() {
        val validJson = """
            {
              "score": 3.74,
              "verdict": "needs_work",
              "findings": [
                "  Missing   explicit output length cap.  ",
                "Handle empty input gracefully.",
                "Handle empty input gracefully."
              ]
            }
        """.trimIndent()
        val parsed = AiJudgePolicy.parseJudgeResponse(validJson, latencyMs = 845, modelUsed = "gemini-4-hydrogen")
        assertEquals(3.5, parsed.score, 0.001)
        assertEquals(JudgeVerdict.NeedsWork.label, parsed.verdict)
        assertEquals(2, parsed.critique.size)
        assertEquals("Missing explicit output length cap.", parsed.critique[0])
        assertEquals(845, parsed.latencyMs)
        assertEquals("gemini-4-hydrogen", parsed.modelUsed)

        // Clamp out-of-range scores
        val low = AiJudgePolicy.parseJudgeResponse("""{"score": 0.1, "verdict": "Fail", "findings": ["Gap"]}""", 300, "m")
        assertEquals(1.0, low.score, 0.001)
        val high = AiJudgePolicy.parseJudgeResponse("""{"score": 9.8, "verdict": "Pass", "findings": ["Solid"]}""", 300, "m")
        assertEquals(5.0, high.score, 0.001)

        // Malformed non-JSON fallback must never crash
        val malformed = AiJudgePolicy.parseJudgeResponse("Score: 2.5/5 - needs work, output lacked JSON format.", 510, "gemini-3.5-flash-lite")
        assertEquals(2.5, malformed.score, 0.001)
        assertEquals(JudgeVerdict.NeedsWork.label, malformed.verdict)
        assertTrue(malformed.critique.isNotEmpty())
        assertTrue(malformed.critique.first().contains("lacked JSON"))
    }

    // 2. Critique-to-enhancement payload construction, JSON parsing, and versioned title helper
    @Test
    fun enhancementPayloadAndParsing_preserveIntentAndSuggestNewVersionTitle() {
        val findings = listOf("Specify JSON keys", "Reject empty input")
        val payload = AiJudgePolicy.buildEnhancementPayload(
            promptText = "Summarize this commit log.",
            latestOutput = "Made some changes.",
            judgeCritique = findings,
        )
        assertTrue(payload.contains("ORIGINAL REUSABLE PROMPT TEMPLATE:"))
        assertTrue(payload.contains("Summarize this commit log."))
        assertTrue(payload.contains("LATEST MODEL OUTPUT (diagnostic evidence only"))
        assertTrue(payload.contains("1. Specify JSON keys"))
        assertTrue(payload.contains("2. Reject empty input"))

        val draftJson = """
            {
              "revisedPromptText": "Summarize commits as JSON with keys summary and breakingChanges.",
              "suggestedVersionNotes": "v2.0 — added JSON schema & empty-input guard",
              "addressedFindings": ["Added explicit JSON keys", "Added empty input instruction"]
            }
        """.trimIndent()
        val draft = AiJudgePolicy.parseEnhancementResponse(
            rawText = draftJson,
            originalPromptText = "Summarize this commit log.",
            originalCritique = findings,
            latencyMs = 990,
            modelUsed = "gemini-4-hydrogen",
        )
        assertTrue(draft.revisedPromptText.contains("breakingChanges"))
        assertEquals(2, draft.addressedFindings.size)
        assertTrue(draft.suggestedVersionNotes.contains("v2.0"))

        assertEquals("Commit Summarizer v2", AiJudgePolicy.suggestNextVersionTitle("Commit Summarizer"))
        assertEquals("Commit Summarizer v3", AiJudgePolicy.suggestNextVersionTitle("Commit Summarizer v2"))
        assertTrue(AiJudgePolicy.suggestNextVersionTitle("A".repeat(80)).length <= PromptItem.MAX_TITLE_LEN)
    }

    // 3. Guest AI gating on both Judge and Enhance (zero cloud calls)
    @Test
    fun guestMode_blocksJudgeAndEnhanceOnBothViewModels() = runTest {
        val db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            GuestPromptDatabase::class.java,
        ).allowMainThreadQueries().build()
        try {
            val repo = GuestPromptRepository(
                dao = db.guestPromptDao(),
                markSeeded = {},
                isSeeded = { true },
                clock = { 1_700_000_000_000L },
            )
            val id = repo.createPrompt(
                title = "Local Draft Prompt",
                category = PromptCategory.Coding,
                promptText = "Explain Kotlin sealed classes.",
                versionNotes = "v1.0",
                rating = 4.5,
            ).getOrThrow()
            repo.saveSnapshot(id, "Sealed classes restrict hierarchies.", 420)
            val item = repo.getAllPromptsOnce().single().copy(
                judgeCritique = listOf("Add code snippet"),
            )

            val benchMessages = mutableListOf<String>()
            val benchVm = TestBenchViewModel(item, repo, evalService = null)
            benchVm.rateWithAiJudge(onMessage = { benchMessages.add(it) })
            assertTrue(benchMessages.single().contains("Sign in with Google"))

            var draftOpened = false
            benchVm.enhanceFromCritique(
                onDraftReady = { draftOpened = true },
                onMessage = { benchMessages.add(it) },
            )
            assertFalse(draftOpened)
            assertTrue(benchMessages.last().contains("Sign in with Google"))

            val formMessages = mutableListOf<String>()
            val formVm = PromptFormViewModel(repo, initialPrompt = item, evalService = null)
            formVm.enhanceFromCritique(onMessage = { formMessages.add(it) })
            assertTrue(formMessages.single().contains("Sign in with Google"))
            assertEquals(item.id, formVm.uiState.value.editingPromptId)
        } finally {
            db.close()
        }
    }

    // 4. Non-overwrite of manual rating in Firestore payload builders + delete-race guard
    @Test
    fun judgePayloadBuilder_isolatesFieldsAndPreservesManualRating() {
        val sentinel = FieldValue.serverTimestamp()
        val judgeMap = PromptPayloadBuilder.buildJudgeUpdateMap(
            score = 2.2,
            verdict = "Fail",
            critique = listOf("Missing constraints"),
            latencyMs = 777,
            modelUsed = "gemini-3.5-flash-lite",
        )
        assertEquals(
            setOf("judgeScore", "judgeVerdict", "judgeCritique", "judgeLatencyMs", "judgeModel", "updatedAt"),
            judgeMap.keys,
        )
        assertEquals(2.0, judgeMap["judgeScore"])
        assertEquals("Fail", judgeMap["judgeVerdict"])
        assertEquals(sentinel, judgeMap["updatedAt"])
        assertFalse(judgeMap.containsKey("rating"))
        assertFalse(judgeMap.containsKey("promptText"))
        assertFalse(judgeMap.containsKey("lastOutput"))
        assertFalse(judgeMap.containsKey("lastLatencyMs"))

        // Edit update must NEVER touch judge fields either
        val editMap = PromptPayloadBuilder.buildEditUpdateMap(
            title = "Edited",
            category = PromptCategory.System,
            promptText = "Updated body",
            versionNotes = "v1.1",
            rating = 5.0,
        )
        assertFalse(editMap.containsKey("judgeScore"))
        assertFalse(editMap.containsKey("judgeVerdict"))
        assertFalse(editMap.containsKey("judgeCritique"))

        // Existence guard aborts mid-flight deletion
        var applied = false
        val thrown = runCatching {
            PromptPayloadBuilder.applyJudgeWithExistenceGuard(
                exists = false,
                existingOwnerId = null,
                expectedUid = "uid_1",
                score = 4.0,
                verdict = "Pass",
                critique = emptyList(),
                latencyMs = 500,
                modelUsed = "m",
                applyUpdate = { applied = true },
            )
        }.exceptionOrNull()
        assertFalse(applied)
        assertTrue(thrown is PromptNotFoundException)
    }

    // 5. Room judge persistence & non-overwrite of manual rating + safe deserialization
    @Test
    fun guestRoomRepository_saveJudgeEvaluationPreservesManualRatingAndSnapshot() = runTest {
        val db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            GuestPromptDatabase::class.java,
        ).allowMainThreadQueries().build()
        try {
            val repo = GuestPromptRepository(
                dao = db.guestPromptDao(),
                markSeeded = {},
                isSeeded = { true },
                clock = { 1_700_000_000_000L },
            )
            val id = repo.createPrompt(
                title = "API Error Explainer",
                category = PromptCategory.Coding,
                promptText = "Explain HTTP 429 simply.",
                versionNotes = "v1.0",
                rating = 4.5,
            ).getOrThrow()
            repo.saveSnapshot(id, "HTTP 429 means rate limited.", 530)

            val judgeResult = repo.saveJudgeEvaluation(
                promptId = id,
                score = 2.5,
                verdict = "Needs Work",
                critique = listOf("Mention Retry-After header", "Add backoff example"),
                latencyMs = 680,
                modelUsed = "gemini-4-hydrogen",
            )
            assertTrue(judgeResult.isSuccess)

            val reloaded = repo.getAllPromptsOnce().single { it.id == id }
            assertEquals(4.5, reloaded.rating, 0.001) // Manual human rating MUST stay 4.5!
            assertEquals("HTTP 429 means rate limited.", reloaded.lastOutput)
            assertEquals(530, reloaded.lastLatencyMs)
            assertEquals(2.5, reloaded.judgeScore ?: 0.0, 0.001)
            assertEquals("Needs Work", reloaded.judgeVerdict)
            assertEquals(listOf("Mention Retry-After header", "Add backoff example"), reloaded.judgeCritique)
            assertEquals(680, reloaded.judgeLatencyMs)
            assertEquals("gemini-4-hydrogen", reloaded.judgeModel)

            // Safe Firestore map deserialization fallback for malformed judge fields
            val safe = mapRawPromptFields(
                id = "legacy_doc",
                fields = mapOf(
                    "userId" to "u1",
                    "title" to "Legacy",
                    "category" to "Coding",
                    "promptText" to "Body",
                    "rating" to 4.0,
                    "judgeScore" to "not_a_number",
                    "judgeCritique" to listOf(123, "  Valid finding  ", null),
                ),
            )
            assertEquals(4.0, safe.rating, 0.001)
            assertNull(safe.judgeScore)
            assertEquals(listOf("Valid finding"), safe.judgeCritique)
            assertEquals(listOf("a", "b"), MinimalJsonCodec.decodeStringList(MinimalJsonCodec.encodeStringList(listOf("a", "b"))))
        } finally {
            db.close()
        }
    }

    // 6. Explicit Room MIGRATION_1_2 preserves existing v1 rows without destructive wipe
    @Test
    fun guestDatabaseMigration1To2_preservesExistingPromptRows() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dbName = "migration_test_v1_v2.db"
        context.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(
                    object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(1) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            db.execSQL(
                                """
                                CREATE TABLE IF NOT EXISTS `guest_prompts` (
                                    `id` TEXT NOT NULL,
                                    `userId` TEXT NOT NULL,
                                    `title` TEXT NOT NULL,
                                    `category` TEXT NOT NULL,
                                    `promptText` TEXT NOT NULL,
                                    `versionNotes` TEXT NOT NULL,
                                    `rating` REAL NOT NULL,
                                    `lastOutput` TEXT,
                                    `lastLatencyMs` INTEGER,
                                    `updatedAtMillis` INTEGER NOT NULL,
                                    PRIMARY KEY(`id`)
                                )
                                """.trimIndent(),
                            )
                            db.execSQL(
                                """
                                INSERT INTO guest_prompts
                                (id, userId, title, category, promptText, versionNotes, rating, lastOutput, lastLatencyMs, updatedAtMillis)
                                VALUES ('p1', '$GUEST_USER_ID', 'Migrated Prompt', 'Coding', 'Keep me safe.', 'v1.0', 4.0, 'Out', 400, 1700000000000)
                                """.trimIndent(),
                            )
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    },
                )
                .build(),
        )
        val rawDb = helper.writableDatabase
        GuestPromptDatabase.MIGRATION_1_2.migrate(rawDb)
        rawDb.query("SELECT id, rating, judgeScore, judgeVerdict, judgeCritiqueJson FROM guest_prompts WHERE id = 'p1'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("p1", cursor.getString(0))
            assertEquals(4.0, cursor.getDouble(1), 0.001)
            assertTrue(cursor.isNull(2))
            assertTrue(cursor.isNull(3))
            assertTrue(cursor.isNull(4))
        }
        rawDb.close()
        helper.close()
        context.deleteDatabase(dbName)
        assertNotNull(GuestPromptDatabase.MIGRATION_1_2)
    }
}
