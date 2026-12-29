package com.unfiltered.chat;

import org.junit.Test;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import static org.junit.Assert.*;

public class RailModelTest {
    static final long DAY = 86_400_000L, NOW = 100 * DAY + 12 * 3_600_000L;   // midday, so a second/day before NOW stays on its calendar day
    @Test public void projects() {
        assertEquals("Sevz", RailModel.projectOf("[Sevz] voice fixes"));
        assertEquals("TikTok", RailModel.projectOf("TikTok: day 12 script"));
        assertNull(RailModel.projectOf("just a chat"));
        assertNull(RailModel.projectOf(null));
    }
    @Test public void groupsInOrder() {
        List<RailModel.Item> l = new ArrayList<>(Arrays.asList(
                new RailModel.Item("a", "Old", "", NOW - 40 * DAY, false),
                new RailModel.Item("b", "New chat", "how do I plan a launch party for friends next week", NOW - 1000, false),
                new RailModel.Item("c", "Fav", "", NOW - 50 * DAY, true),
                new RailModel.Item("d", "[Sevz] build", "", NOW - 3 * DAY, false),
                new RailModel.Item("e", "Yest", "", NOW - DAY - 1000, false)));
        Map<String, List<RailModel.Item>> g = RailModel.group(l, NOW);
        assertEquals(Arrays.asList("Pinned", "Project \u00B7 Sevz", "Today", "Yesterday", "Older"), new ArrayList<>(g.keySet()));
        assertEquals("how do I plan a launch party for friends…", RailModel.displayTitle(g.get("Today").get(0)));
        assertEquals("Old", RailModel.displayTitle(g.get("Older").get(0)));
    }
}
