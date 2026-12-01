package com.jingjing.xinyu.data.ai

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

class ClientResilienceTest {
    private lateinit var server: MockWebServer

    @Before fun start() {
        server = MockWebServer()
        server.start()
    }

    @After fun stop() = server.shutdown()

    @Test fun bodyReadFailureResumesInsteadOfHangingForever() = runBlocking {
        // Headers arrive, then the connection drops while the body is being read: OkHttp would only
        // log this, so the client itself must resume the waiting coroutine.
        server.enqueue(
            MockResponse().setBody("x".repeat(256 * 1024)).setSocketPolicy(SocketPolicy.DISCONNECT_DURING_RESPONSE_BODY),
        )
        val request = Request.Builder().url(server.url("/chat/completions")).build()
        val outcome = withTimeout(15_000) { runCatching { OpenAiCompatibleClient().executeCancellable(request) } }
        assertTrue(outcome.exceptionOrNull() is IOException)
    }

    @Test fun normalResponseStillReturnsBody() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody("{\"ok\":true}"))
        val request = Request.Builder().url(server.url("/chat/completions")).build()
        val result = withTimeout(15_000) { OpenAiCompatibleClient().executeCancellable(request) }
        assertEquals(200, result.code)
        assertEquals("{\"ok\":true}", result.body)
    }

    @Test fun malformedToolArgumentsFailOnlyThatCall() {
        val calls = OpenAiCompatibleClient.parseToolCalls(
            JSONArray()
                .put(toolCall("a", "create_entry", "{\"kind\":\"NOTE\""))
                .put(toolCall("b", "save_daily_state", ""))
                .put(toolCall("c", "search_calendar", "{\"query\":\"会议\"}")),
        )
        assertEquals(listOf("create_entry", "save_daily_state", "search_calendar"), calls.map { it.name })
        assertNotNull(calls[0].argumentError)
        assertNull("blank arguments mean an empty object", calls[1].argumentError)
        assertNull(calls[2].argumentError)
        assertEquals("会议", calls[2].arguments.getString("query"))
    }

    @Test fun httpErrorsSeparateConfigurationFromTransientFailures() {
        assertTrue(AiHttpException(401, "bad key").isConfigurationError)
        assertTrue(AiHttpException(404, "model not found").isConfigurationError)
        assertFalse(AiHttpException(429, "rate limit").isConfigurationError)
        assertFalse(AiHttpException(408, "timeout").isConfigurationError)
        assertFalse(AiHttpException(503, "busy").isConfigurationError)
    }

    private fun toolCall(id: String, name: String, arguments: String) = JSONObject()
        .put("id", id)
        .put("type", "function")
        .put("function", JSONObject().put("name", name).put("arguments", arguments))
}
