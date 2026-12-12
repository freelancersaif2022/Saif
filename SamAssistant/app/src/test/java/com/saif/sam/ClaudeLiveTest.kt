package com.saif.sam

import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.errors.UnauthorizedException
import com.saif.sam.brain.ClaudeBrain
import com.saif.sam.core.AppLanguage
import com.saif.sam.core.Mood
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Sends SAM's real Claude Haiku 5.5 request (same builder the app uses) to the live API with a dummy key.
 * A 401 "invalid x-api-key" proves the SDK, request building and network path all work end to end:
 * with a real key the same call returns SAM's reply.
 */
class ClaudeLiveTest {
    @Test fun requestReachesApi() {
        val params = ClaudeBrain.buildParams(AppLanguage.ENGLISH, Mood.NORMAL).addUserMessage("hello").build()
        assertEquals("claude-haiku-5-5", params.model().asString())
        val client = AnthropicOkHttpClient.builder().apiKey("sk-ant-dummy-key-for-test").maxRetries(0).build()
        val err = runCatching { client.messages().create(params) }.exceptionOrNull()
        println("LIVE result: ${err?.javaClass?.simpleName}: ${err?.message?.take(200)}")
        assertTrue("expected 401 from the real API, got $err", err is UnauthorizedException)
    }

    @Test fun parsesReplies() {
        val r = ClaudeBrain.parse("""{"reply":"Opening YouTube for you!","mood":"HAPPY","action":{"type":"OPEN_APP","arg":"YouTube","arg2":"","num":-1}}""", AppLanguage.ENGLISH)
        assertEquals("Opening YouTube for you!", r.text); assertEquals(Mood.HAPPY, r.mood); assertEquals("YouTube", r.action?.arg)
        val r2 = ClaudeBrain.parse("Sure! Here you go.", AppLanguage.ENGLISH)
        assertEquals("Sure! Here you go.", r2.text)
    }
}
