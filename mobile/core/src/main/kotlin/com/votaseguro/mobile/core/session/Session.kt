package com.votaseguro.mobile.core.session

import java.time.Clock
import java.time.Duration
import java.time.Instant

/**
 * The signed-in voter. Kept only in memory: closing the app ends the session, and the token is
 * never written to the device.
 */
class Session(private val clock: Clock = Clock.systemUTC()) {

    @Volatile
    private var current: Current? = null

    fun start(accessToken: String, expiresAt: Instant, nationalId: String, roles: List<String> = listOf("VOTER"),
              mustChangePassword: Boolean = false) {
        current = Current(accessToken, expiresAt, nationalId, roles, mustChangePassword)
    }

    /** Same voter and session with a new token (after a refresh or a password change). */
    @Synchronized
    fun replaceToken(accessToken: String, expiresAt: Instant, mustChangePassword: Boolean) {
        current = current?.copy(accessToken = accessToken, expiresAt = expiresAt,
            mustChangePassword = mustChangePassword)
    }

    fun end() {
        current = null
    }

    /**
     * The active session, or null if nobody signed in or the token already expired.
     */
    fun current(): Current? = current?.takeIf { it.expiresAt.isAfter(clock.instant()) }

    /** The session even after its token expired, so the app can still try to sign out. */
    fun lastKnown(): Current? = current

    /** Time left before the token expires, zero when there is no session. */
    fun remaining(): Duration {
        val value = current ?: return Duration.ZERO
        val left = Duration.between(clock.instant(), value.expiresAt)
        return if (left.isNegative) Duration.ZERO else left
    }

    data class Current(
        val accessToken: String,
        val expiresAt: Instant,
        val nationalId: String,
        val roles: List<String> = listOf("VOTER"),
        val mustChangePassword: Boolean = false,
    )
}
