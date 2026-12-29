package com.unfiltered.chat;

import static org.junit.Assert.*;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

public class ChatFlowTest {
    @Test public void attachments() {
        assertNull(ChatFlow.checkAttachments(Arrays.asList(1L, 25L * 1024 * 1024)));
        assertNotNull(ChatFlow.checkAttachments(Arrays.asList(0L)));
        assertNotNull(ChatFlow.checkAttachments(Arrays.asList(25L * 1024 * 1024 + 1)));
        assertNotNull(ChatFlow.checkAttachments(Collections.nCopies(9, 10L)));
        assertNull(ChatFlow.checkAttachments(Collections.nCopies(8, 10L)));
    }
    @Test public void streamStopNoConfirm() {
        ChatFlow.Stream s = new ChatFlow.Stream();
        s.start("Searching 3 sources");
        assertEquals("Stop", s.primaryButton());
        assertTrue(s.append("Hel")); assertTrue(s.append("lo"));
        assertEquals("Writing", s.status());
        s.stop();
        assertEquals(ChatFlow.Stream.State.STOPPED, s.state());
        assertFalse(s.append("x"));
        assertEquals("Hello", s.text());
        assertEquals("Send", s.primaryButton());
        assertTrue(s.actions().contains("Regenerate"));
        assertTrue(s.actions().contains("Copy"));
    }
    @Test public void scrollDiscipline() {
        ChatFlow.Scroll sc = new ChatFlow.Scroll();
        assertTrue(sc.onNewContent());
        sc.onUserScrolled(false);
        assertFalse(sc.onNewContent());
        assertTrue(sc.jumpVisible());
        sc.jumpToLatest();
        assertFalse(sc.jumpVisible());
        assertTrue(sc.onNewContent());
    }
    @Test public void labelsAndCitations() {
        assertEquals("Searching 3 sources", ChatFlow.statusLabel("search", 3, null));
        assertEquals("Reading report.pdf", ChatFlow.statusLabel("read", 0, "report.pdf"));
        assertEquals(Arrays.asList(1, 2), ChatFlow.verifiedCitations(Arrays.asList(1, 2, 2, 7, 0), 3));
        assertEquals("New chat", ChatFlow.autoTitle("   "));
        assertEquals("Today", ChatFlow.recencyGroup(0, 1000));
        assertEquals("Yesterday", ChatFlow.recencyGroup(0, 86_400_000L + 5));
    }
    @Test public void recencyUsesCalendarDays() {
        // 23 hours apart but across midnight: yesterday, not today
        java.util.Calendar a = java.util.Calendar.getInstance();
        a.set(2026, java.util.Calendar.DECEMBER, 29, 1, 0, 0);
        a.set(java.util.Calendar.MILLISECOND, 0);
        java.util.Calendar b = (java.util.Calendar) a.clone();
        b.add(java.util.Calendar.DAY_OF_MONTH, 1);
        b.set(java.util.Calendar.HOUR_OF_DAY, 0);
        assertEquals("Yesterday", ChatFlow.recencyGroup(a.getTimeInMillis(), b.getTimeInMillis()));
        java.util.Calendar late = (java.util.Calendar) a.clone();
        late.set(java.util.Calendar.HOUR_OF_DAY, 23);
        assertEquals("Today", ChatFlow.recencyGroup(a.getTimeInMillis(), late.getTimeInMillis()));
    }
}
