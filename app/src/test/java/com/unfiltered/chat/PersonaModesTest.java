package com.unfiltered.chat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PersonaModesTest {
    @Test
    public void defaultsToGroundedAndCyclesAllThree() {
        assertEquals(PersonaModes.Mode.GROUNDED, PersonaModes.parse(null));
        assertEquals(PersonaModes.Mode.GROUNDED, PersonaModes.parse("unknown"));
        assertEquals(PersonaModes.Mode.IMAGINATIVE, PersonaModes.parse("IMAGINATIVE"));
        assertEquals(PersonaModes.Mode.THINK, PersonaModes.parse("think"));
        assertEquals(PersonaModes.Mode.IMAGINATIVE, PersonaModes.next(PersonaModes.Mode.GROUNDED));
        assertEquals(PersonaModes.Mode.THINK, PersonaModes.next(PersonaModes.Mode.IMAGINATIVE));
        assertEquals(PersonaModes.Mode.GROUNDED, PersonaModes.next(PersonaModes.Mode.THINK));
    }

    @Test
    public void promptsMatchEachMode() {
        assertTrue(PersonaModes.prompt(PersonaModes.Mode.GROUNDED).contains("verified facts"));
        assertTrue(PersonaModes.prompt(PersonaModes.Mode.IMAGINATIVE).contains(PersonaModes.SPECULATION_MARK));
        assertTrue(PersonaModes.prompt(PersonaModes.Mode.THINK).toLowerCase().contains("step by step"));
    }

    @Test
    public void onlyImaginativeMarksSpeculation() {
        assertTrue(PersonaModes.marksSpeculation(PersonaModes.Mode.IMAGINATIVE));
        assertFalse(PersonaModes.marksSpeculation(PersonaModes.Mode.GROUNDED));
        assertFalse(PersonaModes.marksSpeculation(PersonaModes.Mode.THINK));
        assertTrue(PersonaModes.explain(PersonaModes.Mode.IMAGINATIVE).contains(PersonaModes.SPECULATION_MARK));
        assertTrue(PersonaModes.explain(PersonaModes.Mode.GROUNDED).contains("no speculation"));
    }
}
