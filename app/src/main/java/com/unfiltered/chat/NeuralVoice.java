package com.unfiltered.chat;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.Handler;
import android.os.Looper;

import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * v1.0.13: plays Source Voice (Kokoro-82M on 127.0.0.1:8096) as ONE continuous, gapless AudioTrack stream, the same way
 * Sevz 0.1.24 does: the first sentence is made and played alone (fast start), the next sentence is made while the current
 * one plays, silences are trimmed, each join gets 6 ms fades plus a short natural breath (no clicks, no choppy gaps).
 * If the server isn't running (or stops mid-reply) the rest of the reply goes to the phone voice via {@link Callback#fallback}.
 */
final class NeuralVoice {
    interface Callback {
        /** Everything was spoken (UI thread). */
        void finished();
        /** Source Voice isn't available: speak this remaining text with the phone voice (UI thread). */
        void fallback(String remaining);
    }

    private static final class Pcm { final int gen, rate; final byte[] pcm; Pcm(int g, int r, byte[] p) { gen = g; rate = r; pcm = p; } }

    private final Handler ui = new Handler(Looper.getMainLooper());
    private volatile int gen;
    private volatile boolean speaking;
    private AudioTrack track; private int trackRate;

    boolean isSpeaking() { return speaking; }

    void speak(final String cleanText, final String voice, final float speed, final Callback cb) {
        stop();
        final int my = ++gen;
        final List<String> chunks = VoiceText.chunksFastStart(cleanText, 80, 320);
        if (chunks.isEmpty()) { ui.post(() -> { if (my == gen) cb.finished(); }); return; }
        speaking = true;
        final LinkedBlockingQueue<Pcm> q = new LinkedBlockingQueue<>();
        final Pcm END = new Pcm(my, 0, new byte[0]);
        final StringBuilder rest = new StringBuilder();
        Thread synth = new Thread(() -> {
            for (int i = 0; i < chunks.size() && my == gen; i++) {
                try {
                    if (!SourceVoice.available()) throw new Exception("Source Voice is not running");
                    byte[] wav = SourceVoice.synth(chunks.get(i), voice, speed);
                    VoiceText.Wav w = VoiceText.parseWav(wav);
                    byte[] pcm = VoiceText.smoothPcm(wav, w, 200, 70, 6);
                    if (pcm.length > 0) q.offer(new Pcm(my, w.rate, pcm));
                } catch (Exception e) {
                    SourceVoice.forget();
                    synchronized (rest) { for (int j = i; j < chunks.size(); j++) { if (rest.length() > 0) rest.append(' '); rest.append(chunks.get(j)); } }
                    break;
                }
            }
            q.offer(END);
        }, "gsai-voice-synth");
        Thread play = new Thread(() -> {
            long written = 0;
            boolean started = false;
            try {
                while (my == gen) {
                    Pcm p = q.poll(200, TimeUnit.MILLISECONDS);
                    if (p == null) continue;
                    if (p == END) break;
                    ensureTrack(p.rate);
                    if (!started) { started = true; track.flush(); track.play(); }
                    int off = 0, step = p.rate / 5 * 2;   // ~200 ms per write so STOP is quick
                    while (off < p.pcm.length && my == gen) { int n = track.write(p.pcm, off, Math.min(step, p.pcm.length - off)); if (n <= 0) break; off += n; }
                    written += off / 2;
                    if (my == gen) { byte[] gap = VoiceText.silence(p.rate, 1, 110); track.write(gap, 0, gap.length); written += gap.length / 2; }
                }
                // let the stream drain before saying we're done
                long until = System.currentTimeMillis() + 30000;
                while (my == gen && started && track != null && track.getPlaybackHeadPosition() < written && System.currentTimeMillis() < until) Thread.sleep(40);
            } catch (Exception ignored) {}
            final String remaining; synchronized (rest) { remaining = rest.toString(); }
            ui.post(() -> {
                if (my != gen) return;
                speaking = false;
                if (!remaining.isEmpty()) cb.fallback(remaining); else cb.finished();
            });
        }, "gsai-voice-play");
        synth.setDaemon(true); play.setDaemon(true);
        synth.start(); play.start();
    }

    private synchronized void ensureTrack(int rate) {
        if (track != null && trackRate == rate) return;
        if (track != null) { try { track.release(); } catch (Exception ignored) {} }
        int min = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
        track = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANT).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                .setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(Math.max(min * 4, rate / 2 * 2))   // ~0.5 s buffer: smooth, and STOP is still quick
                .setTransferMode(AudioTrack.MODE_STREAM).build();
        trackRate = rate;
    }

    /** Barge-in / STOP. */
    void stop() {
        gen++;
        speaking = false;
        AudioTrack t = track;
        if (t != null) try { t.pause(); t.flush(); } catch (Exception ignored) {}
    }

    void release() {
        stop();
        AudioTrack t = track; track = null;
        if (t != null) try { t.release(); } catch (Exception ignored) {}
    }
}
