package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.PromptItem
import com.example.data.network.GeminiEvalService
import com.example.data.network.configureAppCheck
import com.example.data.repository.PromptRepository
import com.example.data.repository.attemptAutoSignIn
import com.example.data.repository.performSignOut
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
    data class Form(val prompt: PromptItem? = null, val sessionKey: String = "new") : VaultRoute
    data class TestBench(val prompt: PromptItem, val sessionKey: String = prompt.id) : VaultRoute
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before UI, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)
        enableEdgeToEdge()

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
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    // Wait until initial frame sync settles before starting silent Credential Manager IPC.
    LaunchedEffect(Unit) {
        if (currentUser == null) {
            withFrameNanos { }
            withFrameNanos { }
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = { /* Stay on AuthGateScreen with interactive button */ },
                scope = scope,
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthGateScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
        )
    } else {
        val uid = user.uid
        // Key composition and ViewModels by authenticated UID so account switches tear down listeners cleanly.
        key(uid) {
            AuthenticatedVaultShell(
                userId = uid,
                userEmail = user.email,
                onSignOut = {
                    performSignOut(
                        credentialManager = credentialManager,
                        scope = scope,
                        onSignOutComplete = { currentUser = null },
                    )
                },
            )
        }
    }
}

private class VaultNavigationViewModel : androidx.lifecycle.ViewModel() {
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

    fun openTestBench(prompt: PromptItem) {
        sessionCounter += 1
        activeRoute = VaultRoute.TestBench(prompt = prompt, sessionKey = "test_${prompt.id}_$sessionCounter")
    }
}

@Composable
private fun AuthenticatedVaultShell(
    userId: String,
    userEmail: String?,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val repository = remember(context) { PromptRepository(context) }
    val evalService = remember(context) { GeminiEvalService(context.applicationContext) }

    val navViewModel: VaultNavigationViewModel = viewModel(
        key = "nav_$userId",
        factory = viewModelFactory {
            initializer { VaultNavigationViewModel() }
        },
    )

    val libraryViewModel: PromptLibraryViewModel = viewModel(
        key = "library_$userId",
        factory = viewModelFactory {
            initializer { PromptLibraryViewModel(userId, repository) }
        },
    )

    fun showMessage(msg: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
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
                    snackbarHostState = snackbarHostState,
                    onCreatePrompt = navViewModel::openCreateForm,
                    onEditPrompt = navViewModel::openEditForm,
                    onTestPrompt = navViewModel::openTestBench,
                    onSignOutClick = onSignOut,
                    onShowMessage = ::showMessage,
                )
            }

            is VaultRoute.Form -> {
                val formViewModel: PromptFormViewModel = viewModel(
                    key = "form_${userId}_${activeRoute.sessionKey}",
                    factory = viewModelFactory {
                        initializer { PromptFormViewModel(repository, activeRoute.prompt) }
                    },
                )
                PromptFormScreen(
                    viewModel = formViewModel,
                    snackbarHostState = snackbarHostState,
                    onNavigateBack = navViewModel::openLibrary,
                    onSaved = { msg ->
                        navViewModel.openLibrary()
                        showMessage(msg)
                    },
                    onShowMessage = ::showMessage,
                )
            }

            is VaultRoute.TestBench -> {
                val testViewModel: TestBenchViewModel = viewModel(
                    key = "bench_${userId}_${activeRoute.sessionKey}",
                    factory = viewModelFactory {
                        initializer { TestBenchViewModel(activeRoute.prompt, repository, evalService) }
                    },
                )
                TestBenchScreen(
                    viewModel = testViewModel,
                    snackbarHostState = snackbarHostState,
                    onNavigateBack = navViewModel::openLibrary,
                    onShowMessage = ::showMessage,
                )
            }
        }
    }
}
