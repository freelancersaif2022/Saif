package com.saif.sam

import com.saif.sam.brain.OpenRouterBrain
import com.saif.sam.core.AppLanguage
import com.saif.sam.core.Mood
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenRouterTest {
    @Test fun requestShape() {
        val r = OpenRouterBrain.buildRequest(OpenRouterBrain.DEFAULT_MODEL, "hello", AppLanguage.BENGALI, Mood.HAPPY)
        assertEquals("anthropic/claude-haiku-5.5", r.getString("model"))
        val msgs = r.getJSONArray("messages")
        assertEquals("system", msgs.getJSONObject(0).getString("role"))
        assertTrue(msgs.getJSONObject(0).getString("content").contains("Bengali"))
        assertEquals("user", msgs.getJSONObject(msgs.length() - 1).getString("role"))
        assertEquals("hello", msgs.getJSONObject(msgs.length() - 1).getString("content"))
        // roles must alternate after the system message
        for (i in 2 until msgs.length()) assertTrue(msgs.getJSONObject(i).getString("role") != msgs.getJSONObject(i - 1).getString("role"))
    }
}
