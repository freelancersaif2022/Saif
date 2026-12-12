package com.saif.sam

import com.saif.sam.brain.Action
import com.saif.sam.brain.Action.Type
import com.saif.sam.brain.CommandParser
import org.junit.Assert.assertEquals
import org.junit.Test

class ChatTest {
    private fun p(s: String): Action = CommandParser.parse(s) ?: error("not parsed: $s")
    private fun check(s: String, type: Type, app: String, pos: Int, text: String = "", name: String = "", video: Boolean = false) {
        val a = p(s)
        assertEquals("type for: $s", type, a.type)
        assertEquals("app for: $s", app, a.arg)
        assertEquals("position for: $s", pos, a.num)
        if (type == Type.CHAT_SEND) assertEquals("text for: $s", text, a.arg2)
        if (type == Type.CHAT_CALL) assertEquals("video for: $s", video, a.arg2 == "video")
        assertEquals("name for: $s", name, a.arg3)
    }

    @Test fun english() {
        check("open WhatsApp and send hello how are you to the first chat", Type.CHAT_SEND, "WhatsApp", 1, "hello how are you")
        check("whatsapp first chat message good morning", Type.CHAT_SEND, "WhatsApp", 1, "good morning")
        check("send I am coming to the second chat on messenger", Type.CHAT_SEND, "Messenger", 2, "I am coming")
        check("open messenger third chat", Type.CHAT_OPEN, "Messenger", 3)
        check("call the first chat on whatsapp", Type.CHAT_CALL, "WhatsApp", 1)
        check("video call second chat on whatsapp", Type.CHAT_CALL, "WhatsApp", 2, video = true)
        check("send hi to rahul on messenger", Type.CHAT_SEND, "Messenger", -1, "hi", name = "rahul")
        check("call rahul on whatsapp", Type.CHAT_CALL, "WhatsApp", -1, name = "rahul")
        check("open telegram chat number 4", Type.CHAT_OPEN, "Telegram", 4)
        assertEquals(Type.OPEN_APP, p("open whatsapp").type)
    }

    @Test fun bengali() {
        check("হোয়াটসঅ্যাপে প্রথম চ্যাটে হাই কেমন আছো পাঠাও", Type.CHAT_SEND, "WhatsApp", 1, "হাই কেমন আছো")
        check("মেসেঞ্জারে দ্বিতীয় চ্যাট খোলো", Type.CHAT_OPEN, "Messenger", 2)
        check("হোয়াটসঅ্যাপে তৃতীয় চ্যাটে কল করো", Type.CHAT_CALL, "WhatsApp", 3)
        check("মেসেঞ্জারে রাহুলকে আমি আসছি পাঠাও", Type.CHAT_SEND, "Messenger", -1, "আমি আসছি", name = "রাহুল")
        assertEquals(Type.OPEN_APP, p("হোয়াটসঅ্যাপ খোলো").type)
    }

    @Test fun hindi() {
        check("व्हाट्सएप पर पहली चैट में नमस्ते भेजो", Type.CHAT_SEND, "WhatsApp", 1, "नमस्ते")
        check("मैसेंजर पर दूसरी चैट खोलो", Type.CHAT_OPEN, "Messenger", 2)
        check("व्हाट्सएप पर पहली चैट को वीडियो कॉल करो", Type.CHAT_CALL, "WhatsApp", 1, video = true)
        check("मैसेंजर पर राहुल को कॉल करो", Type.CHAT_CALL, "Messenger", -1, name = "राहुल")
        assertEquals(Type.OPEN_APP, p("इंस्टाग्राम खोलो").type)
    }

    @Test fun hinglishBanglish() {
        check("whatsapp pe pehli chat me hello bhejo", Type.CHAT_SEND, "WhatsApp", 1, "hello")
        check("messenger e prothom chat e kemon acho pathao", Type.CHAT_SEND, "Messenger", 1, "kemon acho")
        check("whatsapp dusri chat call karo", Type.CHAT_CALL, "WhatsApp", 2)
    }
}
