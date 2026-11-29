package ch.y.bitite.safespot.utils;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class FileUtilsTest {

    @Test
    public void sanitizeFileName_keepsSimpleNames() {
        assertEquals("IMG_2025.jpg", FileUtils.sanitizeFileName("IMG_2025.jpg"));
    }

    @Test
    public void sanitizeFileName_removesPathTraversal() {
        assertEquals("evil.jpg", FileUtils.sanitizeFileName("../../databases/evil.jpg"));
        assertEquals("temp_image", FileUtils.sanitizeFileName(".."));
    }

    @Test
    public void sanitizeFileName_replacesUnsafeCharacters() {
        assertEquals("photo_de_moi.png", FileUtils.sanitizeFileName("photo de moi.png"));
    }

    @Test
    public void sanitizeFileName_fallsBackForEmptyNames() {
        assertEquals("temp_image", FileUtils.sanitizeFileName(null));
        assertEquals("temp_image", FileUtils.sanitizeFileName("  "));
    }
}
