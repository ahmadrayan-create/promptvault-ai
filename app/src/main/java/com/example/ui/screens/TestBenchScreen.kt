package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.compose.runtime.LaunchedEffect
import com.example.R
import com.example.data.model.EvalErrorCategory
import com.example.data.model.EvalRunState
import com.example.data.model.IdeaSynthesisPolicy
import com.example.data.model.JudgeRunState
import com.example.data.model.PromptEnhancementPrefill
import com.example.data.model.PromptItem
import com.example.data.model.PromptNotFoundException
import com.example.data.network.GeminiEvalException
import com.example.data.network.GeminiEvalService
import com.example.data.network.RequestCoalescer
import com.example.data.repository.PromptDataSource
import com.example.data.repository.SessionScopeHolder
import com.example.data.repository.friendlyFirestoreMessage
import com.example.ui.components.AtmosphericBackground
import com.example.ui.components.CategoryBadge
import com.example.ui.components.FrostedBentoCard
import com.example.ui.components.GuestModeBadge
import com.example.ui.components.JudgeCritiqueCard
import com.example.ui.components.LatencyBadge
import com.example.ui.components.OfflineStatusBanner
import com.example.ui.components.RatingBadge
import com.example.ui.components.VersionTag
import com.example.ui.theme.CardHairline
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.IndigoSoftContainer
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.LatencyFastFg
import com.example.ui.theme.MonoBadgeStyle
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.SolidCardWhite
import com.example.ui.theme.SubtleSurfaceTint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TestBenchUiState(
    val prompt: PromptItem,
    val testInput: String = "",
    val runState: EvalRunState = EvalRunState.Idle,
    val displayedOutput: String? = prompt.lastOutput,
    val displayedLatencyMs: Int? = prompt.lastLatencyMs,
    val hasUnsavedSnapshot: Boolean = false,
    val lastModelUsed: String? = null,
    val isSavingSnapshot: Boolean = false,
    // Separate AI Judge state — never overwrites manual `prompt.rating`.
    val judgeState: JudgeRunState = JudgeRunState.Idle,
    val displayedJudgeScore: Double? = prompt.judgeScore,
    val displayedJudgeVerdict: String? = prompt.judgeVerdict,
    val displayedJudgeCritique: List<String> = prompt.judgeCritique,
    val displayedJudgeLatencyMs: Int? = prompt.judgeLatencyMs,
    val displayedJudgeModel: String? = prompt.judgeModel,
    val judgeIsStale: Boolean = false,
    val judgeStaleReason: String? = null,
    val judgedTestInputSnapshot: String? = null,
    val judgedOutputSnapshot: String? = null,
    val lastRunTestInput: String? = null,
    val bindToTestFixture: Boolean = false,
    val isEnhancing: Boolean = false,
)

class TestBenchViewModel(
    initialPrompt: PromptItem,
    private val repository: PromptDataSource,
    private val evalService: GeminiEvalService?,
    private val sessionScopeHolder: SessionScopeHolder? = null,
) : ViewModel() {

    val isGuestMode: Boolean get() = repository.isLocalOnly || evalService == null
    private val activeScope = sessionScopeHolder?.scope ?: viewModelScope
    private val requestCoalescer = RequestCoalescer()
    private val judgeCoalescer = RequestCoalescer()
    private val enhanceCoalescer = RequestCoalescer()

    private val _uiState = MutableStateFlow(TestBenchUiState(prompt = initialPrompt))
    val uiState: StateFlow<TestBenchUiState> = _uiState.asStateFlow()

    // Rotation-safe hoisted in-flight locks paired with RequestCoalescer idempotency tokens.
    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _isJudging = MutableStateFlow(false)
    val isJudging: StateFlow<Boolean> = _isJudging.asStateFlow()

    private val _missingPromptMessage = MutableStateFlow<String?>(null)
    val missingPromptMessage: StateFlow<String?> = _missingPromptMessage.asStateFlow()

    private var lastWasOfflineError = false

    init {
        if (initialPrompt.id.isNotBlank()) {
            activeScope.launch {
                val existsResult = repository.documentExists(initialPrompt.id)
                if (existsResult.getOrNull() == false) {
                    _missingPromptMessage.value = "This prompt was deleted"
                }
            }
        }
    }

    fun consumeMissingPromptMessage() {
        _missingPromptMessage.value = null
    }

    fun onTestInputChange(value: String) {
        _uiState.update { state ->
            val hasDisplayedJudge = state.displayedJudgeScore != null || state.displayedJudgeCritique.isNotEmpty()
            val cleanNext = value.trim()
            val judgedInput = state.judgedTestInputSnapshot
            val outputChanged = state.judgedOutputSnapshot != null && state.displayedOutput != state.judgedOutputSnapshot
            val inputDiverged = hasDisplayedJudge && judgedInput != null && cleanNext != judgedInput
            state.copy(
                testInput = value,
                judgeIsStale = state.judgeIsStale.takeIf { outputChanged || (hasDisplayedJudge && judgedInput == null) }
                    ?: inputDiverged,
                judgeStaleReason = when {
                    outputChanged -> state.judgeStaleReason
                    inputDiverged -> "Test input changed — re-run and Re-Judge before enhancing."
                    else -> null
                },
            )
        }
    }

    fun onBindToFixtureChange(enabled: Boolean) {
        _uiState.update { it.copy(bindToTestFixture = enabled) }
    }

    /**
     * Clears active in-memory judge state when a new evaluation completes so a previous
     * critique can never be displayed or fed into **Enhance from Critique** for a new output.
     * Persisted Firestore/Room judge fields stay untouched until a fresh judge run succeeds.
     */
    internal fun invalidateJudgeForNewRun() {
        _uiState.update { state ->
            val hadJudge = state.displayedJudgeScore != null ||
                state.displayedJudgeVerdict != null ||
                state.displayedJudgeCritique.isNotEmpty()
            state.copy(
                judgeState = JudgeRunState.Idle,
                displayedJudgeScore = null,
                displayedJudgeVerdict = null,
                displayedJudgeCritique = emptyList(),
                displayedJudgeLatencyMs = null,
                displayedJudgeModel = null,
                judgeIsStale = hadJudge,
                judgeStaleReason = if (hadJudge) {
                    "Re-run completed — previous AI Judge rating cleared. Tap Rate with AI Judge to evaluate this output."
                } else {
                    null
                },
                judgedTestInputSnapshot = null,
                judgedOutputSnapshot = null,
                bindToTestFixture = false,
            )
        }
    }

    fun onConnectivityChanged(isOnline: Boolean, onMessage: (String) -> Unit) {
        if (isOnline && lastWasOfflineError) {
            lastWasOfflineError = false
            // Auto-clear offline error and retry once when connectivity is restored.
            if (_uiState.value.runState is EvalRunState.Error &&
                (_uiState.value.runState as EvalRunState.Error).category == EvalErrorCategory.OFFLINE
            ) {
                runPrompt(onMessage = onMessage)
            }
        }
    }

    fun runPrompt(onMessage: (String) -> Unit) {
        val service = evalService
        if (service == null || repository.isLocalOnly) {
            onMessage("Sign in with Google to run live Gemini evaluations.")
            return
        }
        val token = requestCoalescer.tryAcquire() ?: return
        val current = _uiState.value

        _isRunning.value = true
        lastWasOfflineError = false
        _uiState.update { it.copy(runState = EvalRunState.Loading) }

        activeScope.launch {
            try {
                val completion = service.runEvaluation(
                    promptText = current.prompt.promptText,
                    testInput = current.testInput,
                    sessionGuard = { sessionScopeHolder?.isSessionActive ?: true },
                    onChunk = { accumulated, elapsedMs ->
                        if (sessionScopeHolder != null && !sessionScopeHolder.isSessionActive) return@runEvaluation
                        _uiState.update {
                            it.copy(
                                runState = EvalRunState.Streaming(accumulated, elapsedMs),
                                displayedOutput = accumulated,
                                displayedLatencyMs = elapsedMs,
                            )
                        }
                    },
                    onFallback = { fallbackModel ->
                        if (sessionScopeHolder == null || sessionScopeHolder.isSessionActive) {
                            onMessage("Primary model busy — switching to $fallbackModel.")
                        }
                    },
                )
                if (sessionScopeHolder != null && !sessionScopeHolder.isSessionActive) return@launch
                _uiState.update { state ->
                    val hadJudge = state.displayedJudgeScore != null ||
                        state.displayedJudgeVerdict != null ||
                        state.displayedJudgeCritique.isNotEmpty()
                    state.copy(
                        runState = EvalRunState.Success(
                            text = completion.text,
                            latencyMs = completion.latencyMs,
                            modelUsed = completion.modelUsed,
                        ),
                        displayedOutput = completion.text,
                        displayedLatencyMs = completion.latencyMs,
                        lastModelUsed = completion.modelUsed,
                        lastRunTestInput = current.testInput.trim(),
                        hasUnsavedSnapshot = true,
                        // Invalidate stale active judge rating whenever a new output is generated.
                        judgeState = JudgeRunState.Idle,
                        displayedJudgeScore = null,
                        displayedJudgeVerdict = null,
                        displayedJudgeCritique = emptyList(),
                        displayedJudgeLatencyMs = null,
                        displayedJudgeModel = null,
                        judgeIsStale = hadJudge,
                        judgeStaleReason = if (hadJudge) {
                            "Re-run completed — previous AI Judge rating cleared. Tap Rate with AI Judge to evaluate this output."
                        } else {
                            null
                        },
                        judgedTestInputSnapshot = null,
                        judgedOutputSnapshot = null,
                        bindToTestFixture = false,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: GeminiEvalException) {
                if (sessionScopeHolder != null && !sessionScopeHolder.isSessionActive) return@launch
                lastWasOfflineError = e.category == EvalErrorCategory.OFFLINE
                // Preserve any previously saved or rendered output when a run fails or times out.
                _uiState.update {
                    it.copy(
                        runState = EvalRunState.Error(
                            message = e.message,
                            isOffline = e.isOffline,
                            category = e.category,
                            canRetry = e.canRetry,
                            requiresReauth = e.requiresReauth,
                        ),
                    )
                }
                if (e.category != EvalErrorCategory.OFFLINE) {
                    onMessage(e.message)
                }
            } catch (_: Exception) {
                if (sessionScopeHolder != null && !sessionScopeHolder.isSessionActive) return@launch
                val msg = "Evaluation failed. Please check connectivity and try again."
                _uiState.update {
                    it.copy(
                        runState = EvalRunState.Error(
                            message = msg,
                            category = EvalErrorCategory.UNKNOWN,
                            canRetry = true,
                        ),
                    )
                }
                onMessage(msg)
            } finally {
                requestCoalescer.release(token)
                _isRunning.value = false
            }
        }
    }

    /**
     * Separate atomic transactional snapshot update: writes ONLY `lastOutput`, `lastLatencyMs`,
     * and `updatedAt` (via serverTimestamp). Aborts cleanly if document was deleted mid-flight.
     */
    fun saveSnapshot(
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit,
    ) {
        val current = _uiState.value
        val output = current.displayedOutput
        val latency = current.displayedLatencyMs
        if (current.isSavingSnapshot || output.isNullOrBlank() || latency == null) return

        _uiState.update { it.copy(isSavingSnapshot = true) }
        activeScope.launch {
            val result = repository.saveSnapshot(
                promptId = current.prompt.id,
                output = output,
                latencyMs = latency,
            )
            if (sessionScopeHolder != null && !sessionScopeHolder.isSessionActive) return@launch
            _uiState.update { state ->
                if (result.isSuccess) {
                    state.copy(
                        isSavingSnapshot = false,
                        hasUnsavedSnapshot = false,
                        prompt = state.prompt.copy(
                            lastOutput = output,
                            lastLatencyMs = latency,
                        ),
                    )
                } else {
                    state.copy(isSavingSnapshot = false)
                }
            }
            result.onSuccess {
                onSuccess(
                    if (repository.isLocalOnly) {
                        "Local snapshot saved ($latency ms)."
                    } else {
                        "Snapshot saved ($latency ms)."
                    },
                )
            }.onFailure { err ->
                if (err is PromptNotFoundException) {
                    _missingPromptMessage.value = "This prompt no longer exists"
                } else {
                    onError(
                        if (repository.isLocalOnly) {
                            "Failed to save local snapshot."
                        } else {
                            friendlyFirestoreMessage(err, "Failed to save snapshot.")
                        },
                    )
                }
            }
        }
    }

    /**
     * Runs structured AI Judge rubric evaluation over `(promptText, testInput, displayedOutput)`
     * and persists ONLY judge fields (never overwrites human-authored `rating` or snapshot).
     */
    fun rateWithAiJudge(
        onMessage: (String) -> Unit,
        onReauthRequired: () -> Unit = {},
    ) {
        val service = evalService
        if (service == null || repository.isLocalOnly) {
            onMessage("Sign in with Google to run AI Judge ratings and critique-driven prompt enhancements.")
            return
        }
        val current = _uiState.value
        val output = current.displayedOutput?.takeIf { it.isNotBlank() }
        if (output == null) {
            onMessage("Run the prompt first before rating with AI Judge.")
            return
        }
        val token = judgeCoalescer.tryAcquire() ?: return
        _isJudging.value = true
        _uiState.update { it.copy(judgeState = JudgeRunState.Running) }

        activeScope.launch {
            try {
                val evaluation = service.runJudgeEvaluation(
                    promptText = current.prompt.promptText,
                    testInput = current.testInput,
                    modelOutput = output,
                    sessionGuard = { sessionScopeHolder?.isSessionActive ?: true },
                    onFallback = { fallbackModel ->
                        if (sessionScopeHolder == null || sessionScopeHolder.isSessionActive) {
                            onMessage("AI Judge switched to $fallbackModel.")
                        }
                    },
                )
                if (sessionScopeHolder != null && !sessionScopeHolder.isSessionActive) return@launch

                // Persist judge metadata via isolated transaction; never overwrite manual rating.
                val persistResult = repository.saveJudgeEvaluation(
                    promptId = current.prompt.id,
                    score = evaluation.score,
                    verdict = evaluation.verdict,
                    critique = evaluation.critique,
                    latencyMs = evaluation.latencyMs,
                    modelUsed = evaluation.modelUsed,
                )
                if (sessionScopeHolder != null && !sessionScopeHolder.isSessionActive) return@launch

                _uiState.update { state ->
                    state.copy(
                        judgeState = JudgeRunState.Success(evaluation),
                        displayedJudgeScore = evaluation.score,
                        displayedJudgeVerdict = evaluation.verdict,
                        displayedJudgeCritique = evaluation.critique,
                        displayedJudgeLatencyMs = evaluation.latencyMs,
                        displayedJudgeModel = evaluation.modelUsed,
                        judgeIsStale = false,
                        judgeStaleReason = null,
                        judgedTestInputSnapshot = current.testInput.trim(),
                        judgedOutputSnapshot = output,
                        prompt = state.prompt.copy(
                            judgeScore = evaluation.score,
                            judgeVerdict = evaluation.verdict,
                            judgeCritique = evaluation.critique,
                            judgeLatencyMs = evaluation.latencyMs,
                            judgeModel = evaluation.modelUsed,
                        ),
                    )
                }

                persistResult.onSuccess {
                    onMessage("AI Judge rated ${evaluation.score} · ${evaluation.verdict} (manual rating unchanged).")
                }.onFailure { err ->
                    if (err is PromptNotFoundException) {
                        _missingPromptMessage.value = "This prompt no longer exists"
                    } else {
                        onMessage("Rated locally, but failed to save judge metadata.")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: GeminiEvalException) {
                if (sessionScopeHolder != null && !sessionScopeHolder.isSessionActive) return@launch
                _uiState.update {
                    it.copy(
                        judgeState = JudgeRunState.Error(
                            message = e.message,
                            isOffline = e.isOffline,
                            category = e.category,
                            canRetry = e.canRetry,
                            requiresReauth = e.requiresReauth,
                        ),
                    )
                }
                if (e.requiresReauth) onReauthRequired()
                if (e.category != EvalErrorCategory.OFFLINE) onMessage(e.message)
            } catch (_: Exception) {
                if (sessionScopeHolder != null && !sessionScopeHolder.isSessionActive) return@launch
                val msg = "AI Judge failed. Please check connectivity and try again."
                _uiState.update {
                    it.copy(
                        judgeState = JudgeRunState.Error(
                            message = msg,
                            category = EvalErrorCategory.UNKNOWN,
                            canRetry = true,
                        ),
                    )
                }
                onMessage(msg)
            } finally {
                judgeCoalescer.release(token)
                _isJudging.value = false
            }
        }
    }

    /**
     * Generates a critique-driven revision draft and delivers it via [onDraftReady] so
     * `PromptFormScreen` opens as a **Save as New Version** flow without clobbering the original.
     */
    fun enhanceFromCritique(
        onDraftReady: (PromptEnhancementPrefill) -> Unit,
        onMessage: (String) -> Unit,
        onReauthRequired: () -> Unit = {},
    ) {
        val service = evalService
        if (service == null || repository.isLocalOnly) {
            onMessage("Sign in with Google to run AI Judge ratings and critique-driven prompt enhancements.")
            return
        }
        val current = _uiState.value
        val critique = current.displayedJudgeCritique
        if (current.judgeIsStale) {
            onMessage("AI Judge rating is outdated for the current input or output. Re-Judge first.")
            return
        }
        if (critique.isEmpty()) {
            onMessage("Run AI Judge first to produce critique findings.")
            return
        }
        val token = enhanceCoalescer.tryAcquire() ?: return
        _uiState.update { it.copy(isEnhancing = true) }

        val fixtureInput = (current.judgedTestInputSnapshot ?: current.lastRunTestInput ?: current.testInput).trim()
        val bindFixture = current.bindToTestFixture

        activeScope.launch {
            try {
                val draft = service.runPromptEnhancement(
                    promptText = current.prompt.promptText,
                    latestOutput = current.displayedOutput,
                    judgeCritique = critique,
                    testInput = fixtureInput,
                    bindToTestFixture = bindFixture,
                    sessionGuard = { sessionScopeHolder?.isSessionActive ?: true },
                    onFallback = { fallbackModel ->
                        if (sessionScopeHolder == null || sessionScopeHolder.isSessionActive) {
                            onMessage("Enhancer switched to $fallbackModel.")
                        }
                    },
                )
                if (sessionScopeHolder != null && !sessionScopeHolder.isSessionActive) return@launch
                onDraftReady(
                    PromptEnhancementPrefill(
                        sourcePrompt = current.prompt,
                        revisedPromptText = draft.revisedPromptText,
                        suggestedVersionNotes = draft.suggestedVersionNotes,
                        addressedFindings = draft.addressedFindings,
                        originalCritique = critique,
                        testInputContext = fixtureInput,
                        bindToTestFixture = draft.bindToTestFixture,
                        preservedVariables = draft.preservedVariables,
                        droppedVariables = draft.droppedVariables,
                        variableRenames = draft.variableRenames,
                        autoParameterizedTerms = draft.autoParameterizedTerms,
                    ),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: GeminiEvalException) {
                if (sessionScopeHolder != null && !sessionScopeHolder.isSessionActive) return@launch
                if (e.requiresReauth) onReauthRequired()
                if (e.category != EvalErrorCategory.OFFLINE) onMessage(e.message)
            } catch (_: Exception) {
                if (sessionScopeHolder != null && !sessionScopeHolder.isSessionActive) return@launch
                onMessage("Could not generate enhancement draft. Please try again.")
            } finally {
                enhanceCoalescer.release(token)
                _uiState.update { it.copy(isEnhancing = false) }
            }
        }
    }
}

@Suppress("DEPRECATION")
@Composable
fun TestBenchScreen(
    viewModel: TestBenchViewModel,
    isGuestMode: Boolean,
    isOnline: Boolean = true,
    isUpgradeBusy: Boolean = false,
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
    onSignInToRunClick: () -> Unit,
    onOpenEnhancedDraft: (PromptEnhancementPrefill) -> Unit = {},
    onNewFromIdeaClick: () -> Unit = {},
    onPromptDeleted: (String) -> Unit = { onNavigateBack() },
    onReauthRequired: () -> Unit = onSignInToRunClick,
    onShowMessage: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isRunning by viewModel.isRunning.collectAsStateWithLifecycle()
    val isJudging by viewModel.isJudging.collectAsStateWithLifecycle()
    val missingPromptMessage by viewModel.missingPromptMessage.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    var previewExpanded by remember(state.prompt.id) { mutableStateOf(false) }
    var copiedFeedback by remember { mutableStateOf(false) }
    val templateVariables = remember(state.prompt.promptText) {
        IdeaSynthesisPolicy.extractVariables(state.prompt.promptText)
    }

    LaunchedEffect(copiedFeedback) {
        if (copiedFeedback) {
            delay(1500L)
            copiedFeedback = false
        }
    }

    LaunchedEffect(missingPromptMessage) {
        val msg = missingPromptMessage
        if (msg != null) {
            viewModel.consumeMissingPromptMessage()
            onPromptDeleted(msg)
        }
    }

    LaunchedEffect(isOnline) {
        if (!isGuestMode) {
            viewModel.onConnectivityChanged(isOnline = isOnline, onMessage = onShowMessage)
        }
    }

    val hasTelemetry = state.displayedLatencyMs != null || !state.displayedOutput.isNullOrBlank()
    val canSaveSnapshot = state.hasUnsavedSnapshot &&
        !state.displayedOutput.isNullOrBlank() &&
        state.displayedLatencyMs != null &&
        !isRunning &&
        !state.isSavingSnapshot

    BackHandler {
        onNavigateBack()
    }

    AtmosphericBackground {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.navigationBarsPadding().imePadding(),
                )
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .padding(top = innerPadding.calculateTopPadding())
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                // Top bar with back button, prompt title, and tinted category pill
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
                            modifier = Modifier.testTag("test_bench_back_button"),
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
                            text = state.prompt.title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = InkPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.test_bench_title),
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary,
                        )
                    }
                    CategoryBadge(
                        category = state.prompt.resolvedCategory(),
                        isUncategorized = state.prompt.isUncategorized,
                        modifier = Modifier.padding(end = 8.dp),
                    )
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
                    // Collapsible read-only prompt preview card
                    FrostedBentoCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
                        cornerRadius = 24.dp,
                        contentPadding = 16.dp,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { previewExpanded = !previewExpanded }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Prompt template",
                                style = MaterialTheme.typography.titleSmall,
                                color = InkPrimary,
                            )
                            RatingBadge(rating = state.prompt.safeRating())
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                VersionTag(versionNotes = state.prompt.versionNotes)
                            }
                            IconButton(
                                onClick = { previewExpanded = !previewExpanded },
                                modifier = Modifier.testTag("toggle_prompt_preview_button"),
                            ) {
                                Icon(
                                    imageVector = if (previewExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = if (previewExpanded) "Collapse prompt preview" else "Expand prompt preview",
                                    tint = InkSecondary,
                                )
                            }
                        }
                        AnimatedVisibility(visible = previewExpanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(SubtleSurfaceTint, RoundedCornerShape(14.dp))
                                        .padding(12.dp),
                                ) {
                                    SelectionContainer {
                                        Text(
                                            text = state.prompt.promptText,
                                            style = MonoCodeStyle,
                                            color = InkPrimary,
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = onNewFromIdeaClick,
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, CardHairline),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("test_bench_new_from_idea_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = IndigoPrimary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.new_from_idea),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = IndigoPrimary,
                                    )
                                }
                            }
                        }
                    }

                    // Test Input + Full-width Indigo Run Prompt Button (or Guest AI sign-in gate)
                    if (isGuestMode) {
                        FrostedBentoCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("guest_ai_gate_card"),
                            cornerRadius = 24.dp,
                            contentPadding = 18.dp,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(IndigoSoftContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = IndigoPrimary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    GuestModeBadge()
                                    Text(
                                        text = stringResource(R.string.guest_ai_gate_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = InkPrimary,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.guest_ai_gate_message),
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary,
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = onSignInToRunClick,
                                enabled = !isUpgradeBusy,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = InkPrimary,
                                    contentColor = Color.White,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("guest_gate_sign_in_button"),
                            ) {
                                if (isUpgradeBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.sign_in_google),
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        }
                    } else {
                        FrostedBentoCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 24.dp,
                            contentPadding = 16.dp,
                        ) {
                            Text(
                                text = "Test Input (Optional)",
                                style = MaterialTheme.typography.labelLarge,
                                color = InkPrimary,
                            )
                            if (templateVariables.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Template placeholders: ${templateVariables.joinToString(", ") { "{{$it}}" }}",
                                    style = MonoBadgeStyle,
                                    color = IndigoPrimary,
                                    modifier = Modifier.testTag("test_bench_placeholders_hint"),
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = state.testInput,
                                onValueChange = viewModel::onTestInputChange,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("test_input_field"),
                                placeholder = {
                                    Text(
                                        text = "Paste sample code, context, or user text…",
                                        color = InkTertiary,
                                    )
                                },
                                minLines = 3,
                                maxLines = 6,
                                enabled = !isRunning,
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = SolidCardWhite,
                                    unfocusedContainerColor = SolidCardWhite.copy(alpha = 0.85f),
                                    focusedBorderColor = IndigoPrimary,
                                    unfocusedBorderColor = CardHairline,
                                ),
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = { viewModel.runPrompt(onMessage = onShowMessage) },
                                enabled = !isRunning,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = IndigoPrimary,
                                    contentColor = Color.White,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("run_prompt_button"),
                            ) {
                                if (isRunning) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = if (state.runState is EvalRunState.Streaming) "Streaming response…" else "Running prompt…",
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.run_prompt),
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        }
                    }

                    // 3-Way Error Banner (preserves prior output on screen; never retries 401/403)
                    val errState = state.runState as? EvalRunState.Error
                    AnimatedVisibility(visible = errState != null) {
                        errState?.let { err ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth().testTag("test_bench_error_banner"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        if (err.isOffline) {
                                            Icon(
                                                imageVector = Icons.Rounded.WifiOff,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                        Text(
                                            text = err.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    if (err.requiresReauth) {
                                        Button(
                                            onClick = onReauthRequired,
                                            shape = CircleShape,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = InkPrimary,
                                                contentColor = Color.White,
                                            ),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("error_reauth_button"),
                                        ) {
                                            Text("Sign in again")
                                        }
                                    } else if (err.canRetry && !err.isOffline) {
                                        OutlinedButton(
                                            onClick = { viewModel.runPrompt(onMessage = onShowMessage) },
                                            enabled = !isRunning,
                                            shape = CircleShape,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("error_retry_button"),
                                        ) {
                                            Text(
                                                text = "Retry",
                                                color = MaterialTheme.colorScheme.error,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Live Telemetry Bar (shown when a run completes or a saved snapshot exists)
                    AnimatedVisibility(visible = hasTelemetry) {
                        FrostedBentoCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 20.dp,
                            contentPadding = 12.dp,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                LatencyBadge(
                                    latencyMs = state.displayedLatencyMs,
                                    isLiveStreaming = isRunning,
                                )
                                Spacer(modifier = Modifier.weight(1f))
                                if (!state.displayedOutput.isNullOrBlank()) {
                                    IconButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(state.displayedOutput.orEmpty()))
                                            copiedFeedback = true
                                            onShowMessage("Output copied to clipboard.")
                                        },
                                        modifier = Modifier.testTag("copy_output_button"),
                                    ) {
                                        Icon(
                                            imageVector = if (copiedFeedback) Icons.Rounded.Check else Icons.Outlined.ContentCopy,
                                            contentDescription = if (copiedFeedback) "Output copied" else stringResource(R.string.cd_copy_output),
                                            tint = if (copiedFeedback) LatencyFastFg else InkSecondary,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                }
                                Button(
                                    onClick = {
                                        viewModel.saveSnapshot(
                                            onSuccess = onShowMessage,
                                            onError = onShowMessage,
                                        )
                                    },
                                    enabled = canSaveSnapshot,
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = IndigoPrimary,
                                        contentColor = Color.White,
                                        disabledContainerColor = IndigoPrimary.copy(alpha = 0.08f),
                                        disabledContentColor = InkSecondary.copy(alpha = 0.50f),
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("save_snapshot_button"),
                                ) {
                                    if (state.isSavingSnapshot) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = IndigoPrimary,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Outlined.BookmarkAdd,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.save_snapshot),
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Selectable Plain-Text Output Card
                    FrostedBentoCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
                        cornerRadius = 24.dp,
                        contentPadding = 16.dp,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = when {
                                    state.runState is EvalRunState.Streaming -> "Streaming output…"
                                    state.hasUnsavedSnapshot -> "Live output (unsaved)"
                                    !state.displayedOutput.isNullOrBlank() -> "Saved snapshot"
                                    else -> "Output"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = InkPrimary,
                            )
                            state.lastModelUsed?.let { model ->
                                Text(
                                    text = model,
                                    style = MonoBadgeStyle,
                                    color = InkSecondary,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(SubtleSurfaceTint, RoundedCornerShape(16.dp))
                                .padding(14.dp),
                        ) {
                            val outputText = state.displayedOutput
                            if (state.runState is EvalRunState.Loading && outputText.isNullOrBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = IndigoPrimary,
                                    )
                                    Text(
                                        text = "Waiting for Gemini response…",
                                        style = MonoCodeStyle,
                                        color = InkSecondary,
                                    )
                                }
                            } else if (!outputText.isNullOrBlank()) {
                                SelectionContainer {
                                    Text(
                                        text = outputText,
                                        style = MonoCodeStyle,
                                        color = InkPrimary,
                                        modifier = Modifier.testTag("test_bench_output_text"),
                                    )
                                }
                            } else {
                                Text(
                                    text = "Run the prompt to capture a live response and latency reading.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary,
                                )
                            }
                        }
                    }

                    // AI Judge Rubric Card (separate from manual rating; gated in Guest Mode)
                    val canRateWithJudge = !state.displayedOutput.isNullOrBlank() && !isRunning
                    if (canRateWithJudge || state.displayedJudgeScore != null || state.judgeIsStale) {
                        JudgeCritiqueCard(
                            score = state.displayedJudgeScore,
                            verdict = state.displayedJudgeVerdict,
                            critique = state.displayedJudgeCritique,
                            latencyMs = state.displayedJudgeLatencyMs,
                            modelUsed = state.displayedJudgeModel,
                            canRate = canRateWithJudge,
                            isJudging = isJudging,
                            isEnhancing = state.isEnhancing,
                            isGuestMode = isGuestMode,
                            isJudgeStale = state.judgeIsStale,
                            judgeStaleReason = state.judgeStaleReason,
                            bindToTestFixture = state.bindToTestFixture,
                            hasTestInput = state.testInput.isNotBlank() || !state.lastRunTestInput.isNullOrBlank(),
                            onBindToFixtureChange = viewModel::onBindToFixtureChange,
                            onRateClick = {
                                viewModel.rateWithAiJudge(
                                    onMessage = onShowMessage,
                                    onReauthRequired = onReauthRequired,
                                )
                            },
                            onEnhanceClick = {
                                viewModel.enhanceFromCritique(
                                    onDraftReady = onOpenEnhancedDraft,
                                    onMessage = onShowMessage,
                                    onReauthRequired = onReauthRequired,
                                )
                            },
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }
    }
}
