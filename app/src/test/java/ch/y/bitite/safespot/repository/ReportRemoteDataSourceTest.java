package ch.y.bitite.safespot.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import android.content.Context;

import com.google.gson.Gson;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import ch.y.bitite.safespot.R;
import ch.y.bitite.safespot.model.Report;
import ch.y.bitite.safespot.model.ReportValidated;
import ch.y.bitite.safespot.network.ApiService;
import ch.y.bitite.safespot.utils.ImageCompressor;
import okhttp3.OkHttpClient;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * Talks to a fake HTTP server (MockWebServer) through the real Retrofit/OkHttp stack.
 */
public class ReportRemoteDataSourceTest {

    private MockWebServer server;
    private ReportRemoteDataSource dataSource;
    private final List<Long> scheduledDelays = new ArrayList<>();

    @Before
    public void setUp() throws Exception {
        server = new MockWebServer();
        server.start();
        ApiService api = new Retrofit.Builder()
                .baseUrl(server.url("/"))
                .client(new OkHttpClient())
                .callbackExecutor(Runnable::run) // no Android main thread in JVM tests
                .addConverterFactory(GsonConverterFactory.create(new Gson()))
                .build()
                .create(ApiService.class);

        Context context = mock(Context.class);
        when(context.getString(anyInt())).thenReturn("generic error ");
        when(context.getString(R.string.report_added_successfully)).thenReturn("added");
        when(context.getString(R.string.error_too_many_reports)).thenReturn("too many");
        when(context.getString(R.string.error_report_refused)).thenReturn("refused:");
        when(context.getString(R.string.error_network)).thenReturn("network");

        // Retries run immediately instead of after 3 seconds.
        ReportRemoteDataSource.RetryScheduler immediate = (action, delayMs) -> {
            scheduledDelays.add(delayMs);
            action.run();
        };
        dataSource = new ReportRemoteDataSource(api, context, immediate, new ImageCompressor());
    }

    @After
    public void tearDown() throws Exception {
        server.shutdown();
    }

    private static String reportsJson(int count, int firstId) {
        StringBuilder json = new StringBuilder("[");
        for (int i = 0; i < count; i++) {
            if (i > 0) json.append(',');
            json.append("{\"id\":").append(firstId + i)
                    .append(",\"longitude\":7.44,\"latitude\":46.94,\"date_Time\":\"2026-11-20T10:00:00\",")
                    .append("\"description\":\"r").append(firstId + i).append("\",\"image\":null,\"audio\":\"a.m4a\",")
                    .append("\"comment\":\"ok\",\"date_Time_Validation\":\"2026-11-21T10:00:00.1234567\"}");
        }
        return json.append(']').toString();
    }

    /** Waits for an asynchronous callback. */
    private static class Result<T> {
        final CountDownLatch latch = new CountDownLatch(1);
        T value;
        String error;

        void await() throws InterruptedException {
            assertTrue("callback not called", latch.await(5, TimeUnit.SECONDS));
        }
    }

    private Result<List<ReportValidated>> fetch() throws InterruptedException {
        Result<List<ReportValidated>> result = new Result<>();
        dataSource.fetchValidatedReports(new ReportRemoteDataSource.FetchValidatedReportsCallback() {
            @Override
            public void onSuccess(List<ReportValidated> reports) {
                result.value = reports;
                result.latch.countDown();
            }

            @Override
            public void onFailure(String errorMessage) {
                result.error = errorMessage;
                result.latch.countDown();
            }
        });
        result.await();
        return result;
    }

    private Result<String> add() throws InterruptedException {
        Result<String> result = new Result<>();
        Report report = new Report(7.44, 46.94, new Date(), "Broken light", "", "");
        dataSource.addReport(report, null, null, new ReportRemoteDataSource.AddReportCallback() {
            @Override
            public void onSuccess(String message) {
                result.value = message;
                result.latch.countDown();
            }

            @Override
            public void onFailure(String errorMessage) {
                result.error = errorMessage;
                result.latch.countDown();
            }
        });
        result.await();
        return result;
    }

    @Test
    public void fetchFollowsPagesUntilTheTotalIsReached() throws Exception {
        server.enqueue(new MockResponse().setBody(reportsJson(ReportRemoteDataSource.PAGE_SIZE, 1)).addHeader("X-Total-Count", "250"));
        server.enqueue(new MockResponse().setBody(reportsJson(50, 1000)).addHeader("X-Total-Count", "250"));

        Result<List<ReportValidated>> result = fetch();

        assertNull(result.error);
        assertEquals(250, result.value.size());
        assertEquals("a.m4a", result.value.get(0).getAudio());
        assertEquals("ok", result.value.get(0).getComment());
        assertEquals(2026, result.value.get(0).getDate().getYear()); // parsed lazily after Gson
        RecordedRequest first = server.takeRequest();
        assertEquals("/api/reports?page=1&pageSize=" + ReportRemoteDataSource.PAGE_SIZE, first.getPath());
        assertEquals("/api/reports?page=2&pageSize=" + ReportRemoteDataSource.PAGE_SIZE, server.takeRequest().getPath());
    }

    @Test
    public void fetchStopsAfterAShortPage() throws Exception {
        server.enqueue(new MockResponse().setBody(reportsJson(3, 1)));

        Result<List<ReportValidated>> result = fetch();

        assertEquals(3, result.value.size());
        assertEquals(1, server.getRequestCount());
    }

    @Test
    public void fetchReportsHttpErrors() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(500));

        Result<List<ReportValidated>> result = fetch();

        assertNull(result.value);
        assertTrue(result.error.endsWith("500"));
    }

    @Test
    public void addSendsTheFormFieldsTheApiExpects() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(201).setBody("{\"id\":5,\"status\":\"pending\"}"));

        Result<String> result = add();

        assertEquals("added", result.value);
        String body = server.takeRequest().getBody().readUtf8();
        for (String field : new String[]{"name=\"description\"", "name=\"longitude\"", "name=\"latitude\"", "name=\"date_Time\""}) {
            assertTrue("missing " + field, body.contains(field));
        }
        assertTrue(body.contains("46.94"));
    }

    @Test
    public void serverErrorsAreRetriedThenSucceed() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(503));
        server.enqueue(new MockResponse().setResponseCode(502));
        server.enqueue(new MockResponse().setResponseCode(201));

        Result<String> result = add();

        assertEquals("added", result.value);
        assertEquals(3, server.getRequestCount());
        assertEquals(2, scheduledDelays.size());
        assertEquals(Long.valueOf(ReportRemoteDataSource.RETRY_DELAY_MS), scheduledDelays.get(0));
    }

    @Test
    public void validationErrorsAreNotRetriedAndShowTheServerReason() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(400)
                .setBody("{\"title\":\"x\",\"errors\":{\"Longitude\":[\"The position (0, 0) is not a valid incident location.\"]}}"));

        Result<String> result = add();

        assertEquals("refused: The position (0, 0) is not a valid incident location.", result.error);
        assertEquals(1, server.getRequestCount());
        assertTrue(scheduledDelays.isEmpty());
    }

    @Test
    public void rateLimitIsReportedWithoutRetry() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(429));

        Result<String> result = add();

        assertEquals("too many", result.error);
        assertEquals(1, server.getRequestCount());
    }

    @Test
    public void retryPolicyOnlyCoversTransientErrors() {
        assertTrue(ReportRemoteDataSource.isRetryable(500));
        assertTrue(ReportRemoteDataSource.isRetryable(503));
        assertTrue(ReportRemoteDataSource.isRetryable(408));
        assertFalse(ReportRemoteDataSource.isRetryable(400));
        assertFalse(ReportRemoteDataSource.isRetryable(404));
        assertFalse(ReportRemoteDataSource.isRetryable(413));
    }
}
