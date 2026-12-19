package com.unfiltered.chat;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.Inflater;

/**
 * v1.0.16 PDF attachments are READ, not just listed by name (pure Java, unit-tested, no library).
 * Walks every stream object, inflates /FlateDecode (tolerates truncated / broken streams), runs the text-showing
 * operators (Tj, TJ, ', ") inside BT/ET blocks, decodes literal and hex strings (incl. a merged ToUnicode CMap for
 * 2-byte CID fonts) and reads the Info dictionary (Title, Author, Subject, Producer, CreationDate) + page count.
 * Honest limits: encrypted PDFs are not decrypted; image-only / scanned PDFs have no text layer and are flagged
 * {@link Result#imageOnly} so the app can try on-device OCR or say so plainly; exotic font encodings may come out
 * imperfect. LZW / ASCII85 / other filters are skipped.
 */
final class PdfText {
    private PdfText() {}

    static final int DEFAULT_MAX_CHARS = 60000;
    static final String SCANNED_CAVEAT = "This PDF looks scanned / image-only (no text layer), so its words could not be read directly. "
            + "On-device OCR is needed to read it.";
    static final String ENCRYPTED_CAVEAT = "This PDF is encrypted / password-protected, so its text could not be read.";

    static final class Result {
        String text = "", title = "", author = "", subject = "", producer = "", created = "";
        int pages, streams, textStreams, images;
        boolean pdf, encrypted, imageOnly, truncated;
        /** Plain-language caveat, or "" when the text was read normally. */
        String caveat = "";

        /** One header line for the model + the user: pages and metadata that exist. */
        String header() {
            StringBuilder b = new StringBuilder("[PDF");
            if (pages > 0) b.append(", ").append(pages).append(pages == 1 ? " page" : " pages");
            if (!title.isEmpty()) b.append(", title: ").append(title);
            if (!author.isEmpty()) b.append(", author: ").append(author);
            if (!subject.isEmpty()) b.append(", subject: ").append(subject);
            if (!created.isEmpty()) b.append(", created: ").append(created);
            if (!producer.isEmpty()) b.append(", made with: ").append(producer);
            return b.append(']').toString();
        }

        /** What rides with the chat message (header, text or caveat). */
        String forChat() {
            StringBuilder b = new StringBuilder(header()).append('\n');
            if (!caveat.isEmpty()) b.append(caveat).append('\n');
            if (!text.isEmpty()) b.append(text);
            if (truncated) b.append("\n…(PDF text shortened)");
            return b.toString().trim();
        }
    }

    static boolean isPdf(String name, String mime) {
        if (mime != null && mime.toLowerCase(Locale.US).contains("pdf")) return true;
        return name != null && name.toLowerCase(Locale.US).endsWith(".pdf");
    }

    static Result extract(byte[] data) { return extract(data, DEFAULT_MAX_CHARS); }

    static Result extract(byte[] data, int maxChars) {
        Result r = new Result();
        if (data == null || data.length < 8) { r.caveat = "The file is empty or not a PDF."; return r; }
        String s = new String(data, StandardCharsets.ISO_8859_1);   // 1 char == 1 byte, so offsets match
        int head = s.indexOf("%PDF-");
        r.pdf = head >= 0 && head < 1024;
        if (!r.pdf) { r.caveat = "The file is not a PDF (no %PDF header)."; return r; }
        r.encrypted = Pattern.compile("/Encrypt\\s*(\\d+\\s+\\d+\\s+R|<<)").matcher(s).find();
        r.pages = countPages(s);
        readInfo(s, r);

        // pass 1: collect streams (dictionary + decoded bytes) and any ToUnicode CMaps
        java.util.List<String[]> contents = new java.util.ArrayList<>();
        Map<Integer, String> cmap = new HashMap<>();
        int from = 0;
        while (true) {
            int k = s.indexOf("stream", from);
            if (k < 0) break;
            if (k >= 3 && s.startsWith("end", k - 3)) { from = k + 6; continue; }
            int dataStart = k + 6;
            if (dataStart < s.length() && s.charAt(dataStart) == '\r') dataStart++;
            if (dataStart < s.length() && s.charAt(dataStart) == '\n') dataStart++;
            int end = s.indexOf("endstream", dataStart);
            if (end < 0) break;
            int dictStart = s.lastIndexOf("obj", k);
            String dict = dictStart >= 0 && k - dictStart < 4096 ? s.substring(dictStart, k) : "";
            int len = directLength(dict);
            int dataEnd = len > 0 && dataStart + len <= end ? dataStart + len : trimEol(s, dataStart, end);
            from = end + 9;
            r.streams++;
            if (dict.matches("(?s).*/Subtype\\s*/Image.*")) { r.images++; continue; }
            byte[] raw = new byte[dataEnd - dataStart];
            System.arraycopy(data, dataStart, raw, 0, raw.length);
            byte[] dec;
            if (dict.contains("/FlateDecode") || dict.contains("/Fl ") || dict.contains("/Fl]")) dec = inflate(raw);
            else if (dict.contains("/Filter")) continue;   // DCT / JPX / LZW / ASCII85 etc. are not text we can read here
            else dec = raw;
            if (dec == null || dec.length == 0) continue;
            String body = new String(dec, StandardCharsets.ISO_8859_1);
            if (body.contains("begincmap")) { parseCMap(body, cmap); continue; }
            if (body.contains("BT") && (body.contains("Tj") || body.contains("TJ") || body.contains("'") || body.contains("\""))) contents.add(new String[]{body});
        }

        // pass 2: run the text operators
        StringBuilder out = new StringBuilder();
        for (String[] c : contents) {
            int before = out.length();
            showText(c[0], cmap, out);
            if (out.length() > before) { r.textStreams++; out.append('\n'); }
            if (out.length() > maxChars * 2) break;
        }
        String text = tidy(out.toString());
        if (text.length() > maxChars) { text = text.substring(0, maxChars); r.truncated = true; }
        r.text = text;
        int letters = 0;
        for (int i = 0; i < text.length(); i++) if (Character.isLetterOrDigit(text.charAt(i))) letters++;
        if (r.encrypted && letters < 20) { r.caveat = ENCRYPTED_CAVEAT; r.text = ""; }
        else if (letters < 20) { r.imageOnly = true; r.caveat = SCANNED_CAVEAT; r.text = letters == 0 ? "" : text; }
        return r;
    }

    static int countPages(String s) {
        Matcher m = Pattern.compile("/Type\\s*/Page(?![a-zA-Z])").matcher(s);
        int n = 0; while (m.find()) n++;
        if (n == 0) {   // compressed object streams hide page objects: fall back to the largest /Count
            Matcher c = Pattern.compile("/Type\\s*/Pages[^>]*?/Count\\s+(\\d+)").matcher(s);
            while (c.find()) try { n = Math.max(n, Integer.parseInt(c.group(1))); } catch (Exception ignored) {}
        }
        return n;
    }

    private static void readInfo(String s, Result r) {
        r.title = infoField(s, "Title"); r.author = infoField(s, "Author"); r.subject = infoField(s, "Subject");
        r.producer = infoField(s, "Producer"); r.created = pdfDate(infoField(s, "CreationDate"));
    }

    static String infoField(String s, String key) {
        Matcher m = Pattern.compile("/" + key + "\\s*(\\((?:\\\\.|[^\\\\)])*\\)|<[0-9A-Fa-f\\s]*>)").matcher(s);
        if (!m.find()) return "";
        String tok = m.group(1);
        byte[] b = tok.startsWith("(") ? literal(tok, 1, new int[1]) : hex(tok.substring(1, tok.length() - 1));
        String v = docString(b).replaceAll("[\\x00-\\x1F]", " ").trim();
        return v.length() > 160 ? v.substring(0, 160) : v;
    }

    /** "D:20240301120000Z" -> "2024-03-01". */
    static String pdfDate(String d) {
        if (d == null) return "";
        Matcher m = Pattern.compile("(?:D:)?(\\d{4})(\\d{2})?(\\d{2})?").matcher(d.trim());
        if (!m.lookingAt()) return d.trim();
        return m.group(1) + (m.group(2) != null ? "-" + m.group(2) : "") + (m.group(3) != null ? "-" + m.group(3) : "");
    }

    private static int directLength(String dict) {
        Matcher m = Pattern.compile("/Length\\s+(\\d+)(?!\\s+\\d+\\s+R)").matcher(dict);
        if (!m.find()) return -1;
        try { return Integer.parseInt(m.group(1)); } catch (Exception e) { return -1; }
    }

    private static int trimEol(String s, int start, int end) {
        int e = end;
        if (e > start && s.charAt(e - 1) == '\n') e--;
        if (e > start && s.charAt(e - 1) == '\r') e--;
        return e;
    }

    /** Inflates zlib (or raw deflate); keeps whatever came out before a broken / truncated tail. */
    static byte[] inflate(byte[] in) {
        byte[] r = inflate(in, false);
        if (r == null || r.length == 0) r = inflate(in, true);
        return r;
    }

    private static byte[] inflate(byte[] in, boolean nowrap) {
        Inflater inf = new Inflater(nowrap);
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        try {
            inf.setInput(in);
            byte[] buf = new byte[16384];
            int guard = 0;
            while (!inf.finished() && guard++ < 100000) {
                int n = inf.inflate(buf);
                if (n == 0) { if (inf.needsInput() || inf.needsDictionary()) break; }
                o.write(buf, 0, n);
                if (o.size() > 64 * 1024 * 1024) break;
            }
        } catch (Exception ignored) {
        } finally { inf.end(); }
        return o.toByteArray();
    }

    /** ToUnicode CMap: bfchar and bfrange entries merged into one code -> char map (approximation across fonts). */
    static void parseCMap(String body, Map<Integer, String> map) {
        Matcher blk = Pattern.compile("beginbfchar(.*?)endbfchar", Pattern.DOTALL).matcher(body);
        Pattern pair = Pattern.compile("<([0-9A-Fa-f]+)>\\s*<([0-9A-Fa-f]+)>");
        while (blk.find()) {
            Matcher p = pair.matcher(blk.group(1));
            while (p.find()) map.put(Integer.parseInt(p.group(1), 16), utf16(hex(p.group(2))));
        }
        Matcher rng = Pattern.compile("beginbfrange(.*?)endbfrange", Pattern.DOTALL).matcher(body);
        Pattern tri = Pattern.compile("<([0-9A-Fa-f]+)>\\s*<([0-9A-Fa-f]+)>\\s*<([0-9A-Fa-f]+)>");
        while (rng.find()) {
            Matcher t = tri.matcher(rng.group(1));
            while (t.find()) {
                int a = Integer.parseInt(t.group(1), 16), z = Integer.parseInt(t.group(2), 16);
                byte[] dst = hex(t.group(3));
                int base = 0; for (byte b : dst) base = (base << 8) | (b & 0xFF);
                for (int c = a; c <= z && c - a < 65536; c++) map.put(c, new String(Character.toChars(Math.max(0, Math.min(0x10FFFF, base + (c - a))))));
            }
        }
    }

    /** Runs Tj / TJ / ' / " inside BT..ET; Td / TD / T* / Tm with a vertical move start a new line. */
    static void showText(String c, Map<Integer, String> cmap, StringBuilder out) {
        int i = 0, n = c.length();
        boolean inText = false;
        java.util.List<Object> ops = new java.util.ArrayList<>();   // operands: byte[] (string), Double, List (array)
        java.util.List<Object> arr = null;
        while (i < n) {
            char ch = c.charAt(i);
            if (ch == '%') { while (i < n && c.charAt(i) != '\n' && c.charAt(i) != '\r') i++; continue; }
            if (ch == '(') { int[] end = new int[1]; byte[] b = literal(c, i + 1, end); i = end[0]; (arr != null ? arr : ops).add(new Str(b, false)); continue; }
            if (ch == '<' && i + 1 < n && c.charAt(i + 1) != '<') {
                int e = c.indexOf('>', i); if (e < 0) break;
                (arr != null ? arr : ops).add(new Str(hex(c.substring(i + 1, e)), true)); i = e + 1; continue;
            }
            if (ch == '<' || ch == '>') { i += (i + 1 < n && c.charAt(i + 1) == ch) ? 2 : 1; continue; }
            if (ch == '[') { arr = new java.util.ArrayList<>(); i++; continue; }
            if (ch == ']') { if (arr != null) ops.add(arr); arr = null; i++; continue; }
            if (Character.isWhitespace(ch)) { i++; continue; }
            if (ch == '-' || ch == '+' || ch == '.' || Character.isDigit(ch)) {
                int j = i + 1; while (j < n && (Character.isDigit(c.charAt(j)) || c.charAt(j) == '.')) j++;
                try { (arr != null ? arr : ops).add(Double.parseDouble(c.substring(i, j))); } catch (Exception ignored) {}
                i = j; continue;
            }
            if (ch == '/') { int j = i + 1; while (j < n && !delim(c.charAt(j))) j++; ops.add("/" + c.substring(i + 1, j)); i = j; continue; }
            int j = i; while (j < n && !delim(c.charAt(j))) j++;
            if (j == i) { i++; continue; }
            String op = c.substring(i, j); i = j;
            switch (op) {
                case "BT": inText = true; break;
                case "ET": inText = false; newline(out); break;
                case "Tj": if (inText) for (Object o : ops) if (o instanceof Str) out.append(decode((Str) o, cmap)); break;
                case "'": case "\"": if (inText) { newline(out); for (Object o : ops) if (o instanceof Str) out.append(decode((Str) o, cmap)); } break;
                case "TJ":
                    if (inText) for (Object o : ops) if (o instanceof java.util.List) for (Object e : (java.util.List<?>) o) {
                        if (e instanceof Str) out.append(decode((Str) e, cmap));
                        else if (e instanceof Double && (Double) e < -180 && out.length() > 0 && out.charAt(out.length() - 1) != ' ') out.append(' ');
                    }
                    break;
                case "T*": if (inText) newline(out); break;
                case "Td": case "TD":
                    if (inText && ops.size() >= 2 && ops.get(ops.size() - 1) instanceof Double) {
                        double dy = (Double) ops.get(ops.size() - 1), dx = ops.get(ops.size() - 2) instanceof Double ? (Double) ops.get(ops.size() - 2) : 0;
                        if (Math.abs(dy) > 0.01) newline(out); else if (dx > 0.5) space(out);
                    }
                    break;
                case "Tm": if (inText) newline(out); break;
                default: break;
            }
            ops.clear();
        }
    }

    private static final class Str { final byte[] b; final boolean hex; Str(byte[] b, boolean h) { this.b = b; hex = h; } }

    private static boolean delim(char ch) { return Character.isWhitespace(ch) || "()<>[]{}/%".indexOf(ch) >= 0; }
    private static void newline(StringBuilder o) { if (o.length() > 0 && o.charAt(o.length() - 1) != '\n') o.append('\n'); }
    private static void space(StringBuilder o) { if (o.length() > 0 && !Character.isWhitespace(o.charAt(o.length() - 1))) o.append(' '); }

    private static String decode(Str s, Map<Integer, String> cmap) {
        if (s.hex && !cmap.isEmpty() && s.b.length % 2 == 0 && s.b.length > 0) {
            StringBuilder b = new StringBuilder(); boolean all = true;
            for (int k = 0; k + 1 < s.b.length; k += 2) {
                String m = cmap.get(((s.b[k] & 0xFF) << 8) | (s.b[k + 1] & 0xFF));
                if (m == null) { all = false; break; }
                b.append(m);
            }
            if (all) return b.toString();
        }
        if (!cmap.isEmpty() && s.b.length > 0) {   // 1-byte codes with a ToUnicode map
            StringBuilder b = new StringBuilder(); boolean all = true;
            for (byte x : s.b) { String m = cmap.get(x & 0xFF); if (m == null) { all = false; break; } b.append(m); }
            if (all) return b.toString();
        }
        return docString(s.b);
    }

    /** UTF-16BE with BOM, else WinAnsi / PDFDocEncoding (latin-1 + smart punctuation). */
    static String docString(byte[] b) {
        if (b.length >= 2 && (b[0] & 0xFF) == 0xFE && (b[1] & 0xFF) == 0xFF) return utf16(java.util.Arrays.copyOfRange(b, 2, b.length));
        StringBuilder o = new StringBuilder(b.length);
        for (byte x : b) {
            int v = x & 0xFF;
            switch (v) {
                case 0x91: case 0x92: o.append(v == 0x91 ? '\u2018' : '\u2019'); break;
                case 0x93: case 0x94: o.append(v == 0x93 ? '\u201C' : '\u201D'); break;
                case 0x95: o.append('\u2022'); break;
                case 0x96: o.append('\u2013'); break;
                case 0x97: o.append('\u2014'); break;
                case 0x85: o.append('\u2026'); break;
                case 0x80: o.append('\u20AC'); break;
                default: o.append(v < 0x20 && v != '\n' && v != '\t' ? ' ' : (char) v);
            }
        }
        return o.toString();
    }

    private static String utf16(byte[] b) {
        StringBuilder o = new StringBuilder();
        for (int k = 0; k + 1 < b.length; k += 2) o.append((char) (((b[k] & 0xFF) << 8) | (b[k + 1] & 0xFF)));
        return o.toString();
    }

    static byte[] hex(String h) {
        String x = h.replaceAll("[^0-9A-Fa-f]", "");
        if (x.length() % 2 == 1) x = x + "0";
        byte[] b = new byte[x.length() / 2];
        for (int k = 0; k < b.length; k++) b[k] = (byte) Integer.parseInt(x.substring(2 * k, 2 * k + 2), 16);
        return b;
    }

    /** Literal string starting after '(' at index i; end[0] gets the index after the closing ')'. */
    static byte[] literal(String c, int i, int[] end) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        int depth = 1, n = c.length();
        while (i < n) {
            char ch = c.charAt(i++);
            if (ch == '\\' && i < n) {
                char e = c.charAt(i++);
                switch (e) {
                    case 'n': o.write('\n'); break; case 'r': o.write('\r'); break; case 't': o.write('\t'); break;
                    case 'b': o.write('\b'); break; case 'f': o.write('\f'); break;
                    case '\r': if (i < n && c.charAt(i) == '\n') i++; break;
                    case '\n': break;
                    default:
                        if (e >= '0' && e <= '7') {
                            int v = e - '0', k = 0;
                            while (k < 2 && i < n && c.charAt(i) >= '0' && c.charAt(i) <= '7') { v = v * 8 + (c.charAt(i++) - '0'); k++; }
                            o.write(v & 0xFF);
                        } else o.write(e & 0xFF);
                }
                continue;
            }
            if (ch == '(') depth++;
            else if (ch == ')' && --depth == 0) break;
            o.write(ch & 0xFF);
        }
        end[0] = i;
        return o.toByteArray();
    }

    static String tidy(String t) {
        return t.replace("\r", "\n").replaceAll("[ \\t\\x0B\\f]+", " ").replaceAll(" *\n *", "\n").replaceAll("\n{3,}", "\n\n").trim();
    }
}
