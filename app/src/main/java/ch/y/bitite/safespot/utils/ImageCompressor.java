package ch.y.bitite.safespot.utils;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/**
 * Resizes and compresses a photo before upload (JPEG, 1024x768 maximum, quality 80):
 * a phone photo of several MB becomes a few hundred KB, well under the server limit.
 */
public class ImageCompressor {
    private static final String TAG = "ImageCompressor";
    private static final int MAX_IMAGE_WIDTH = 1024;
    private static final int MAX_IMAGE_HEIGHT = 768;
    private static final int IMAGE_QUALITY = 80;

    /**
     * @param file The original image file.
     * @return The compressed JPEG file, or null if the file is not a decodable image.
     */
    public File compress(File file) {
        if (file == null) {
            return null;
        }
        try {
            // Read the dimensions only, to choose a sampling factor without loading the full bitmap.
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getAbsolutePath(), options);

            int scale = 1;
            while (options.outWidth / scale / 2 >= MAX_IMAGE_WIDTH
                    && options.outHeight / scale / 2 >= MAX_IMAGE_HEIGHT) {
                scale *= 2;
            }

            options.inJustDecodeBounds = false;
            options.inSampleSize = scale;
            Bitmap bitmap = BitmapFactory.decodeFile(file.getAbsolutePath(), options);
            if (bitmap == null) {
                Log.e(TAG, "compress: unable to decode " + file.getName());
                return null;
            }
            bitmap = resizeBitmap(bitmap);

            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            bitmap.compress(Bitmap.CompressFormat.JPEG, IMAGE_QUALITY, bos);
            bitmap.recycle();

            // The content is always JPEG, so the extension must be .jpg (the server checks both).
            String baseName = file.getName();
            int dot = baseName.lastIndexOf('.');
            if (dot > 0) {
                baseName = baseName.substring(0, dot);
            }
            File compressedFile = new File(file.getParentFile(), "compressed_" + baseName + ".jpg");
            try (FileOutputStream fos = new FileOutputStream(compressedFile)) {
                fos.write(bos.toByteArray());
                fos.flush();
            }
            return compressedFile;
        } catch (IOException e) {
            Log.e(TAG, "Error compressing image", e);
            return null;
        }
    }

    private static Bitmap resizeBitmap(Bitmap bitmap) {
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        if (width <= MAX_IMAGE_WIDTH && height <= MAX_IMAGE_HEIGHT) {
            return bitmap;
        }
        float ratio = Math.min((float) MAX_IMAGE_WIDTH / width, (float) MAX_IMAGE_HEIGHT / height);
        Bitmap resized = Bitmap.createScaledBitmap(bitmap, Math.round(ratio * width), Math.round(ratio * height), true);
        bitmap.recycle();
        return resized;
    }
}
