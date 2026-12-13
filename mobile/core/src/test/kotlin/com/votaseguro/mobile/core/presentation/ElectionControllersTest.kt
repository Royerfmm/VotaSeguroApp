package com.votaseguro.mobile.core.presentation

import com.votaseguro.mobile.core.api.ApiException
import com.votaseguro.mobile.core.api.ElectionApi
import com.votaseguro.mobile.core.api.HttpClient
import com.votaseguro.mobile.core.api.dto.Ballot
import com.votaseguro.mobile.core.api.dto.BallotOption
import com.votaseguro.mobile.core.api.dto.BallotSection
import com.votaseguro.mobile.core.api.dto.ElectionPosition
import com.votaseguro.mobile.core.api.dto.ElectionSummary
import com.votaseguro.mobile.core.service.ElectionService
import com.votaseguro.mobile.core.session.Session
import com.votaseguro.mobile.core.support.VALID_ID
import java.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

fun election(id: String, status: String, startsAt: String) = ElectionSummary(
    id = id, code = "E-$id", name = "Election $id", scope = "UNIVERSITY", votingDate = startsAt.take(10),
    startsAt = startsAt, endsAt = startsAt, status = status,
    positions = listOf(ElectionPosition("p1", "Rector", 1)),
)

class FakeElectionApi : ElectionApi(HttpClient(), "http://unused") {
    var elections = listOf<ElectionSummary>()
    var failure: RuntimeException? = null
    val tokens = mutableListOf<String>()

    override fun currentElections(token: String): List<ElectionSummary> {
        tokens += token
        failure?.let { throw it }
        return elections
    }

    override fun ballot(token: String, electionId: String): Ballot {
        tokens += token
        failure?.let { throw it }
        return Ballot(electionId, "E-$electionId", "Election", "2027-03-10", "SCHEDULED", listOf(
            BallotSection("p1", "Rector", 1, listOf(
                BallotOption("c1", "Ana Perez", "l1", "Unidad", "UN", 1, "#1F4E79"),
            )),
        ))
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ElectionControllersTest {

    private val dispatcher = StandardTestDispatcher()
    private val session = Session()
    private val api = FakeElectionApi()
    private val service = ElectionService(api, session)

    @BeforeEach
    fun signIn() {
        session.start("jwt", Instant.now().plusSeconds(600), VALID_ID)
    }

    @Test
    fun `home lists open elections first, then scheduled by start`() = runTest(dispatcher) {
        api.elections = listOf(
            election("b", "SCHEDULED", "2027-05-01T12:00:00Z"),
            election("a", "SCHEDULED", "2027-04-01T12:00:00Z"),
            election("c", "OPEN", "2027-06-01T12:00:00Z"),
        )
        val controller = HomeController(service, this, dispatcher)

        controller.load()
        assertTrue(controller.state.value.loading)
        advanceUntilIdle()

        assertEquals(listOf("c", "a", "b"), controller.state.value.elections.map { it.id })
        assertFalse(controller.state.value.empty)
        assertEquals(listOf("jwt"), api.tokens)
    }

    @Test
    fun `home is empty when there are no elections`() = runTest(dispatcher) {
        val controller = HomeController(service, this, dispatcher)

        controller.load()
        advanceUntilIdle()

        assertTrue(controller.state.value.empty)
        assertNull(controller.state.value.error)
    }

    @Test
    fun `home shows service errors and is not empty then`() = runTest(dispatcher) {
        api.failure = ApiException(503, "SERVICE_UNAVAILABLE", null, emptyList(), "t1")
        val controller = HomeController(service, this, dispatcher)

        controller.load()
        advanceUntilIdle()

        assertEquals(AppError(AppError.Kind.SERVICE, "SERVICE_UNAVAILABLE", 503, "t1"), controller.state.value.error)
        assertFalse(controller.state.value.empty)
    }

    @Test
    fun `a rejected token ends the session`() = runTest(dispatcher) {
        api.failure = ApiException(401, null, null, emptyList(), "t1")
        val controller = HomeController(service, this, dispatcher)

        controller.load()
        advanceUntilIdle()

        assertTrue(controller.state.value.sessionExpired)
        assertNull(session.current())
    }

    @Test
    fun `ballot loads the candidates grouped by authority`() = runTest(dispatcher) {
        val controller = BallotController(service, this, dispatcher)

        controller.load("e1")
        advanceUntilIdle()

        val ballot = controller.state.value.ballot!!
        assertEquals("Rector", ballot.sections.single().positionName)
        assertEquals("Ana Perez", ballot.sections.single().options.single().fullName)
    }

    @Test
    fun `ballot without a session asks to sign in again`() = runTest(dispatcher) {
        session.end()
        val controller = BallotController(service, this, dispatcher)

        controller.load("e1")
        advanceUntilIdle()

        assertTrue(controller.state.value.sessionExpired)
    }

    @Test
    fun `ballot shows errors`() = runTest(dispatcher) {
        api.failure = ApiException(422, "BALLOT_NOT_PUBLISHED", null, emptyList(), "t2")
        val controller = BallotController(service, this, dispatcher)

        controller.load("e1")
        advanceUntilIdle()

        assertEquals("BALLOT_NOT_PUBLISHED", controller.state.value.error?.code)
    }
}
