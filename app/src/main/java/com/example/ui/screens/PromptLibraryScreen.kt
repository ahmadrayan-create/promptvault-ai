package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterAltOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.model.LibraryFilter
import com.example.data.model.PromptItem
import com.example.data.model.PromptLibraryState
import com.example.data.repository.PromptDataSource
import com.example.data.repository.SessionScopeHolder
import com.example.data.repository.friendlyFirestoreMessage
import com.example.ui.components.AtmosphericBackground
import com.example.ui.components.CategoryBadge
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.FilterPillChip
import com.example.ui.components.FloatingCreateDock
import com.example.ui.components.FrostedBentoCard
import com.example.ui.components.GuestModeBadge
import com.example.ui.components.JudgeScoreBadge
import com.example.ui.components.LatencyBadge
import com.example.ui.components.OfflineStatusBanner
import com.example.ui.components.RatingBadge
import com.example.ui.components.UserAvatar
import com.example.ui.components.VersionTag
import com.example.ui.theme.CardHairline
import com.example.ui.theme.FrostedCardWhite
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.IndigoSoftContainer
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.MonoBadgeStyle
import com.example.ui.theme.OnIndigoSoft
import com.example.ui.theme.SolidCardWhite
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PromptLibraryViewModel(
    private val userId: String,
    private val repository: PromptDataSource,
    private val sessionScopeHolder: SessionScopeHolder? = null,
) : ViewModel() {

    private val activeScope = sessionScopeHolder?.scope ?: viewModelScope

    val libraryState: StateFlow<PromptLibraryState> = repository.observePrompts(userId)
        .map<List<PromptItem>, PromptLibraryState> { PromptLibraryState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(
                PromptLibraryState.Error(
                    friendlyFirestoreMessage(rootError, "Failed to load your prompts."),
                ),
            )
        }
        .stateIn(
            scope = activeScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = PromptLibraryState.Loading,
        )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFilter = MutableStateFlow(LibraryFilter.All)
    val selectedFilter: StateFlow<LibraryFilter> = _selectedFilter.asStateFlow()

    private val _deletingPromptId = MutableStateFlow<String?>(null)
    val deletingPromptId: StateFlow<String?> = _deletingPromptId.asStateFlow()

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun onFilterSelected(filter: LibraryFilter) {
        _selectedFilter.value = filter
    }

    fun resetFilters() {
        _searchQuery.value = ""
        _selectedFilter.value = LibraryFilter.All
    }

    fun deletePrompt(prompt: PromptItem, onResult: (Result<Unit>) -> Unit) {
        if (_deletingPromptId.value != null) return
        _deletingPromptId.value = prompt.id
        viewModelScope.launch {
            val result = repository.deletePrompt(prompt.id)
            _deletingPromptId.value = null
            onResult(result)
        }
    }
}

@Composable
fun PromptLibraryScreen(
    viewModel: PromptLibraryViewModel,
    userEmail: String?,
    userDisplayName: String? = null,
    userPhotoUrl: String? = null,
    isGuestMode: Boolean,
    isOnline: Boolean = true,
    isUpgradeBusy: Boolean = false,
    snackbarHostState: SnackbarHostState,
    onCreatePrompt: () -> Unit,
    onEditPrompt: (PromptItem) -> Unit,
    onTestPrompt: (PromptItem) -> Unit,
    onSignOutClick: () -> Unit,
    onSignInToSyncClick: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val libraryState by viewModel.libraryState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val deletingPromptId by viewModel.deletingPromptId.collectAsStateWithLifecycle()

    var pendingDelete by remember { mutableStateOf<PromptItem?>(null) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    pendingDelete?.let { prompt ->
        ConfirmActionDialog(
            title = stringResource(R.string.delete_prompt_title),
            message = stringResource(R.string.delete_prompt_message, prompt.title),
            confirmLabel = stringResource(R.string.delete),
            isDestructive = true,
            confirmTestTag = "confirm_delete_prompt_button",
            onDismiss = { pendingDelete = null },
            onConfirm = {
                pendingDelete = null
                viewModel.deletePrompt(prompt) { result ->
                    result.onSuccess {
                        onShowMessage("Deleted \"${prompt.title}\".")
                    }.onFailure { err ->
                        onShowMessage(friendlyFirestoreMessage(err, "Could not delete prompt."))
                    }
                }
            },
        )
    }

    if (showSignOutDialog) {
        ConfirmActionDialog(
            title = stringResource(if (isGuestMode) R.string.exit_guest_title else R.string.sign_out_title),
            message = stringResource(if (isGuestMode) R.string.exit_guest_message else R.string.sign_out_message),
            confirmLabel = stringResource(if (isGuestMode) R.string.exit_guest_confirm else R.string.sign_out),
            isDestructive = false,
            confirmTestTag = if (isGuestMode) "confirm_exit_guest_button" else "confirm_sign_out_button",
            onDismiss = { showSignOutDialog = false },
            onConfirm = {
                showSignOutDialog = false
                onSignOutClick()
            },
        )
    }

    AtmosphericBackground {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(bottom = 84.dp),
                )
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding()),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp)
                        .align(Alignment.TopCenter)
                        .imePadding(),
                ) {
                    // Editorial Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 8.dp, top = 16.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.library_title),
                                style = MaterialTheme.typography.displaySmall,
                                color = InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (isGuestMode) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    GuestModeBadge()
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(CircleShape)
                                            .clickable(enabled = !isUpgradeBusy, onClick = onSignInToSyncClick)
                                            .testTag("guest_header_sign_in_pill"),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = IndigoPrimary,
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                if (isUpgradeBusy) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(12.dp),
                                                        strokeWidth = 2.dp,
                                                        color = Color.White,
                                                    )
                                                }
                                                Text(
                                                    text = "Sign in",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = Color.White,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    text = stringResource(R.string.library_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (!isGuestMode) {
                                UserAvatar(
                                    photoUrl = userPhotoUrl,
                                    displayName = userDisplayName,
                                    email = userEmail,
                                    size = 38.dp,
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.72f),
                                border = BorderStroke(1.dp, CardHairline),
                            ) {
                                IconButton(
                                    onClick = { showSignOutDialog = true },
                                    enabled = !isUpgradeBusy,
                                    modifier = Modifier.testTag(
                                        if (isGuestMode) "exit_guest_button" else "sign_out_button",
                                    ),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                                        contentDescription = stringResource(
                                            if (isGuestMode) R.string.cd_exit_guest else R.string.cd_sign_out,
                                        ),
                                        tint = InkPrimary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }

                    if (!isOnline && !isGuestMode) {
                        OfflineStatusBanner(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                        )
                    }

                    // Search Bar
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = viewModel::onSearchQueryChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("library_search_input"),
                        placeholder = {
                            Text(
                                text = stringResource(R.string.search_placeholder),
                                color = InkTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = InkSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { viewModel.onSearchQueryChange("") },
                                    modifier = Modifier.testTag("clear_search_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.cd_clear_search),
                                        tint = InkSecondary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = SolidCardWhite,
                            unfocusedContainerColor = FrostedCardWhite,
                            focusedBorderColor = IndigoPrimary,
                            unfocusedBorderColor = CardHairline,
                        ),
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Category Filter Pills (show Uncategorized chip when out-of-enum docs exist)
                    val hasUncategorized = (libraryState as? PromptLibraryState.Success)
                        ?.prompts
                        ?.any { it.isUncategorized } == true
                    val visibleFilters = remember(hasUncategorized, selectedFilter) {
                        if (hasUncategorized || selectedFilter == LibraryFilter.Uncategorized) {
                            LibraryFilter.entries
                        } else {
                            LibraryFilter.entries.filter { it != LibraryFilter.Uncategorized }
                        }
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(visibleFilters, key = { it.name }) { filter ->
                            FilterPillChip(
                                label = filter.label,
                                selected = selectedFilter == filter,
                                onClick = { viewModel.onFilterSelected(filter) },
                                testTag = "filter_chip_${filter.name.lowercase()}",
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Content Switcher
                    AnimatedContent(
                        targetState = libraryState,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        modifier = Modifier.weight(1f),
                        label = "library_state",
                    ) { state ->
                        when (state) {
                            PromptLibraryState.Loading -> {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 8.dp,
                                        bottom = 124.dp,
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    items(3) {
                                        FrostedBentoCard(
                                            modifier = Modifier.fillMaxWidth(),
                                            cornerRadius = 22.dp,
                                            contentPadding = 16.dp,
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(72.dp)
                                                        .height(22.dp)
                                                        .clip(CircleShape)
                                                        .background(CardHairline.copy(alpha = 0.55f)),
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .width(48.dp)
                                                        .height(22.dp)
                                                        .clip(CircleShape)
                                                        .background(CardHairline.copy(alpha = 0.4f)),
                                                )
                                                Spacer(modifier = Modifier.weight(1f))
                                                Box(
                                                    modifier = Modifier
                                                        .width(64.dp)
                                                        .height(22.dp)
                                                        .clip(CircleShape)
                                                        .background(CardHairline.copy(alpha = 0.45f)),
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(14.dp))
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(0.68f)
                                                    .height(20.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(CardHairline.copy(alpha = 0.6f)),
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(0.92f)
                                                    .height(14.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(CardHairline.copy(alpha = 0.38f)),
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(0.55f)
                                                    .height(14.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(CardHairline.copy(alpha = 0.32f)),
                                            )
                                        }
                                    }
                                }
                            }

                            is PromptLibraryState.Error -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    FrostedBentoCard(modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            text = "Unable to sync vault",
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = state.message,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = InkSecondary,
                                        )
                                    }
                                }
                            }

                            is PromptLibraryState.Success -> {
                                val allPrompts = state.prompts
                                val query = searchQuery.trim()
                                val filtered = remember(allPrompts, query, selectedFilter) {
                                    allPrompts.filter { item ->
                                        val matchesCat = selectedFilter.matches(item)
                                        val matchesText = query.isEmpty() ||
                                            item.title.contains(query, ignoreCase = true) ||
                                            item.versionNotes.contains(query, ignoreCase = true)
                                        matchesCat && matchesText
                                    }
                                }

                                if (allPrompts.isEmpty()) {
                                    EmptyStateCard(
                                        isFiltered = false,
                                        title = stringResource(R.string.empty_vault_title),
                                        message = stringResource(R.string.empty_vault_message),
                                        buttonLabel = stringResource(R.string.create_first_prompt),
                                        onButtonClick = onCreatePrompt,
                                    )
                                } else if (filtered.isEmpty()) {
                                    EmptyStateCard(
                                        isFiltered = true,
                                        title = stringResource(R.string.empty_filter_title),
                                        message = stringResource(R.string.empty_filter_message),
                                        buttonLabel = stringResource(R.string.reset_filter),
                                        onButtonClick = viewModel::resetFilters,
                                    )
                                } else {
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(
                                            start = 16.dp,
                                            end = 16.dp,
                                            top = 4.dp,
                                            bottom = 124.dp,
                                        ),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        item(key = "vault_summary_strip") {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = "${filtered.size} prompt${if (filtered.size == 1) "" else "s"}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = InkSecondary,
                                                )
                                                val tested = allPrompts.count { it.lastLatencyMs != null }
                                                Text(
                                                    text = "$tested tested",
                                                    style = MonoBadgeStyle,
                                                    color = OnIndigoSoft,
                                                )
                                            }
                                        }

                                        items(
                                            items = filtered,
                                            key = { it.id },
                                        ) { prompt ->
                                            PromptBentoCard(
                                                prompt = prompt,
                                                isDeleting = deletingPromptId == prompt.id,
                                                onCardClick = { onTestPrompt(prompt) },
                                                onEditClick = { onEditPrompt(prompt) },
                                                onTestClick = { onTestPrompt(prompt) },
                                                onDeleteClick = { pendingDelete = prompt },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Hide Create dock on filtered zero-matches so ONLY "Reset Filter" is shown.
                val loadedPrompts = (libraryState as? PromptLibraryState.Success)?.prompts
                val isZeroPrompts = loadedPrompts != null && loadedPrompts.isEmpty()
                val isFilteredEmpty = loadedPrompts != null && loadedPrompts.isNotEmpty() && run {
                    val q = searchQuery.trim()
                    loadedPrompts.none { item ->
                        selectedFilter.matches(item) && (
                            q.isEmpty() ||
                                item.title.contains(q, ignoreCase = true) ||
                                item.versionNotes.contains(q, ignoreCase = true)
                            )
                    }
                }
                if (!isFilteredEmpty) {
                    FloatingCreateDock(
                        onCreateClick = onCreatePrompt,
                        ambientPulseEnabled = isZeroPrompts,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PromptBentoCard(
    prompt: PromptItem,
    isDeleting: Boolean,
    onCardClick: () -> Unit,
    onEditClick: () -> Unit,
    onTestClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    FrostedBentoCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("prompt_card_${prompt.id}")
            .clip(RoundedCornerShape(22.dp))
            .clickable(enabled = !isDeleting, onClick = onCardClick),
        cornerRadius = 22.dp,
        contentPadding = 16.dp,
    ) {
        // Top metadata row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CategoryBadge(
                category = prompt.resolvedCategory(),
                isUncategorized = prompt.isUncategorized,
            )
            RatingBadge(rating = prompt.safeRating())
            if (prompt.judgeScore != null) {
                JudgeScoreBadge(
                    score = prompt.judgeScore,
                    verdict = prompt.judgeVerdict,
                    compact = true,
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            LatencyBadge(latencyMs = prompt.lastLatencyMs)
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Prominent title
        Text(
            text = prompt.title,
            style = MaterialTheme.typography.headlineSmall,
            color = InkPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        // Compact word-safe prompt snippet (never cuts mid-word on typical widths)
        if (prompt.promptText.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            val snippet = remember(prompt.promptText) { wordSafePreview(prompt.promptText) }
            Text(
                text = snippet,
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (prompt.versionNotes.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            VersionTag(versionNotes = prompt.versionNotes)
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = CardHairline.copy(alpha = 0.7f))
        Spacer(modifier = Modifier.height(4.dp))

        // Action row (every interactive control >= 48dp touch target, clear spacing & labels)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TextButton(
                    onClick = onEditClick,
                    enabled = !isDeleting,
                    colors = ButtonDefaults.textButtonColors(contentColor = InkSecondary),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("edit_prompt_${prompt.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = stringResource(R.string.cd_edit_prompt),
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Edit",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                TextButton(
                    onClick = onDeleteClick,
                    enabled = !isDeleting,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error.copy(alpha = 0.9f),
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("delete_prompt_${prompt.id}"),
                ) {
                    if (isDeleting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.error,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = stringResource(R.string.cd_delete_prompt),
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Delete",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }

            Surface(
                shape = CircleShape,
                color = IndigoSoftContainer,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("test_prompt_${prompt.id}")
                    .clip(CircleShape)
                    .clickable(enabled = !isDeleting, onClick = onTestClick),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.cd_test_prompt),
                        tint = OnIndigoSoft,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Test",
                        style = MaterialTheme.typography.labelLarge,
                        color = OnIndigoSoft,
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyStateCard(
    isFiltered: Boolean,
    title: String,
    message: String,
    buttonLabel: String,
    onButtonClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        FrostedBentoCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 26.dp,
            contentPadding = 24.dp,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(IndigoSoftContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isFiltered) Icons.Rounded.FilterAltOff else Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = IndigoPrimary,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(6.dp))
                if (isFiltered) {
                    OutlinedButton(
                        onClick = onButtonClick,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, IndigoPrimary),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("reset_filter_button"),
                    ) {
                        Text(
                            text = buttonLabel,
                            color = IndigoPrimary,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                } else {
                    Button(
                        onClick = onButtonClick,
                        shape = CircleShape,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("empty_create_button"),
                    ) {
                        Text(buttonLabel)
                    }
                }
            }
        }
    }
}

private fun wordSafePreview(raw: String, maxChars: Int = 92): String {
    val normalized = raw.replace(Regex("\\s+"), " ").trim()
    if (normalized.length <= maxChars) return normalized
    val slice = normalized.substring(0, maxChars)
    val lastSpace = slice.lastIndexOf(' ')
    val cut = if (lastSpace > maxChars / 2) slice.substring(0, lastSpace) else slice
    return cut.trimEnd(',', ';', ':', '.', '-', '—') + "…"
}
