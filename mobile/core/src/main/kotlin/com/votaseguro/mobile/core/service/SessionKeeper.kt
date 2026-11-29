package com.votaseguro.mobile.core.service

import com.votaseguro.mobile.core.api.ApiException
import com.votaseguro.mobile.core.api.AuthApi
import com.votaseguro.mobile.core.api.ConnectionException
import com.votaseguro.mobile.core.session.Session
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Keeps the mobile session open while the voter is signed in. Every minute it sends a heartbeat (the auth service
 * ends a session after 5 minutes without one) and, when the token has less than five minutes left, asks for a new
 * token instead. When the service says the session ended (closed by an administrator, account deactivated) or the
 * token expired, [ended] becomes true and the app returns to sign in.
 */
class SessionKeeper(
    private val authApi: AuthApi,
    private val session: Session,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val interval: Duration = Duration.ofMinutes(1),
) {
    private val mutableEnded = MutableStateFlow(false)
    val ended: StateFlow<Boolean> = mutableEnded.asStateFlow()
    private var job: Job? = null

    @Synchronized
    fun start() {
        job?.cancel()
        mutableEnded.value = false
        job = scope.launch(ioDispatcher) {
            while (isActive) {
                delay(interval.toMillis())
                beat()
            }
        }
    }

    @Synchronized
    fun stop() {
        job?.cancel()
        job = null
    }

    /** One heartbeat or refresh. Public so it can be tested without waiting. */
    fun beat() {
        if (mutableEnded.value) {
            return
        }
        val current = session.current()
        if (current == null) {
            end()
            return
        }
        try {
            if (session.remaining() < REFRESH_BEFORE_EXPIRY) {
                val token = authApi.refresh(current.accessToken)
                session.replaceToken(token.accessToken, Instant.parse(token.expiresAt), current.mustChangePassword)
            } else {
                authApi.heartbeat(current.accessToken)
            }
        } catch (ex: ApiException) {
            if (ex.status == 401) {
                end()
            }
        } catch (ex: ConnectionException) {
            // No network right now: try again in a minute.
        }
    }

    private fun end() {
        mutableEnded.value = true
        job?.cancel()
    }

    companion object {
        val REFRESH_BEFORE_EXPIRY: Duration = Duration.ofMinutes(5)
    }
}
