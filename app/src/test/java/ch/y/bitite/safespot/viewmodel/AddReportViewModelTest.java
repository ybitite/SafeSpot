package ch.y.bitite.safespot.viewmodel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.google.android.gms.maps.model.LatLng;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import ch.y.bitite.safespot.model.Report;
import ch.y.bitite.safespot.repository.ReportRepository;

public class AddReportViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private ReportRepository repository;
    private final List<ReportRepository.AddReportCallback> callbacks = new ArrayList<>();

    @Before
    public void setUp() {
        repository = mock(ReportRepository.class);
        doAnswer(invocation -> {
            callbacks.add(invocation.getArgument(3));
            return null;
        }).when(repository).addReport(any(), any(), any(), any());
    }

    @Test
    public void sendsTheReportAndPublishesTheResult() {
        AddReportViewModel viewModel = new AddReportViewModel(repository);
        viewModel.setDescription("Broken light");
        viewModel.setLocation(new LatLng(46.94, 7.44));
        viewModel.setDateTime(new Date(0));

        viewModel.addReport();
        assertTrue(viewModel.getIsLoading().getValue());

        ArgumentCaptor<Report> report = ArgumentCaptor.forClass(Report.class);
        verify(repository).addReport(report.capture(), isNull(), isNull(), any());
        assertEquals("Broken light", report.getValue().getDescription());
        assertEquals(46.94, report.getValue().getLatitude(), 0.0);
        assertEquals("1970-01-01T00:00:00Z", report.getValue().getDateTimeUtc());

        callbacks.get(0).onSuccess("Report sent");
        assertFalse(viewModel.getIsLoading().getValue());
        assertEquals("Report sent", viewModel.getErrorMessage().getValue());

        viewModel.clearMessage();
        assertNull(viewModel.getErrorMessage().getValue());
    }

    @Test
    public void failureIsPublishedAndLoadingStops() {
        AddReportViewModel viewModel = new AddReportViewModel(repository);
        viewModel.setDescription("x");
        viewModel.setLocation(new LatLng(46.94, 7.44));

        viewModel.addReport();
        callbacks.get(0).onFailure("Report refused");

        assertFalse(viewModel.getIsLoading().getValue());
        assertEquals("Report refused", viewModel.getErrorMessage().getValue());
    }
}
