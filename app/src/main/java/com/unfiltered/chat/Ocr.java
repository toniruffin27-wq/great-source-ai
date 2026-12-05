package com.unfiltered.chat;

import android.graphics.Bitmap;

import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.util.concurrent.TimeUnit;

/**
 * v1.0.8: reads the text in a picture on this tablet (ML Kit text recognition, the bundled Latin model: works offline,
 * free, no account). Used when the answering brain can't see pictures. Blocking: call from a background thread only.
 */
final class Ocr {
    private Ocr() {}

    static String read(String path) throws Exception {
        Bitmap b = ImageCache.decode(path, Vision.MAX_SIDE);
        if (b == null) return "";
        TextRecognizer r = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        try {
            return Tasks.await(r.process(InputImage.fromBitmap(b, 0)), 30, TimeUnit.SECONDS).getText();
        } finally { r.close(); }
    }
}
