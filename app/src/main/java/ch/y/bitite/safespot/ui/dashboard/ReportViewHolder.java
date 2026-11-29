package ch.y.bitite.safespot.ui.dashboard;

import android.content.Context;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import ch.y.bitite.safespot.BuildConfig;
import ch.y.bitite.safespot.R;
import ch.y.bitite.safespot.databinding.InfoWindowLayoutBinding;
import ch.y.bitite.safespot.databinding.ItemReportBinding;
import ch.y.bitite.safespot.model.ReportValidated;
import ch.y.bitite.safespot.ui.FullScreenImageActivity;
import ch.y.bitite.safespot.utils.AudioPlayer;
import ch.y.bitite.safespot.utils.ImageLoader;

/**
 * ViewHolder of the dashboard list: a compact row, or the expanded detail card (photo, comment,
 * voice memo player) for the selected report.
 */
public class ReportViewHolder extends RecyclerView.ViewHolder {
    private final ImageLoader imageLoader;
    private final Context context;
    private TextView textViewDescription;
    private TextView textViewLatitude;
    private TextView textViewLongitude;
    private TextView textViewDateTime;
    private ImageView imageViewReport;
    private TextView infoWindowTitle;
    private TextView infoWindowDate;
    private TextView infoWindowComment;
    private ImageView infoWindowImage;
    private Button infoWindowPlay;

    public ReportViewHolder(@NonNull ItemReportBinding binding, ImageLoader imageLoader, Context context) {
        super(binding.getRoot());
        textViewDescription = binding.textViewDescription;
        textViewLatitude = binding.textViewLatitude;
        textViewLongitude = binding.textViewLongitude;
        textViewDateTime = binding.textViewDateTime;
        imageViewReport = binding.imageViewReport;
        this.imageLoader = imageLoader;
        this.context = context;
    }

    public ReportViewHolder(@NonNull InfoWindowLayoutBinding binding, ImageLoader imageLoader, Context context) {
        super(binding.getRoot());
        infoWindowTitle = binding.infoWindowTitle;
        infoWindowDate = binding.infoWindowDate;
        infoWindowComment = binding.infoWindowComment;
        infoWindowImage = binding.infoWindowImage;
        infoWindowPlay = binding.infoWindowPlay;
        this.imageLoader = imageLoader;
        this.context = context;
    }

    /** Binds the compact row. */
    public void bindSimple(ReportValidated report) {
        textViewDescription.setText(displayDescription(report));
        textViewLatitude.setText(String.valueOf(report.getLatitude()));
        textViewLongitude.setText(String.valueOf(report.getLongitude()));
        textViewDateTime.setText(formatDateTime(report.getDateTimeString()));
        imageLoader.loadImage(report.getImage(), imageViewReport, null);
        imageViewReport.setOnClickListener(v -> openDetail(report));
    }

    /** Binds the expanded card, with the voice memo player when the report has one. */
    public void bindDetail(ReportValidated report, AudioPlayer audioPlayer) {
        infoWindowTitle.setText(displayDescription(report));
        infoWindowDate.setText(formatDateTime(report.getDateTimeString()));
        if (TextUtils.isEmpty(report.getComment())) {
            infoWindowComment.setVisibility(View.GONE);
        } else {
            infoWindowComment.setText(report.getComment());
            infoWindowComment.setVisibility(View.VISIBLE);
        }
        imageLoader.loadImage(report.getImage(), infoWindowImage, null);
        infoWindowImage.setOnClickListener(v -> openDetail(report));

        if (TextUtils.isEmpty(report.getAudio())) {
            infoWindowPlay.setVisibility(View.GONE);
            return;
        }
        String url = BuildConfig.BASE_URL_IMAGES + report.getAudio();
        infoWindowPlay.setVisibility(View.VISIBLE);
        infoWindowPlay.setText(audioPlayer.isPlaying(url) ? R.string.stop_voice_memo : R.string.play_voice_memo);
        infoWindowPlay.setOnClickListener(v -> audioPlayer.toggle(url, new AudioPlayer.Listener() {
            @Override
            public void onPlayingChanged(boolean playing) {
                infoWindowPlay.setText(playing ? R.string.stop_voice_memo : R.string.play_voice_memo);
            }

            @Override
            public void onError() {
                Toast.makeText(context, R.string.error_playing_audio, Toast.LENGTH_SHORT).show();
            }
        }));
    }

    private void openDetail(ReportValidated report) {
        context.startActivity(FullScreenImageActivity.newIntent(context, report.getImage(), report.getAudio(),
                displayDescription(report), report.getComment(), report.getDateTimeString()));
    }

    /** A voice-memo-only report has no text: show a label instead of an empty line. */
    private String displayDescription(ReportValidated report) {
        if (!TextUtils.isEmpty(report.getDescription())) {
            return report.getDescription();
        }
        return context.getString(R.string.voice_memo_only);
    }

    /**
     * Formats an ISO date ("2025-02-13T04:31:38.123") for display; reports without a date show an empty string.
     */
    static String formatDateTime(String isoDateTime) {
        if (isoDateTime == null) {
            return "";
        }
        String date = isoDateTime.replace("T", " ");
        int fraction = date.indexOf('.');
        return fraction > 0 ? date.substring(0, fraction) : date;
    }
}
