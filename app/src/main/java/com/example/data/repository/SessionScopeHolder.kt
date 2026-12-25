package com.example.data.repository

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import java.util.concurrent.atomic.AtomicBoolean

/**
 * UID/session-scoped coroutine owner that outlives individual Compose subtrees
 * and can be cancelled synchronously on sign-out or account switch before the
 * next user's scope is instantiated.
 */
class SessionScopeHolder(
    val sessionKey: String,
    val ownerId: String,
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) {
    private val job = SupervisorJob()
    val scope: CoroutineScope = CoroutineScope(job + dispatcher)
    private val cancelled = AtomicBoolean(false)

    val isSessionActive: Boolean
        get() = !cancelled.get() && scope.isActive

    fun cancelSynchronously() {
        if (cancelled.compareAndSet(false, true)) {
            scope.cancel("Session $sessionKey ended; cancelling active listeners and in-flight requests.")
        }
    }
}
