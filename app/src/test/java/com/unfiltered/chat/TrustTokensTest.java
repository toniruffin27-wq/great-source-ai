package com.unfiltered.chat;

import static org.junit.Assert.*;
import java.util.Arrays;
import java.util.HashSet;
import org.junit.Test;

public class TrustTokensTest {
    TrustTokens tt = new TrustTokens("k1-session-key".getBytes(), "S1");
    String tok = tt.mint("sevz", new HashSet<>(Arrays.asList("bots:read", "chat:stream", "send:external")), true);
    @Test public void routineFlowsNoPrompt() { assertEquals(TrustTokens.Verdict.OK, tt.check(tok, "bots:read", true)); }
    @Test public void externalSendConfirmOnce() { assertEquals(TrustTokens.Verdict.CONFIRM, tt.check(tok, "send:external", true)); }
    @Test public void scopeNotGranted() { assertEquals(TrustTokens.Verdict.DENY, tt.check(tok, "memory:write", true)); }
    @Test public void lockedDenies() { assertEquals(TrustTokens.Verdict.DENY, tt.check(tok, "bots:read", false)); }
    @Test public void tamperDenies() { assertEquals(TrustTokens.Verdict.DENY, tt.check(tok.replace("sevz", "evil"), "bots:read", true)); }
    @Test public void newSessionInvalidates() {
        TrustTokens next = new TrustTokens("k2".getBytes(), "S2");
        assertEquals(TrustTokens.Verdict.DENY, next.check(tok, "bots:read", true));
    }
    @Test(expected = IllegalStateException.class) public void cannotMintLocked() { tt.mint("sevz", new HashSet<>(Arrays.asList("bots:read")), false); }
    @Test(expected = IllegalArgumentException.class) public void unknownApp() { tt.mint("other", new HashSet<>(Arrays.asList("bots:read")), true); }
}
