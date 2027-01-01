package com.unfiltered.chat;

import android.content.Context;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * v1.1.0 optional Studio voice narration for local slideshow videos.
 * Uses the tablet's on-device TextToSpeech engine (free, offline where a voice is installed).
 * Returns 16-bit mono PCM cut or padded to the clip length. Returns null when no voice works.
 */
final class ClipNarrator {
    private ClipNarrator() {}

    static final class Pcm {
        final int sampleRate;
        final byte[] data;

        Pcm(int sampleRate, byte[] data) {
            this.sampleRate = sampleRate;
            this.data = data;
        }
    }

    static Pcm narrate(Context ctx, List<String> lines, long maxMs) {
        if (ctx == null || lines == null || lines.isEmpty() || maxMs <= 0) return null;
        final Object lock = new Object();
        final boolean[] ready = {false};
        final int[] status = {TextToSpeech.ERROR};
        TextToSpeech tts = new TextToSpeech(ctx.getApplicationContext(), s -> {
            synchronized (lock) {
                status[0] = s;
                ready[0] = true;
                lock.notifyAll();
            }
        });
        try {
            synchronized (lock) {
                long end = System.currentTimeMillis() + 10_000L;
                while (!ready[0] && System.currentTimeMillis() < end) lock.wait(200);
            }
            if (!ready[0] || status[0] != TextToSpeech.SUCCESS) return null;
            tts.setLanguage(Locale.US);
            tts.setSpeechRate(0.95f);
            int rate = 0;
            ByteArrayOutputStream all = new ByteArrayOutputStream();
            for (int i = 0; i < lines.size(); i++) {
                File f = new File(ctx.getCacheDir(), "clip-narration-" + i + ".wav");
                if (f.exists()) f.delete();
                final CountDownLatch done = new CountDownLatch(1);
                final int[] ok = {0};
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override public void onStart(String id) {}
                    @Override public void onDone(String id) { ok[0] = 1; done.countDown(); }
                    @Override public void onError(String id) { ok[0] = -1; done.countDown(); }
                    @Override public void onError(String id, int code) { ok[0] = -1; done.countDown(); }
                });
                int r = tts.synthesizeToFile(lines.get(i), new Bundle(), f, "clip-" + i);
                if (r != TextToSpeech.SUCCESS) continue;
                if (!done.await(15, TimeUnit.SECONDS) || ok[0] != 1) { f.delete(); continue; }
                Pcm one = readWav(f);
                f.delete();
                if (one == null || one.data.length == 0) continue;
                if (rate == 0) rate = one.sampleRate;
                if (one.sampleRate != rate) one = resample(one, rate);
                all.write(one.data, 0, one.data.length);
            }
            if (rate <= 0 || all.size() == 0) return null;
            byte[] spoken = all.toByteArray();
            long wanted = maxMs * rate / 1000L * 2L;
            int maxBytes = (int) Math.min(Integer.MAX_VALUE, wanted);
            byte[] fixed = new byte[maxBytes];
            System.arraycopy(spoken, 0, fixed, 0, Math.min(spoken.length, maxBytes));
            return new Pcm(rate, fixed);
        } catch (Throwable t) {
            return null;
        } finally {
            try { tts.shutdown(); } catch (Throwable ignored) {}
        }
    }

    /** Reads a 16-bit RIFF WAV file and returns 16-bit mono PCM. */
    static Pcm readWav(File f) {
        try (FileInputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int n;
            while ((n = in.read(chunk)) > 0) buf.write(chunk, 0, n);
            byte[] b = buf.toByteArray();
            if (b.length < 44) return null;
            if (!"RIFF".equals(new String(b, 0, 4, StandardCharsets.US_ASCII))
                    || !"WAVE".equals(new String(b, 8, 4, StandardCharsets.US_ASCII))) return null;
            int channels = 0, rate = 0, bits = 0, dataOff = -1, dataLen = 0;
            int pos = 12;
            while (pos + 8 <= b.length) {
                String id = new String(b, pos, 4, StandardCharsets.US_ASCII);
                long size = le32(b, pos + 4);
                if ("fmt ".equals(id) && pos + 24 <= b.length) {
                    channels = le16(b, pos + 10);
                    rate = (int) le32(b, pos + 12);
                    bits = le16(b, pos + 22);
                } else if ("data".equals(id)) {
                    dataOff = pos + 8;
                    dataLen = (int) Math.min(size, b.length - dataOff);
                    break;
                }
                pos += 8 + (int) size + ((int) size & 1);
            }
            if (dataOff < 0 || dataLen <= 0 || bits != 16 || channels <= 0 || rate <= 0) return null;
            int frameBytes = channels * 2;
            int frames = dataLen / frameBytes;
            byte[] mono = new byte[frames * 2];
            for (int i = 0; i < frames; i++) {
                int sum = 0;
                for (int c = 0; c < channels; c++) sum += (short) le16(b, dataOff + i * frameBytes + c * 2);
                short v = (short) (sum / channels);
                mono[i * 2] = (byte) (v & 0xFF);
                mono[i * 2 + 1] = (byte) ((v >> 8) & 0xFF);
            }
            return new Pcm(rate, mono);
        } catch (Throwable t) {
            return null;
        }
    }

    static Pcm resample(Pcm p, int newRate) {
        if (p == null || newRate <= 0 || p.sampleRate <= 0 || p.sampleRate == newRate) return p;
        int inFrames = p.data.length / 2;
        if (inFrames == 0) return new Pcm(newRate, new byte[0]);
        int outFrames = Math.max(1, (int) ((long) inFrames * newRate / p.sampleRate));
        byte[] out = new byte[outFrames * 2];
        for (int i = 0; i < outFrames; i++) {
            double src = i * (double) p.sampleRate / newRate;
            int i0 = Math.min((int) src, inFrames - 1);
            int i1 = Math.min(i0 + 1, inFrames - 1);
            double frac = src - i0;
            double s0 = (short) le16(p.data, i0 * 2);
            double s1 = (short) le16(p.data, i1 * 2);
            short v = (short) Math.round(s0 + (s1 - s0) * frac);
            out[i * 2] = (byte) (v & 0xFF);
            out[i * 2 + 1] = (byte) ((v >> 8) & 0xFF);
        }
        return new Pcm(newRate, out);
    }

    private static int le16(byte[] b, int off) {
        return (b[off] & 0xFF) | ((b[off + 1] & 0xFF) << 8);
    }

    private static long le32(byte[] b, int off) {
        return (b[off] & 0xFFL) | ((b[off + 1] & 0xFFL) << 8) | ((b[off + 2] & 0xFFL) << 16) | ((b[off + 3] & 0xFFL) << 24);
    }
}
