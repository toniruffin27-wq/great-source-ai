package com.unfiltered.chat;

/**
 * v1.0.15 frame VAD for the live voice screen (pure Java, unit-tested). 20 ms frames of 16 kHz mono PCM
 * (320 samples). Speech = frame energy well above an adaptive noise floor. Feeds VoiceTurn.frame().
 */
final class EnergyVad {
    static final int SAMPLE_RATE = 16_000, FRAME_SAMPLES = 320;   // 20 ms
    static final double MIN_RMS = 180.0, RATIO = 2.8;
    private double floor = 120.0;
    private int frames = 0;

    static long frameMs() { return FRAME_SAMPLES * 1000L / SAMPLE_RATE; }

    static double rms(short[] pcm, int n) {
        if (pcm == null || n <= 0) return 0;
        double s = 0; for (int i = 0; i < n; i++) s += (double) pcm[i] * pcm[i];
        return Math.sqrt(s / n);
    }

    /** True when this frame is speech. The noise floor tracks quiet frames (fast down, slow up). */
    boolean voiced(short[] pcm, int n) {
        double r = rms(pcm, n);
        frames++;
        boolean v = r >= MIN_RMS && r >= floor * RATIO;
        if (!v) floor = r < floor ? floor * 0.80 + r * 0.20 : floor * 0.98 + r * 0.02;
        if (frames < 10 && !v) floor = Math.max(60.0, floor);
        return v;
    }

    double noiseFloor() { return floor; }
    /** 0..1 level for the on-screen meter. */
    static float level(double rms) { return (float) Math.max(0, Math.min(1, Math.log10(1 + rms) / 4.0)); }
}
