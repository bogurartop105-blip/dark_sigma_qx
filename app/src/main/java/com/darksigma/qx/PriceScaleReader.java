package com.darksigma.qx;

import android.graphics.Bitmap;
import android.graphics.Rect;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public final class PriceScaleReader {

    private static final TextRecognizer recognizer =
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);

    private static final AtomicBoolean busy = new AtomicBoolean(false);

    private PriceScaleReader() {}

    public interface Callback {
        void onResult(String result);
    }

    public static void read(Bitmap source, Callback callback) {
        if (source == null || callback == null) return;
        if (!busy.compareAndSet(false, true)) return;

        int left = (int)(source.getWidth() * 0.84f);
        int top = (int)(source.getHeight() * 0.17f);
        int right = source.getWidth();
        int bottom = (int)(source.getHeight() * 0.86f);

        if (right <= left || bottom <= top) {
            busy.set(false);
            callback.onResult("PRICE SCALE: INVALID REGION");
            return;
        }

        Bitmap crop = Bitmap.createBitmap(
            source, left, top, right - left, bottom - top
        );

        InputImage input = InputImage.fromBitmap(crop, 0);

        recognizer.process(input)
            .addOnSuccessListener(text -> {
                List<String> labels = new ArrayList<>();

                for (Text.TextBlock block : text.getTextBlocks()) {
                    for (Text.Line line : block.getLines()) {
                        Rect box = line.getBoundingBox();
                        if (box == null) continue;

                        String value = line.getText()
                            .replaceAll("[^0-9.]", "");

                        if (value.matches("[0-9]+\\.[0-9]+")) {
                            labels.add(
                                value + " @Y:" +
                                (top + box.centerY())
                            );
                        }
                    }
                }

                callback.onResult(
                    labels.isEmpty()
                    ? "PRICE SCALE: NO NUMBERS DETECTED"
                    : "PRICE SCALE OCR:\n" +
                      String.join("\n", labels)
                );
            })
            .addOnFailureListener(error ->
                callback.onResult("PRICE SCALE OCR ERROR: " +
                    error.getMessage())
            )
            .addOnCompleteListener(task -> {
                crop.recycle();
                busy.set(false);
            });
    }
}
