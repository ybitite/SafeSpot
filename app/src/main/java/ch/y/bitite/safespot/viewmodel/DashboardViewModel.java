package ch.y.bitite.safespot.viewmodel;

import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModel;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import javax.inject.Inject;

import ch.y.bitite.safespot.model.ReportValidated;
import ch.y.bitite.safespot.repository.ReportRepository;
import ch.y.bitite.safespot.utils.ReportListUtils;
import dagger.hilt.android.lifecycle.HiltViewModel;
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.core.Observable;
import io.reactivex.rxjava3.disposables.CompositeDisposable;
import io.reactivex.rxjava3.disposables.Disposable;
import io.reactivex.rxjava3.schedulers.Schedulers;

/**
 * ViewModel for the DashboardFragment.
 * This class handles the logic for displaying, sorting and searching validated reports.
 */
@HiltViewModel
public class DashboardViewModel extends ViewModel {
    private static final String TAG = "DashboardViewModel";
    private static final long REFRESH_INTERVAL = TimeUnit.HOURS.toMillis(2); // 2 hours

    /** Sort state of the list: not sorted, newest first, oldest first. */
    private enum SortMode { NONE, NEWEST_FIRST, OLDEST_FIRST }

    private final ReportRepository repository;
    private final MutableLiveData<List<ReportValidated>> filteredReports = new MutableLiveData<>();
    private final MutableLiveData<Boolean> isLoading = new MutableLiveData<>(false);
    private final MutableLiveData<String> errorMessage = new MutableLiveData<>(null);
    private final CompositeDisposable disposables = new CompositeDisposable();
    private final LiveData<List<ReportValidated>> cachedReports;
    // Kept so it can be removed in onCleared() (observeForever would otherwise leak the ViewModel).
    private final Observer<List<ReportValidated>> cacheObserver = reports -> {
        if (reports != null) {
            setAllReports(reports);
        }
    };

    private List<ReportValidated> allReports = new ArrayList<>();
    private SortMode sortMode = SortMode.NONE;
    private String currentSearchQuery = "";

    /**
     * Constructor for DashboardViewModel.
     *
     * @param repository The ReportRepository for data operations.
     */
    @Inject
    public DashboardViewModel(ReportRepository repository) {
        this.repository = repository;

        // Observe changes in the local cache (Room), filled by every successful fetch.
        cachedReports = repository.getAllValidatedReports();
        cachedReports.observeForever(cacheObserver);

        // Initial fetch of validated reports
        fetchValidatedReports();
        // Start the periodic refresh
        startPeriodicRefresh();
    }

    /**
     * Gets the reports to display (sorted and filtered).
     *
     * @return The displayed reports LiveData.
     */
    public LiveData<List<ReportValidated>> getValidatedReports() {
        return filteredReports;
    }

    /**
     * Refreshes the validated reports from the API.
     */
    public void fetchValidatedReports() {
        Log.d(TAG, "fetchValidatedReports: Fetching validated reports");
        isLoading.setValue(true);
        repository.fetchValidatedReports(new ReportRepository.FetchValidatedReportsCallback() {
            @Override
            public void onSuccess(List<ReportValidated> reports) {
                Log.d(TAG, "fetchValidatedReports: Success - Received " + reports.size() + " reports");
                // The current sort order and search are kept (they used to be lost or inverted on refresh).
                isLoading.setValue(false);
                setAllReports(reports);
            }

            @Override
            public void onFailure(String errorMessage) {
                Log.e(TAG, "fetchValidatedReports: Error fetching validated reports: " + errorMessage);
                isLoading.setValue(false);
                // The cached reports stay displayed; the user is told they may be outdated.
                DashboardViewModel.this.errorMessage.setValue(errorMessage);
            }
        });
    }

    public LiveData<Boolean> getIsLoading() {
        return isLoading;
    }

    public LiveData<String> getErrorMessage() {
        return errorMessage;
    }

    /** Clears the error once shown, so it is not shown again when the screen is recreated. */
    public void clearErrorMessage() {
        errorMessage.setValue(null);
    }

    /**
     * Starts the periodic refresh of validated reports.
     */
    private void startPeriodicRefresh() {
        Log.d(TAG, "startPeriodicRefresh: Starting periodic refresh with interval: " + REFRESH_INTERVAL + "ms");
        Disposable disposable = Observable.interval(REFRESH_INTERVAL, TimeUnit.MILLISECONDS)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(tick -> {
                    Log.d(TAG, "startPeriodicRefresh: Periodic refresh triggered");
                    fetchValidatedReports();
                });
        disposables.add(disposable);
    }

    /**
     * Called when the ViewModel is no longer used and will be destroyed.
     */
    @Override
    protected void onCleared() {
        super.onCleared();
        Log.d(TAG, "onCleared: ViewModel is being cleared");
        // Remove callbacks to prevent memory leaks
        cachedReports.removeObserver(cacheObserver);
        disposables.clear();
    }

    /**
     * Toggles the sort by date: first click = newest first, then oldest first, and so on.
     */
    public void sortReportsByDate() {
        sortMode = sortMode == SortMode.NEWEST_FIRST ? SortMode.OLDEST_FIRST : SortMode.NEWEST_FIRST;
        publish();
    }

    /**
     * Filters the displayed reports by description.
     *
     * @param query The search text typed by the user.
     */
    public void filterReports(String query) {
        currentSearchQuery = query == null ? "" : query;
        publish();
    }

    private void setAllReports(List<ReportValidated> reports) {
        allReports = new ArrayList<>(reports);
        publish();
    }

    /** Applies the current sort and search to the full list and publishes the result. */
    private void publish() {
        List<ReportValidated> reports = allReports;
        if (sortMode != SortMode.NONE) {
            reports = ReportListUtils.sortByDate(reports, sortMode == SortMode.OLDEST_FIRST);
        }
        filteredReports.setValue(ReportListUtils.filterByDescription(reports, currentSearchQuery));
    }
}
