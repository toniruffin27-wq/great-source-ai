package com.unfiltered.chat;

import static org.junit.Assert.*;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

/** v1.1.0 shared protocol tests: schemas, redaction, fingerprint dedupe, GitHub issue round-trip, IdeaBrief. */
public class EcosystemProtocolTest {
    static final String ID1 = "11111111-1111-4111-8111-111111111111";
    static final String ID2 = "22222222-2222-4222-8222-222222222222";
    static final String ID3 = "33333333-3333-4333-8333-333333333333";
    static final String ID4 = "44444444-4444-4444-8444-444444444444";
    static final String ID5 = "55555555-5555-4555-8555-555555555555";
    static final String ID6 = "66666666-6666-4666-8666-666666666666";
    static final String ISO = "2026-12-30T12:00:00Z";

    static JSONObject issueEvent() {
        return EcosystemProtocol.issueEvent(EcosystemProtocol.APP_GSAI, "1.1.0", "error", "network", "TIMEOUT",
                "No reply after 45 seconds", new JSONObject(), "at Net$Stream.run(Net.java:1)", 45000L, 1798632000000L);
    }

    @Test public void everySchemaFixtureValidates() throws Exception {
        JSONObject brief = EcosystemProtocol.ideaBrief("great_source_ai", ID2, "Overhaul", "Fix all five apps",
                Collections.singletonList("zero spend"), Collections.singletonList("tests pass"), "high", new JSONArray(), 1L);
        assertEquals(Collections.emptyList(), EcosystemProtocol.validateIdeaBrief(brief));

        JSONObject plan = new JSONObject()
                .put("id", ID2).put("brief_id", brief.getString("id")).put("created_at", ISO)
                .put("created_by", "source_bots").put("summary", "Plan it")
                .put("steps", new JSONArray().put(new JSONObject().put("n", 1).put("action", "Inspect")
                        .put("owner", "bots").put("done_when", "report written").put("risk", "low")))
                .put("requires_confirmation", true).put("questions", new JSONArray()).put("status", "draft");
        assertEquals(Collections.emptyList(), EcosystemProtocol.validateBotPlan(plan));

        JSONObject packet = new JSONObject()
                .put("id", ID3).put("plan_id", ID2).put("created_at", ISO).put("target_repo", "great-source-ai")
                .put("base_branch", "main").put("work_branch", "overhaul/abc123").put("title", "Fix protocol")
                .put("files", new JSONArray().put(new JSONObject().put("path", "docs/ecosystem/schemas.json")
                        .put("change", "create").put("summary", "Add schemas")))
                .put("workflow", "android-ci.yml").put("inputs", new JSONObject())
                .put("needs_pat", true).put("approved_by_operator", false);
        assertEquals(Collections.emptyList(), EcosystemProtocol.validateBuildPacket(packet));

        JSONObject run = new JSONObject()
                .put("id", ID4).put("packet_id", ID3).put("repo", "great-source-ai").put("run_id", 123)
                .put("run_url", "https://github.com/toniruffin27-wq/great-source-ai/actions/runs/123")
                .put("branch", "overhaul/abc123").put("commit_sha", "abcdef1")
                .put("started_at", ISO).put("completed_at", JSONObject.NULL).put("status", "in_progress")
                .put("conclusion", JSONObject.NULL)
                .put("phases", new JSONArray().put(new JSONObject().put("name", "gradle")
                        .put("started_at", ISO).put("completed_at", ISO).put("duration_ms", 1234)))
                .put("total_duration_ms", 1234);
        assertEquals(Collections.emptyList(), EcosystemProtocol.validateGitHubRun(run));

        JSONObject report = new JSONObject()
                .put("id", ID5).put("run_id", ID4).put("created_at", ISO).put("repo", "great-source-ai")
                .put("version_name", "1.1.0").put("version_code", 38).put("apk_bytes", 24000000)
                .put("tests_total", 200).put("tests_passed", 200).put("tests_failed", 0)
                .put("artifact_url", JSONObject.NULL).put("summary", "All tests passed")
                .put("issues", new JSONArray());
        assertEquals(Collections.emptyList(), EcosystemProtocol.validateBuildReport(report));

        JSONObject ev = issueEvent();
        assertEquals(Collections.emptyList(), EcosystemProtocol.validateIssueEvent(ev));
    }

    @Test public void invalidIssueEventsAreRejected() throws Exception {
        JSONObject ev = issueEvent();
        assertFalse(EcosystemProtocol.validateIssueEvent(new JSONObject().put("id", ev.getString("id"))).isEmpty());
        ev.put("app", "unknown_app");
        ev.put("severity", "critical");
        ev.put("fingerprint", "xyz");
        ev.put("reported_to_hub", "no");
        assertTrue(EcosystemProtocol.validateIssueEvent(ev).size() >= 4);
        JSONObject missingFingerprint = issueEvent();
        missingFingerprint.remove("fingerprint");
        assertFalse(EcosystemProtocol.validateIssueEvent(missingFingerprint).isEmpty());
    }

    @Test public void issueEventRedactsSecretsAndEmails() throws Exception {
        JSONObject ctx = new JSONObject().put("screen", "chat").put("operation", "reply");
        JSONObject ev = EcosystemProtocol.issueEvent(EcosystemProtocol.APP_GSAI, "1.1.0", "error", "network", "HTTP_401",
                "Bad key sk-abcdefghijk123456 for kate@example.com and Bearer abcdefghijklmnop",
                ctx, "Authorization: Bearer abcdefghijklmnop\napi_key=sk-abcdefghijk123456", 12L, 1798632000000L);
        assertEquals(Collections.emptyList(), EcosystemProtocol.validateIssueEvent(ev));
        String all = ev.toString();
        assertFalse(all.contains("sk-abcdefghijk123456"));
        assertFalse(all.contains("kate@example.com"));
        assertFalse(all.contains("abcdefghijklmnop"));
        assertTrue(all.contains("[redacted]"));
        assertTrue(all.contains("[email]"));
        assertEquals(ISO, ev.getString("created_at"));
        assertFalse(ev.getBoolean("reported_to_hub"));
    }

    @Test public void fingerprintIsStableAcrossVolatileIdsAndWhitespace() {
        String a = EcosystemProtocol.fingerprint("great_source_ai", "ERR", "Failed for 123e4567-e89b-12d3-a456-426614174000 at  12:30");
        String b = EcosystemProtocol.fingerprint("great_source_ai", "ERR", " failed for 123e4567-e89b-12d3-a456-426614174000 at 12:30 ");
        assertEquals(a, b);
        assertNotEquals(a, EcosystemProtocol.fingerprint("source_bots", "ERR", "Failed for 123e4567-e89b-12d3-a456-426614174000 at 12:30"));
        assertNotEquals(a, EcosystemProtocol.fingerprint("great_source_ai", "OTHER", "Failed for 123e4567-e89b-12d3-a456-426614174000 at 12:30"));
        assertEquals(64, a.length());
        assertEquals("great_source_ai:" + a.substring(0, 16), EcosystemProtocol.dedupeKey("great_source_ai", a));
    }

    @Test public void issueRequestAndIngestRoundTrip() throws Exception {
        JSONObject ev = issueEvent();
        JSONObject req = EcosystemProtocol.issueRequest(ev);
        assertTrue(req.getString("title").startsWith("[IssueEvent] great_source_ai TIMEOUT:"));
        JSONArray labels = req.getJSONArray("labels");
        assertEquals("issue-event", labels.getString(0));
        assertEquals("app:great_source_ai", labels.getString(1));
        assertEquals("severity:error", labels.getString(2));
        assertTrue(req.getString("body").contains("```json"));
        assertTrue(req.getString("body").contains(ev.getString("fingerprint")));

        JSONObject issue = new JSONObject().put("body", req.getString("body"))
                .put("labels", new JSONArray().put(new JSONObject().put("name", "issue-event"))
                        .put(new JSONObject().put("name", "app:great_source_ai")));
        JSONObject parsed = EcosystemProtocol.parseIssueEvent(issue);
        assertNotNull(parsed);
        assertEquals(ev.getString("id"), parsed.getString("id"));
        assertEquals(ev.getString("fingerprint"), parsed.getString("fingerprint"));

        issue.put("labels", new JSONArray().put("bug"));
        assertNull(EcosystemProtocol.parseIssueEvent(issue));
        JSONObject badBody = new JSONObject().put("body", "```json\n{\"id\":\"nope\"}\n```")
                .put("labels", new JSONArray().put("issue-event"));
        assertNull(EcosystemProtocol.parseIssueEvent(badBody));
    }

    @Test public void ideaBriefFromChatIsValidAndStable() throws Exception {
        String chatId = "c1760000000000-abc123";
        String user = "Build a shared issue queue for all five apps";
        String assistant = "Here is the plan: use GitHub Issues as the queue.";
        JSONObject brief = EcosystemProtocol.ideaBriefFromChat(chatId, "Issue queue idea with a very long title that should be clipped to a safe length", user, assistant, 1798622400000L);
        assertEquals(Collections.emptyList(), EcosystemProtocol.validateIdeaBrief(brief));
        assertEquals(EcosystemProtocol.APP_GSAI, brief.getString("source_app"));
        assertEquals(user, brief.getString("goal"));
        assertEquals("normal", brief.getString("priority"));
        assertEquals(1, brief.getJSONArray("attachments").length());
        assertTrue(brief.getString("title").length() <= 120);
        JSONObject again = EcosystemProtocol.ideaBriefFromChat(chatId, "t", user, assistant, 1798622400000L);
        assertEquals(brief.getString("session_id"), again.getString("session_id"));
        assertNotEquals(brief.getString("id"), again.getString("id"));
        assertEquals(Collections.emptyList(), EcosystemProtocol.validateIdeaBrief(
                EcosystemProtocol.ideaBriefFromChat(chatId, "", "", "", 1798622400000L)));
    }

    @Test public void problemSchemasAreRejected() throws Exception {
        JSONObject plan = new JSONObject().put("id", ID2).put("brief_id", ID1).put("created_at", ISO)
                .put("created_by", "source_bots").put("summary", "x").put("steps", new JSONArray())
                .put("requires_confirmation", true).put("questions", new JSONArray()).put("status", "bogus");
        assertTrue(EcosystemProtocol.validateBotPlan(plan).size() >= 2);
        JSONObject packet = new JSONObject().put("id", ID3).put("plan_id", ID2).put("created_at", ISO)
                .put("target_repo", "other-repo").put("base_branch", "main").put("work_branch", "x")
                .put("title", "x").put("files", new JSONArray()).put("workflow", "ci.yml")
                .put("inputs", new JSONObject()).put("needs_pat", true).put("approved_by_operator", true);
        assertFalse(EcosystemProtocol.validateBuildPacket(packet).isEmpty());
        assertTrue(EcosystemProtocol.validateBotPlan(null).size() == 1);
        assertTrue(EcosystemProtocol.validateIdeaBrief(null).size() == 1);
        assertTrue(EcosystemProtocol.validateGitHubRun(null).size() == 1);
        assertTrue(EcosystemProtocol.validateBuildReport(null).size() == 1);
    }

    @Test public void githubPatShapeAndTimestampHelpers() {
        assertTrue(EcosystemProtocol.looksLikeGithubPat("github_pat_11ABCDEFG_abcdefghijklmnopqrstuvwxyz"));
        assertFalse(EcosystemProtocol.looksLikeGithubPat("ghp_short"));
        assertFalse(EcosystemProtocol.looksLikeGithubPat("password"));
        assertFalse(EcosystemProtocol.looksLikeGithubPat(null));
        assertTrue(EcosystemProtocol.isUuid(ID1));
        assertFalse(EcosystemProtocol.isUuid("c1760000000000-abc123"));
        assertTrue(EcosystemProtocol.isIso(ISO));
        assertFalse(EcosystemProtocol.isIso("December 30, 2026"));
        assertEquals(ISO, EcosystemProtocol.nowIso(1798632000000L));
        assertEquals(Arrays.asList("ok"), Collections.singletonList("ok"));
    }
}
