/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.dialer.reminder;

import android.app.AlertDialog;
import android.content.Context;
import android.widget.Toast;

import com.android.dialer.R;

public final class CallbackReminderDialog {

  private CallbackReminderDialog() {}

  public static void show(Context context, String number, CharSequence name) {
    String[] options = {
      context.getString(R.string.callback_reminder_in_15_minutes),
      context.getString(R.string.callback_reminder_in_1_hour),
      context.getString(R.string.callback_reminder_in_3_hours),
      context.getString(R.string.callback_reminder_tomorrow)
    };
    new AlertDialog.Builder(context)
        .setTitle(R.string.callback_reminder_dialog_title)
        .setItems(options, (dialog, which) -> {
          long triggerAt;
          switch (which) {
            case 0:
              triggerAt = CallbackReminders.timeInMinutes(15);
              break;
            case 1:
              triggerAt = CallbackReminders.timeInMinutes(60);
              break;
            case 2:
              triggerAt = CallbackReminders.timeInMinutes(180);
              break;
            default:
              triggerAt = CallbackReminders.tomorrowMorning();
              break;
          }
          CallbackReminders.schedule(
              context, number, name == null ? "" : name.toString(), triggerAt);
          Toast.makeText(context, R.string.callback_reminder_set, Toast.LENGTH_SHORT).show();
        })
        .setNegativeButton(android.R.string.cancel, null)
        .show();
  }
}
