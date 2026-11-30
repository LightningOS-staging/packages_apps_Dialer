/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.dialer.callrecord.library;

import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.ContactsContract.PhoneLookup;
import android.provider.MediaStore;
import android.text.TextUtils;

import com.android.dialer.callrecord.CallRecording;
import com.android.dialer.callrecord.CallRecordingDataStore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class RecordingsLoader {

  private RecordingsLoader() {}

  static List<RecordingEntry> load(Context context) {
    CallRecordingDataStore dataStore = new CallRecordingDataStore();
    dataStore.open(context);
    List<CallRecording> recordings = dataStore.getAllRecordings();
    dataStore.close();

    Map<String, String> names = new HashMap<>();
    List<RecordingEntry> entries = new ArrayList<>();
    for (CallRecording recording : recordings) {
      long duration = queryDuration(context, recording.mediaId);
      if (duration <= 0) {
        continue;
      }
      String name = names.get(recording.phoneNumber);
      if (name == null) {
        name = lookupName(context, recording.phoneNumber);
        names.put(recording.phoneNumber, name);
      }
      entries.add(new RecordingEntry(recording, name, duration));
    }
    return entries;
  }

  private static long queryDuration(Context context, long mediaId) {
    Uri uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, mediaId);
    try (Cursor cursor = context.getContentResolver().query(
        uri, new String[] {MediaStore.Audio.Media.DURATION}, null, null, null)) {
      if (cursor != null && cursor.moveToFirst()) {
        return cursor.getLong(0);
      }
    } catch (RuntimeException e) {
      return -1;
    }
    return -1;
  }

  private static String lookupName(Context context, String number) {
    if (TextUtils.isEmpty(number)) {
      return "";
    }
    Uri uri = Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number));
    try (Cursor cursor = context.getContentResolver().query(
        uri, new String[] {PhoneLookup.DISPLAY_NAME}, null, null, null)) {
      if (cursor != null && cursor.moveToFirst() && !TextUtils.isEmpty(cursor.getString(0))) {
        return cursor.getString(0);
      }
    } catch (RuntimeException e) {
      return number;
    }
    return number;
  }
}
