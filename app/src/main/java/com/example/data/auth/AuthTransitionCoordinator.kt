package com.example.data.auth

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class AuthTransitionOutcome(
    val succeeded: Boolean,
    val deduplicated: Boolean = false,
    val publishedAccount: GoogleAccountInfo? = null,
    val isGuestSession: Boolean = false,
    val errorMessage: String? = null
)

/**
 * Serializes authentication-driven workspace transitions so UI identity, active workspace scope,
 * Room database contents, and cloud synchronization stay strictly consistent:
 *
 * - Never publishes an incoming account as active until its workspace switch succeeds.
 * - Deduplicates overlapping callbacks targeting the same UID (e.g., AuthStateListener racing
 *   an explicit Google/Email sign-in completion).
 * - Preserves the outgoing account identity and Guest Mode flag when a workspace switch fails.
 * - Starts cloud synchronization strictly after a successful workspace switch.
 * - Avoids recursive callback loops by skipping redundant transitions when already active.
 */
class AuthTransitionCoordinator(
    private val mutex: Mutex = Mutex()
) {
    @Volatile
    private var activeTransitionRunning: Boolean = false

    @Volatile
    private var inFlightTargetUid: String? = null

    @Volatile
    var publishedAccount: GoogleAccountInfo? = null
        private set

    @Volatile
    var isGuestSession: Boolean = false
        private set

    fun seedInitialState(account: GoogleAccountInfo?, guestSession: Boolean) {
        publishedAccount = account
        isGuestSession = guestSession
    }

    fun isTransitionLocked(): Boolean = mutex.isLocked || activeTransitionRunning

    suspend fun activateAccount(
        incoming: GoogleAccountInfo,
        needsWorkspaceSwitch: (targetUid: String) -> Boolean,
        switchWorkspace: suspend (targetUid: String, account: GoogleAccountInfo) -> Boolean,
        onTransitionStarted: () -> Unit = {},
        onPublishAccount: (account: GoogleAccountInfo, uidChanged: Boolean) -> Unit,
        onStartSync: (account: GoogleAccountInfo) -> Unit,
        onSwitchFailed: (previousAccount: GoogleAccountInfo?, preservedGuest: Boolean) -> Unit = { _, _ -> },
        onTransitionFinished: () -> Unit = {}
    ): AuthTransitionOutcome {
        val targetUid = incoming.uid
        if (targetUid.isBlank()) {
            return AuthTransitionOutcome(
                succeeded = false,
                publishedAccount = publishedAccount,
                isGuestSession = isGuestSession,
                errorMessage = "Invalid account identifier."
            )
        }

        // Prevent duplicate concurrent transitions for the same UID (e.g., listener + sign-in result).
        if (activeTransitionRunning && inFlightTargetUid == targetUid) {
            return AuthTransitionOutcome(
                succeeded = false,
                deduplicated = true,
                publishedAccount = publishedAccount,
                isGuestSession = isGuestSession
            )
        }

        return mutex.withLock {
            val previous = publishedAccount
            val previousGuest = isGuestSession

            // If a prior queued transition already published this UID and workspace matches, skip repeat switch.
            if (previous?.uid == targetUid && !previousGuest && !needsWorkspaceSwitch(targetUid)) {
                return@withLock AuthTransitionOutcome(
                    succeeded = true,
                    deduplicated = true,
                    publishedAccount = previous,
                    isGuestSession = false
                )
            }

            val shouldShowSwitching = needsWorkspaceSwitch(targetUid)
            activeTransitionRunning = true
            inFlightTargetUid = targetUid
            if (shouldShowSwitching) {
                onTransitionStarted()
            }
            try {
                val switched = switchWorkspace(targetUid, incoming)
                if (!switched) {
                    // Fail closed: keep outgoing UI account/guest flag and never start incoming sync.
                    onSwitchFailed(previous, previousGuest)
                    return@withLock AuthTransitionOutcome(
                        succeeded = false,
                        deduplicated = false,
                        publishedAccount = previous,
                        isGuestSession = previousGuest,
                        errorMessage = "Could not switch account workspace. Existing local data was preserved."
                    )
                }

                val uidChanged = previous?.uid != targetUid
                publishedAccount = incoming
                isGuestSession = false
                onPublishAccount(incoming, uidChanged)
                onStartSync(incoming)

                AuthTransitionOutcome(
                    succeeded = true,
                    deduplicated = false,
                    publishedAccount = incoming,
                    isGuestSession = false
                )
            } finally {
                inFlightTargetUid = null
                activeTransitionRunning = false
                if (shouldShowSwitching) {
                    onTransitionFinished()
                }
            }
        }
    }

    /**
     * Runs a sign-out or Guest Mode transition exclusively under the same mutex so external
     * auth callbacks cannot race with it.
     */
    suspend fun runExclusive(block: suspend () -> Unit) {
        mutex.withLock {
            block()
        }
    }

    /**
     * Records a completed sign-out or Guest Mode transition while holding [runExclusive].
     */
    fun recordSignedOutOrGuest(guestSession: Boolean) {
        publishedAccount = null
        isGuestSession = guestSession
    }
}
