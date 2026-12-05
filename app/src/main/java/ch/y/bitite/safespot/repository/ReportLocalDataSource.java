package ch.y.bitite.safespot.repository;

import androidx.lifecycle.LiveData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;

import javax.inject.Inject;

import ch.y.bitite.safespot.model.ReportValidated;
import ch.y.bitite.safespot.model.room.ReportDao;

/**
 * Data source for managing Report data in the local database (offline cache of validated reports).
 */
public class ReportLocalDataSource {

    private final ReportDao reportDao;
    private final ExecutorService executorService;

    /**
     * Constructor for ReportLocalDataSource.
     *
     * @param reportDao       The ReportDao for database operations.
     * @param executorService The ExecutorService for background tasks.
     */
    @Inject
    public ReportLocalDataSource(ReportDao reportDao, ExecutorService executorService) {
        this.reportDao = reportDao;
        this.executorService = executorService;
    }

    /**
     * Retrieves all validated reports from the local database.
     *
     * @return A LiveData list of ReportValidated objects.
     */
    public LiveData<List<ReportValidated>> getAllValidatedReports() {
        return reportDao.getAllValidatedReports();
    }

    /**
     * Synchronises the local cache with the list returned by the server:
     * new reports are inserted, changed ones updated, and reports no longer on the server deleted.
     *
     * @param reports The list of ReportValidated objects returned by the API.
     */
    public void insertValidatedReports(List<ReportValidated> reports) {
        executorService.execute(() -> {
            List<ReportValidated> existingReports = reportDao.getListReports();
            Map<Integer, ReportValidated> existingById = new HashMap<>();
            for (ReportValidated existing : existingReports) {
                existingById.put(existing.getId(), existing);
            }

            List<ReportValidated> reportsToInsert = new ArrayList<>();
            List<ReportValidated> reportsToUpdate = new ArrayList<>();
            for (ReportValidated report : reports) {
                ReportValidated existing = existingById.remove(report.getId());
                if (existing == null) {
                    reportsToInsert.add(report);
                } else if (!report.equals(existing)) {
                    reportsToUpdate.add(report);
                }
            }
            // What is left in the map no longer exists on the server.
            List<ReportValidated> reportsToDelete = new ArrayList<>(existingById.values());

            if (!reportsToInsert.isEmpty()) {
                reportDao.insertValidatedReports(reportsToInsert);
            }
            if (!reportsToUpdate.isEmpty()) {
                reportDao.updateValidatedReports(reportsToUpdate);
            }
            if (!reportsToDelete.isEmpty()) {
                reportDao.deleteValidatedReports(reportsToDelete);
            }
        });
    }
}
