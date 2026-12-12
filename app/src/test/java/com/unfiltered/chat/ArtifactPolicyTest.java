package com.unfiltered.chat;

import org.junit.Test;
import static org.junit.Assert.*;

public class ArtifactPolicyTest {
    static final String F = "\u0060\u0060\u0060";
    @Test public void sandboxSettingsAreLocked() {
        assertFalse(ArtifactPolicy.ALLOW_FILE_ACCESS);
        assertFalse(ArtifactPolicy.ALLOW_CONTENT_ACCESS);
        assertFalse(ArtifactPolicy.DOM_STORAGE);
        assertFalse(ArtifactPolicy.JS_BRIDGES);
        assertFalse(ArtifactPolicy.DATABASE);
        assertTrue(ArtifactPolicy.CSP.contains("default-src 'none'"));
        assertTrue(ArtifactPolicy.CSP.contains("connect-src 'none'"));
        assertTrue(ArtifactPolicy.CSP.contains("form-action 'none'"));
        assertTrue(ArtifactPolicy.CSP.contains("frame-src 'none'"));
    }
    @Test public void extractsNewestHtml() {
        String r = "Sure:\n" + F + "html\n<html><head><title>Shop</title></head><body>hi</body></html>\n" + F + "\nDone";
        ArtifactPolicy.Artifact a = ArtifactPolicy.extract(r);
        assertNotNull(a);
        assertEquals("html", a.kind);
        assertEquals("Shop", a.title);
        String doc = ArtifactPolicy.document(a, true);
        assertTrue(doc.contains("Content-Security-Policy"));
        assertTrue(doc.indexOf("Content-Security-Policy") < doc.indexOf("<title>"));
    }
    @Test public void svgAndCode() {
        ArtifactPolicy.Artifact s = ArtifactPolicy.extract(F + "svg\n<svg><script>x()</script><circle r=\"4\"/></svg>\n" + F);
        assertEquals("svg", s.kind);
        assertFalse(ArtifactPolicy.document(s, false).contains("<script>x()"));
        ArtifactPolicy.Artifact c = ArtifactPolicy.extract(F + "python\na=1\nb=2\nc=3\nd=4\ne=5\nprint('<b>')\n" + F);
        assertEquals("code", c.kind);
        assertTrue(ArtifactPolicy.document(c, false).contains("&lt;b&gt;"));
        assertNull(ArtifactPolicy.extract(F + "python\nprint(1)\n" + F));
        assertNull(ArtifactPolicy.extract("plain text"));
        assertNull(ArtifactPolicy.extract(null));
    }
    @Test public void htmlWithoutHeadGetsWrapped() {
        ArtifactPolicy.Artifact a = ArtifactPolicy.extract(F + "html\n<div>x</div><meta http-equiv=\"refresh\" content=\"0\">\n" + F);
        String d = ArtifactPolicy.document(a, false);
        assertTrue(d.startsWith("<!doctype html>"));
        assertFalse(d.contains("refresh"));
    }
}
