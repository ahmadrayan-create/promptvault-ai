package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import java.util.Locale
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.model.AiJudgePolicy
import com.example.data.model.EvalErrorCategory
import com.example.data.model.IdeaSynthesisPolicy
import com.example.data.model.PromptCategory
import com.example.data.model.PromptEnhancementPrefill
import com.example.data.model.PromptFormValidator
import com.example.data.model.PromptItem
import com.example.data.model.PromptNotFoundException
import com.example.data.model.SynthesisOutputFormat
import com.example.data.model.SynthesisPersona
import com.example.data.model.SynthesizedPromptDraft
import com.example.data.network.GeminiEvalException
import com.example.data.network.GeminiEvalService
import com.example.data.network.RequestCoalescer
import com.example.data.repository.PromptDataSource
import com.example.data.repository.SessionScopeHolder
import com.example.data.repository.friendlyFirestoreMessage
import com.example.ui.components.AtmosphericBackground
import com.example.ui.components.DraftFromIdeaCard
import com.example.ui.components.EnhancementSummaryCard
import com.example.ui.components.FrostedBentoCard
import com.example.ui.components.OfflineStatusBanner
import com.example.ui.components.PlaceholderPreviewStrip
import com.example.ui.components.RatingBadge
import com.example.ui.components.SynthesisInsightsStrip
import androidx.compose.runtime.LaunchedEffect
import com.example.ui.theme.CardHairline
import com.example.ui.theme.FrostedCardWhite
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.IndigoSoftContainer
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.SolidCardWhite
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PromptFormUiState(
    val editingPromptId: String? = null,
    val title: String = "",
    val category: PromptCategory = PromptCategory.Coding,
    val promptText: String = "",
    val versionNotes: String = "",
    val rating: Double = PromptItem.DEFAULT_RATING,
    val titleError: String? = null,
    val promptError: String? = null,
    val isSaving: Boolean = false,
    val isEnhancing: Boolean = false,
    val availableCritique: List<String> = emptyList(),
    val originalPromptTextForCritique: String = "",
    val critiqueIsStale: Boolean = false,
    val latestOutputForEnhance: String? = null,
    val enhancementSourceTitle: String? = null,
    val addressedFindings: List<String> = emptyList(),
    val enhancementBindToFixture: Boolean = false,
    val autoParameterizedTerms: List<String> = emptyList(),
    val droppedVariables: List<String> = emptyList(),
    val variableRenames: List<String> = emptyList(),
    // Idea-to-Prompt Synthesizer draft state (transient; never alters Firestore schema or manual rating).
    val ideaText: String = "",
    val selectedPersona: SynthesisPersona? = null,
    val selectedOutputFormat: SynthesisOutputFormat? = null,
    val isSynthesizing: Boolean = false,
    val ideaExpanded: Boolean = false,
    val synthesisError: String? = null,
    val synthesisErrorRequiresReauth: Boolean = false,
    val synthesisAssumptions: List<String> = emptyList(),
    val synthesisDetectedVariables: List<String> = emptyList(),
    val synthesisCompletenessHints: List<String> = emptyList(),
    val synthesisIsLocalFallback: Boolean = false,
    val synthesisSourceModel: String? = null,
) {
    val isEditMode: Boolean get() = editingPromptId != null
    val isNewEnhancedVersion: Boolean get() = editingPromptId == null && enhancementSourceTitle != null
}

class PromptFormViewModel(
    private val repository: PromptDataSource,
    initialPrompt: PromptItem?,
    private val sessionScopeHolder: SessionScopeHolder? = null,
    enhancementPrefill: PromptEnhancementPrefill? = null,
    private val evalService: GeminiEvalService? = null,
    openIdeaDraftExpanded: Boolean = false,
) : ViewModel() {

    private val activeScope = sessionScopeHolder?.scope ?: viewModelScope
    private val enhanceCoalescer = RequestCoalescer()
    private val synthesisCoalescer = RequestCoalescer()

    private val _uiState = MutableStateFlow(
        when {
            enhancementPrefill != null -> PromptFormUiState(
                editingPromptId = null, // Always save critique-driven enhancement as a NEW version.
                title = AiJudgePolicy.suggestNextVersionTitle(enhancementPrefill.sourcePrompt.title),
                category = enhancementPrefill.sourcePrompt.resolvedCategory(),
                promptText = enhancementPrefill.revisedPromptText,
                versionNotes = enhancementPrefill.suggestedVersionNotes,
                rating = enhancementPrefill.sourcePrompt.safeRating(), // Preserve manual rating untouched.
                availableCritique = enhancementPrefill.originalCritique,
                originalPromptTextForCritique = enhancementPrefill.revisedPromptText.trim(),
                latestOutputForEnhance = enhancementPrefill.sourcePrompt.lastOutput,
                enhancementSourceTitle = enhancementPrefill.sourcePrompt.title,
                addressedFindings = enhancementPrefill.addressedFindings,
                enhancementBindToFixture = enhancementPrefill.bindToTestFixture,
                autoParameterizedTerms = enhancementPrefill.autoParameterizedTerms,
                droppedVariables = enhancementPrefill.droppedVariables,
                variableRenames = enhancementPrefill.variableRenames,
                synthesisDetectedVariables = IdeaSynthesisPolicy.extractVariables(enhancementPrefill.revisedPromptText),
                synthesisCompletenessHints = IdeaSynthesisPolicy.analyzeCompleteness(enhancementPrefill.revisedPromptText),
            )
            initialPrompt != null -> PromptFormUiState(
                editingPromptId = initialPrompt.id,
                title = initialPrompt.title,
                category = initialPrompt.resolvedCategory(),
                promptText = initialPrompt.promptText,
                versionNotes = initialPrompt.versionNotes,
                rating = initialPrompt.safeRating(),
                availableCritique = initialPrompt.judgeCritique,
                originalPromptTextForCritique = initialPrompt.promptText.trim(),
                latestOutputForEnhance = initialPrompt.lastOutput,
                ideaExpanded = openIdeaDraftExpanded,
                synthesisDetectedVariables = IdeaSynthesisPolicy.extractVariables(initialPrompt.promptText),
                synthesisCompletenessHints = IdeaSynthesisPolicy.analyzeCompleteness(initialPrompt.promptText),
            )
            else -> PromptFormUiState(ideaExpanded = openIdeaDraftExpanded)
        },
    )
    val uiState: StateFlow<PromptFormUiState> = _uiState.asStateFlow()

    private val _missingPromptMessage = MutableStateFlow<String?>(null)
    val missingPromptMessage: StateFlow<String?> = _missingPromptMessage.asStateFlow()

    init {
        val editId = if (enhancementPrefill == null) initialPrompt?.id else null
        if (!editId.isNullOrBlank()) {
            activeScope.launch {
                val existsResult = repository.documentExists(editId)
                if (existsResult.getOrNull() == false) {
                    _missingPromptMessage.value = "This prompt was deleted"
                }
            }
        }
    }

    fun consumeMissingPromptMessage() {
        _missingPromptMessage.value = null
    }

    fun onTitleChange(value: String) {
        _uiState.update { it.copy(title = value.take(PromptItem.MAX_TITLE_LEN), titleError = null) }
    }

    fun onCategoryChange(category: PromptCategory) {
        _uiState.update { it.copy(category = category) }
    }

    fun onPromptTextChange(value: String) {
        val clean = value.take(PromptItem.MAX_PROMPT_LEN)
        _uiState.update { state ->
            val wordingChanged = state.availableCritique.isNotEmpty() &&
                state.originalPromptTextForCritique.isNotEmpty() &&
                clean.trim() != state.originalPromptTextForCritique
            state.copy(
                promptText = clean,
                promptError = null,
                critiqueIsStale = wordingChanged,
                synthesisDetectedVariables = IdeaSynthesisPolicy.extractVariables(clean),
                synthesisCompletenessHints = IdeaSynthesisPolicy.analyzeCompleteness(clean),
            )
        }
    }

    fun onVersionNotesChange(value: String) {
        _uiState.update { it.copy(versionNotes = value.take(PromptItem.MAX_VERSION_NOTES_LEN)) }
    }

    fun onRatingChange(rawValue: Float) {
        val snapped = PromptItem.clampRatingToHalfStep(rawValue.toDouble())
        _uiState.update { it.copy(rating = snapped) }
    }

    fun onIdeaTextChange(value: String) {
        _uiState.update {
            it.copy(
                ideaText = value.take(IdeaSynthesisPolicy.MAX_IDEA_LEN),
                synthesisError = null,
                synthesisErrorRequiresReauth = false,
            )
        }
    }

    fun onToggleIdeaExpanded() {
        _uiState.update { it.copy(ideaExpanded = !it.ideaExpanded) }
    }

    fun onTogglePersona(persona: SynthesisPersona) {
        _uiState.update {
            it.copy(selectedPersona = if (it.selectedPersona == persona) null else persona)
        }
    }

    fun onToggleOutputFormat(format: SynthesisOutputFormat) {
        _uiState.update {
            it.copy(selectedOutputFormat = if (it.selectedOutputFormat == format) null else format)
        }
    }

    /**
     * Synthesizes an editable prompt draft from raw idea text using `RequestCoalescer` and
     * `SessionScopeHolder`. In Guest Mode (or when no live evaluator is attached), runs the
     * deterministic local builder with zero cloud calls. Always sets `editingPromptId = null`,
     * preserves manual `rating`, and never auto-saves.
     */
    fun synthesizeFromIdea(
        onMessage: (String) -> Unit,
        onReauthRequired: () -> Unit = {},
    ) {
        val current = _uiState.value
        val cleanIdea = current.ideaText.trim()
        if (cleanIdea.isEmpty()) {
            _uiState.update { it.copy(synthesisError = "Enter a rough idea first.") }
            return
        }
        if (current.isSaving || current.isEnhancing) return

        val service = evalService
        if (repository.isLocalOnly || service == null) {
            val localDraft = IdeaSynthesisPolicy.buildDeterministicFallback(
                rawIdea = cleanIdea,
                persona = current.selectedPersona,
                outputFormat = current.selectedOutputFormat,
            )
            applySynthesizedDraft(localDraft)
            onMessage("Drafted locally (sign in with Google for live Gemini synthesis).")
            return
        }

        val token = synthesisCoalescer.tryAcquire() ?: return
        _uiState.update {
            it.copy(
                isSynthesizing = true,
                synthesisError = null,
                synthesisErrorRequiresReauth = false,
            )
        }

        activeScope.launch {
            try {
                val draft = service.runIdeaSynthesis(
                    rawIdea = cleanIdea,
                    persona = current.selectedPersona,
                    outputFormat = current.selectedOutputFormat,
                    sessionGuard = { sessionScopeHolder?.isSessionActive ?: true },
                    onFallback = { fallbackModel ->
                        if (sessionScopeHolder == null || sessionScopeHolder.isSessionActive) {
                            onMessage("Synthesizer switched to $fallbackModel.")
                        }
                    },
                )
                if (sessionScopeHolder != null && !sessionScopeHolder.isSessionActive) return@launch
                applySynthesizedDraft(draft)
                onMessage(
                    if (draft.isLocalFallback) {
                        "Used local template fallback. Review draft before saving."
                    } else {
                        "Draft ready. Review assumptions and tap Save Prompt."
                    },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: GeminiEvalException) {
                if (sessionScopeHolder != null && !sessionScopeHolder.isSessionActive) return@launch
                _uiState.update {
                    it.copy(
                        synthesisError = e.message,
                        synthesisErrorRequiresReauth = e.requiresReauth,
                    )
                }
                if (e.requiresReauth) onReauthRequired()
                if (e.category != EvalErrorCategory.OFFLINE) onMessage(e.message)
            } catch (_: Exception) {
                if (sessionScopeHolder != null && !sessionScopeHolder.isSessionActive) return@launch
                val msg = "Could not synthesize prompt from idea. Please try again."
                _uiState.update { it.copy(synthesisError = msg, synthesisErrorRequiresReauth = false) }
                onMessage(msg)
            } finally {
                synthesisCoalescer.release(token)
                _uiState.update { it.copy(isSynthesizing = false) }
            }
        }
    }

    private fun applySynthesizedDraft(draft: SynthesizedPromptDraft) {
        _uiState.update { state ->
            state.copy(
                // Always load synthesized output as a new editable draft; never overwrite existing prompts or snapshots.
                editingPromptId = null,
                title = draft.suggestedTitle,
                category = draft.suggestedCategory,
                promptText = draft.suggestedPromptText,
                versionNotes = draft.suggestedVersionNotes,
                // Preserve state.rating untouched.
                titleError = null,
                promptError = null,
                ideaExpanded = false,
                synthesisError = null,
                synthesisErrorRequiresReauth = false,
                synthesisAssumptions = draft.assumptions,
                synthesisDetectedVariables = draft.detectedVariables,
                synthesisCompletenessHints = draft.completenessHints,
                synthesisIsLocalFallback = draft.isLocalFallback,
                synthesisSourceModel = draft.sourceModel,
            )
        }
    }

    fun save(
        onSuccess: (message: String) -> Unit,
        onError: (message: String) -> Unit,
    ) {
        val current = _uiState.value
        if (current.isSaving || current.isSynthesizing || current.isEnhancing) return

        val validation = PromptFormValidator.validate(current.title, current.promptText)
        if (!validation.isValid) {
            _uiState.update { it.copy(titleError = validation.titleError, promptError = validation.promptError) }
            return
        }

        val cleanTitle = validation.cleanTitle
        val cleanPrompt = validation.cleanPrompt

        _uiState.update { it.copy(isSaving = true) }
        activeScope.launch {
            val result = if (current.editingPromptId != null) {
                repository.updatePrompt(
                    promptId = current.editingPromptId,
                    title = cleanTitle,
                    category = current.category,
                    promptText = cleanPrompt,
                    versionNotes = current.versionNotes,
                    rating = current.rating,
                )
            } else {
                repository.createPrompt(
                    title = cleanTitle,
                    category = current.category,
                    promptText = cleanPrompt,
                    versionNotes = current.versionNotes,
                    rating = current.rating,
                ).map { }
            }

            if (sessionScopeHolder != null && !sessionScopeHolder.isSessionActive) return@launch
            _uiState.update { it.copy(isSaving = false) }
            result.onSuccess {
                val msg = when {
                    current.isNewEnhancedVersion && repository.isLocalOnly -> "New local enhanced version saved."
                    current.isNewEnhancedVersion -> "New enhanced version saved to vault."
                    current.isEditMode && repository.isLocalOnly -> "Local prompt updated."
                    current.isEditMode -> "Prompt updated."
                    repository.isLocalOnly -> "Saved locally in Guest Mode."
                    else -> "Prompt saved to vault."
                }
                onSuccess(msg)
            }.onFailure { err ->
                if (err is PromptNotFoundException) {
                    _missingPromptMessage.value = "This prompt no longer exists"
                } else {
                    onError(
                        if (repository.isLocalOnly) {
                            "Failed to save local prompt. Please check inputs and try again."
                        } else {
                            friendlyFirestoreMessage(err, "Failed to save prompt.")
                        },
                    )
                }
            }
        }
    }

    /**
     * Generates a critique-driven revision right from `PromptFormScreen` and switches the form
     * into a **Save as New Version** draft (`editingPromptId = null`) so the original stays intact.
     */
    fun enhanceFromCritique(
        onMessage: (String) -> Unit,
        onReauthRequired: () -> Unit = {},
    ) {
        val service = evalService
        if (service == null || repository.isLocalOnly) {
            onMessage("Sign in with Google to run AI Judge ratings and critique-driven prompt enhancements.")
            return
        }
        val current = _uiState.value
        if (current.critiqueIsStale) {
            onMessage("Prompt wording changed — save and re-evaluate in Test Bench for fresh critique.")
            return
        }
        if (current.availableCritique.isEmpty() || current.isSaving || current.isSynthesizing) {
            onMessage("Run AI Judge in Test Bench first to gather critique findings.")
            return
        }
        val token = enhanceCoalescer.tryAcquire() ?: return
        _uiState.update { it.copy(isEnhancing = true) }

        activeScope.launch {
            try {
                val draft = service.runPromptEnhancement(
                    promptText = current.promptText,
                    latestOutput = current.latestOutputForEnhance,
                    judgeCritique = current.availableCritique,
                    testInput = "",
                    bindToTestFixture = false,
                    sessionGuard = { sessionScopeHolder?.isSessionActive ?: true },
                    onFallback = { fallbackModel ->
                        if (sessionScopeHolder == null || sessionScopeHolder.isSessionActive) {
                            onMessage("Enhancer switched to $fallbackModel.")
                        }
                    },
                )
                if (sessionScopeHolder != null && !sessionScopeHolder.isSessionActive) return@launch
                _uiState.update { state ->
                    state.copy(
                        editingPromptId = null, // Preserve original prompt; save as NEW version.
                        title = AiJudgePolicy.suggestNextVersionTitle(state.title),
                        promptText = draft.revisedPromptText,
                        versionNotes = draft.suggestedVersionNotes,
                        enhancementSourceTitle = state.enhancementSourceTitle ?: state.title,
                        addressedFindings = draft.addressedFindings,
                        enhancementBindToFixture = draft.bindToTestFixture,
                        autoParameterizedTerms = draft.autoParameterizedTerms,
                        droppedVariables = draft.droppedVariables,
                        variableRenames = draft.variableRenames,
                        originalPromptTextForCritique = draft.revisedPromptText.trim(),
                        critiqueIsStale = false,
                        // Recompute live placeholder chips & completeness hints for revised body.
                        synthesisDetectedVariables = IdeaSynthesisPolicy.extractVariables(draft.revisedPromptText),
                        synthesisCompletenessHints = IdeaSynthesisPolicy.analyzeCompleteness(draft.revisedPromptText),
                        titleError = null,
                        promptError = null,
                    )
                }
                onMessage("Draft ready. Review changes and tap Save as New Version.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: GeminiEvalException) {
                if (sessionScopeHolder != null && !sessionScopeHolder.isSessionActive) return@launch
                if (e.requiresReauth) onReauthRequired()
                if (e.category != EvalErrorCategory.OFFLINE) onMessage(e.message)
            } catch (_: Exception) {
                if (sessionScopeHolder != null && !sessionScopeHolder.isSessionActive) return@launch
                onMessage("Could not enhance prompt from critique. Please try again.")
            } finally {
                enhanceCoalescer.release(token)
                _uiState.update { it.copy(isEnhancing = false) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PromptFormScreen(
    viewModel: PromptFormViewModel,
    isGuestMode: Boolean,
    isOnline: Boolean = true,
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
    onSaved: (message: String) -> Unit,
    onPromptDeleted: (message: String) -> Unit = { msg ->
        onNavigateBack()
    },
    onReauthRequired: () -> Unit = {},
    onSignInRequested: () -> Unit = {},
    onShowMessage: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val missingPromptMessage by viewModel.missingPromptMessage.collectAsStateWithLifecycle()
    var categoryExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(missingPromptMessage) {
        val msg = missingPromptMessage
        if (msg != null) {
            viewModel.consumeMissingPromptMessage()
            onPromptDeleted(msg)
        }
    }

    BackHandler(enabled = !state.isSaving) {
        onNavigateBack()
    }

    AtmosphericBackground {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState)
            },
            bottomBar = {
                Surface(
                    color = FrostedCardWhite,
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .imePadding(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        HorizontalDivider(color = CardHairline.copy(alpha = 0.85f))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 720.dp)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                            Button(
                                onClick = {
                                    viewModel.save(
                                        onSuccess = onSaved,
                                        onError = onShowMessage,
                                    )
                                },
                                enabled = !state.isSaving && !state.isSynthesizing && !state.isEnhancing,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = InkPrimary,
                                    contentColor = Color.White,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("save_prompt_button"),
                            ) {
                                if (state.isSaving) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text("Saving…")
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(
                                            if (state.isNewEnhancedVersion) R.string.save_as_new_version else R.string.save_prompt,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .padding(
                        top = innerPadding.calculateTopPadding(),
                        bottom = innerPadding.calculateBottomPadding(),
                    ),
            ) {
                // Header bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, CardHairline),
                    ) {
                        IconButton(
                            onClick = onNavigateBack,
                            enabled = !state.isSaving,
                            modifier = Modifier.testTag("form_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = InkPrimary,
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(
                                when {
                                    state.isNewEnhancedVersion -> R.string.form_new_version_title
                                    state.isEditMode -> R.string.form_edit_title
                                    else -> R.string.form_create_title
                                },
                            ),
                            style = MaterialTheme.typography.headlineMedium,
                            color = InkPrimary,
                        )
                        Text(
                            text = when {
                                state.isNewEnhancedVersion -> "Saving creates a new prompt record; original stays intact"
                                isGuestMode -> "Guest Mode — saved locally on this device"
                                state.isEditMode -> "Saved snapshots stay intact when editing wording"
                                else -> "Store template metadata & rating"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary,
                        )
                    }
                }

                if (!isOnline && !isGuestMode) {
                    OfflineStatusBanner(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (state.enhancementSourceTitle != null) {
                        EnhancementSummaryCard(
                            sourceTitle = state.enhancementSourceTitle.orEmpty(),
                            addressedFindings = state.addressedFindings,
                            bindToTestFixture = state.enhancementBindToFixture,
                            autoParameterizedTerms = state.autoParameterizedTerms,
                            droppedVariables = state.droppedVariables,
                            variableRenames = state.variableRenames,
                        )
                    } else {
                        DraftFromIdeaCard(
                            ideaText = state.ideaText,
                            selectedPersona = state.selectedPersona,
                            selectedOutputFormat = state.selectedOutputFormat,
                            isExpanded = state.ideaExpanded,
                            isSynthesizing = state.isSynthesizing,
                            isSaving = state.isSaving || state.isEnhancing,
                            isGuestMode = isGuestMode,
                            errorMessage = state.synthesisError,
                            errorRequiresReauth = state.synthesisErrorRequiresReauth,
                            onToggleExpanded = viewModel::onToggleIdeaExpanded,
                            onIdeaTextChange = viewModel::onIdeaTextChange,
                            onTogglePersona = viewModel::onTogglePersona,
                            onToggleOutputFormat = viewModel::onToggleOutputFormat,
                            onGenerateClick = {
                                viewModel.synthesizeFromIdea(
                                    onMessage = onShowMessage,
                                    onReauthRequired = onReauthRequired,
                                )
                            },
                            onSignInRequested = onSignInRequested,
                        )
                        SynthesisInsightsStrip(
                            sourceModel = state.synthesisSourceModel,
                            isLocalFallback = state.synthesisIsLocalFallback,
                            assumptions = state.synthesisAssumptions,
                            detectedVariables = state.synthesisDetectedVariables,
                        )
                    }

                    if (state.enhancementSourceTitle == null &&
                        state.availableCritique.isNotEmpty() &&
                        state.isEditMode &&
                        !isGuestMode
                    ) {
                        if (state.critiqueIsStale) {
                            Text(
                                text = "Wording edited — save and re-evaluate in Test Bench to refresh AI Judge critique.",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary,
                                modifier = Modifier.testTag("form_critique_stale_hint"),
                            )
                        } else {
                            OutlinedButton(
                                onClick = {
                                    viewModel.enhanceFromCritique(
                                        onMessage = onShowMessage,
                                        onReauthRequired = onReauthRequired,
                                    )
                                },
                                enabled = !state.isEnhancing && !state.isSaving && !state.isSynthesizing,
                                shape = CircleShape,
                                border = BorderStroke(1.dp, IndigoPrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("form_enhance_from_critique_button"),
                            ) {
                                if (state.isEnhancing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = IndigoPrimary,
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(R.string.enhancing_in_progress))
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoFixHigh,
                                        contentDescription = null,
                                        tint = IndigoPrimary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.enhance_from_critique),
                                        color = IndigoPrimary,
                                    )
                                }
                            }
                        }
                    }

                    FrostedBentoCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 24.dp,
                        contentPadding = 18.dp,
                    ) {
                        // Title
                        Text(
                            text = "Title",
                            style = MaterialTheme.typography.labelLarge,
                            color = InkPrimary,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = state.title,
                            onValueChange = viewModel::onTitleChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("prompt_title_input"),
                            placeholder = { Text("e.g., SQL Query Optimizer", color = InkTertiary) },
                            isError = state.titleError != null,
                            supportingText = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(state.titleError ?: "3–80 characters")
                                    Text("${state.title.trim().length}/${PromptItem.MAX_TITLE_LEN}")
                                }
                            },
                            singleLine = true,
                            enabled = !state.isSaving,
                            shape = RoundedCornerShape(16.dp),
                            colors = formFieldColors(),
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Category dropdown
                        Text(
                            text = "Category",
                            style = MaterialTheme.typography.labelLarge,
                            color = InkPrimary,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        ExposedDropdownMenuBox(
                            expanded = categoryExpanded,
                            onExpandedChange = {
                                if (!state.isSaving) categoryExpanded = !categoryExpanded
                            },
                        ) {
                            OutlinedTextField(
                                value = state.category.label,
                                onValueChange = {},
                                readOnly = true,
                                enabled = !state.isSaving,
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded)
                                },
                                shape = RoundedCornerShape(16.dp),
                                colors = formFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                    .testTag("prompt_category_dropdown"),
                            )
                            ExposedDropdownMenu(
                                expanded = categoryExpanded,
                                onDismissRequest = { categoryExpanded = false },
                                containerColor = SolidCardWhite,
                            ) {
                                PromptCategory.entries.forEach { cat ->
                                    DropdownMenuItem(
                                        text = { Text(cat.label) },
                                        onClick = {
                                            viewModel.onCategoryChange(cat)
                                            categoryExpanded = false
                                        },
                                        modifier = Modifier.testTag("category_option_${cat.name.lowercase()}"),
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Version Notes
                        Text(
                            text = "Version Notes (optional)",
                            style = MaterialTheme.typography.labelLarge,
                            color = InkPrimary,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = state.versionNotes,
                            onValueChange = viewModel::onVersionNotesChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("prompt_version_notes_input"),
                            placeholder = { Text("e.g., v1.2 — stricter JSON rules", color = InkTertiary) },
                            textStyle = MonoCodeStyle,
                            singleLine = true,
                            enabled = !state.isSaving,
                            shape = RoundedCornerShape(16.dp),
                            colors = formFieldColors(),
                        )
                    }

                    // Prompt Body card
                    FrostedBentoCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 24.dp,
                        contentPadding = 18.dp,
                    ) {
                        Text(
                            text = "Prompt Body",
                            style = MaterialTheme.typography.labelLarge,
                            color = InkPrimary,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = state.promptText,
                            onValueChange = viewModel::onPromptTextChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("prompt_body_input"),
                            placeholder = {
                                Text(
                                    text = "Write the instruction template sent to Gemini…",
                                    color = InkTertiary,
                                    style = MonoCodeStyle,
                                )
                            },
                            textStyle = MonoCodeStyle,
                            minLines = 6,
                            maxLines = 14,
                            isError = state.promptError != null,
                            supportingText = state.promptError?.let { msg -> { Text(msg) } },
                            enabled = !state.isSaving,
                            shape = RoundedCornerShape(16.dp),
                            colors = formFieldColors(),
                        )
                        if (state.promptText.isNotBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            PlaceholderPreviewStrip(
                                detectedVariables = state.synthesisDetectedVariables,
                                completenessHints = state.synthesisCompletenessHints,
                            )
                        }
                    }

                    // Rating card
                    FrostedBentoCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 24.dp,
                        contentPadding = 18.dp,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    text = "Quality Rating",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = InkPrimary,
                                )
                                Text(
                                    text = "1.0 to 5.0 in 0.5 increments",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary,
                                )
                            }
                            RatingBadge(rating = state.rating)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        val ratingLabel = String.format(Locale.US, "%.1f", state.rating)
                        val sliderEnabled = !state.isSaving
                        Slider(
                            value = state.rating.toFloat(),
                            onValueChange = viewModel::onRatingChange,
                            valueRange = PromptItem.MIN_RATING.toFloat()..PromptItem.MAX_RATING.toFloat(),
                            steps = 7,
                            enabled = sliderEnabled,
                            colors = SliderDefaults.colors(
                                thumbColor = IndigoPrimary,
                                activeTrackColor = IndigoPrimary,
                                inactiveTrackColor = IndigoSoftContainer,
                            ),
                            thumb = {
                                Box(
                                    modifier = Modifier.size(48.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Surface(
                                        modifier = Modifier.size(24.dp),
                                        shape = CircleShape,
                                        color = if (sliderEnabled) IndigoPrimary else InkTertiary,
                                        border = BorderStroke(2.5.dp, Color.White),
                                        shadowElevation = 3.dp,
                                    ) {}
                                }
                            },
                            modifier = Modifier
                                .testTag("prompt_rating_slider")
                                .semantics {
                                    stateDescription = "$ratingLabel out of 5"
                                },
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("1.0", style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                            Text("3.0", style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                            Text("5.0", style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun formFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = SolidCardWhite,
    unfocusedContainerColor = SolidCardWhite.copy(alpha = 0.85f),
    focusedBorderColor = IndigoPrimary,
    unfocusedBorderColor = CardHairline,
)
