package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.GuestPromptDatabase
import com.example.data.model.IdeaSynthesisPolicy
import com.example.data.model.PromptCategory
import com.example.data.model.PromptItem
import com.example.data.model.SynthesisOutputFormat
import com.example.data.model.SynthesisPersona
import com.example.data.repository.GuestPromptRepository
import com.example.ui.screens.PromptFormViewModel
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
class IdeaToPromptSynthesizerTest {

    @Test
    fun parseSynthesisResponse_validJson_extractsAndNormalizesAllFields() {
        val rawIdea = "Review {{kotlin_diff}} for coroutine cancellation bugs."
        val rawJson = """
            {
              "suggestedTitle": "  Coroutine Leak Reviewer  ",
              "suggestedCategory": "Coding",
              "suggestedPromptText": "Role: Senior Android Engineer.\nAnalyze {{kotlin_diff}} with {{context}}.\nOutput Format: Return strict JSON with keys issues and severity.\nEdge cases: If input is empty or invalid, return an empty issues list.",
              "suggestedVersionNotes": "v1.0 · synthesized from idea",
              "detectedVariables": ["{{kotlin_diff}}", "extra_var"],
              "assumptions": ["Focused on structured concurrency rules.", "Focused on structured concurrency rules."]
            }
        """.trimIndent()

        val draft = IdeaSynthesisPolicy.parseSynthesisResponse(
            rawText = rawJson,
            rawIdea = rawIdea,
            persona = SynthesisPersona.SeniorEngineer,
            outputFormat = SynthesisOutputFormat.StructuredJson,
            modelUsed = "gemini-4-hydrogen",
        )

        assertFalse(draft.isLocalFallback)
        assertEquals("Coroutine Leak Reviewer", draft.suggestedTitle)
        assertEquals(PromptCategory.Coding, draft.suggestedCategory)
        assertEquals("v1.0 · synthesized from idea", draft.suggestedVersionNotes)
        assertEquals("gemini-4-hydrogen", draft.sourceModel)
        assertTrue(draft.suggestedPromptText.contains("{{kotlin_diff}}"))
        assertEquals(listOf("kotlin_diff", "context", "extra_var"), draft.detectedVariables)
        assertEquals(listOf("Focused on structured concurrency rules."), draft.assumptions)
        assertTrue(draft.completenessHints.isEmpty())
    }

    @Test
    fun parseSynthesisResponse_clampsTitleAndNormalizesUnknownCategory() {
        val tooShort = """
            {
              "suggestedTitle": "Hi",
              "suggestedCategory": "Research",
              "suggestedPromptText": "Summarize {{notes}} cleanly."
            }
        """.trimIndent()
        val shortDraft = IdeaSynthesisPolicy.parseSynthesisResponse(
            rawText = tooShort,
            rawIdea = "Summarize meeting notes",
            persona = null,
            outputFormat = null,
            modelUsed = "gemini-3.5-flash-lite",
        )
        assertEquals("Synthesized Prompt", shortDraft.suggestedTitle)
        assertEquals(PromptCategory.Coding, shortDraft.suggestedCategory)
        assertEquals("v1.0 · synthesized from idea", shortDraft.suggestedVersionNotes)

        val longTitle = "X".repeat(120)
        val clamped = IdeaSynthesisPolicy.clampTitle(longTitle, "fallback idea")
        assertEquals(PromptItem.MAX_TITLE_LEN, clamped.length)
    }

    @Test
    fun extractVariablesAndCompletenessHints_handlesDuplicatesWhitespaceAndCaps() {
        val manyVars = (1..16).joinToString(" ") { "{{var_$it}}" }
        val extracted = IdeaSynthesisPolicy.extractVariables("{{ alpha }} {{alpha}} {{ beta.name }} $manyVars")
        assertEquals(IdeaSynthesisPolicy.MAX_VARIABLES, extracted.size)
        assertEquals("alpha", extracted[0])
        assertEquals("beta.name", extracted[1])

        val vagueHints = IdeaSynthesisPolicy.analyzeCompleteness("Explain recursion to a beginner.")
        assertEquals(2, vagueHints.size)
        assertTrue(vagueHints.any { it.contains("output format", ignoreCase = true) })
        assertTrue(vagueHints.any { it.contains("edge-case", ignoreCase = true) })

        val completeHints = IdeaSynthesisPolicy.analyzeCompleteness(
            "Return a concise Markdown table. If input is empty or invalid, reply with an error note.",
        )
        assertTrue(completeHints.isEmpty())
    }

    @Test
    fun deterministicFallback_malformedOrEmptyResponse_preservesTokensAndPersonas() {
        val rawIdea = "Write a product launch email for {{feature_name}} targeting {{audience}}."
        val draft = IdeaSynthesisPolicy.parseSynthesisResponse(
            rawText = "not valid json {{{",
            rawIdea = rawIdea,
            persona = SynthesisPersona.ProductWriter,
            outputFormat = SynthesisOutputFormat.BulletSummary,
            modelUsed = "gemini-4-hydrogen",
        )

        assertTrue(draft.isLocalFallback)
        assertEquals(IdeaSynthesisPolicy.LOCAL_FALLBACK_MODEL, draft.sourceModel)
        assertEquals(PromptCategory.Marketing, draft.suggestedCategory)
        assertEquals(listOf("feature_name", "audience"), draft.detectedVariables)
        assertTrue(draft.suggestedPromptText.contains("{{feature_name}}"))
        assertTrue(draft.suggestedPromptText.contains("{{audience}}"))
        assertTrue(draft.suggestedPromptText.contains(SynthesisPersona.ProductWriter.instruction))
        assertTrue(draft.suggestedPromptText.contains(SynthesisOutputFormat.BulletSummary.instruction))
        assertTrue(draft.suggestedVersionNotes.contains("local draft"))
        assertTrue(draft.assumptions.isNotEmpty())
        assertTrue(draft.completenessHints.isEmpty())

        val blankDraft = IdeaSynthesisPolicy.buildDeterministicFallback("   ")
        assertTrue(blankDraft.suggestedTitle.length >= PromptItem.MIN_TITLE_LEN)
        assertEquals(listOf("input"), blankDraft.detectedVariables)
    }

    @Test
    fun guestMode_synthesizesLocallyWithoutCloudOrAutoSaveAndPreservesManualRating() = runTest {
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
            val existingId = repo.createPrompt(
                title = "Existing Prompt",
                category = PromptCategory.System,
                promptText = "Original protected wording.",
                versionNotes = "v1.0",
                rating = 4.5,
            ).getOrThrow()
            repo.saveSnapshot(existingId, "Original saved snapshot.", 380)
            val existing = repo.getAllPromptsOnce().single()

            val messages = mutableListOf<String>()
            val vm = PromptFormViewModel(
                repository = repo,
                initialPrompt = existing,
                evalService = null,
                openIdeaDraftExpanded = true,
            )
            assertTrue(vm.uiState.value.ideaExpanded)
            assertEquals(existingId, vm.uiState.value.editingPromptId)
            assertEquals(4.5, vm.uiState.value.rating, 0.001)

            // Empty idea validation must leave existing prompt fields untouched
            vm.synthesizeFromIdea(onMessage = { messages.add(it) })
            assertNotNull(vm.uiState.value.synthesisError)
            assertEquals(existingId, vm.uiState.value.editingPromptId)
            assertEquals("Original protected wording.", vm.uiState.value.promptText)

            // Valid idea in Guest Mode uses local deterministic fallback, switches to draft mode,
            // preserves manual rating, and never auto-saves or overwrites the existing record.
            vm.onIdeaTextChange("Audit {{sql_query}} for slow full-table scans.")
            vm.onTogglePersona(SynthesisPersona.SystemArchitect)
            vm.onToggleOutputFormat(SynthesisOutputFormat.StructuredJson)
            vm.synthesizeFromIdea(onMessage = { messages.add(it) })

            val state = vm.uiState.value
            assertNull(state.editingPromptId) // Never overwrite existing prompt!
            assertFalse(state.ideaExpanded)
            assertTrue(state.synthesisIsLocalFallback)
            assertEquals(IdeaSynthesisPolicy.LOCAL_FALLBACK_MODEL, state.synthesisSourceModel)
            assertEquals(4.5, state.rating, 0.001) // Manual rating slider untouched!
            assertEquals(PromptCategory.System, state.category)
            assertEquals(listOf("sql_query"), state.synthesisDetectedVariables)
            assertTrue(state.synthesisAssumptions.isNotEmpty())
            assertTrue(messages.last().contains("Drafted locally"))

            // Confirm database still has ONLY the untouched original record and snapshot.
            val rows = repo.getAllPromptsOnce()
            assertEquals(1, rows.size)
            assertEquals("Original protected wording.", rows.single().promptText)
            assertEquals("Original saved snapshot.", rows.single().lastOutput)
            assertEquals(4.5, rows.single().rating, 0.001)

            // Live edit recomputes placeholders and completeness hints
            vm.onPromptTextChange("Summarize {{report}} cleanly.")
            assertEquals(listOf("report"), vm.uiState.value.synthesisDetectedVariables)
            assertEquals(2, vm.uiState.value.synthesisCompletenessHints.size)
        } finally {
            db.close()
        }
    }
}
