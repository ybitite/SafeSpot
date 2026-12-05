package ch.y.bitite.safespot.viewmodel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.MutableLiveData;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import ch.y.bitite.safespot.model.ReportValidated;
import ch.y.bitite.safespot.repository.ReportRepository;
import io.reactivex.rxjava3.android.plugins.RxAndroidPlugins;
import io.reactivex.rxjava3.schedulers.Schedulers;

public class DashboardViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private final MutableLiveData<List<ReportValidated>> cache = new MutableLiveData<>();
    private final List<ReportRepository.FetchValidatedReportsCallback> pendingFetches = new ArrayList<>();
    private ReportRepository repository;

    private static ReportValidated report(int id, String description, String date) {
        ReportValidated report = new ReportValidated(7, 46, date, description, null, null, "ok", null);
        report.setId(id);
        return report;
    }

    private final ReportValidated oldLight = report(1, "Street light", "2026-01-01T10:00:00");
    private final ReportValidated newFire = report(2, "Fire", "2026-03-01T10:00:00");
    private final ReportValidated midLight = report(3, "Another light", "2026-02-01T10:00:00");

    @Before
    public void setUp() {
        RxAndroidPlugins.setInitMainThreadSchedulerHandler(scheduler -> Schedulers.trampoline());
        repository = mock(ReportRepository.class);
        when(repository.getAllValidatedReports()).thenReturn(cache);
        doAnswer(invocation -> {
            pendingFetches.add(invocation.getArgument(0));
            return null;
        }).when(repository).fetchValidatedReports(any());
    }

    @After
    public void tearDown() {
        RxAndroidPlugins.reset();
    }

    private DashboardViewModel create() {
        return new DashboardViewModel(repository);
    }

    @Test
    public void startsLoadingAndShowsCachedReports() {
        DashboardViewModel viewModel = create();
        assertTrue(viewModel.getIsLoading().getValue());

        cache.setValue(Arrays.asList(oldLight, newFire));

        assertEquals(2, viewModel.getValidatedReports().getValue().size());
    }

    @Test
    public void sortTogglesBetweenNewestAndOldestFirst() {
        DashboardViewModel viewModel = create();
        cache.setValue(Arrays.asList(oldLight, newFire, midLight));

        viewModel.sortReportsByDate();
        assertEquals(Arrays.asList(newFire, midLight, oldLight), viewModel.getValidatedReports().getValue());

        viewModel.sortReportsByDate();
        assertEquals(Arrays.asList(oldLight, midLight, newFire), viewModel.getValidatedReports().getValue());
    }

    @Test
    public void refreshKeepsTheSortOrderAndTheSearch() {
        DashboardViewModel viewModel = create();
        viewModel.sortReportsByDate();          // newest first
        viewModel.filterReports("light");

        pendingFetches.get(0).onSuccess(Arrays.asList(oldLight, newFire, midLight));

        assertEquals(Arrays.asList(midLight, oldLight), viewModel.getValidatedReports().getValue());
        assertFalse(viewModel.getIsLoading().getValue());
    }

    @Test
    public void failureStopsLoadingAndExposesTheErrorOnce() {
        DashboardViewModel viewModel = create();

        pendingFetches.get(0).onFailure("No connection");

        assertFalse(viewModel.getIsLoading().getValue());
        assertEquals("No connection", viewModel.getErrorMessage().getValue());
        viewModel.clearErrorMessage();
        assertNull(viewModel.getErrorMessage().getValue());
    }

    @Test
    public void clearingTheViewModelStopsObservingTheCache() {
        DashboardViewModel viewModel = create();
        assertTrue(cache.hasObservers());

        viewModel.onCleared();

        assertFalse(cache.hasObservers());
    }
}
