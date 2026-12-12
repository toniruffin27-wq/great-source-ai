package com.unfiltered.chat;

import java.io.File;

/**
 * v1.0.15 non-Google offline speech-to-text hook (pure Java, unit-tested). The engine is sherpa-onnx (streaming
 * zipformer, English). This build does NOT bundle the sherpa-onnx native library; it detects weights placed in
 * the app's asr folder and reports an honest status with a one-tap setup. Google speech recognition is never used.
 */
final class OfflineAsr {
    private OfflineAsr() {}

    static final String MODEL_DIR = "asr/sherpa-onnx-streaming-zipformer-en";
    static final String[] MODEL_FILES = {"encoder.onnx", "decoder.onnx", "joiner.onnx", "tokens.txt"};
    static final String MODEL_URL = "https://github.com/k2-fsa/sherpa-onnx/releases/tag/asr-models";
    static final String ENGINE_CLASS = "com.k2fsa.sherpa.onnx.OnlineRecognizer";

    enum Status { READY, WEIGHTS_MISSING, ENGINE_MISSING }

    static boolean weightsPresent(File filesDir) {
        if (filesDir == null) return false;
        File d = new File(filesDir, MODEL_DIR);
        for (String f : MODEL_FILES) { File x = new File(d, f); if (!x.isFile() || x.length() == 0) return false; }
        return true;
    }

    static boolean engineBundled() {
        try { Class.forName(ENGINE_CLASS); return true; } catch (Throwable t) { return false; }
    }

    static Status status(boolean engine, boolean weights) {
        if (!engine) return Status.ENGINE_MISSING;
        return weights ? Status.READY : Status.WEIGHTS_MISSING;
    }

    static String label(Status s) {
        switch (s) {
            case READY: return "Offline speech engine ready (sherpa-onnx, on this tablet)";
            case WEIGHTS_MISSING: return "Offline speech model not downloaded yet \u2014 tap Set up to get it (about 70 MB, once)";
            default: return "Offline speech engine is not in this build yet \u2014 voice timing, barge-in and echo cancel work; words appear once the engine and model are installed";
        }
    }
}
