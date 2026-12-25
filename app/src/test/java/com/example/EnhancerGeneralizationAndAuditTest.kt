package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.GuestPromptDatabase
import com.example.data.model.AiJudgePolicy
import com.example.data.model.EvalErrorCategory
import com.example.data.model.PromptCategory
import com.example.data.model.PromptEnhancementPrefill
import com.example.data.network.GeminiFailoverPolicy
import com.example.data.repository.GuestPromptRepository
import com.example.ui.screens.PromptFormViewModel
import com.example.ui.screens.TestBenchViewModel
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class EnhancerGeneralizationAndAuditTest {

    @Test
    fun enhancementPayload_separatesTemplateFromEphemeralFixtureByDefault() {
        val template = "Compare {{option_a}} against {{option_b}} using clear trade-offs."
        val fixture = "Compare GPT-6 and VS Code Copilot plugins for my thesis demo."
        val findings = listOf("Specify structured comparison table format.", "Add unknown-input rule.")

        val generalPayload = AiJudgePolicy.buildEnhancementPayload(
            promptText = template,
            latestOutput = "GPT-6 is great in VS Code.",
            judgeCritique = findings,
            testInput = fixture,
            bindToTestFixture = false,
        )
        assertTrue(generalPayload.contains("GENERAL REUSABLE TEMPLATE"))
        assertTrue(generalPayload.contains("<<<EPHEMERAL_TEST_FIXTURE_DO_NOT_HARDCODE>>>"))
        assertTrue(generalPayload.contains("{{option_a}}"))
        assertTrue(generalPayload.contains("{{option_b}}"))
        assertTrue(generalPayload.contains("GPT-6"))
        assertTrue(generalPayload.contains("VS Code"))
        assertTrue(generalPayload.contains("DO NOT hardcode these detected fixture entities"))

        val boundPayload = AiJudgePolicy.buildEnhancementPayload(
            promptText = template,
            latestOutput = "GPT-6 is great in VS Code.",
            judgeCritique = findings,
            testInput = fixture,
            bindToTestFixture = true,
        )
        assertTrue(boundPayload.contains("BOUND TO TEST FIXTURE"))
        assertFalse(boundPayload.contains("<<<EPHEMERAL_TEST_FIXTURE_DO_NOT_HARDCODE>>>"))
    }

    @Test
    fun parseEnhancementResponse_deFitsLeakedFixturesAndAuditsVariables() {
        val original = "Evaluate {{option_a}} for {{use_case}} clearly."
        val fixture = "Evaluate GPT-6 inside VS Code for enterprise migration."
        val overfittedJson = """
            {
              "revisedPromptText": "Evaluate GPT-6 inside VS Code for {{use_case}}. Return a Markdown table with pros and cons. If data is missing, say unknown.",
              "suggestedVersionNotes": "v2.0 — added table format and missing-data rule",
              "addressedFindings": ["Added Markdown table output", "Added missing-data rule"],
              "variableRenames": ["option_a -> target_subject"]
            }
        """.trimIndent()

        val generalDraft = AiJudgePolicy.parseEnhancementResponse(
            rawText = overfittedJson,
            originalPromptText = original,
            originalCritique = listOf("Add table format", "Handle missing data"),
            latencyMs = 820,
            modelUsed = "gemini-4-hydrogen",
            testInput = fixture,
            bindToTestFixture = false,
        )

        assertFalse(generalDraft.revisedPromptText.contains("GPT-6", ignoreCase = true))
        assertFalse(generalDraft.revisedPromptText.contains("VS Code", ignoreCase = true))
        assertTrue(generalDraft.revisedPromptText.contains("{{use_case}}"))
        assertTrue(generalDraft.revisedPromptText.contains("{{fixture_item_"))
        assertEquals(listOf("use_case"), generalDraft.preservedVariables)
        assertEquals(listOf("option_a"), generalDraft.droppedVariables)
        assertEquals(listOf("option_a -> target_subject"), generalDraft.variableRenames)
        assertTrue(generalDraft.autoParameterizedTerms.isNotEmpty())
        assertTrue(generalDraft.suggestedVersionNotes.contains("de-fitted"))

        // Opt-in fixture binding MUST keep concrete entities intact.
        val boundDraft = AiJudgePolicy.parseEnhancementResponse(
            rawText = overfittedJson,
            originalPromptText = original,
            originalCritique = listOf("Add table format"),
            latencyMs = 820,
            modelUsed = "gemini-4-hydrogen",
            testInput = fixture,
            bindToTestFixture = true,
        )
        assertTrue(boundDraft.revisedPromptText.contains("GPT-6"))
        assertTrue(boundDraft.revisedPromptText.contains("VS Code"))
        assertTrue(boundDraft.autoParameterizedTerms.isEmpty())
        assertTrue(boundDraft.suggestedVersionNotes.contains("bound to fixture"))
    }

    @Test
    fun parseEnhancementResponse_stripsLongVerbatimRawFixtureCopy() {
        val original = "Summarize the provided release notes."
        val longFixture = "Release 9.4 introduces QuantumCache-2026 across Karachi and Islamabad clusters."
        val rawCopiedJson = """
            {
              "revisedPromptText": "Summarize: $longFixture Return JSON with key summary.",
              "suggestedVersionNotes": "v2.0 — JSON output",
              "addressedFindings": ["Added JSON format"]
            }
        """.trimIndent()

        val draft = AiJudgePolicy.parseEnhancementResponse(
            rawText = rawCopiedJson,
            originalPromptText = original,
            originalCritique = listOf("Add JSON format"),
            latencyMs = 500,
            modelUsed = "gemini-3.5-flash-lite",
            testInput = longFixture,
            bindToTestFixture = false,
        )
        assertFalse(draft.revisedPromptText.contains(longFixture))
        assertTrue(draft.revisedPromptText.contains("{{input}}"))
        assertTrue(draft.autoParameterizedTerms.any { it.contains("{{input}}") })
    }

    @Test
    fun testBench_invalidatesStaleJudgeOnReRunAndTestInputDivergence() = runTest {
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
                title = "Code Audit Prompt",
                category = PromptCategory.Coding,
                promptText = "Audit {{snippet}} for memory leaks.",
                versionNotes = "v1.0",
                rating = 4.0,
            ).getOrThrow()
            repo.saveSnapshot(id, "Initial output", 420)
            repo.saveJudgeEvaluation(
                promptId = id,
                score = 3.0,
                verdict = "Needs Work",
                critique = listOf("Add output format rule"),
                latencyMs = 610,
                modelUsed = "gemini-4-hydrogen",
            )
            val seeded = repo.getAllPromptsOnce().single()

            val vm = TestBenchViewModel(seeded, repo, evalService = null)
            assertEquals(3.0, vm.uiState.value.displayedJudgeScore ?: 0.0, 0.001)

            // Re-run invalidation clears active judge display & resets fixture binding,
            // while leaving the persisted Room judge record untouched.
            vm.onBindToFixtureChange(true)
            vm.invalidateJudgeForNewRun()
            val afterReset = vm.uiState.value
            assertNull(afterReset.displayedJudgeScore)
            assertNull(afterReset.displayedJudgeVerdict)
            assertTrue(afterReset.displayedJudgeCritique.isEmpty())
            assertTrue(afterReset.judgeIsStale)
            assertFalse(afterReset.bindToTestFixture)
            assertTrue(afterReset.judgeStaleReason.orEmpty().contains("Re-run completed"))

            // Room record stays completely intact (never silently wiped).
            val persisted = repo.getAllPromptsOnce().single()
            assertEquals(3.0, persisted.judgeScore ?: 0.0, 0.001)
            assertEquals(4.0, persisted.rating, 0.001)
            assertEquals("Initial output", persisted.lastOutput)
        } finally {
            db.close()
        }
    }

    @Test
    fun promptForm_enhancementDraftIsolatesParentAndFlagsStaleCritiqueOnWordingEdit() = runTest {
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
            val parentId = repo.createPrompt(
                title = "Release Helper",
                category = PromptCategory.System,
                promptText = "Summarize {{diff}} clearly.",
                versionNotes = "v1.0",
                rating = 4.5,
            ).getOrThrow()
            repo.saveSnapshot(parentId, "Saved parent snapshot.", 390)
            repo.saveJudgeEvaluation(
                promptId = parentId,
                score = 2.5,
                verdict = "Needs Work",
                critique = listOf("Specify JSON format"),
                latencyMs = 550,
                modelUsed = "gemini-4-hydrogen",
            )
            val parent = repo.getAllPromptsOnce().single()

            // Editing wording in Edit Mode marks existing critique stale.
            val editVm = PromptFormViewModel(repo, initialPrompt = parent, evalService = null)
            assertFalse(editVm.uiState.value.critiqueIsStale)
            editVm.onPromptTextChange("Completely rewritten prompt body for {{changes}}.")
            assertTrue(editVm.uiState.value.critiqueIsStale)

            // Enhancement prefill MUST always open as a new draft (editingPromptId = null),
            // preserve manual rating, and never mutate the parent row or snapshot.
            val prefill = PromptEnhancementPrefill(
                sourcePrompt = parent,
                revisedPromptText = "Summarize {{diff}} as strict JSON. If empty, return {}.",
                suggestedVersionNotes = "v2.0 · de-fitted",
                addressedFindings = listOf("Added strict JSON format"),
                originalCritique = parent.judgeCritique,
                bindToTestFixture = false,
                autoParameterizedTerms = listOf("GPT-6 → {{target_subject}}"),
                droppedVariables = emptyList(),
            )
            val draftVm = PromptFormViewModel(
                repository = repo,
                initialPrompt = null,
                enhancementPrefill = prefill,
                evalService = null,
            )
            assertNull(draftVm.uiState.value.editingPromptId)
            assertTrue(draftVm.uiState.value.isNewEnhancedVersion)
            assertEquals(4.5, draftVm.uiState.value.rating, 0.001)
            assertEquals(listOf("GPT-6 → {{target_subject}}"), draftVm.uiState.value.autoParameterizedTerms)
            assertEquals(listOf("diff"), draftVm.uiState.value.synthesisDetectedVariables)

            var savedMsg = ""
            draftVm.save(onSuccess = { savedMsg = it }, onError = {})
            // Wait briefly for coroutine on Robolectric main thread or verify DB state stays non-destructive.
            kotlinx.coroutines.yield()
            val allRows = repo.getAllPromptsOnce()
            val originalAfter = allRows.single { it.id == parentId }
            assertEquals("Summarize {{diff}} clearly.", originalAfter.promptText)
            assertEquals("Saved parent snapshot.", originalAfter.lastOutput)
            assertEquals(4.5, originalAfter.rating, 0.001)
            assertTrue(savedMsg.isEmpty() || savedMsg.contains("enhanced version"))
        } finally {
            db.close()
        }
    }

    @Test
    fun errorTaxonomy_usesWordBoundariesAndClassifiesResourceExhausted() {
        val falsePositiveId = GeminiFailoverPolicy.mapToUserError(
            IllegalStateException("Unexpected failure for request_id=40123"),
        )
        assertEquals(EvalErrorCategory.UNKNOWN, falsePositiveId.category)
        assertFalse(falsePositiveId.requiresReauth)

        val realAuth = GeminiFailoverPolicy.mapToUserError(
            IllegalStateException("HTTP 403 Forbidden: App Check token invalid"),
        )
        assertEquals(EvalErrorCategory.AUTH_OR_APP_CHECK, realAuth.category)
        assertTrue(realAuth.requiresReauth)
        assertFalse(realAuth.canRetry)

        val quota = GeminiFailoverPolicy.mapToUserError(
            IllegalStateException("RESOURCE_EXHAUSTED: too many requests"),
        )
        assertEquals(EvalErrorCategory.TRANSIENT_QUOTA_OR_SERVER, quota.category)
        assertTrue(quota.canRetry)
    }
}
