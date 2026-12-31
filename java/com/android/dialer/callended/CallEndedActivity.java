/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.dialer.callended;

import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract.PhoneLookup;
import android.text.format.DateUtils;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.android.dialer.R;
import com.android.dialer.callintent.CallInitiationType;
import com.android.dialer.callintent.CallIntentBuilder;
import com.android.dialer.callnotes.CallNoteDialog;
import com.android.dialer.callrecord.impl.CallRecorderService;
import com.android.dialer.callrecord.library.CallRecordingsActivity;
import com.android.dialer.lettertile.LetterTileDrawable;
import com.android.dialer.precall.PreCall;
import com.android.dialer.reminder.CallbackReminderDialog;

public final class CallEndedActivity extends AppCompatActivity {

  private static final String EXTRA_NUMBER = "number";
  private static final String EXTRA_SECONDS = "seconds";

  private String name;

  public static void start(Context context, String number, long connectTimeMillis) {
    KeyguardManager keyguard = context.getSystemService(KeyguardManager.class);
    if (keyguard.isKeyguardLocked()) {
      return;
    }
    long seconds =
        connectTimeMillis > 0 ? (System.currentTimeMillis() - connectTimeMillis) / 1000 : 0;
    context.startActivity(
        new Intent(context, CallEndedActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(EXTRA_NUMBER, number)
            .putExtra(EXTRA_SECONDS, seconds));
  }

  @Override
  protected void onCreate(@Nullable Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    String number = getIntent().getStringExtra(EXTRA_NUMBER);
    if (number == null) {
      finish();
      return;
    }
    setContentView(R.layout.activity_call_ended);

    long seconds = getIntent().getLongExtra(EXTRA_SECONDS, 0);
    TextView status = findViewById(R.id.call_ended_status);
    status.setText(
        seconds > 0
            ? getString(R.string.call_ended_status, DateUtils.formatElapsedTime(seconds))
            : getString(R.string.call_ended_title));
    bindCaller(number);
    new Thread(
            () -> {
              String found = lookupName(number);
              if (found != null) {
                runOnUiThread(() -> bindCaller(found));
              }
            })
        .start();

    findViewById(R.id.call_ended_note)
        .setOnClickListener(v -> CallNoteDialog.show(this, number, name, () -> {}));
    findViewById(R.id.call_ended_reminder)
        .setOnClickListener(v -> CallbackReminderDialog.show(this, number, name));
    View recording = findViewById(R.id.call_ended_recording);
    recording.setVisibility(CallRecorderService.isEnabled(this) ? View.VISIBLE : View.GONE);
    recording.setOnClickListener(
        v -> startActivity(new Intent(this, CallRecordingsActivity.class)));
    findViewById(R.id.call_ended_again)
        .setOnClickListener(
            v -> {
              PreCall.start(
                  this, new CallIntentBuilder(number, CallInitiationType.Type.CALL_DETAILS));
              finish();
            });
    findViewById(R.id.call_ended_done).setOnClickListener(v -> finish());
  }

  private void bindCaller(String caller) {
    name = caller;
    boolean night =
        (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
            == Configuration.UI_MODE_NIGHT_YES;
    findViewById(R.id.call_ended_root)
        .setBackgroundColor(LetterTileDrawable.tint(caller, night));
    TextView title = findViewById(R.id.call_ended_name);
    title.setText(caller);
    title.setTextColor(LetterTileDrawable.ink(caller, night));
    ((TextView) findViewById(R.id.call_ended_status))
        .setTextColor(LetterTileDrawable.ink(caller, night));
    ImageView avatar = findViewById(R.id.call_ended_avatar);
    avatar.setImageDrawable(
        new LetterTileDrawable(getResources())
            .setCanonicalDialerLetterTileDetails(
                caller, caller, LetterTileDrawable.SHAPE_CIRCLE, LetterTileDrawable.TYPE_PERSON));
  }

  @Nullable
  private String lookupName(String number) {
    Uri uri = Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number));
    try (Cursor cursor =
        getContentResolver()
            .query(uri, new String[] {PhoneLookup.DISPLAY_NAME}, null, null, null)) {
      return cursor != null && cursor.moveToFirst() ? cursor.getString(0) : null;
    } catch (RuntimeException e) {
      return null;
    }
  }
}
