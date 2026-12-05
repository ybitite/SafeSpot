package ch.y.bitite.safespot.repository;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.VisibleForTesting;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import javax.inject.Inject;

import ch.y.bitite.safespot.R;
import ch.y.bitite.safespot.model.Report;
import ch.y.bitite.safespot.model.ReportValidated;
import ch.y.bitite.safespot.network.ApiErrorParser;
import ch.y.bitite.safespot.network.ApiService;
import ch.y.bitite.safespot.utils.ImageCompressor;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Data source for the SafeSpotAPI backend: paginated download of validated reports and report
 * submission with a retry policy for transient errors.
 */
public class ReportRemoteDataSource {
    private static final String TAG = "ReportRemoteDataSource";

    /** Reports requested per page (the API accepts up to 500). */
    static final int PAGE_SIZE = 200;
    /** Safety stop: at most 50 pages (10 000 reports) per refresh. */
    static final int MAX_PAGES = 50;
    static final int MAX_RETRIES = 5;
    static final long RETRY_DELAY_MS = 3000;

    /** Schedules a delayed retry; replaced by an immediate one in unit tests. */
    public interface RetryScheduler {
        void schedule(Runnable action, long delayMs);
    }

    private final ApiService apiService;
    private final Context context;
    private final RetryScheduler retryScheduler;
    private final ImageCompressor imageCompressor;

    @Inject
    public ReportRemoteDataSource(ApiService apiService, Context context) {
        this(apiService, context, (action, delayMs) -> new Handler(Looper.getMainLooper()).postDelayed(action, delayMs),
                new ImageCompressor());
    }

    @VisibleForTesting
    ReportRemoteDataSource(ApiService apiService, Context context, RetryScheduler retryScheduler, ImageCompressor imageCompressor) {
        this.apiService = apiService;
        this.context = context;
        this.retryScheduler = retryScheduler;
        this.imageCompressor = imageCompressor;
    }

    /**
     * Downloads all validated reports, page after page, and returns them in one list.
     */
    public void fetchValidatedReports(FetchValidatedReportsCallback callback) {
        fetchPage(1, new ArrayList<>(), callback);
    }

    private void fetchPage(int page, List<ReportValidated> accumulated, FetchValidatedReportsCallback callback) {
        apiService.getValidatedReports(page, PAGE_SIZE).enqueue(new Callback<List<ReportValidated>>() {
            @Override
            public void onResponse(@NonNull Call<List<ReportValidated>> call, @NonNull Response<List<ReportValidated>> response) {
                List<ReportValidated> body = response.body();
                if (!response.isSuccessful() || body == null) {
                    callback.onFailure(context.getString(R.string.error_fetching_validated_reports) + response.code());
                    return;
                }
                accumulated.addAll(body);
                int total = parseTotal(response.headers().get("X-Total-Count"));
                boolean more = body.size() == PAGE_SIZE && page < MAX_PAGES && (total < 0 || accumulated.size() < total);
                if (more) {
                    fetchPage(page + 1, accumulated, callback);
                } else {
                    callback.onSuccess(accumulated);
                }
            }

            @Override
            public void onFailure(@NonNull Call<List<ReportValidated>> call, @NonNull Throwable t) {
                callback.onFailure(context.getString(R.string.error_network));
            }
        });
    }

    private static int parseTotal(String header) {
        if (header == null) {
            return -1;
        }
        try {
            return Integer.parseInt(header.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /**
     * Sends a new report. The photo is compressed first; transient errors (network, 5xx, 408, 429)
     * are retried, validation errors (400) are reported with the server's explanation.
     */
    public void addReport(Report report, File imageFile, File audioFile, AddReportCallback callback) {
        File compressedImageFile = null;
        if (imageFile != null) {
            compressedImageFile = imageCompressor.compress(imageFile);
            if (compressedImageFile == null) {
                // The selected image could not be read or decoded.
                callback.onFailure(context.getString(R.string.error_reading_image));
                return;
            }
        }
        addReportWithRetry(report, compressedImageFile, audioFile, callback, 0);
    }

    private void addReportWithRetry(Report report, File imageFile, File audioFile, AddReportCallback callback, int retryCount) {
        MultipartBody.Part imagePart = null;
        if (imageFile != null) {
            RequestBody requestImageFile = RequestBody.create(imageFile, MediaType.parse("image/jpeg"));
            imagePart = MultipartBody.Part.createFormData("image", imageFile.getName(), requestImageFile);
        }
        MultipartBody.Part audioPart = null;
        if (audioFile != null) {
            RequestBody requestAudioFile = RequestBody.create(audioFile, MediaType.parse("audio/mp4"));
            audioPart = MultipartBody.Part.createFormData("audio", audioFile.getName(), requestAudioFile);
        }

        MediaType text = MediaType.parse("text/plain");
        RequestBody description = RequestBody.create(report.getDescription() != null ? report.getDescription() : "", text);
        RequestBody longitude = RequestBody.create(String.valueOf(report.getLongitude()), text);
        RequestBody latitude = RequestBody.create(String.valueOf(report.getLatitude()), text);
        RequestBody dateTime = RequestBody.create(report.getDateTimeUtc() != null ? report.getDateTimeUtc() : "", text);

        apiService.addReport(imagePart, audioPart, description, longitude, latitude, dateTime).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(@NonNull Call<Void> call, @NonNull Response<Void> response) {
                if (response.isSuccessful()) {
                    callback.onSuccess(context.getString(R.string.report_added_successfully));
                    return;
                }
                int code = response.code();
                Log.e(TAG, "Error adding report: " + code);
                if (code == 429) {
                    // Rate limited: retrying immediately would only make it worse.
                    callback.onFailure(context.getString(R.string.error_too_many_reports));
                } else if (isRetryable(code) && retryCount < MAX_RETRIES) {
                    scheduleRetry(report, imageFile, audioFile, callback, retryCount + 1);
                } else if (code >= 400 && code < 500) {
                    String reason = ApiErrorParser.parse(readBody(response.errorBody()));
                    callback.onFailure(context.getString(R.string.error_report_refused)
                            + (reason != null ? " " + reason : ""));
                } else {
                    callback.onFailure(context.getString(R.string.error_adding_report_after_multiple_retries) + code);
                }
            }

            @Override
            public void onFailure(@NonNull Call<Void> call, @NonNull Throwable t) {
                Log.e(TAG, "Error adding report", t);
                if (retryCount < MAX_RETRIES) {
                    scheduleRetry(report, imageFile, audioFile, callback, retryCount + 1);
                } else {
                    callback.onFailure(context.getString(R.string.error_network));
                }
            }
        });
    }

    /** Server errors and timeouts may succeed later; client errors will not. */
    static boolean isRetryable(int code) {
        return code >= 500 || code == 408;
    }

    private void scheduleRetry(Report report, File imageFile, File audioFile, AddReportCallback callback, int retryCount) {
        retryScheduler.schedule(() -> {
            Log.d(TAG, "Retrying to add report (attempt " + (retryCount + 1) + ")");
            addReportWithRetry(report, imageFile, audioFile, callback, retryCount);
        }, RETRY_DELAY_MS);
    }

    private static String readBody(ResponseBody body) {
        if (body == null) {
            return null;
        }
        try {
            return body.string();
        } catch (IOException e) {
            return null;
        }
    }

    /**
     * Callback interface for the fetchValidatedReports operation.
     */
    public interface FetchValidatedReportsCallback {
        void onSuccess(List<ReportValidated> reports);

        void onFailure(String errorMessage);
    }

    /**
     * Callback interface for the addReport operation.
     */
    public interface AddReportCallback {
        void onSuccess(String message);

        void onFailure(String errorMessage);
    }
}
