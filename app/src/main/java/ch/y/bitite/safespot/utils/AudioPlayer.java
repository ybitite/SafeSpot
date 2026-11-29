package ch.y.bitite.safespot.utils;

import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.util.Log;

import java.io.IOException;

/**
 * Streams one voice memo at a time from the API (/uploads/...). Starting another memo stops
 * the current one; the owner must call {@link #stop()} when its screen goes away.
 */
public class AudioPlayer {
    private static final String TAG = "AudioPlayer";

    /** Notified when playback starts or stops, and on errors. */
    public interface Listener {
        void onPlayingChanged(boolean playing);

        void onError();
    }

    private MediaPlayer player;
    private String currentUrl;
    private Listener listener;

    public boolean isPlaying(String url) {
        return player != null && url != null && url.equals(currentUrl);
    }

    /** Plays the memo, or stops it if it is the one already playing. */
    public void toggle(String url, Listener newListener) {
        if (isPlaying(url)) {
            stop();
            return;
        }
        stop();
        listener = newListener;
        currentUrl = url;
        player = new MediaPlayer();
        player.setAudioAttributes(new AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .build());
        player.setOnPreparedListener(mp -> {
            mp.start();
            if (listener != null) {
                listener.onPlayingChanged(true);
            }
        });
        player.setOnCompletionListener(mp -> stop());
        player.setOnErrorListener((mp, what, extra) -> {
            Log.e(TAG, "Playback error " + what + "/" + extra + " for " + currentUrl);
            Listener failed = listener;
            stop();
            if (failed != null) {
                failed.onError();
            }
            return true;
        });
        try {
            player.setDataSource(url);
            player.prepareAsync(); // network stream: never block the main thread
        } catch (IOException | IllegalArgumentException | IllegalStateException e) {
            Log.e(TAG, "Cannot play " + url, e);
            Listener failed = listener;
            stop();
            if (failed != null) {
                failed.onError();
            }
        }
    }

    /** Stops and releases the current memo, if any. */
    public void stop() {
        if (player != null) {
            player.release();
            player = null;
        }
        currentUrl = null;
        Listener previous = listener;
        listener = null;
        if (previous != null) {
            previous.onPlayingChanged(false);
        }
    }
}
