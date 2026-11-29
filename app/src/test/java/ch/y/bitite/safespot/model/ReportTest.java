package ch.y.bitite.safespot.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.junit.After;
import org.junit.Test;

import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Date;
import java.util.Locale;

public class ReportTest {

    private final Locale originalLocale = Locale.getDefault();

    @After
    public void restoreLocale() {
        Locale.setDefault(originalLocale);
    }

    private static Date utc(int year, int month, int day, int hour, int minute) {
        return Date.from(ZonedDateTime.of(year, month, day, hour, minute, 0, 0, ZoneOffset.UTC).toInstant());
    }

    @Test
    public void report_formatsDateInUtcIso8601() {
        Report report = new Report(7.44, 46.94, utc(2025, 2, 13, 4, 31), "desc", "", "");
        assertEquals("2025-02-13T04:31:00Z", report.getDateTimeUtc());
    }

    @Test
    public void report_usesLatinDigitsWhateverTheDeviceLanguage() {
        // The app is translated into Arabic and Persian: the date sent to the API must stay parseable.
        Locale.setDefault(new Locale("fa"));
        Report report = new Report(0, 0, utc(2025, 2, 13, 4, 31), "desc", "", "");
        assertEquals("2025-02-13T04:31:00Z", report.getDateTimeUtc());
    }

    @Test
    public void reportValidated_parsesApiDatesWithAndWithoutFraction() {
        ReportValidated report = new ReportValidated(0, 0, "2025-02-13T04:31:38", "desc", null, "memo.m4a",
                "ok", "2025-02-14T10:00:00.1234567");
        assertNotNull(report.getDate());
        assertEquals(2025, report.getDate().getYear());
        assertEquals("memo.m4a", report.getAudio());
    }

    @Test
    public void reportValidated_toleratesMissingDate() {
        ReportValidated report = new ReportValidated(0, 0, null, "desc", null, null, null, null);
        assertNull(report.getDate());
    }
}
