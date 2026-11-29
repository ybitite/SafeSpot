package ch.y.bitite.safespot.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import ch.y.bitite.safespot.model.ReportValidated;

public class ReportListUtilsTest {

    private static ReportValidated report(String description, String date) {
        return new ReportValidated(7.44, 46.94, date, description, null, null, null, null);
    }

    private final ReportValidated old = report("Broken street light", "2025-01-01T10:00:00");
    private final ReportValidated recent = report("Fire near the station", "2025-03-01T10:00:00");
    private final ReportValidated noDate = report("Flood", null);
    private final ReportValidated noDescription = report(null, "2025-02-01T10:00:00");

    @Test
    public void sortByDate_newestFirst_putsReportsWithoutDateLast() {
        List<ReportValidated> sorted = ReportListUtils.sortByDate(Arrays.asList(noDate, old, recent), false);
        assertEquals(Arrays.asList(recent, old, noDate), sorted);
    }

    @Test
    public void sortByDate_oldestFirst_putsReportsWithoutDateLast() {
        List<ReportValidated> sorted = ReportListUtils.sortByDate(Arrays.asList(recent, noDate, old), true);
        assertEquals(Arrays.asList(old, recent, noDate), sorted);
    }

    @Test
    public void sortByDate_doesNotModifyInput() {
        List<ReportValidated> input = new ArrayList<>(Arrays.asList(old, recent));
        ReportListUtils.sortByDate(input, false);
        assertEquals(Arrays.asList(old, recent), input);
    }

    @Test
    public void sortByDate_nullList_returnsEmptyList() {
        assertTrue(ReportListUtils.sortByDate(null, true).isEmpty());
    }

    @Test
    public void filterByDescription_isCaseInsensitive() {
        List<ReportValidated> result = ReportListUtils.filterByDescription(Arrays.asList(old, recent, noDate), "FIRE");
        assertEquals(Arrays.asList(recent), result);
    }

    @Test
    public void filterByDescription_emptyQuery_keepsReportsWithDescription() {
        List<ReportValidated> result = ReportListUtils.filterByDescription(Arrays.asList(old, noDescription, recent), "");
        assertEquals(Arrays.asList(old, recent), result);
    }

    @Test
    public void filterByDescription_nullQueryAndNullList_areSafe() {
        assertEquals(1, ReportListUtils.filterByDescription(Arrays.asList(old), null).size());
        assertTrue(ReportListUtils.filterByDescription(null, "x").isEmpty());
    }
}
