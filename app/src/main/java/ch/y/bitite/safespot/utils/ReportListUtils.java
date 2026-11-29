package ch.y.bitite.safespot.utils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import ch.y.bitite.safespot.model.ReportValidated;

/**
 * Pure helpers (no Android dependency) used by the dashboard to sort and filter reports.
 * Kept separate from the ViewModel so they can be unit tested on the JVM.
 */
public final class ReportListUtils {

    private ReportListUtils() {
    }

    /**
     * Returns a new list sorted by report date. Reports without a date are always placed last.
     * The input list is not modified.
     *
     * @param reports   The reports to sort (may be null).
     * @param ascending True for oldest first, false for newest first.
     */
    public static List<ReportValidated> sortByDate(List<ReportValidated> reports, boolean ascending) {
        if (reports == null) {
            return new ArrayList<>();
        }
        List<ReportValidated> sorted = new ArrayList<>(reports);
        // ISO-8601 strings ("yyyy-MM-ddTHH:mm:ss") sort chronologically as plain strings.
        Comparator<String> byDate = ascending ? Comparator.naturalOrder() : Collections.reverseOrder();
        sorted.sort(Comparator.comparing(ReportValidated::getDateTimeString, Comparator.nullsLast(byDate)));
        return sorted;
    }

    /**
     * Returns the reports whose description contains the query (case-insensitive).
     * Reports without a description are excluded, as before.
     *
     * @param reports The reports to filter (may be null).
     * @param query   The search text (null or empty keeps every report that has a description).
     */
    public static List<ReportValidated> filterByDescription(List<ReportValidated> reports, String query) {
        List<ReportValidated> result = new ArrayList<>();
        if (reports == null) {
            return result;
        }
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        for (ReportValidated report : reports) {
            String description = report.getDescription();
            if (description != null && description.toLowerCase(Locale.ROOT).contains(needle)) {
                result.add(report);
            }
        }
        return result;
    }
}
