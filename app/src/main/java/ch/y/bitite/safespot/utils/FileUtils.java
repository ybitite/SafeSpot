package ch.y.bitite.safespot.utils;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Objects;

/**
 * Utility class for file operations.
 */
public class FileUtils {

    private static final String TAG = "FileUtils";

    /**
     * Copies the content behind a URI (gallery picker, etc.) into the app cache directory.
     *
     * @param uri     The URI of the file.
     * @param context The application context.
     * @return The copied File, or null if the content could not be read.
     */
    public static File getFileFromUri(Uri uri, Context context) {
        String fileName = sanitizeFileName(getFileName(uri, context));
        File file = new File(context.getCacheDir(), fileName);
        try (InputStream inputStream = context.getContentResolver().openInputStream(uri)) {
            if (inputStream == null) {
                Log.e(TAG, "getFileFromUri: no input stream for " + uri);
                return null;
            }
            try (FileOutputStream outputStream = new FileOutputStream(file)) {
                byte[] buffer = new byte[4 * 1024];
                int read;
                while ((read = inputStream.read(buffer)) != -1) {
                    outputStream.write(buffer, 0, read);
                }
                outputStream.flush();
            }
            return file;
        } catch (IOException | SecurityException e) {
            Log.e(TAG, "Error reading file from URI", e);
            return null;
        }
    }

    /**
     * Keeps only the last path segment and replaces unsafe characters, so a provider-supplied
     * display name can never point outside the cache directory.
     */
    static String sanitizeFileName(String name) {
        if (name == null || name.trim().isEmpty()) {
            return "temp_image";
        }
        String cleaned = name.substring(name.lastIndexOf('/') + 1).replaceAll("[^A-Za-z0-9._-]", "_");
        if (cleaned.isEmpty() || cleaned.equals(".") || cleaned.equals("..")) {
            return "temp_image";
        }
        return cleaned;
    }

    /**
     * Gets the file name from a given URI.
     *
     * @param uri     The URI of the file.
     * @param context The application context.
     * @return The file name, or null if it could not be determined.
     */
    private static String getFileName(Uri uri, Context context) {
        String result = null;
        if (Objects.equals(uri.getScheme(), "content")) {
            try (Cursor cursor = context.getContentResolver().query(uri, null, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (index != -1) {
                        result = cursor.getString(index);
                    }
                }
            } catch (SecurityException e) {
                Log.e(TAG, "getFileName: no access to " + uri, e);
            }
        }
        if (result == null) {
            result = uri.getPath();
            if (result == null) {
                return null;
            }
            int cut = result.lastIndexOf('/');
            if (cut != -1) {
                result = result.substring(cut + 1);
            }
        }
        return result;
    }
}
