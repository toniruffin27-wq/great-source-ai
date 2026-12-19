package com.unfiltered.chat;

import android.content.ComponentName;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.os.Build;
import android.os.IBinder;
import android.os.Parcel;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * v1.0.16 durable long-term personal memory + SEVZ cross-app bridge.
 *
 * Local store (always on): long_term_memory.db, table ltm(id, app, role, text, ts) with an FTS5 index; FTS4 when the
 * tablet's SQLite has no FTS5, plain LIKE scan when it has neither. Kept across app updates, never in backups
 * (allowBackup=false). Secrets are never stored ({@link LtmCore#worthStoring}).
 *
 * SEVZ bridge (when SEVZ is installed AND its signing certificate matches the pin): binds SEVZ's AuthBrokerService
 * (action com.sourceai.action.ECOSYSTEM_AUTH, descriptor com.sourceai.sevz.IEcosystemAuth), asks for a
 * memory:read,memory:append token (SEVZ only issues it while SEVZ is unlocked), then mirrors new memories into SEVZ's
 * universal memory (MEM_APPEND) and adds SEVZ's matches (MEM_SEARCH, which also holds SourceBots' memories) to each
 * recall. When SEVZ is missing, locked or answers slowly (350 ms cap), recall uses the local store only.
 */
final class LongTermMemory extends SQLiteOpenHelper {
    static final String DB = "long_term_memory.db";
    static final int ISSUE = IBinder.FIRST_CALL_TRANSACTION, STATUS = ISSUE + 3, MEM_APPEND = ISSUE + 4, MEM_SEARCH = ISSUE + 5, MEM_RECENT = ISSUE + 6;
    static final long BRIDGE_TIMEOUT_MS = 350;

    private static LongTermMemory inst;
    static synchronized LongTermMemory get(Context c) { if (inst == null) inst = new LongTermMemory(c.getApplicationContext()); return inst; }

    private final Context ctx;
    private volatile String fts = null;
    private final ExecutorService io = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "ltm-io"); t.setDaemon(true); return t; });

    private LongTermMemory(Context c) { super(c, DB, null, 1); ctx = c; }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE ltm(id INTEGER PRIMARY KEY AUTOINCREMENT, app TEXT NOT NULL, role TEXT NOT NULL, text TEXT NOT NULL, ts INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX ltm_ts ON ltm(ts)");
    }
    @Override public void onUpgrade(SQLiteDatabase db, int o, int n) {}
    @Override public void onOpen(SQLiteDatabase db) {
        super.onOpen(db);
        if (fts != null) return;
        try { db.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS ltm_fts USING fts5(text, content='ltm', content_rowid='id')"); fts = "fts5"; }
        catch (Exception e5) {
            try { db.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS ltm_fts4 USING fts4(text)"); fts = "fts4"; } catch (Exception e4) { fts = "none"; }
        }
    }

    /** "fts5", "fts4" or "none" (LIKE scan). */
    String engine() { getReadableDatabase(); return fts; }

    long count() {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM ltm", null)) { return c.moveToFirst() ? c.getLong(0) : 0; }
        catch (Exception e) { return 0; }
    }

    /** Stores one memory (local, then mirrored to SEVZ when linked). Returns the local row id, or -1 when skipped. */
    long remember(String role, String text, long ts) {
        if (!LtmCore.worthStoring(role, text)) return -1;
        final String t = LtmCore.clip(text);
        long id = insertLocal(EcosystemPins.GSAI, role, t, ts);
        if (id < 0) return -1;
        io.execute(() -> bridgeAppend(role, t));
        if ("fact".equals(role)) EcosystemBus.get(ctx).memoryFact(t);   // real-time to SEVZ + SourceBots
        return id;
    }

    /** A memory that came from another Source app (event / SEVZ sync): stored locally once, never re-broadcast. */
    long rememberFrom(String app, String role, String text, long ts) {
        if (!LtmCore.worthStoring(role, text)) return -1;
        String t = LtmCore.clip(text);
        try (Cursor c = getReadableDatabase().rawQuery("SELECT 1 FROM ltm WHERE text=? LIMIT 1", new String[]{t})) { if (c.moveToFirst()) return -1; }
        return insertLocal(app == null || app.isEmpty() ? EcosystemPins.SEVZ : app, role, t, ts > 0 ? ts : System.currentTimeMillis());
    }

    void rememberFromAsync(String app, String role, String text, long ts) { io.execute(() -> { try { rememberFrom(app, role, text, ts); } catch (Exception ignored) {} }); }

    long maxId() {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT MAX(id) FROM ltm", null)) { return c.moveToFirst() ? c.getLong(0) : 0; }
        catch (Exception e) { return 0; }
    }

    /** Pulls SEVZ's newest shared memories (incl. SourceBots') into this tablet's store. Background thread only. */
    int syncFromSevz(int limit) {
        if (!bridgeReady() || !ensureToken()) return 0;
        int n = 0;
        try {
            for (LtmCore.Rec r : LtmCore.parseSevz(call(MEM_RECENT, token, limit)))
                if (!EcosystemPins.GSAI.equals(r.app) && rememberFrom(r.app, r.role.isEmpty() ? "fact" : r.role, r.text, r.ts) >= 0) n++;
        } catch (Exception e) { broker = null; }
        return n;
    }

    /** SEVZ session state from its broker: "UNLOCKED", "LOCKED" or "" (not linked). Background thread only. */
    String sevzStatus() {
        try { return broker == null ? "" : call(STATUS); } catch (Exception e) { return ""; }
    }

    private long insertLocal(String app, String role, String t, long ts) {
        long id;
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            ContentValues v = new ContentValues();
            v.put("app", app); v.put("role", role); v.put("text", t); v.put("ts", ts);
            id = db.insert("ltm", null, v);
            if (id >= 0 && "fts5".equals(fts)) db.execSQL("INSERT INTO ltm_fts(rowid, text) VALUES(?, ?)", new Object[]{id, LtmCore.norm(t)});
            else if (id >= 0 && "fts4".equals(fts)) db.execSQL("INSERT INTO ltm_fts4(docid, text) VALUES(?, ?)", new Object[]{id, LtmCore.norm(t)});
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
        return id;
    }

    void rememberAsync(final String role, final String text) { final long ts = System.currentTimeMillis(); io.execute(() -> { try { remember(role, text, ts); } catch (Exception ignored) {} }); }

    List<LtmCore.Rec> searchLocal(List<String> terms, int limit) {
        List<LtmCore.Rec> out = new ArrayList<>();
        if (terms.isEmpty()) return out;
        SQLiteDatabase db = getReadableDatabase();
        String sql; String[] args;
        if ("fts5".equals(fts)) { sql = "SELECT l.id,l.app,l.role,l.text,l.ts FROM ltm_fts f JOIN ltm l ON l.id=f.rowid WHERE ltm_fts MATCH ? ORDER BY bm25(ltm_fts) LIMIT 60"; args = new String[]{LtmCore.ftsQuery(terms)}; }
        else if ("fts4".equals(fts)) { sql = "SELECT l.id,l.app,l.role,l.text,l.ts FROM ltm_fts4 f JOIN ltm l ON l.id=f.docid WHERE ltm_fts4 MATCH ? LIMIT 60"; args = new String[]{LtmCore.ftsQuery(terms).replace("\"", "").replace(" OR ", " OR ")}; }
        else {
            StringBuilder w = new StringBuilder(); args = new String[terms.size()];
            for (int i = 0; i < terms.size(); i++) { if (i > 0) w.append(" OR "); w.append("lower(text) LIKE ?"); args[i] = "%" + terms.get(i).replace("%", "").replace("_", "") + "%"; }
            sql = "SELECT id,app,role,text,ts FROM ltm WHERE " + w + " ORDER BY ts DESC LIMIT 400";
        }
        try (Cursor c = db.rawQuery(sql, args)) {
            while (c.moveToNext()) out.add(new LtmCore.Rec(c.getLong(0), c.getString(1), c.getString(2), c.getString(3), c.getLong(4), 0));
        } catch (Exception e) {   // malformed MATCH on odd input: fall back to LIKE once
            if (!"none".equals(fts)) { String keep = fts; fts = "none"; try { return searchLocal(terms, limit); } finally { fts = keep; } }
        }
        return out;
    }

    List<LtmCore.Rec> recent(int limit) {
        List<LtmCore.Rec> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT id,app,role,text,ts FROM ltm ORDER BY ts DESC LIMIT ?", new String[]{String.valueOf(limit)})) {
            while (c.moveToNext()) out.add(new LtmCore.Rec(c.getLong(0), c.getString(1), c.getString(2), c.getString(3), c.getLong(4), 0));
        } catch (Exception ignored) {}
        return out;
    }

    boolean delete(long id) {
        try {
            SQLiteDatabase db = getWritableDatabase();
            if ("fts5".equals(fts)) {
                try (Cursor c = db.rawQuery("SELECT text FROM ltm WHERE id=?", new String[]{String.valueOf(id)})) {
                    if (c.moveToFirst()) db.execSQL("INSERT INTO ltm_fts(ltm_fts, rowid, text) VALUES('delete', ?, ?)", new Object[]{id, LtmCore.norm(c.getString(0))});
                }
            } else if ("fts4".equals(fts)) db.execSQL("DELETE FROM ltm_fts4 WHERE docid=?", new Object[]{id});
            return db.delete("ltm", "id=?", new String[]{String.valueOf(id)}) > 0;
        } catch (Exception e) { return false; }
    }

    /** Local + SEVZ (if linked, max 350 ms) recall for this text, ranked. Safe on the main thread. */
    List<LtmCore.Rec> recall(String query, int limit) {
        final List<String> terms = LtmCore.terms(query);
        if (terms.isEmpty()) return new ArrayList<>();
        List<LtmCore.Rec> local = searchLocal(terms, limit);
        List<LtmCore.Rec> remote = new ArrayList<>();
        if (bridgeReady()) {
            Future<String> f = io.submit(() -> bridgeSearch(query, 20));
            try { remote = LtmCore.parseSevz(f.get(BRIDGE_TIMEOUT_MS, TimeUnit.MILLISECONDS)); } catch (Exception e) { f.cancel(true); }
        }
        return LtmCore.merge(local, remote, terms, System.currentTimeMillis(), limit);
    }

    // ------------------------------------------------------------------ SEVZ bridge
    private volatile IBinder broker;
    private volatile String token = "";
    private volatile long lastBind, lastIssue;
    private volatile String bridgeState = "SEVZ not checked yet";

    /** Readable status for Settings. */
    String bridgeStatus() { return bridgeState; }

    static boolean sevzPinned(Context c) { return EcosystemBus.pinned(c, EcosystemPins.SEVZ); }

    static boolean sevzPinnedLegacy(Context c) {
        try {
            PackageManager pm = c.getPackageManager();
            Signature[] sig;
            if (Build.VERSION.SDK_INT >= 28) {
                PackageInfo pi = pm.getPackageInfo(EcosystemPins.SEVZ, PackageManager.GET_SIGNING_CERTIFICATES);
                if (pi.signingInfo == null || pi.signingInfo.hasMultipleSigners()) return false;
                Signature[] h = pi.signingInfo.getSigningCertificateHistory();
                sig = h == null || h.length == 0 ? null : new Signature[]{h[h.length - 1]};
            } else {
                @SuppressWarnings("deprecation") Signature[] s = pm.getPackageInfo(EcosystemPins.SEVZ, PackageManager.GET_SIGNATURES).signatures;
                sig = s;
            }
            return sig != null && sig.length == 1 && EcosystemPins.pinned(EcosystemPins.SEVZ, EcosystemPins.sha256Hex(sig[0].toByteArray()));
        } catch (PackageManager.NameNotFoundException e) { return false; }
        catch (Exception e) { return false; }
    }

    static boolean sevzInstalled(Context c) {
        try { c.getPackageManager().getPackageInfo(EcosystemPins.SEVZ, 0); return true; } catch (Exception e) { return false; }
    }

    private final ServiceConnection conn = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName n, IBinder b) { broker = b; token = ""; bridgeState = "SEVZ linked (shared key verified)"; io.execute(() -> ensureToken()); }
        @Override public void onServiceDisconnected(ComponentName n) { broker = null; token = ""; bridgeState = "SEVZ disconnected; using this tablet's memory only"; }
        @Override public void onBindingDied(ComponentName n) { broker = null; token = ""; try { ctx.unbindService(this); } catch (Exception ignored) {} }
    };

    /** Binds SEVZ's broker when SEVZ is installed and pinned. Cheap to call often (rate-limited). */
    void connect() {
        if (broker != null) return;
        long now = System.currentTimeMillis();
        if (now - lastBind < 15_000) return;
        lastBind = now;
        if (!sevzInstalled(ctx)) { bridgeState = "SEVZ not installed; using this tablet's memory only"; return; }
        if (!sevzPinned(ctx)) { bridgeState = "SEVZ signing key does not match the pin; not linked"; return; }
        try {
            Intent i = new Intent(EcosystemPins.AUTH_ACTION).setPackage(EcosystemPins.SEVZ);
            if (!ctx.bindService(i, conn, Context.BIND_AUTO_CREATE)) bridgeState = "SEVZ did not accept the link (update SEVZ to 0.1.29+)";
            else bridgeState = "Linking to SEVZ…";
        } catch (Exception e) { bridgeState = "SEVZ link refused: " + e.getClass().getSimpleName(); }
    }

    boolean bridgeReady() { connect(); return broker != null; }

    private String call(int code, Object... args) throws Exception {
        IBinder b = broker;
        if (b == null) return "";
        Parcel d = Parcel.obtain(), r = Parcel.obtain();
        try {
            d.writeInterfaceToken(EcosystemPins.AUTH_DESCRIPTOR);
            for (Object a : args) { if (a instanceof Integer) d.writeInt((Integer) a); else d.writeString(a == null ? "" : a.toString()); }
            if (!b.transact(code, d, r, 0)) return "";
            r.readException();
            String s = r.readString();
            return s == null ? "" : s;
        } finally { d.recycle(); r.recycle(); }
    }

    private boolean ensureToken() {
        if (!token.isEmpty()) return true;
        long now = System.currentTimeMillis();
        if (now - lastIssue < 5_000) return false;
        lastIssue = now;
        try {
            String t = call(ISSUE, "memory:read,memory:append");
            if (t.isEmpty()) { bridgeState = "SEVZ linked, but SEVZ is locked: unlock SEVZ once to share memories"; return false; }
            token = t; bridgeState = "SEVZ shared memory on (memory:read + memory:append)"; return true;
        } catch (Exception e) { broker = null; bridgeState = "SEVZ link lost"; return false; }
    }

    private void bridgeAppend(String role, String text) {
        if (!bridgeReady() || !ensureToken()) return;
        try { if (call(MEM_APPEND, token, role, text).isEmpty()) token = ""; } catch (Exception e) { broker = null; }
    }

    private String bridgeSearch(String q, int limit) {
        if (!ensureToken()) return "[]";
        try { return call(MEM_SEARCH, token, q, limit); } catch (Exception e) { broker = null; return "[]"; }
    }
}
