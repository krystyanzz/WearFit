package com.wearfit.app

import com.sun.net.httpserver.HttpServer
import com.wearfit.app.data.ai.CoachPersona
import com.wearfit.app.data.ai.CoachSuggestedExercise
import com.wearfit.app.data.ai.CoachSuggestedPlan
import com.wearfit.app.data.ai.WorkoutCoachParser
import com.wearfit.app.data.ai.WorkoutCoachService
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.net.InetSocketAddress

class CoachProxyRoutingTest {
    @Test fun normalizesBaseAndExistingEndpoint() {
        val expected = "https://example.org/path/v1/coach"
        for (url in listOf("https://example.org/path/", expected, "$expected/")) {
            assertEquals(expected, WorkoutCoachParser.normalizeProxyEndpoint(url))
        }
        assertEquals("http://localhost:8787/v1/coach", WorkoutCoachParser.normalizeProxyEndpoint("http://localhost:8787"))
    }

    @Test fun rejectsInvalidEndpoints() {
        for (url in listOf("", "coach", "https://", "ftp://host", "https://a b", "https://a?b", "https://a:99999")) {
            assertNull(WorkoutCoachParser.normalizeProxyEndpoint(url))
        }
    }

    @Test fun parsesSplitAndProfile() {
        val content = """{"reply":"Aqui está","profileUpdate":{"daysPerWeek":4},"days":[
            {"planName":"Peito","exercises":[{"name":"Supino","muscleGroup":"Peito"}]}]}"""
        val result = WorkoutCoachParser.parseProxyResponse(200, JSONObject().put("content", content).toString())
        assertEquals("Peito", result?.split?.days?.single()?.planName)
        assertEquals(4, result?.profileUpdate?.daysPerWeek)
        assertTrue(result!!.usedRemoteAi)
    }

    @Test fun handlesPlainTextAndMissingErrorBody() {
        assertEquals("Olá", WorkoutCoachParser.parseProxyResponse(200, """{"content":"Olá"}""")?.reply)
        assertTrue(WorkoutCoachParser.parseProxyResponse(429, "")!!.reply.contains("100 carteiras"))
        assertNull(WorkoutCoachParser.parseProxyResponse(502, "details"))
    }

    @Test fun proxyLimitKeepsOfflinePersonaAndDoesNotSendKey() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/v1/coach") { exchange ->
            val headers = exchange.requestHeaders
            val body = JSONObject(exchange.requestBody.bufferedReader().readText())
            val valid = headers.getFirst("X-WearFit-Device") == "device" &&
                headers.getFirst("X-WearFit-Client") == "android" && headers.getFirst("Authorization") == null &&
                !body.has("model") && body.getJSONArray("messages").length() == 2
            val bytes = """{"message":"Volte amanhã."}""".toByteArray()
            exchange.sendResponseHeaders(if (valid) 429 else 400, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        try {
            val day = CoachSuggestedPlan(planName = "A", exercises = listOf(CoachSuggestedExercise("Supino", "Peito")))
            val persona = CoachPersona("ab", "Atleta", emptyList(), "BR", "Foco", 1, "", "Ficha", "", listOf(day))
            val result = WorkoutCoachService().requestConversationTurn(
                "Treino do Atleta", emptyList(), emptyList(), listOf(persona), null, "private",
                proxyUrl = "http://127.0.0.1:${server.address.port}", deviceId = "device"
            )
            assertTrue(result.reply.startsWith("Volte amanhã."))
            assertEquals("Ficha", result.split?.splitName)
        } finally {
            server.stop(0)
        }
    }
}
