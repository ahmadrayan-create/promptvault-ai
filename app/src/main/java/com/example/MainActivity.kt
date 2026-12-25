package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.PromptEnhancementPrefill
import com.example.data.model.PromptItem
import com.example.data.network.ConnectivityMonitor
import com.example.data.network.GeminiEvalService
import com.example.data.network.configureAppCheck
import com.example.data.repository.GUEST_SESSION_KEY
import com.example.data.repository.GUEST_USER_ID
import com.example.data.repository.GuestPromptRepository
import com.example.data.repository.GuestUpgradeCoordinator
import com.example.data.repository.PromptDataSource
import com.example.data.repository.PromptRepository
import com.example.data.repository.SessionScopeHolder
import com.example.data.repository.attemptAutoSignIn
import com.example.data.repository.authSessionKey
import com.example.data.repository.onGoogleSignInClicked
import com.example.data.repository.performSignOut
import com.example.ui.components.GuestUpgradeAction
import com.example.ui.components.GuestUpgradeDialog
import com.example.ui.screens.AuthGateScreen
import com.example.ui.screens.PromptFormScreen
import com.example.ui.screens.PromptFormViewModel
import com.example.ui.screens.PromptLibraryScreen
import com.example.ui.screens.PromptLibraryViewModel
import com.example.ui.screens.TestBenchScreen
import com.example.ui.screens.TestBenchViewModel
import com.example.ui.theme.PromptVaultTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private sealed interface VaultRoute {
    data object Library : VaultRoute
    data class Form(
        val prompt: PromptItem? = null,
        val sessionKey: String = "new",
        val enhancementPrefill: PromptEnhancementPrefill? = null,
        val openIdeaDraft: Boolean = false,
    ) : VaultRoute
    data class TestBench(val prompt: PromptItem, val sessionKey: String = prompt.id) : VaultRoute
}

/**
 * Holds Guest Mode selection, active UID-scoped [SessionScopeHolder], and post-upgrade
 * SnackBar banner across configuration changes without leaking any prompt data or in-flight
 * Gemini/Firestore coroutines between sessions.
 */
internal class SessionCoordinatorViewModel : ViewModel() {
    var isGuestSessionActive by mutableStateOf(false)
        private set
    var pendingStatusMessage by mutableStateOf<String?>(null)
        private set

    private var activeScopeHolder: SessionScopeHolder? = null

    fun ensureSessionScope(sessionKey: String, ownerId: String): SessionScopeHolder {
        val current = activeScopeHolder
        if (current != null && current.sessionKey == sessionKey && current.isSessionActive) {
            return current
        }
        // Synchronously cancel prior user's scope before creating the next user's scope.
        current?.cancelSynchronously()
        return SessionScopeHolder(sessionKey = sessionKey, ownerId = ownerId).also {
            activeScopeHolder = it
        }
    }

    fun cancelActiveSessionSynchronously() {
        activeScopeHolder?.cancelSynchronously()
        activeScopeHolder = null
    }

    override fun onCleared() {
        cancelActiveSessionSynchronously()
        super.onCleared()
    }

    fun enterGuestMode() {
        isGuestSessionActive = true
    }

    fun exitGuestMode() {
        isGuestSessionActive = false
    }

    fun enqueueStatusMessage(message: String) {
        pendingStatusMessage = message
    }

    fun consumeStatusMessage(): String? {
        val msg = pendingStatusMessage
        pendingStatusMessage = null
        return msg
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before UI, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT,
            ),
            navigationBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT,
            ),
        )

        setContent {
            PromptVaultTheme {
                PromptVaultRoot()
            }
        }
    }
}

@Composable
private fun PromptVaultRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val guestRepository = remember(context) { GuestPromptRepository(context.applicationContext) }
    val sessionCoordinator: SessionCoordinatorViewModel = viewModel(
        factory = viewModelFactory {
            initializer { SessionCoordinatorViewModel() }
        },
    )

    val connectivityFlow = remember(context) { ConnectivityMonitor.observeIsOnline(context) }
    val isOnline by connectivityFlow.collectAsStateWithLifecycle(
        initialValue = remember(context) { ConnectivityMonitor.isCurrentlyOnline(context) },
    )

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isUpgradeBusy by remember { mutableStateOf(false) }
    var showUpgradeDialog by remember { mutableStateOf(false) }
    var guestPromptCountForDialog by remember { mutableIntStateOf(0) }
    var pendingUpgradeErrorCallback by remember { mutableStateOf<((String) -> Unit)?>(null) }
    var pendingUpgradeSettledCallback by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingGuestMessage by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val nextUser = auth.currentUser
            val previousUid = currentUser?.uid
            if (nextUser?.uid != previousUid) {
                // Cancel old user's listeners & in-flight Gemini calls synchronously on switch.
                sessionCoordinator.cancelActiveSessionSynchronously()
            }
            currentUser = nextUser
            if (nextUser != null) {
                sessionCoordinator.exitGuestMode()
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    // Wait until initial frame sync settles before starting silent Credential Manager IPC.
    LaunchedEffect(Unit) {
        if (currentUser == null && !sessionCoordinator.isGuestSessionActive) {
            withFrameNanos { }
            withFrameNanos { }
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = { /* Stay on AuthGateScreen with interactive buttons */ },
                scope = scope,
            )
        }
    }

    fun executeGoogleSignIn(
        upgradeAction: GuestUpgradeAction?,
        onStart: () -> Unit = {},
        onError: (String) -> Unit = { pendingGuestMessage = it },
        onSettled: () -> Unit = {},
    ) {
        if (isUpgradeBusy) return
        isUpgradeBusy = true
        onStart()

        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = {
                scope.launch {
                    val signedIn = Firebase.auth.currentUser
                    if (signedIn == null) {
                        isUpgradeBusy = false
                        onSettled()
                        onError("Sign-in did not complete. Please try again.")
                        return@launch
                    }

                    when (upgradeAction) {
                        GuestUpgradeAction.DISCARD -> {
                            val result = GuestUpgradeCoordinator.discardGuestData {
                                guestRepository.clearAllPrompts()
                            }
                            if (result.isSuccess) {
                                sessionCoordinator.enqueueStatusMessage("Signed in. Local guest data discarded.")
                            } else {
                                sessionCoordinator.enqueueStatusMessage("Signed in. Could not clear local guest data.")
                            }
                        }

                        GuestUpgradeAction.IMPORT -> {
                            val cloudRepo = PromptRepository(context.applicationContext)
                            val localPrompts = guestRepository.getAllPromptsOnce()
                            val report = GuestUpgradeCoordinator.importGuestPrompts(
                                guestPrompts = localPrompts,
                                createInCloud = { prompt ->
                                    cloudRepo.createPrompt(
                                        title = prompt.title,
                                        category = prompt.resolvedCategory(),
                                        promptText = prompt.promptText,
                                        versionNotes = prompt.versionNotes,
                                        rating = prompt.safeRating(),
                                    )
                                },
                                deleteLocalById = { id -> guestRepository.deleteLocalQuietly(id) },
                            )
                            val summary = when {
                                report.fullySucceeded && report.importedCount > 0 ->
                                    "Imported ${report.importedCount} prompt(s) to your account."
                                report.importedCount > 0 ->
                                    "Imported ${report.importedCount} prompt(s); ${report.failedCount} stayed local."
                                report.failedCount > 0 ->
                                    "Could not import local prompts. They remain safely on this device."
                                else -> "Signed in with Google."
                            }
                            sessionCoordinator.enqueueStatusMessage(summary)
                        }

                        null -> Unit
                    }

                    sessionCoordinator.exitGuestMode()
                    currentUser = signedIn
                    isUpgradeBusy = false
                    onSettled()
                }
            },
            onAuthError = { msg ->
                isUpgradeBusy = false
                onSettled()
                onError(msg)
            },
            onAuthCancelled = {
                // Never wipe or import local guest data when sign-in is cancelled.
                isUpgradeBusy = false
                onSettled()
            },
        )
    }

    fun requestGoogleSignIn(
        onStart: () -> Unit = {},
        onError: (String) -> Unit = { pendingGuestMessage = it },
        onSettled: () -> Unit = {},
    ) {
        if (isUpgradeBusy || showUpgradeDialog) return
        scope.launch {
            val localCount = guestRepository.countPrompts()
            if (localCount > 0) {
                guestPromptCountForDialog = localCount
                pendingUpgradeErrorCallback = onError
                pendingUpgradeSettledCallback = onSettled
                showUpgradeDialog = true
            } else {
                executeGoogleSignIn(
                    upgradeAction = null,
                    onStart = onStart,
                    onError = onError,
                    onSettled = onSettled,
                )
            }
        }
    }

    if (showUpgradeDialog) {
        GuestUpgradeDialog(
            guestPromptCount = guestPromptCountForDialog,
            isBusy = isUpgradeBusy,
            onSelectAction = { action ->
                val errorCb = pendingUpgradeErrorCallback ?: { msg -> pendingGuestMessage = msg }
                val settledCb = pendingUpgradeSettledCallback ?: {}
                showUpgradeDialog = false
                pendingUpgradeErrorCallback = null
                pendingUpgradeSettledCallback = null
                executeGoogleSignIn(
                    upgradeAction = action,
                    onError = errorCb,
                    onSettled = settledCb,
                )
            },
            onDismiss = {
                if (!isUpgradeBusy) {
                    showUpgradeDialog = false
                    pendingUpgradeSettledCallback?.invoke()
                    pendingUpgradeErrorCallback = null
                    pendingUpgradeSettledCallback = null
                }
            },
        )
    }

    val user = currentUser
    when {
        user != null -> {
            val sessionKey = authSessionKey(user.uid)
            val sessionScopeHolder = remember(sessionKey) {
                sessionCoordinator.ensureSessionScope(sessionKey = sessionKey, ownerId = user.uid)
            }
            // Hard-reset ViewModels, repositories, and snapshot listeners across account switches.
            key(sessionKey) {
                VaultShell(
                    sessionKey = sessionKey,
                    ownerId = user.uid,
                    userEmail = user.email,
                    userDisplayName = user.displayName,
                    userPhotoUrl = user.photoUrl?.toString(),
                    isGuestMode = false,
                    isOnline = isOnline,
                    isUpgradeBusy = isUpgradeBusy,
                    sessionScopeHolder = sessionScopeHolder,
                    repositoryFactory = { PromptRepository(context.applicationContext) },
                    evalServiceFactory = { GeminiEvalService(context.applicationContext) },
                    pendingStatusMessage = sessionCoordinator.pendingStatusMessage,
                    onConsumePendingMessage = { sessionCoordinator.consumeStatusMessage() },
                    onSignOut = {
                        // Cancel active scope & listeners synchronously BEFORE signing out.
                        sessionCoordinator.cancelActiveSessionSynchronously()
                        performSignOut(
                            credentialManager = credentialManager,
                            scope = scope,
                            onSignOutComplete = {
                                sessionCoordinator.exitGuestMode()
                                currentUser = null
                            },
                        )
                    },
                    onSignInToSync = {},
                )
            }
        }

        sessionCoordinator.isGuestSessionActive -> {
            val guestScopeHolder = remember(GUEST_SESSION_KEY) {
                sessionCoordinator.ensureSessionScope(sessionKey = GUEST_SESSION_KEY, ownerId = GUEST_USER_ID)
            }
            LaunchedEffect(GUEST_SESSION_KEY) {
                guestRepository.ensureSeeded()
            }
            // Isolated `guest:local` session — never touches Firestore or GeminiEvalService.
            key(GUEST_SESSION_KEY) {
                VaultShell(
                    sessionKey = GUEST_SESSION_KEY,
                    ownerId = GUEST_USER_ID,
                    userEmail = null,
                    userDisplayName = null,
                    userPhotoUrl = null,
                    isGuestMode = true,
                    isOnline = isOnline,
                    isUpgradeBusy = isUpgradeBusy,
                    sessionScopeHolder = guestScopeHolder,
                    repositoryFactory = { guestRepository },
                    evalServiceFactory = { null },
                    pendingStatusMessage = pendingGuestMessage,
                    onConsumePendingMessage = { pendingGuestMessage = null },
                    onSignOut = {
                        sessionCoordinator.cancelActiveSessionSynchronously()
                        sessionCoordinator.exitGuestMode()
                    },
                    onSignInToSync = {
                        requestGoogleSignIn()
                    },
                )
            }
        }

        else -> {
            AuthGateScreen(
                onGoogleSignInRequested = { onStart, onError, onSettled ->
                    requestGoogleSignIn(
                        onStart = onStart,
                        onError = onError,
                        onSettled = onSettled,
                    )
                },
                onContinueAsGuest = {
                    if (!isUpgradeBusy && !showUpgradeDialog) {
                        scope.launch {
                            guestRepository.ensureSeeded()
                            sessionCoordinator.enterGuestMode()
                        }
                    }
                },
                isExternalBusy = isUpgradeBusy,
            )
        }
    }
}

private class VaultNavigationViewModel : ViewModel() {
    var activeRoute by mutableStateOf<VaultRoute>(VaultRoute.Library)
        private set
    private var sessionCounter = 0

    fun openLibrary() {
        activeRoute = VaultRoute.Library
    }

    fun openCreateForm() {
        sessionCounter += 1
        activeRoute = VaultRoute.Form(prompt = null, sessionKey = "create_$sessionCounter")
    }

    fun openEditForm(prompt: PromptItem) {
        sessionCounter += 1
        activeRoute = VaultRoute.Form(prompt = prompt, sessionKey = "edit_${prompt.id}_$sessionCounter")
    }

    fun openEnhancedVersionForm(prefill: PromptEnhancementPrefill) {
        sessionCounter += 1
        activeRoute = VaultRoute.Form(
            prompt = null,
            sessionKey = "enhance_${prefill.sourcePrompt.id}_$sessionCounter",
            enhancementPrefill = prefill,
        )
    }

    fun openIdeaDraftForm() {
        sessionCounter += 1
        activeRoute = VaultRoute.Form(
            prompt = null,
            sessionKey = "idea_$sessionCounter",
            openIdeaDraft = true,
        )
    }

    fun openTestBench(prompt: PromptItem) {
        sessionCounter += 1
        activeRoute = VaultRoute.TestBench(prompt = prompt, sessionKey = "test_${prompt.id}_$sessionCounter")
    }
}

@Composable
private fun VaultShell(
    sessionKey: String,
    ownerId: String,
    userEmail: String?,
    userDisplayName: String?,
    userPhotoUrl: String?,
    isGuestMode: Boolean,
    isOnline: Boolean,
    isUpgradeBusy: Boolean,
    sessionScopeHolder: SessionScopeHolder,
    repositoryFactory: () -> PromptDataSource,
    evalServiceFactory: () -> GeminiEvalService?,
    pendingStatusMessage: String? = null,
    onConsumePendingMessage: () -> Unit = {},
    onSignOut: () -> Unit,
    onSignInToSync: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val repository = remember(sessionKey) { repositoryFactory() }
    val evalService = remember(sessionKey) { evalServiceFactory() }

    val navViewModel: VaultNavigationViewModel = viewModel(
        key = "nav_$sessionKey",
        factory = viewModelFactory {
            initializer { VaultNavigationViewModel() }
        },
    )

    val libraryViewModel: PromptLibraryViewModel = viewModel(
        key = "library_$sessionKey",
        factory = viewModelFactory {
            initializer { PromptLibraryViewModel(ownerId, repository, sessionScopeHolder) }
        },
    )

    fun showMessage(msg: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(pendingStatusMessage) {
        val msg = pendingStatusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
            onConsumePendingMessage()
        }
    }

    AnimatedContent(
        targetState = navViewModel.activeRoute,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "vault_route",
    ) { activeRoute ->
        when (activeRoute) {
            VaultRoute.Library -> {
                PromptLibraryScreen(
                    viewModel = libraryViewModel,
                    userEmail = userEmail,
                    userDisplayName = userDisplayName,
                    userPhotoUrl = userPhotoUrl,
                    isGuestMode = isGuestMode,
                    isOnline = isOnline,
                    isUpgradeBusy = isUpgradeBusy,
                    snackbarHostState = snackbarHostState,
                    onCreatePrompt = navViewModel::openCreateForm,
                    onEditPrompt = navViewModel::openEditForm,
                    onTestPrompt = navViewModel::openTestBench,
                    onSignOutClick = onSignOut,
                    onSignInToSyncClick = onSignInToSync,
                    onShowMessage = ::showMessage,
                )
            }

            is VaultRoute.Form -> {
                val formViewModel: PromptFormViewModel = viewModel(
                    key = "form_${sessionKey}_${activeRoute.sessionKey}",
                    factory = viewModelFactory {
                        initializer {
                            PromptFormViewModel(
                                repository = repository,
                                initialPrompt = activeRoute.prompt,
                                sessionScopeHolder = sessionScopeHolder,
                                enhancementPrefill = activeRoute.enhancementPrefill,
                                evalService = evalService,
                                openIdeaDraftExpanded = activeRoute.openIdeaDraft,
                            )
                        }
                    },
                )
                PromptFormScreen(
                    viewModel = formViewModel,
                    isGuestMode = isGuestMode,
                    isOnline = isOnline,
                    snackbarHostState = snackbarHostState,
                    onNavigateBack = navViewModel::openLibrary,
                    onSaved = { msg ->
                        navViewModel.openLibrary()
                        showMessage(msg)
                    },
                    onPromptDeleted = { msg ->
                        navViewModel.openLibrary()
                        showMessage(msg)
                    },
                    onReauthRequired = onSignOut,
                    onSignInRequested = onSignInToSync,
                    onShowMessage = ::showMessage,
                )
            }

            is VaultRoute.TestBench -> {
                val testViewModel: TestBenchViewModel = viewModel(
                    key = "bench_${sessionKey}_${activeRoute.sessionKey}",
                    factory = viewModelFactory {
                        initializer {
                            TestBenchViewModel(activeRoute.prompt, repository, evalService, sessionScopeHolder)
                        }
                    },
                )
                TestBenchScreen(
                    viewModel = testViewModel,
                    isGuestMode = isGuestMode,
                    isOnline = isOnline,
                    isUpgradeBusy = isUpgradeBusy,
                    snackbarHostState = snackbarHostState,
                    onNavigateBack = navViewModel::openLibrary,
                    onSignInToRunClick = onSignInToSync,
                    onOpenEnhancedDraft = navViewModel::openEnhancedVersionForm,
                    onNewFromIdeaClick = navViewModel::openIdeaDraftForm,
                    onPromptDeleted = { msg ->
                        navViewModel.openLibrary()
                        showMessage(msg)
                    },
                    onReauthRequired = onSignOut,
                    onShowMessage = ::showMessage,
                )
            }
        }
    }
}
