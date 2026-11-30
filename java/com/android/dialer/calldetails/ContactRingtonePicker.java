/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.dialer.calldetails;

import android.app.Activity;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.ContactsContract.Contacts;
import android.provider.ContactsContract.PhoneLookup;
import android.provider.Settings;
import android.text.TextUtils;
import android.widget.Toast;

import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.android.dialer.R;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class ContactRingtonePicker {

  private final AppCompatActivity activity;
  private final ExecutorService executor = Executors.newSingleThreadExecutor();
  private final Handler handler = new Handler(Looper.getMainLooper());
  private final ActivityResultLauncher<Intent> launcher;
  private long contactId = -1;

  ContactRingtonePicker(AppCompatActivity activity) {
    this.activity = activity;
    launcher = activity.registerForActivityResult(
        new ActivityResultContracts.StartActivityForResult(), this::onResult);
  }

  void pick(String number) {
    if (TextUtils.isEmpty(number)) {
      return;
    }
    executor.execute(() -> {
      long id = -1;
      String ringtone = null;
      Uri uri = Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number));
      try (Cursor cursor = activity.getContentResolver().query(uri,
          new String[] {PhoneLookup._ID, PhoneLookup.CUSTOM_RINGTONE}, null, null, null)) {
        if (cursor != null && cursor.moveToFirst()) {
          id = cursor.getLong(0);
          ringtone = cursor.getString(1);
        }
      } catch (RuntimeException e) {
        id = -1;
      }
      long foundId = id;
      String current = ringtone;
      handler.post(() -> launchPicker(foundId, current));
    });
  }

  private void launchPicker(long id, String current) {
    if (activity.isFinishing()) {
      return;
    }
    if (id < 0) {
      Toast.makeText(activity, R.string.call_details_ringtone_no_contact, Toast.LENGTH_SHORT)
          .show();
      return;
    }
    contactId = id;
    Uri existing;
    if (current == null) {
      existing = Settings.System.DEFAULT_RINGTONE_URI;
    } else if (current.isEmpty()) {
      existing = null;
    } else {
      existing = Uri.parse(current);
    }
    Intent intent = new Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
        .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_RINGTONE)
        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
        .putExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI, Settings.System.DEFAULT_RINGTONE_URI)
        .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, existing);
    launcher.launch(intent);
  }

  private void onResult(ActivityResult result) {
    Intent data = result.getData();
    long id = contactId;
    contactId = -1;
    if (result.getResultCode() != Activity.RESULT_OK || data == null || id < 0) {
      return;
    }
    Uri picked = data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri.class);
    ContentValues values = new ContentValues(1);
    if (picked == null) {
      values.put(Contacts.CUSTOM_RINGTONE, "");
    } else if (RingtoneManager.isDefault(picked)) {
      values.putNull(Contacts.CUSTOM_RINGTONE);
    } else {
      values.put(Contacts.CUSTOM_RINGTONE, picked.toString());
    }
    executor.execute(() -> {
      try {
        activity.getContentResolver().update(
            ContentUris.withAppendedId(Contacts.CONTENT_URI, id), values, null, null);
        handler.post(() -> Toast.makeText(
            activity, R.string.call_details_ringtone_saved, Toast.LENGTH_SHORT).show());
      } catch (RuntimeException e) {
        handler.post(() -> Toast.makeText(
            activity, R.string.call_details_ringtone_failed, Toast.LENGTH_SHORT).show());
      }
    });
  }
}
