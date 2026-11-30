/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.dialer.callrecord.library;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Insets;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.android.dialer.R;
import com.android.dialer.callrecord.CallRecordingDataStore;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class CallRecordingsActivity extends AppCompatActivity
    implements RecordingsAdapter.Listener {

  private static final float[] SPEEDS = {1f, 1.5f, 2f, 0.75f};
  private static final long PROGRESS_INTERVAL_MS = 250;

  private final ExecutorService executor = Executors.newSingleThreadExecutor();
  private final Handler handler = new Handler(Looper.getMainLooper());
  private final Runnable progressTask = new Runnable() {
    @Override
    public void run() {
      if (player != null && player.isPlaying()) {
        adapter.setPosition(player.getCurrentPosition());
        handler.postDelayed(this, PROGRESS_INTERVAL_MS);
      }
    }
  };

  private RecordingsAdapter adapter;
  private View emptyView;
  private AudioManager audioManager;
  @Nullable private AudioFocusRequest focusRequest;
  @Nullable private MediaPlayer player;
  @Nullable private RecordingEntry activeEntry;
  private boolean prepared;
  private int speedIndex;

  @Override
  protected void onCreate(@Nullable Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    setContentView(R.layout.activity_call_recordings);
    audioManager = getSystemService(AudioManager.class);

    View content = findViewById(R.id.recordings_content);
    RecyclerView list = findViewById(R.id.recordings_list);
    int listBottom = list.getPaddingBottom();
    content.setOnApplyWindowInsetsListener((v, insets) -> {
      Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
      v.setPadding(bars.left, bars.top, bars.right, 0);
      list.setPadding(list.getPaddingLeft(), list.getPaddingTop(), list.getPaddingRight(),
          listBottom + bars.bottom);
      return insets;
    });

    findViewById(R.id.recordings_back)
        .setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
    emptyView = findViewById(R.id.recordings_empty);
    adapter = new RecordingsAdapter(this);
    list.setLayoutManager(new LinearLayoutManager(this));
    list.setItemAnimator(null);
    list.setAdapter(adapter);
    loadRecordings();
  }

  @Override
  protected void onPause() {
    super.onPause();
    if (player != null && player.isPlaying()) {
      player.pause();
      publishState();
    }
  }

  @Override
  protected void onDestroy() {
    releasePlayer();
    executor.shutdownNow();
    super.onDestroy();
  }

  private void loadRecordings() {
    executor.execute(() -> {
      List<RecordingEntry> entries = RecordingsLoader.load(getApplicationContext());
      handler.post(() -> {
        if (isDestroyed()) {
          return;
        }
        adapter.setEntries(entries);
        updateEmptyView();
      });
    });
  }

  private void updateEmptyView() {
    emptyView.setVisibility(adapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
  }

  @Override
  public void onTogglePlayback(RecordingEntry entry) {
    if (entry == activeEntry && player != null) {
      if (!prepared) {
        return;
      }
      if (player.isPlaying()) {
        player.pause();
        abandonFocus();
      } else if (requestFocus()) {
        player.start();
        applySpeed();
        handler.post(progressTask);
      }
      publishState();
      return;
    }
    startPlayback(entry);
  }

  private void startPlayback(RecordingEntry entry) {
    releasePlayer();
    activeEntry = entry;
    prepared = false;
    MediaPlayer mediaPlayer = new MediaPlayer();
    player = mediaPlayer;
    mediaPlayer.setAudioAttributes(new AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build());
    mediaPlayer.setOnPreparedListener(mp -> {
      prepared = true;
      if (requestFocus()) {
        mp.start();
        applySpeed();
        handler.post(progressTask);
      }
      publishState();
    });
    mediaPlayer.setOnCompletionListener(mp -> {
      abandonFocus();
      mp.seekTo(0);
      publishState();
    });
    mediaPlayer.setOnErrorListener((mp, what, extra) -> {
      Toast.makeText(this, R.string.recordings_play_failed, Toast.LENGTH_SHORT).show();
      releasePlayer();
      publishState();
      return true;
    });
    try {
      mediaPlayer.setDataSource(this, entry.getUri());
      mediaPlayer.prepareAsync();
    } catch (IOException | RuntimeException e) {
      Toast.makeText(this, R.string.recordings_play_failed, Toast.LENGTH_SHORT).show();
      releasePlayer();
    }
    publishState();
  }

  private void releasePlayer() {
    handler.removeCallbacks(progressTask);
    if (player != null) {
      player.release();
      player = null;
    }
    prepared = false;
    activeEntry = null;
    abandonFocus();
  }

  private void applySpeed() {
    if (player != null && player.isPlaying()) {
      player.setPlaybackParams(player.getPlaybackParams().setSpeed(SPEEDS[speedIndex]));
    }
  }

  private void publishState() {
    boolean playing = player != null && prepared && player.isPlaying();
    int position = player != null && prepared ? player.getCurrentPosition() : 0;
    adapter.setPlaybackState(activeEntry, playing, position, speedLabel());
  }

  private String speedLabel() {
    float speed = SPEEDS[speedIndex];
    String value = speed == (int) speed
        ? String.valueOf((int) speed)
        : String.format(Locale.getDefault(), "%.2f", speed).replaceAll("0+$", "");
    return getString(R.string.recordings_speed, value);
  }

  private boolean requestFocus() {
    if (focusRequest == null) {
      focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
          .setAudioAttributes(new AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_MEDIA)
              .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
              .build())
          .setOnAudioFocusChangeListener(change -> {
            if (change != AudioManager.AUDIOFOCUS_GAIN && player != null && player.isPlaying()) {
              player.pause();
              publishState();
            }
          })
          .build();
    }
    return audioManager.requestAudioFocus(focusRequest)
        == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
  }

  private void abandonFocus() {
    if (focusRequest != null) {
      audioManager.abandonAudioFocusRequest(focusRequest);
    }
  }

  @Override
  public void onSeek(int positionMs) {
    if (player != null && prepared) {
      player.seekTo(positionMs);
      adapter.setPosition(positionMs);
    }
  }

  @Override
  public void onChangeSpeed() {
    speedIndex = (speedIndex + 1) % SPEEDS.length;
    applySpeed();
    publishState();
  }

  @Override
  public void onShare(RecordingEntry entry) {
    Intent intent = new Intent(Intent.ACTION_SEND)
        .setType("audio/*")
        .putExtra(Intent.EXTRA_STREAM, entry.getUri())
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    startActivity(Intent.createChooser(intent, getString(R.string.recordings_share)));
  }

  @Override
  public void onDelete(RecordingEntry entry) {
    new AlertDialog.Builder(this)
        .setMessage(R.string.recordings_delete_confirm)
        .setPositiveButton(R.string.recordings_delete, (dialog, which) -> delete(entry))
        .setNegativeButton(android.R.string.cancel, null)
        .show();
  }

  private void delete(RecordingEntry entry) {
    if (entry == activeEntry) {
      releasePlayer();
      publishState();
    }
    adapter.remove(entry);
    updateEmptyView();
    executor.execute(() -> {
      try {
        getContentResolver().delete(entry.getUri(), null, null);
      } catch (RuntimeException e) {
        handler.post(() -> Toast.makeText(
            this, R.string.recordings_delete_failed, Toast.LENGTH_SHORT).show());
      }
      CallRecordingDataStore dataStore = new CallRecordingDataStore();
      dataStore.open(getApplicationContext());
      dataStore.deleteRecording(entry.recording.mediaId);
      dataStore.close();
    });
  }
}
