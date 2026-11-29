package com.votaseguro.mobile.core.service

import com.votaseguro.mobile.core.api.ApiException
import com.votaseguro.mobile.core.api.ConnectionException
import com.votaseguro.mobile.core.session.Session
import com.votaseguro.mobile.core.support.FakeAuthApi
import com.votaseguro.mobile.core.support.VALID_ID
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SessionKeeperTest {

    private val session = Session()
    private val authApi = FakeAuthApi()
    private val keeper = SessionKeeper(authApi, session, CoroutineScope(Dispatchers.Unconfined))

    private fun signIn(secondsLeft: Long) = session.start("jwt", Instant.now().plusSeconds(secondsLeft), VALID_ID)

    @Test
    fun `sends a heartbeat while the token has time left`() {
        signIn(1800)

        keeper.beat()

        assertEquals(listOf("heartbeat:jwt"), authApi.calls)
        assertFalse(keeper.ended.value)
    }

    @Test
    fun `renews the token when less than five minutes are left`() {
        signIn(120)

        keeper.beat()

        assertEquals(listOf("refresh:jwt"), authApi.calls)
        assertEquals("jwt-refreshed", session.current()?.accessToken)
    }

    @Test
    fun `ends when the server says the session ended`() {
        signIn(1800)
        authApi.failure = ApiException(401, "SESSION_ENDED", null, emptyList(), "t")

        keeper.beat()

        assertTrue(keeper.ended.value)
    }

    @Test
    fun `keeps the session when the network is down`() {
        signIn(1800)
        authApi.failure = ConnectionException(IOException("down"))

        keeper.beat()

        assertFalse(keeper.ended.value)
    }

    @Test
    fun `ends when the token expired without renewal`() {
        signIn(-1)

        keeper.beat()

        assertTrue(keeper.ended.value)
        assertTrue(authApi.calls.isEmpty())
    }
}
