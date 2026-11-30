/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.dialer.callrecord.library;

import android.content.Context;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

import com.android.dialer.R;

import java.util.ArrayList;
import java.util.List;

final class RecordingsAdapter extends RecyclerView.Adapter<RecordingsAdapter.ViewHolder> {

  interface Listener {
    void onTogglePlayback(RecordingEntry entry);

    void onSeek(int positionMs);

    void onChangeSpeed();

    void onShare(RecordingEntry entry);

    void onDelete(RecordingEntry entry);
  }

  private static final Object PAYLOAD_PROGRESS = new Object();

  private final List<RecordingEntry> entries = new ArrayList<>();
  private final Listener listener;

  @Nullable private RecordingEntry activeEntry;
  private boolean playing;
  private int positionMs;
  private String speedLabel = "";

  RecordingsAdapter(Listener listener) {
    this.listener = listener;
  }

  void setEntries(List<RecordingEntry> newEntries) {
    entries.clear();
    entries.addAll(newEntries);
    notifyDataSetChanged();
  }

  void remove(RecordingEntry entry) {
    int index = entries.indexOf(entry);
    if (index >= 0) {
      entries.remove(index);
      notifyItemRemoved(index);
    }
  }

  void setPlaybackState(
      @Nullable RecordingEntry entry, boolean playing, int positionMs, String speedLabel) {
    RecordingEntry previous = activeEntry;
    activeEntry = entry;
    this.playing = playing;
    this.positionMs = positionMs;
    this.speedLabel = speedLabel;
    if (previous != null && previous != entry) {
      notifyEntryChanged(previous, null);
    }
    if (entry != null) {
      notifyEntryChanged(entry, null);
    }
  }

  void setPosition(int positionMs) {
    this.positionMs = positionMs;
    if (activeEntry != null) {
      notifyEntryChanged(activeEntry, PAYLOAD_PROGRESS);
    }
  }

  private void notifyEntryChanged(RecordingEntry entry, @Nullable Object payload) {
    int index = entries.indexOf(entry);
    if (index >= 0) {
      notifyItemChanged(index, payload);
    }
  }

  @NonNull
  @Override
  public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
    View view = LayoutInflater.from(parent.getContext())
        .inflate(R.layout.call_recording_item, parent, false);
    return new ViewHolder(view);
  }

  @Override
  public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
    holder.bind(entries.get(position));
  }

  @Override
  public void onBindViewHolder(
      @NonNull ViewHolder holder, int position, @NonNull List<Object> payloads) {
    if (payloads.contains(PAYLOAD_PROGRESS)) {
      holder.bindProgress(entries.get(position));
    } else {
      super.onBindViewHolder(holder, position, payloads);
    }
  }

  @Override
  public int getItemCount() {
    return entries.size();
  }

  private static String formatDuration(long ms) {
    return DateUtils.formatElapsedTime(ms / 1000);
  }

  final class ViewHolder extends RecyclerView.ViewHolder {

    private final ImageView playButton;
    private final TextView name;
    private final TextView details;
    private final View player;
    private final SeekBar seekBar;
    private final TextView positionText;
    private final TextView speed;
    private boolean tracking;

    ViewHolder(View view) {
      super(view);
      playButton = view.findViewById(R.id.recording_play);
      name = view.findViewById(R.id.recording_name);
      details = view.findViewById(R.id.recording_details);
      player = view.findViewById(R.id.recording_player);
      seekBar = view.findViewById(R.id.recording_seek);
      positionText = view.findViewById(R.id.recording_position);
      speed = view.findViewById(R.id.recording_speed);
      seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
        @Override
        public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
          if (fromUser) {
            updatePositionText(progress, bar.getMax());
          }
        }

        @Override
        public void onStartTrackingTouch(SeekBar bar) {
          tracking = true;
        }

        @Override
        public void onStopTrackingTouch(SeekBar bar) {
          tracking = false;
          listener.onSeek(bar.getProgress());
        }
      });
    }

    void bind(RecordingEntry entry) {
      Context context = itemView.getContext();
      name.setText(entry.displayName);
      String date = DateUtils.formatDateTime(context, entry.recording.startRecordingTime,
          DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_TIME
              | DateUtils.FORMAT_ABBREV_MONTH);
      details.setText(context.getString(
          R.string.recordings_item_details, date, formatDuration(entry.durationMs)));

      boolean active = entry == activeEntry;
      boolean isPlaying = active && playing;
      playButton.setImageResource(isPlaying
          ? R.drawable.quantum_ic_pause_vd_theme_24
          : R.drawable.quantum_ic_play_arrow_vd_theme_24);
      playButton.setContentDescription(context.getString(
          isPlaying ? R.string.recordings_pause : R.string.recordings_play));
      itemView.findViewById(R.id.recording_header)
          .setOnClickListener(v -> listener.onTogglePlayback(entry));
      player.setVisibility(active ? View.VISIBLE : View.GONE);
      speed.setText(speedLabel);
      speed.setOnClickListener(v -> listener.onChangeSpeed());
      itemView.findViewById(R.id.recording_share).setOnClickListener(v -> listener.onShare(entry));
      itemView.findViewById(R.id.recording_delete)
          .setOnClickListener(v -> listener.onDelete(entry));
      seekBar.setMax((int) entry.durationMs);
      bindProgress(entry);
    }

    void bindProgress(RecordingEntry entry) {
      if (entry != activeEntry || tracking) {
        return;
      }
      seekBar.setProgress(positionMs);
      updatePositionText(positionMs, (int) entry.durationMs);
    }

    private void updatePositionText(int position, int duration) {
      positionText.setText(itemView.getContext().getString(
          R.string.recordings_position, formatDuration(position), formatDuration(duration)));
    }
  }
}
