package com.unfiltered.chat;

import static org.junit.Assert.*;

import org.junit.Test;

/** v1.1.0 Cloud / Local / Auto route rules. */
public class ModelRouterTest {
    @Test public void cloudIsTheSafeDefault() {
        assertEquals(ModelRouter.Mode.CLOUD, ModelRouter.parse(null));
        assertEquals(ModelRouter.Mode.CLOUD, ModelRouter.parse(""));
        assertEquals(ModelRouter.Mode.CLOUD, ModelRouter.parse("something-else"));
        assertEquals(ModelRouter.Mode.LOCAL, ModelRouter.parse("LOCAL"));
        assertEquals(ModelRouter.Mode.AUTO, ModelRouter.parse("auto"));
    }

    @Test public void cycleSkipsLocalWhenNoLocalModelIsInstalled() {
        assertEquals(ModelRouter.Mode.AUTO, ModelRouter.next(ModelRouter.Mode.CLOUD, false));
        assertEquals(ModelRouter.Mode.CLOUD, ModelRouter.next(ModelRouter.Mode.AUTO, false));
        assertEquals(ModelRouter.Mode.LOCAL, ModelRouter.next(ModelRouter.Mode.CLOUD, true));
        assertEquals(ModelRouter.Mode.AUTO, ModelRouter.next(ModelRouter.Mode.LOCAL, true));
        assertEquals(ModelRouter.Mode.CLOUD, ModelRouter.next(ModelRouter.Mode.AUTO, true));
    }

    @Test public void localNeverFallsBackToCloudAndCloudNeverSelectsLocal() {
        assertEquals("local/qwen", ModelRouter.chooseModel(ModelRouter.Mode.LOCAL, "openai/gpt-4o-mini", "local/qwen", true));
        assertNull(ModelRouter.chooseModel(ModelRouter.Mode.LOCAL, "openai/gpt-4o-mini", "local/qwen", false));
        assertEquals("openai/gpt-4o-mini", ModelRouter.chooseModel(ModelRouter.Mode.CLOUD, "openai/gpt-4o-mini", "local/qwen", true));
        assertEquals("openai/gpt-4o-mini", ModelRouter.chooseModel(ModelRouter.Mode.AUTO, "openai/gpt-4o-mini", "local/qwen", true));
        assertFalse(ModelRouter.sendsToCloud(ModelRouter.Mode.LOCAL));
        assertTrue(ModelRouter.sendsToCloud(ModelRouter.Mode.CLOUD));
        assertTrue(ModelRouter.sendsToCloud(ModelRouter.Mode.AUTO));
        assertTrue(ModelRouter.explain(ModelRouter.Mode.LOCAL).contains("stay on this tablet"));
        assertTrue(ModelRouter.explain(ModelRouter.Mode.CLOUD).contains("Bridge"));
    }
}
