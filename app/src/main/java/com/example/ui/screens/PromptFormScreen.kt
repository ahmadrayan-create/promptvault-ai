package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.example.data.model.PromptCategory
import com.example.data.model.PromptFormValidator
import com.example.data.model.PromptItem
import com.example.data.model.PromptNotFoundException
import com.example.data.repository.PromptDataSource
import com.example.data.repository.SessionScopeHolder
import com.example.data.repository.friendlyFirestoreMessage
import com.example.ui.components.AtmosphericBackground
import com.example.ui.components.FrostedBentoCard
import com.example.ui.components.OfflineStatusBanner
import com.example.ui.components.RatingBadge
import androidx.compose.runtime.LaunchedEffect
import com.example.ui.theme.CardHairline
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.IndigoSoftContainer
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.SolidCardWhite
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
) {
    val isEditMode: Boolean get() = editingPromptId != null
}

class PromptFormViewModel(
    private val repository: PromptDataSource,
    initialPrompt: PromptItem?,
    private val sessionScopeHolder: SessionScopeHolder? = null,
) : ViewModel() {

    private val activeScope = sessionScopeHolder?.scope ?: viewModelScope

    private val _uiState = MutableStateFlow(
        if (initialPrompt != null) {
            PromptFormUiState(
                editingPromptId = initialPrompt.id,
                title = initialPrompt.title,
                category = initialPrompt.resolvedCategory(),
                promptText = initialPrompt.promptText,
                versionNotes = initialPrompt.versionNotes,
                rating = initialPrompt.safeRating(),
            )
        } else {
            PromptFormUiState()
        },
    )
    val uiState: StateFlow<PromptFormUiState> = _uiState.asStateFlow()

    private val _missingPromptMessage = MutableStateFlow<String?>(null)
    val missingPromptMessage: StateFlow<String?> = _missingPromptMessage.asStateFlow()

    init {
        val editId = initialPrompt?.id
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
        _uiState.update { it.copy(promptText = value.take(PromptItem.MAX_PROMPT_LEN), promptError = null) }
    }

    fun onVersionNotesChange(value: String) {
        _uiState.update { it.copy(versionNotes = value.take(PromptItem.MAX_VERSION_NOTES_LEN)) }
    }

    fun onRatingChange(rawValue: Float) {
        val snapped = PromptItem.clampRatingToHalfStep(rawValue.toDouble())
        _uiState.update { it.copy(rating = snapped) }
    }

    fun save(
        onSuccess: (message: String) -> Unit,
        onError: (message: String) -> Unit,
    ) {
        val current = _uiState.value
        if (current.isSaving) return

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
                                if (state.isEditMode) R.string.form_edit_title else R.string.form_create_title,
                            ),
                            style = MaterialTheme.typography.headlineMedium,
                            color = InkPrimary,
                        )
                        Text(
                            text = when {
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
                        Slider(
                            value = state.rating.toFloat(),
                            onValueChange = viewModel::onRatingChange,
                            valueRange = PromptItem.MIN_RATING.toFloat()..PromptItem.MAX_RATING.toFloat(),
                            steps = 7,
                            enabled = !state.isSaving,
                            colors = SliderDefaults.colors(
                                thumbColor = IndigoPrimary,
                                activeTrackColor = IndigoPrimary,
                                inactiveTrackColor = IndigoSoftContainer,
                            ),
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

                    Spacer(modifier = Modifier.height(4.dp))

                    Button(
                        onClick = {
                            viewModel.save(
                                onSuccess = onSaved,
                                onError = onShowMessage,
                            )
                        },
                        enabled = !state.isSaving,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = InkPrimary,
                            contentColor = Color.White,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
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
                            Text(stringResource(R.string.save_prompt))
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))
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
