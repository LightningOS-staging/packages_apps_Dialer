/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.dialer.callrecord.library;

import android.content.ContentUris;
import android.net.Uri;
import android.provider.MediaStore;

import com.android.dialer.callrecord.CallRecording;

final class RecordingEntry {

  final CallRecording recording;
  final String displayName;
  final long durationMs;

  RecordingEntry(CallRecording recording, String displayName, long durationMs) {
    this.recording = recording;
    this.displayName = displayName;
    this.durationMs = durationMs;
  }

  Uri getUri() {
    return ContentUris.withAppendedId(
        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, recording.mediaId);
  }
}
