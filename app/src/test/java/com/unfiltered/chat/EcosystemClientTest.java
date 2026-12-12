package com.unfiltered.chat;

import org.junit.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

public class EcosystemClientTest {
    final List<String> calls = new ArrayList<>();
    EcosystemClient client(final int code, final String body) {
        return new EcosystemClient(EcosystemClient.SOURCEBOTS_BASE, "tok", (m, u, b, bd) -> { calls.add(m + " " + u + " " + b); return new EcosystemClient.Response(code, body); });
    }
    @Test public void pointsAtSourceBotsLoopback() {
        assertEquals("http://127.0.0.1:8097", EcosystemClient.SOURCEBOTS_BASE);
        assertEquals("com.sourceai.permission.ECOSYSTEM_AUTH", EcosystemClient.AUTH_PERMISSION);
    }
    @Test public void listsBotsWithBearer() throws Exception {
        List<EcosystemClient.Bot> b = client(200, "{\"bots\":[{\"id\":\"b1\",\"name\":\"Robert\",\"status\":\"idle\",\"lastActive\":5}]}").listBots();
        assertEquals(1, b.size());
        assertEquals("Robert", b.get(0).name);
        assertEquals("GET http://127.0.0.1:8097/bots tok", calls.get(0));
        assertEquals("b1", EcosystemClient.findByName(b, "robert").id);
    }
    @Test public void deleteNeverSentWithoutConfirmation() throws Exception {
        EcosystemClient c = client(200, "{\"deleted\":true}");
        try { c.deleteBot("b1", false); fail(); } catch (IllegalStateException expected) {}
        assertTrue(calls.isEmpty());
        assertEquals("{\"deleted\":true}", c.deleteBot("b1", true));
        assertEquals("DELETE http://127.0.0.1:8097/bots/b1?confirmed=true tok", calls.get(0));
    }
    @Test public void errorsAreHonest() {
        try { client(409, "{}").deleteBot("b1", true); fail(); } catch (Exception e) { assertTrue(e.getMessage().contains("refused")); }
        try { client(401, "{}").listBots(); fail(); } catch (Exception e) { assertTrue(e.getMessage().contains("token")); }
        assertFalse(client(500, "").health());
        assertTrue(client(200, "{\"ok\":true}").health());
    }
    @Test public void spokenConfirmation() {
        assertTrue(EcosystemClient.isDeleteConfirmation("Yes, delete it."));
        assertTrue(EcosystemClient.isDeleteConfirmation("okay yes delete it"));
        assertFalse(EcosystemClient.isDeleteConfirmation("no don't delete it"));
        assertFalse(EcosystemClient.isDeleteConfirmation("delete it"));
        assertFalse(EcosystemClient.isDeleteConfirmation(null));
        assertEquals("Robert", EcosystemClient.deleteRequestName("Delete bot Robert."));
        assertEquals("Sky Helper", EcosystemClient.deleteRequestName("please delete the bot named Sky Helper"));
        assertNull(EcosystemClient.deleteRequestName("what bots do I have"));
    }
    @Test public void trustTokensGateDeleteBehindOneConfirm() {
        TrustTokens tt = new TrustTokens(new byte[]{1, 2, 3, 4}, "s1");
        String tok = tt.mint("greatsourceai", new java.util.HashSet<>(java.util.Arrays.asList(EcosystemClient.DELETE_SCOPE, "bots:read")), true);
        assertEquals(TrustTokens.Verdict.CONFIRM, tt.check(tok, EcosystemClient.DELETE_SCOPE, true));
        assertEquals(TrustTokens.Verdict.OK, tt.check(tok, "bots:read", true));
        assertEquals(TrustTokens.Verdict.DENY, tt.check(tok, EcosystemClient.DELETE_SCOPE, false));
    }
}
