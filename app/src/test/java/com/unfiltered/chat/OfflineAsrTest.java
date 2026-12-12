package com.unfiltered.chat;

import org.junit.Test;
import java.io.File;
import java.nio.file.Files;
import static org.junit.Assert.*;

public class OfflineAsrTest {
    @Test public void statusIsHonest() {
        assertEquals(OfflineAsr.Status.ENGINE_MISSING, OfflineAsr.status(false, true));
        assertEquals(OfflineAsr.Status.WEIGHTS_MISSING, OfflineAsr.status(true, false));
        assertEquals(OfflineAsr.Status.READY, OfflineAsr.status(true, true));
        assertFalse(OfflineAsr.engineBundled());
        for (OfflineAsr.Status s : OfflineAsr.Status.values()) assertFalse(OfflineAsr.label(s).toLowerCase().contains("google"));
    }
    @Test public void weightsDetection() throws Exception {
        File d = Files.createTempDirectory("asr").toFile();
        assertFalse(OfflineAsr.weightsPresent(d));
        File m = new File(d, OfflineAsr.MODEL_DIR); assertTrue(m.mkdirs());
        for (String f : OfflineAsr.MODEL_FILES) Files.write(new File(m, f).toPath(), new byte[]{1});
        assertTrue(OfflineAsr.weightsPresent(d));
        assertFalse(OfflineAsr.weightsPresent(null));
    }
    @Test public void neverGoogleEngine() {
        assertFalse(VoiceTurn.engineAllowed("com.google.android.googlequicksearchbox"));
        assertTrue(VoiceTurn.engineAllowed("com.k2fsa.sherpa.onnx"));
    }
}
