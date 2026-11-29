package com.votaseguro.mobile.core.api

import com.votaseguro.mobile.core.api.dto.LoginRequest
import com.votaseguro.mobile.core.api.dto.UpdateContactRequest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class HttpClientTest {

    private val server = MockWebServer()
    private lateinit var voterApi: VoterApi

    @BeforeEach
    fun setUp() {
        server.start()
        voterApi = VoterApi(HttpClient(transactionIds = { "txn-1" }), server.url("/").toString())
    }

    @AfterEach
    fun tearDown() {
        server.close()
    }

    @Test
    fun `sends token and transaction id and reads the profile`() {
        server.enqueue(MockResponse.Builder().code(200).body(PROFILE_JSON).build())

        val profile = voterApi.getMe("jwt")

        val request = server.takeRequest()
        assertEquals("/v1/voters/me", request.url.encodedPath)
        assertEquals("Bearer jwt", request.headers["Authorization"])
        assertEquals("txn-1", request.headers["X-Transaction-Id"])
        assertEquals("Maria Andrade", profile.fullName)
        assertEquals(12, profile.tableNumber)
        assertEquals("Quito", profile.pollingPlace?.canton)
        assertEquals("170150", profile.residence?.parishCode)
        assertNull(profile.email)
    }

    @Test
    fun `reads a voter without polling place yet`() {
        server.enqueue(MockResponse.Builder().code(200).body(PROFILE_JSON
            .replace(Regex("\"pollingPlace\":\\{[^}]*\\}"), "\"pollingPlace\":null")
            .replace("\"tableNumber\":12", "\"tableNumber\":null")).build())

        val profile = voterApi.getMe("jwt")

        assertNull(profile.pollingPlace)
        assertNull(profile.tableNumber)
    }

    @Test
    fun `signs in as a mobile client and accepts empty answers`() {
        val authApi = AuthApi(HttpClient(transactionIds = { "txn-1" }), server.url("/").toString())
        server.enqueue(MockResponse.Builder().code(200).body("""
            {"accessToken":"jwt","tokenType":"Bearer","expiresAt":"2099-01-01T00:00:00Z","userId":"u1",
             "username":"1712345675","roles":["VOTER"],"sessionId":"s1","mustChangePassword":true}""").build())
        server.enqueue(MockResponse.Builder().code(204).build())

        val login = authApi.login(LoginRequest("1712345675", "x"))
        authApi.heartbeat("jwt")

        assertEquals(listOf("VOTER"), login.roles)
        assertEquals(true, login.mustChangePassword)
        val loginRequest = server.takeRequest()
        assertEquals(true, loginRequest.body?.utf8()?.contains("\"clientType\":\"MOBILE\""))
        val heartbeat = server.takeRequest()
        assertEquals("/v1/auth/sessions/current/heartbeat", heartbeat.url.encodedPath)
        assertEquals("Bearer jwt", heartbeat.headers["Authorization"])
    }

    @Test
    fun `sends only e-mail and phone on patch`() {
        server.enqueue(MockResponse.Builder().code(200).body(PROFILE_JSON).build())

        voterApi.updateMyContact("jwt", UpdateContactRequest("maria@mail.com", null))

        val request = server.takeRequest()
        assertEquals("PATCH", request.method)
        assertEquals("""{"email":"maria@mail.com","phone":null}""", request.body?.utf8())
    }

    @Test
    fun `turns problem details into ApiException`() {
        server.enqueue(MockResponse.Builder().code(400)
            .addHeader("X-Transaction-Id", "server-txn")
            .body("""{"status":400,"code":"VALIDATION_FAILED","detail":"Request validation failed",
                "errors":["phone: must be 7 to 15 digits"],"fields":["phone"]}""")
            .build())

        val error = assertThrows<ApiException> { voterApi.getMe("jwt") }

        assertEquals(400, error.status)
        assertEquals("VALIDATION_FAILED", error.code)
        assertEquals(listOf("phone"), error.fields)
        assertEquals("server-txn", error.transactionId)
    }

    @Test
    fun `keeps status when the error body is not json`() {
        server.enqueue(MockResponse.Builder().code(502).body("Bad gateway").build())

        val error = assertThrows<ApiException> { voterApi.getMe("jwt") }

        assertEquals(502, error.status)
        assertNull(error.code)
        assertEquals("txn-1", error.transactionId)
    }

    @Test
    fun `reports unreachable service as ConnectionException`() {
        val url = server.url("/").toString()
        server.close()

        assertThrows<ConnectionException> { VoterApi(HttpClient(), url).getMe("jwt") }
    }

    companion object {
        private val PROFILE_JSON = """
            {"id":"6f1c","nationalId":"1712345675","firstName":"Maria","lastName":"Andrade",
             "birthDate":"1990-03-15","email":null,"phone":"0991234567","address":"Av. Amazonas",
             "residence":{"parishCode":"170150","mainStreet":"Av. Amazonas"},"active":true,
             "pollingPlace":{"code":"PP-UIO-001","name":"Unidad Educativa Central","address":"Calle 1",
                             "canton":"Quito","province":"Pichincha"},
             "tableNumber":12,"createdAt":"2026-11-25T00:00:00Z","updatedAt":"2026-11-25T00:00:00Z"}
        """.trimIndent()
    }
}
