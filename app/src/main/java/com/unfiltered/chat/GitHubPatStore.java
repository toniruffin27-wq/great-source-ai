package com.unfiltered.chat;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.SecureRandom;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * GitHub PAT storage backed by Android Keystore (AES-256-GCM). The token is never stored in plain
 * SharedPreferences, logs, source, Gradle files, backups or notifications. No plaintext fallback.
 */
public final class GitHubPatStore {
    private GitHubPatStore() {}

    private static final String KEYSTORE = "AndroidKeyStore";
    private static final String ALIAS = "gsai_github_pat_v1";
    private static final String PREFS = "github_secure";
    private static final String KEY = "pat_v1";
    private static final int IV_BYTES = 12;

    private static SecretKey getOrCreateKey() throws Exception {
        KeyStore ks = KeyStore.getInstance(KEYSTORE);
        ks.load(null);
        if (ks.containsAlias(ALIAS)) {
            KeyStore.Entry entry = ks.getEntry(ALIAS, null);
            if (entry instanceof KeyStore.SecretKeyEntry) return ((KeyStore.SecretKeyEntry) entry).getSecretKey();
        }
        KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE);
        kg.init(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build());
        return kg.generateKey();
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Returns false when the value is not a GitHub PAT or Keystore is unavailable. */
    public static boolean set(Context context, String pat) {
        if (context == null) return false;
        String value = pat == null ? "" : pat.trim();
        if (!EcosystemProtocol.looksLikeGithubPat(value)) return false;
        try {
            SecretKey key = getOrCreateKey();
            byte[] iv = new byte[IV_BYTES];
            new SecureRandom().nextBytes(iv);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, iv));
            byte[] enc = c.doFinal(value.getBytes(StandardCharsets.UTF_8));
            byte[] all = new byte[iv.length + enc.length];
            System.arraycopy(iv, 0, all, 0, iv.length);
            System.arraycopy(enc, 0, all, iv.length, enc.length);
            prefs(context).edit().putString(KEY, Base64.encodeToString(all, Base64.NO_WRAP)).apply();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Only the PAT saved in this app's Keystore. Used by the provider and to detect a local override. */
    public static String local(Context context) {
        if (context == null) return "";
        try {
            String stored = prefs(context).getString(KEY, "");
            if (stored == null || stored.isEmpty()) return "";
            byte[] all = Base64.decode(stored, Base64.NO_WRAP);
            if (all.length <= IV_BYTES) return "";
            byte[] iv = new byte[IV_BYTES];
            byte[] enc = new byte[all.length - IV_BYTES];
            System.arraycopy(all, 0, iv, 0, IV_BYTES);
            System.arraycopy(all, IV_BYTES, enc, 0, enc.length);
            SecretKey key = getOrCreateKey();
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, iv));
            return new String(c.doFinal(enc), StandardCharsets.UTF_8);
        } catch (Throwable t) {
            return "";
        }
    }

    /** Local Keystore PAT first, then a token linked from Source Hub or SourceBots. */
    public static String get(Context context) {
        String own = local(context);
        if (!own.isEmpty()) return own;
        return EcosystemTokenSync.githubPat(context);
    }

    public static boolean has(Context context) { return !get(context).isEmpty(); }

    public static String sourceLabel(Context context) {
        if (!local(context).isEmpty()) return "PAT saved in Keystore";
        String src = EcosystemTokenSync.githubPatSource(context);
        return src.isEmpty() ? "Not connected" : "Auto-linked from " + src;
    }

    public static void clear(Context context) {
        if (context == null) return;
        prefs(context).edit().remove(KEY).apply();
        try {
            KeyStore ks = KeyStore.getInstance(KEYSTORE);
            ks.load(null);
            if (ks.containsAlias(ALIAS)) ks.deleteEntry(ALIAS);
        } catch (Throwable ignored) {}
    }
}
