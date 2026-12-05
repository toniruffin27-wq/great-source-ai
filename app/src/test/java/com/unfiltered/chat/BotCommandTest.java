package com.unfiltered.chat;

import static org.junit.Assert.*;

import org.junit.Test;

public class BotCommandTest {
    private static String name(String s) { BotCommand.Parsed p = BotCommand.parse(s); return p == null ? null : p.botName; }

    @Test public void basicForms() {
        assertEquals("Robert", name("send that to my bot Robert"));
        assertEquals("Robert", name("Send this to my bot Robert."));
        assertEquals("Robert", name("send it to Robert"));
        assertEquals("Robert", name("give that to my bot Robert"));
        assertEquals("Robert", name("pass it to Robert please"));
        assertEquals("Robert", name("pass that along to bot Robert"));
        assertEquals("Robert", name("Hey, can you send that to my bot Robert?"));
        assertEquals("Robert", name("okay send that over to Robert"));
        assertEquals("Robert", name("send that reply to my bot named Robert in SourceBots"));
    }
    @Test public void multiWordAndCase() {
        assertEquals("Money Mike", name("send that to my bot Money Mike"));
        assertEquals("robert", name("SEND THAT TO ROBERT".toLowerCase()));
        assertEquals("R2-D2", name("send it to my bot R2-D2"));
        assertEquals("Robert", name("send that to my bot \u201CRobert\u201D"));
    }
    @Test public void inlineContent() {
        BotCommand.Parsed p = BotCommand.parse("send this to my bot Robert: buy oat milk and call the vet");
        assertNotNull(p);
        assertEquals("Robert", p.botName);
        assertEquals("buy oat milk and call the vet", p.inline);
        assertEquals("buy oat milk and call the vet", BotCommand.content(p, "last reply", "idea"));
    }
    @Test public void contentFallbacks() {
        BotCommand.Parsed p = BotCommand.parse("send that to Robert");
        assertEquals("The plan.", BotCommand.content(p, "The plan.\n<<<FOLLOWUPS>>>\nmore?", "my idea"));
        assertEquals("my idea", BotCommand.content(p, "", "my idea"));
        assertEquals("my idea", BotCommand.content(p, "<think>only thoughts</think>", "my idea"));
        assertEquals("", BotCommand.content(p, null, null));
    }
    @Test public void notCommands() {
        assertNull(name("send it to me"));
        assertNull(name("give it to them"));
        assertNull(name("pass it to the next function"));
        assertNull(name("how do I send that to my mom by email in Gmail and also copy my sister on it"));
        assertNull(name("Write a function that should send it to the printer"));
        assertNull(name("send it to the printer"));
        assertNull(name("what does send that to Robert mean"));
        assertNull(name("send a letter to Robert"));
        assertNull(name(""));
        assertNull(name(null));
        assertNull(name("send that to"));
    }
    @Test public void confirmNamesTheBot() { assertTrue(BotCommand.confirmLine("Robert").contains("Robert")); }
    @Test public void contractConstants() {
        assertEquals("com.sourcebots.action.SEND_TO_BOT", BotCommand.ACTION);
        assertEquals("bot_name", BotCommand.EXTRA_BOT_NAME);
        assertEquals("text", BotCommand.EXTRA_TEXT);
        assertEquals("source", BotCommand.EXTRA_SOURCE);
        assertEquals("start", BotCommand.EXTRA_START);
        assertEquals("great_source", BotCommand.SOURCE);
    }
}
