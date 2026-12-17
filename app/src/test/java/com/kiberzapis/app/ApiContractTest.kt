package com.kiberzapis.app

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import com.kiberzapis.app.data.remote.ApiException
import com.kiberzapis.app.data.remote.AuthApi
import com.kiberzapis.app.data.remote.LoginRequest
import com.kiberzapis.app.data.remote.apiRequest
import retrofit2.Retrofit

class ApiContractTest {
    private lateinit var server: MockWebServer
    private lateinit var api: AuthApi

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val json = Json { ignoreUnknownKeys = true }
        api = Retrofit.Builder()
            .baseUrl(server.url("/api/v1/"))
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(AuthApi::class.java)
    }

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun loginUsesIdentifierAndReadsTokens() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody(
                    """
                    {
                      "accessToken":"access","refreshToken":"refresh",
                      "accessExpiresAt":"2026-12-04T12:00:00Z",
                      "refreshExpiresAt":"2026-12-24T12:00:00Z",
                      "user":{
                        "id":1,"email":"parent@demo.ru","phone":"+79990000000",
                        "fullName":"Анна Смирнова","role":"PARENT","status":"ACTIVE",
                        "createdAt":"2026-12-03T12:00:00Z","updatedAt":"2026-12-03T12:00:00Z"
                      },
                      "futureServerField":"ignored"
                    }
                    """.trimIndent()
                )
        )

        val response = apiRequest { api.login(LoginRequest("+7 999 000-00-00", "secret")) }
        val request = server.takeRequest()

        assertEquals("/api/v1/auth/login", request.path)
        assertTrue(request.body.readUtf8().contains("\"identifier\":\"+7 999 000-00-00\""))
        assertEquals("access", response.accessToken)
        assertEquals("refresh", response.refreshToken)
        assertEquals(1, response.user.id)
    }

    @Test
    fun serverValidationMessageIsPassedToUi() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(409)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"code":"CONFLICT","message":"Телефон уже используется","fieldErrors":{"phone":"Дублирование телефона"}}""")
        )

        val error = runCatching {
            apiRequest { api.login(LoginRequest("parent@demo.ru", "wrong")) }
        }.exceptionOrNull()

        assertTrue(error is ApiException)
        assertEquals("Дублирование телефона", error?.message)
        assertEquals(409, (error as ApiException).httpCode)
    }
}
