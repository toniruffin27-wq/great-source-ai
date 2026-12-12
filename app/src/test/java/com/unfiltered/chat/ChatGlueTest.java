package com.unfiltered.chat;

import org.junit.Test;
import java.util.Arrays;
import java.util.List;
import static org.junit.Assert.*;

public class ChatGlueTest {
    @Test public void sendBecomesStopWhileStreaming() {
        ChatFlow.Stream s = new ChatFlow.Stream();
        assertEquals("SEND", ChatGlue.primaryLabel(s));
        s.start("Sending your message");
        assertEquals("STOP", ChatGlue.primaryLabel(s));
        assertEquals("Stop the reply", ChatGlue.primaryDescription(s));
        s.stop();
        assertEquals("SEND", ChatGlue.primaryLabel(s));
        assertEquals("Reply stopped", ChatGlue.announcement(s.state()));
        assertEquals(5, s.actions().size());
    }
    @Test public void announcements() {
        assertEquals("MUI is writing", ChatGlue.announcement(ChatFlow.Stream.State.STREAMING));
        assertEquals("Reply complete", ChatGlue.announcement(ChatFlow.Stream.State.DONE));
        assertNull(ChatGlue.announcement(ChatFlow.Stream.State.IDLE));
    }
    @Test public void stepsCollapseToNewest() {
        ChatGlue.Steps st = new ChatGlue.Steps();
        assertEquals("", st.collapsed());
        st.add("Searching 3 sources"); st.add("Searching 3 sources"); st.add("Reading page"); st.add("Writing");
        assertEquals(3, st.all().size());
        assertEquals("3 steps \u00B7 Writing", st.collapsed());
        assertTrue(st.expanded().startsWith("1. Searching 3 sources"));
        st.reset(); st.add("Writing");
        assertEquals("Writing", st.collapsed());
    }
    @Test public void startLabelsAreNamed() {
        assertEquals("Reading notes.txt", ChatGlue.startLabel(false, true, "notes.txt", false));
        assertEquals("Searching 1 source", ChatGlue.startLabel(true, false, null, false));
        assertEquals("Running the on-device model", ChatGlue.startLabel(false, false, null, true));
        assertEquals("Sending your message", ChatGlue.startLabel(false, false, null, false));
    }
    @Test public void citationsOnlyForListedSources() {
        String r = "Paris is the capital [1]. It has 2.1M people [2][9].\n\nSources:\n[1] Britannica - https://www.britannica.com/place/Paris\n2. [INSEE](https://insee.fr/en/stats)";
        List<ChatGlue.Source> src = ChatGlue.sources(r);
        assertEquals(2, src.size());
        assertEquals("Britannica", src.get(0).title);
        assertEquals("INSEE", src.get(1).title);
        assertEquals("https://insee.fr/en/stats", src.get(1).url);
        assertEquals(Arrays.asList(1, 2), ChatGlue.citations(r, src));
        assertTrue(ChatGlue.citations("no sources [1]", ChatGlue.sources("no sources [1]")).isEmpty());
        assertEquals("example.org", ChatGlue.hostOf("https://www.example.org/a/b"));
    }
    @Test public void sanitizerRemovesActiveContent() {
        String bad = "Hi <script>alert(1)</script><img src=x onerror=\"steal()\"> [x](javascript:alert(1)) <a href=\"javascript:bad()\">a</a> <iframe src=y></iframe>";
        String s = ChatGlue.sanitizeMarkdown(bad);
        assertFalse(s.contains("<script"));
        assertFalse(s.contains("onerror"));
        assertFalse(s.toLowerCase().contains("javascript:"));
        assertFalse(s.contains("<iframe"));
        assertTrue(s.contains("[x](#)"));
    }
    @Test public void sanitizerClosesCutOffFence() {
        String cut = "Here:\n\u0060\u0060\u0060java\nint x = 1;";
        String s = ChatGlue.sanitizeMarkdown(cut);
        assertTrue(s.endsWith("\u0060\u0060\u0060"));
        String ok = "a\n\u0060\u0060\u0060\nb\n\u0060\u0060\u0060\n";
        assertEquals(ok, ChatGlue.sanitizeMarkdown(ok));
        assertEquals("", ChatGlue.sanitizeMarkdown(null));
    }
    @Test public void emptyStateChips() {
        assertTrue(ChatGlue.EXAMPLE_PROMPTS.size() >= 4);
        for (String p : ChatGlue.EXAMPLE_PROMPTS) assertFalse(p.trim().isEmpty());
    }
    @Test public void filesContextAndChip() {
        assertTrue(ChatGlue.isTextLike("a.md", null));
        assertTrue(ChatGlue.isTextLike("x", "application/json"));
        assertFalse(ChatGlue.isTextLike("a.pdf", "application/pdf"));
        assertTrue(ChatGlue.isImage("image/png"));
        String ctx = ChatGlue.filesContext(Arrays.asList("a.txt", "b.pdf"), Arrays.asList("hello", null));
        assertTrue(ctx.contains("--- a.txt ---\nhello"));
        assertTrue(ctx.contains("b.pdf (not a text file"));
        assertEquals("", ChatGlue.filesContext(null, null));
        assertEquals("2 files \u00B7 1.5 MB", ChatGlue.filesChip(2, 1572864L));
        StringBuilder big = new StringBuilder(); for (int i = 0; i < 50_000; i++) big.append('x');
        assertTrue(ChatGlue.filesContext(Arrays.asList("big.txt"), Arrays.asList(big.toString())).contains("(file shortened)"));
    }
    @Test public void attachmentCapUsesChatFlow() {
        assertNull(ChatFlow.checkAttachments(Arrays.asList(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L)));
        assertNotNull(ChatFlow.checkAttachments(Arrays.asList(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L)));
        assertNotNull(ChatFlow.checkAttachments(Arrays.asList(0L)));
        assertNotNull(ChatFlow.checkAttachments(Arrays.asList(25L * 1024 * 1024 + 1)));
    }
}
