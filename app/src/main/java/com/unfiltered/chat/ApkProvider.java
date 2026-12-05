package com.unfiltered.chat;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.UriMatcher;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileNotFoundException;

/** Tiny file provider so an APK in files/updates can be handed to the system installer. No AndroidX. */
public class ApkProvider extends ContentProvider {
    public static final String AUTH = "com.unfiltered.chat.apk";

    @Override public boolean onCreate() { return true; }

    public static Uri uriFor(String name) {
        return Uri.parse("content://" + AUTH + "/updates/" + name);
    }

    public static File dir(android.content.Context c) {
        File d = new File(c.getFilesDir(), "updates");
        d.mkdirs();
        return d;
    }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        String path = uri.getPath();
        if (path == null || !path.startsWith("/updates/")) throw new FileNotFoundException("denied");
        String name = new File(path).getName();
        if (name.contains("..")) throw new FileNotFoundException("denied");
        File f = new File(dir(getContext()), name);
        if (!f.isFile()) throw new FileNotFoundException(name);
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public String getType(Uri u) { return "application/vnd.android.package-archive"; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
