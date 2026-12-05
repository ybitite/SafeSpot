package ch.y.bitite.safespot.ui;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import ch.y.bitite.safespot.BuildConfig;
import ch.y.bitite.safespot.R;
import ch.y.bitite.safespot.databinding.ActivityFullScreenImageBinding;
import ch.y.bitite.safespot.utils.AudioPlayer;
import ch.y.bitite.safespot.utils.ImageLoader;

/**
 * Report detail: the photo full screen with the date, description, moderator comment and the
 * voice memo player. Opened from a map marker or from the dashboard list.
 */
public class FullScreenImageActivity extends AppCompatActivity {
    public static final String EXTRA_IMAGE_URL = "image_url";
    public static final String EXTRA_AUDIO = "audio";
    public static final String EXTRA_DESCRIPTION = "description";
    public static final String EXTRA_COMMENT = "comment";
    public static final String EXTRA_DATE = "date";

    private final AudioPlayer audioPlayer = new AudioPlayer();

    /** Builds the intent for a report (any field may be null). */
    public static Intent newIntent(Context context, String image, String audio, String description, String comment, String date) {
        return new Intent(context, FullScreenImageActivity.class)
                .putExtra(EXTRA_IMAGE_URL, image)
                .putExtra(EXTRA_AUDIO, audio)
                .putExtra(EXTRA_DESCRIPTION, description)
                .putExtra(EXTRA_COMMENT, comment)
                .putExtra(EXTRA_DATE, date);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ActivityFullScreenImageBinding binding = ActivityFullScreenImageBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        Intent intent = getIntent();
        new ImageLoader(this).loadImage(intent.getStringExtra(EXTRA_IMAGE_URL), binding.fullScreenImageView, null);

        showOrHide(binding.detailDate, formatDate(intent.getStringExtra(EXTRA_DATE)));
        showOrHide(binding.detailDescription, intent.getStringExtra(EXTRA_DESCRIPTION));
        showOrHide(binding.detailComment, intent.getStringExtra(EXTRA_COMMENT));

        String audio = intent.getStringExtra(EXTRA_AUDIO);
        if (!TextUtils.isEmpty(audio)) {
            binding.detailPlay.setVisibility(View.VISIBLE);
            String url = BuildConfig.BASE_URL_IMAGES + audio;
            binding.detailPlay.setOnClickListener(v -> audioPlayer.toggle(url, new AudioPlayer.Listener() {
                @Override
                public void onPlayingChanged(boolean playing) {
                    binding.detailPlay.setText(playing ? R.string.stop_voice_memo : R.string.play_voice_memo);
                }

                @Override
                public void onError() {
                    Toast.makeText(FullScreenImageActivity.this, R.string.error_playing_audio, Toast.LENGTH_SHORT).show();
                }
            }));
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        audioPlayer.stop();
    }

    private static void showOrHide(android.widget.TextView view, String text) {
        if (TextUtils.isEmpty(text)) {
            view.setVisibility(View.GONE);
        } else {
            view.setText(text);
        }
    }

    private static String formatDate(String isoDate) {
        if (isoDate == null) {
            return null;
        }
        String date = isoDate.replace("T", " ");
        int fraction = date.indexOf('.');
        return fraction > 0 ? date.substring(0, fraction) : date;
    }
}
