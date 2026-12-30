package com.unfiltered.chat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Shared ecosystem protocol (docs/ecosystem/schemas.json): pure Java + org.json so every rule is JVM-tested.
 * IssueEvents are validated and redacted on emit and on ingest. No bridge secret, token, email or prompt text
 * belongs in an event.
 */
public final class EcosystemProtocol {
    private EcosystemProtocol() {}

    public static final String ISSUE_REPO = "toniruffin27-wq/Source-Hub";
    public static final String ISSUE_LABEL = "issue-event";
    public static final String ISSUE_API = "https://api.github.com/repos/" + ISSUE_REPO + "/issues";
    public static final String EXTRA_IDEA_BRIEF = "idea_brief";

    public static final String APP_HUB = "source_hub";
    public static final String APP_GSAI = "great_source_ai";
    public static final String APP_BOTS = "source_bots";
    public static final String APP_READER = "source_ai_reader";
    public static final String APP_MUSIC = "source_music";

    public static final Set<String> ISSUE_APPS = unmodifiableSet(APP_HUB, APP_GSAI, APP_BOTS, APP_READER, APP_MUSIC);
    public static final Set<String> SOURCE_APPS = unmodifiableSet(APP_GSAI, APP_BOTS, APP_HUB);
    public static final Set<String> SEVERITIES = unmodifiableSet("error", "warning", "info");
    public static final Set<String> CATEGORIES = unmodifiableSet("runtime", "build", "sync", "network", "logic");
    public static final Set<String> PRIORITIES = unmodifiableSet("low", "normal", "high");
    public static final Set<String> ATTACHMENT_KINDS = unmodifiableSet("text", "link", "image");
    public static final Set<String> PLAN_OWNERS = unmodifiableSet("bots", "great_source_ai", "source_hub");
    public static final Set<String> RISKS = unmodifiableSet("low", "medium", "high");
    public static final Set<String> PLAN_STATUSES = unmodifiableSet("draft", "open", "approved", "rejected");
    public static final Set<String> TARGET_REPOS = unmodifiableSet(
            "Source-Hub", "great-source-ai", "source-reader-ai", "sourcebots", "source-music");
    public static final Set<String> FILE_CHANGES = unmodifiableSet("create", "update", "delete");
    public static final Set<String> RUN_STATUSES = unmodifiableSet("queued", "in_progress", "completed");
    public static final Set<String> CONCLUSIONS = unmodifiableSet("success", "failure", "cancelled", "skipped");
    public static final Set<String> PHASES = unmodifiableSet("checkout", "setup-java", "gradle", "test", "package", "upload");

    private static final Pattern UUID_RE = Pattern.compile(
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$");
    private static final Pattern ISO_RE = Pattern.compile(
            "^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?Z$");
    private static final Pattern FINGERPRINT_RE = Pattern.compile("^[0-9a-f]{64}$");
    private static final Pattern FENCED_JSON = Pattern.compile("(?s)```(?:json)?\\s*(\\{.*?\\})\\s*```");

    private static Set<String> unmodifiableSet(String... values) {
        return Collections.unmodifiableSet(new HashSet<>(Arrays.asList(values)));
    }

    public static String nowIso(long epochMs) {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(new Date(epochMs));
    }

    public static boolean isUuid(String s) { return s != null && UUID_RE.matcher(s).matches(); }
    public static boolean isIso(String s) { return s != null && ISO_RE.matcher(s).matches(); }

    private static String str(JSONObject o, String key) {
        if (o == null || !o.has(key) || o.isNull(key)) return "";
        Object v = o.opt(key);
        return v instanceof String ? ((String) v).trim() : "";
    }

    private static boolean isString(JSONObject o, String key) {
        return o != null && o.has(key) && !o.isNull(key) && o.opt(key) instanceof String;
    }

    private static boolean isInteger(JSONObject o, String key) {
        if (o == null || !o.has(key) || o.isNull(key)) return false;
        Object v = o.opt(key);
        return v instanceof Integer || v instanceof Long || v instanceof Short || v instanceof Byte;
    }

    private static boolean isBoolean(JSONObject o, String key) {
        return o != null && o.has(key) && o.opt(key) instanceof Boolean;
    }

    private static void requireUuid(JSONObject o, String key, List<String> errors) {
        String v = str(o, key);
        if (!isUuid(v)) errors.add(key + " must be a UUID");
    }

    private static void requireIso(JSONObject o, String key, boolean nullable, List<String> errors) {
        if (nullable && o != null && o.has(key) && o.isNull(key)) return;
        if (!isString(o, key) || !isIso(str(o, key))) errors.add(key + " must be an ISO-8601 UTC timestamp");
    }

    private static void requireText(JSONObject o, String key, List<String> errors) {
        if (!isString(o, key) || str(o, key).isEmpty()) errors.add(key + " must be a non-empty string");
    }

    private static void requireEnum(JSONObject o, String key, Set<String> allowed, List<String> errors) {
        String v = str(o, key);
        if (!allowed.contains(v)) errors.add(key + " must be one of " + allowed);
    }

    private static void requireStringArray(JSONObject o, String key, List<String> errors) {
        if (o == null || !(o.opt(key) instanceof JSONArray)) { errors.add(key + " must be an array of strings"); return; }
        JSONArray a = o.optJSONArray(key);
        for (int i = 0; i < a.length(); i++) {
            if (!(a.opt(i) instanceof String)) errors.add(key + "[" + i + "] must be a string");
        }
    }

    // ---------------------------------------------------------------- IssueEvent

    public static List<String> validateIssueEvent(JSONObject o) {
        List<String> errors = new ArrayList<>();
        if (o == null) { errors.add("IssueEvent is null"); return errors; }
        requireUuid(o, "id", errors);
        requireIso(o, "created_at", false, errors);
        requireEnum(o, "app", ISSUE_APPS, errors);
        requireText(o, "app_version", errors);
        requireEnum(o, "severity", SEVERITIES, errors);
        requireEnum(o, "category", CATEGORIES, errors);
        requireText(o, "code", errors);
        if (!str(o, "code").isEmpty() && !str(o, "code").matches("[A-Za-z0-9_.-]{1,64}"))
            errors.add("code must be 1-64 letters, digits, dot, dash or underscore");
        requireText(o, "message", errors);
        if (str(o, "message").length() > 1000) errors.add("message must be at most 1000 characters");
        if (!(o.opt("context") instanceof JSONObject)) errors.add("context must be an object with screen and operation");
        else {
            JSONObject ctx = o.optJSONObject("context");
            for (String k : new String[]{"screen", "operation"}) {
                if (!(ctx.opt(k) instanceof String)) errors.add("context." + k + " must be a string");
                else if (str(ctx, k).length() > 80) errors.add("context." + k + " must be at most 80 characters");
            }
        }
        if (!isString(o, "stack")) errors.add("stack must be a string");
        else if (str(o, "stack").length() > 8000) errors.add("stack must be at most 8000 characters");
        if (!isString(o, "fingerprint") || !FINGERPRINT_RE.matcher(str(o, "fingerprint")).matches())
            errors.add("fingerprint must be a 64-character lowercase sha256 hex string");
        requireText(o, "dedupe_key", errors);
        if (str(o, "dedupe_key").length() > 200) errors.add("dedupe_key must be at most 200 characters");
        if (!isInteger(o, "duration_ms") || o.optLong("duration_ms") < 0) errors.add("duration_ms must be a non-negative integer");
        if (!isBoolean(o, "reported_to_hub")) errors.add("reported_to_hub must be a boolean");
        return errors;
    }

    public static String normalizeMessage(String message) {
        String s = message == null ? "" : message.toLowerCase(Locale.US);
        s = s.replaceAll("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}", "<uuid>");
        s = s.replaceAll("\\b[0-9a-f]{16,}\\b", "<id>");
        s = s.replaceAll("\\s+", " ").trim();
        return s.length() > 300 ? s.substring(0, 300) : s;
    }

    public static String sha256Hex(String s) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest((s == null ? "" : s).getBytes(StandardCharsets.UTF_8));
            StringBuilder b = new StringBuilder();
            for (byte x : d) b.append(String.format(Locale.US, "%02x", x));
            return b.toString();
        } catch (Exception e) {
            return "";
        }
    }

    public static String fingerprint(String app, String code, String message) {
        return sha256Hex((app == null ? "" : app) + "|" + (code == null ? "" : code) + "|" + normalizeMessage(message));
    }

    public static String dedupeKey(String app, String fingerprint) {
        String fp = fingerprint == null ? "" : fingerprint;
        return (app == null ? "" : app) + ":" + (fp.length() > 16 ? fp.substring(0, 16) : fp);
    }

    public static String redact(String text) {
        if (text == null) return "";
        String s = text;
        s = s.replaceAll("(?i)(Bearer\\s+)[A-Za-z0-9._~+/=-]{6,}", "$1[redacted]");
        s = s.replaceAll("(?i)\\b(shb_|ghp_|github_pat_|sk-or-v1-|sk-proj-|sk-)[A-Za-z0-9_-]{6,}", "$1[redacted]");
        s = s.replaceAll("(?i)\\b(api[_-]?key|token|secret|password|passcode)\\s*[:=]\\s*\\S+", "$1=[redacted]");
        s = s.replaceAll("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}", "[email]");
        return s;
    }

    public static boolean looksLikeGithubPat(String pat) {
        if (pat == null) return false;
        String p = pat.trim();
        return p.length() >= 20 && (p.startsWith("github_pat_") || p.startsWith("ghp_"));
    }

    public static JSONObject issueEvent(String app, String appVersion, String severity, String category,
                                        String code, String message, JSONObject context, String stack,
                                        long durationMs, long nowMs) {
        JSONObject ev = new JSONObject();
        try {
            String safeMessage = redact(shorten(message, 600));
            String fp = fingerprint(app, code, safeMessage);
            JSONObject ctx = new JSONObject();
            ctx.put("screen", redact(shorten(context == null ? "" : context.optString("screen", ""), 80)));
            ctx.put("operation", redact(shorten(context == null ? "" : context.optString("operation", ""), 80)));
            ev.put("id", UUID.randomUUID().toString());
            ev.put("created_at", nowIso(nowMs));
            ev.put("app", app);
            ev.put("app_version", appVersion == null ? "" : appVersion);
            ev.put("severity", severity);
            ev.put("category", category);
            ev.put("code", code == null ? "" : code);
            ev.put("message", safeMessage);
            ev.put("context", ctx);
            ev.put("stack", redact(shorten(stack == null ? "" : stack, 4000)));
            ev.put("fingerprint", fp);
            ev.put("dedupe_key", dedupeKey(app, fp));
            ev.put("duration_ms", Math.max(0L, durationMs));
            ev.put("reported_to_hub", false);
        } catch (Exception ignored) {}
        return ev;
    }

    public static String shorten(String s, int max) {
        String t = s == null ? "" : s.replaceAll("\\s+", " ").trim();
        return t.length() > max ? t.substring(0, Math.max(0, max - 1)) + "\u2026" : t;
    }

    public static JSONObject issueRequest(JSONObject ev) {
        JSONObject req = new JSONObject();
        try {
            String app = str(ev, "app");
            String code = str(ev, "code");
            String sev = str(ev, "severity");
            JSONArray labels = new JSONArray()
                    .put(ISSUE_LABEL)
                    .put("app:" + app)
                    .put("severity:" + sev);
            req.put("title", "[IssueEvent] " + app + " " + code + ": " + shorten(str(ev, "message"), 72));
            req.put("labels", labels);
            String human = "Source app: " + app + " " + str(ev, "app_version") + "\n"
                    + "Severity: " + sev + "\n"
                    + "Category: " + str(ev, "category") + "\n"
                    + "Code: " + code + "\n"
                    + "When: " + str(ev, "created_at") + "\n"
                    + "Summary: " + shorten(str(ev, "message"), 300) + "\n";
            req.put("body", human + "\n```json\n" + ev.toString(2) + "\n```\n");
        } catch (Exception ignored) {}
        return req;
    }

    /** Returns the validated IssueEvent in a GitHub issue body, or null. */
    public static JSONObject parseIssueEvent(JSONObject issue) {
        if (issue == null) return null;
        JSONArray labels = issue.optJSONArray("labels");
        boolean labelled = false;
        if (labels != null) {
            for (int i = 0; i < labels.length(); i++) {
                Object l = labels.opt(i);
                String name = l instanceof JSONObject ? ((JSONObject) l).optString("name") : String.valueOf(l);
                if (ISSUE_LABEL.equals(name)) { labelled = true; break; }
            }
        }
        if (!labelled) return null;
        String body = issue.optString("body", "");
        Matcher m = FENCED_JSON.matcher(body);
        if (!m.find()) return null;
        try {
            JSONObject ev = new JSONObject(m.group(1));
            return validateIssueEvent(ev).isEmpty() ? ev : null;
        } catch (Exception e) {
            return null;
        }
    }

    // ---------------------------------------------------------------- IdeaBrief / BotPlan / build flow

    public static List<String> validateIdeaBrief(JSONObject o) {
        List<String> errors = new ArrayList<>();
        if (o == null) { errors.add("IdeaBrief is null"); return errors; }
        requireUuid(o, "id", errors);
        requireIso(o, "created_at", false, errors);
        requireEnum(o, "source_app", SOURCE_APPS, errors);
        requireUuid(o, "session_id", errors);
        requireText(o, "title", errors);
        requireText(o, "goal", errors);
        requireStringArray(o, "constraints", errors);
        requireStringArray(o, "acceptance", errors);
        requireEnum(o, "priority", PRIORITIES, errors);
        if (!(o.opt("attachments") instanceof JSONArray)) errors.add("attachments must be an array");
        else {
            JSONArray a = o.optJSONArray("attachments");
            for (int i = 0; i < a.length(); i++) {
                JSONObject at = a.optJSONObject(i);
                if (at == null) { errors.add("attachments[" + i + "] must be an object"); continue; }
                if (!ATTACHMENT_KINDS.contains(str(at, "kind"))) errors.add("attachments[" + i + "].kind is invalid");
                if (str(at, "value").isEmpty()) errors.add("attachments[" + i + "].value must be non-empty");
            }
        }
        return errors;
    }

    public static JSONObject ideaBrief(String sourceApp, String sessionId, String title, String goal,
                                       List<String> constraints, List<String> acceptance, String priority,
                                       JSONArray attachments, long nowMs) {
        JSONObject o = new JSONObject();
        try {
            o.put("id", UUID.randomUUID().toString());
            o.put("created_at", nowIso(nowMs));
            o.put("source_app", sourceApp);
            o.put("session_id", sessionId);
            o.put("title", title == null ? "" : title.trim());
            o.put("goal", goal == null ? "" : goal.trim());
            o.put("constraints", new JSONArray(constraints == null ? Collections.emptyList() : constraints));
            o.put("acceptance", new JSONArray(acceptance == null ? Collections.emptyList() : acceptance));
            o.put("priority", priority == null ? "normal" : priority);
            o.put("attachments", attachments == null ? new JSONArray() : attachments);
        } catch (Exception ignored) {}
        return o;
    }

    /** Converts the current chat idea into a valid IdeaBrief. The chat id maps to a stable UUID session id. */
    public static JSONObject ideaBriefFromChat(String chatId, String title, String userText, String assistantText, long nowMs) {
        String session = isUuid(chatId) ? chatId : UUID.nameUUIDFromBytes(
                ("gsai-chat:" + (chatId == null ? "" : chatId)).getBytes(StandardCharsets.UTF_8)).toString();
        String goal = shorten(userText, 4000);
        if (goal.isEmpty()) goal = shorten(assistantText, 4000);
        String safeTitle = shorten(title == null || title.trim().isEmpty() ? "Idea from Great Source AI" : title, 120);
        List<String> constraints = new ArrayList<>();
        constraints.add("Single personal operator; no teams, billing seats or admin panels.");
        constraints.add("Zero spend: free tiers, open-source tools and on-device features only.");
        JSONArray attachments = new JSONArray();
        String evidence = shorten(assistantText, 1000);
        if (!evidence.isEmpty()) {
            try { attachments.put(new JSONObject().put("kind", "text").put("value", evidence)); } catch (Exception ignored) {}
        }
        JSONObject brief = ideaBrief(APP_GSAI, session, safeTitle, goal, constraints,
                Collections.singletonList("Source Bots returns a BotPlan for operator approval before any build."),
                "normal", attachments, nowMs);
        if (brief.optString("goal", "").isEmpty()) {
            try { brief.put("goal", "Refine the idea from the current conversation."); } catch (Exception ignored) {}
        }
        return brief;
    }

    public static List<String> validateBotPlan(JSONObject o) {
        List<String> errors = new ArrayList<>();
        if (o == null) { errors.add("BotPlan is null"); return errors; }
        requireUuid(o, "id", errors);
        requireUuid(o, "brief_id", errors);
        requireIso(o, "created_at", false, errors);
        if (!"source_bots".equals(str(o, "created_by"))) errors.add("created_by must be source_bots");
        requireText(o, "summary", errors);
        if (!(o.opt("steps") instanceof JSONArray) || o.optJSONArray("steps").length() == 0)
            errors.add("steps must be a non-empty array");
        else {
            JSONArray steps = o.optJSONArray("steps");
            for (int i = 0; i < steps.length(); i++) {
                JSONObject st = steps.optJSONObject(i);
                if (st == null) { errors.add("steps[" + i + "] must be an object"); continue; }
                if (!isInteger(st, "n") || st.optInt("n") < 1) errors.add("steps[" + i + "].n must be a positive integer");
                for (String k : new String[]{"action", "done_when"}) if (str(st, k).isEmpty()) errors.add("steps[" + i + "]." + k + " must be non-empty");
                if (!PLAN_OWNERS.contains(str(st, "owner"))) errors.add("steps[" + i + "].owner is invalid");
                if (!RISKS.contains(str(st, "risk"))) errors.add("steps[" + i + "].risk is invalid");
            }
        }
        if (!isBoolean(o, "requires_confirmation")) errors.add("requires_confirmation must be a boolean");
        requireStringArray(o, "questions", errors);
        requireEnum(o, "status", PLAN_STATUSES, errors);
        return errors;
    }

    public static List<String> validateBuildPacket(JSONObject o) {
        List<String> errors = new ArrayList<>();
        if (o == null) { errors.add("BuildPacket is null"); return errors; }
        requireUuid(o, "id", errors);
        requireUuid(o, "plan_id", errors);
        requireIso(o, "created_at", false, errors);
        requireEnum(o, "target_repo", TARGET_REPOS, errors);
        requireText(o, "base_branch", errors);
        requireText(o, "work_branch", errors);
        String workBranch = str(o, "work_branch");
        if (!workBranch.isEmpty() && !workBranch.matches("^(overhaul|bots)/[A-Za-z0-9._-]+$"))
            errors.add("work_branch must use overhaul/<id> or bots/<id>");
        requireText(o, "title", errors);
        if (!(o.opt("files") instanceof JSONArray)) errors.add("files must be an array");
        else {
            JSONArray files = o.optJSONArray("files");
            for (int i = 0; i < files.length(); i++) {
                JSONObject f = files.optJSONObject(i);
                if (f == null) { errors.add("files[" + i + "] must be an object"); continue; }
                requireText(f, "path", errors);
                requireText(f, "summary", errors);
                if (!FILE_CHANGES.contains(str(f, "change"))) errors.add("files[" + i + "].change is invalid");
            }
        }
        requireText(o, "workflow", errors);
        if (!(o.opt("inputs") instanceof JSONObject)) errors.add("inputs must be an object");
        if (!isBoolean(o, "needs_pat")) errors.add("needs_pat must be a boolean");
        if (!isBoolean(o, "approved_by_operator")) errors.add("approved_by_operator must be a boolean");
        return errors;
    }

    public static List<String> validateGitHubRun(JSONObject o) {
        List<String> errors = new ArrayList<>();
        if (o == null) { errors.add("GitHubRun is null"); return errors; }
        requireUuid(o, "id", errors);
        requireUuid(o, "packet_id", errors);
        requireText(o, "repo", errors);
        if (!isInteger(o, "run_id") || o.optLong("run_id") < 0) errors.add("run_id must be a non-negative integer");
        requireText(o, "run_url", errors);
        requireText(o, "branch", errors);
        requireText(o, "commit_sha", errors);
        requireIso(o, "started_at", false, errors);
        requireIso(o, "completed_at", true, errors);
        requireEnum(o, "status", RUN_STATUSES, errors);
        if (!(o.has("conclusion") && (o.isNull("conclusion") || CONCLUSIONS.contains(str(o, "conclusion")))))
            errors.add("conclusion must be null or one of " + CONCLUSIONS);
        if (!(o.opt("phases") instanceof JSONArray)) errors.add("phases must be an array");
        else {
            JSONArray phases = o.optJSONArray("phases");
            for (int i = 0; i < phases.length(); i++) {
                JSONObject p = phases.optJSONObject(i);
                if (p == null) { errors.add("phases[" + i + "] must be an object"); continue; }
                if (!PHASES.contains(str(p, "name"))) errors.add("phases[" + i + "].name is invalid");
                requireIso(p, "started_at", false, errors);
                requireIso(p, "completed_at", false, errors);
                if (!isInteger(p, "duration_ms") || p.optLong("duration_ms") < 0) errors.add("phases[" + i + "].duration_ms must be non-negative");
            }
        }
        if (!isInteger(o, "total_duration_ms") || o.optLong("total_duration_ms") < 0) errors.add("total_duration_ms must be non-negative");
        return errors;
    }

    public static List<String> validateBuildReport(JSONObject o) {
        List<String> errors = new ArrayList<>();
        if (o == null) { errors.add("BuildReport is null"); return errors; }
        requireUuid(o, "id", errors);
        requireUuid(o, "run_id", errors);
        requireIso(o, "created_at", false, errors);
        requireText(o, "repo", errors);
        requireText(o, "version_name", errors);
        if (!isInteger(o, "version_code") || o.optLong("version_code") < 0) errors.add("version_code must be non-negative");
        if (!isInteger(o, "apk_bytes") || o.optLong("apk_bytes") < 0) errors.add("apk_bytes must be non-negative");
        for (String k : new String[]{"tests_total", "tests_passed", "tests_failed"})
            if (!isInteger(o, k) || o.optLong(k) < 0) errors.add(k + " must be non-negative");
        if (!(o.has("artifact_url") && (o.isNull("artifact_url") || o.opt("artifact_url") instanceof String)))
            errors.add("artifact_url must be null or a string");
        requireText(o, "summary", errors);
        requireStringArray(o, "issues", errors);
        return errors;
    }
}
