/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.dialer.reminder;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.telecom.TelecomManager;
import android.text.TextUtils;

import com.android.dialer.R;
import com.android.dialer.main.impl.MainActivity;
import com.android.dialer.notification.NotificationChannelId;

public class CallbackReminderReceiver extends BroadcastReceiver {

  static final String ACTION_REMIND = "com.android.dialer.reminder.REMIND";
  static final String ACTION_CALL_BACK = "com.android.dialer.reminder.CALL_BACK";

  private static final String NOTIFICATION_TAG = "callback_reminder";

  @Override
  public void onReceive(Context context, Intent intent) {
    String action = intent.getAction();
    if (Intent.ACTION_BOOT_COMPLETED.equals(action)
        || Intent.ACTION_LOCKED_BOOT_COMPLETED.equals(action)) {
      CallbackReminders.rescheduleAll(context);
      return;
    }
    int id = intent.getIntExtra(CallbackReminders.EXTRA_ID, 0);
    String number = intent.getStringExtra(CallbackReminders.EXTRA_NUMBER);
    if (TextUtils.isEmpty(number)) {
      return;
    }
    if (ACTION_REMIND.equals(action)) {
      CallbackReminders.remove(context, id);
      showNotification(context, id, number, intent.getStringExtra(CallbackReminders.EXTRA_NAME));
    } else if (ACTION_CALL_BACK.equals(action)) {
      context.getSystemService(NotificationManager.class).cancel(NOTIFICATION_TAG, id);
      context.getSystemService(TelecomManager.class)
          .placeCall(Uri.fromParts("tel", number, null), null);
    }
  }

  private static void showNotification(Context context, int id, String number, String name) {
    String who = TextUtils.isEmpty(name) ? number : name;
    PendingIntent openIntent = PendingIntent.getActivity(
        context, id, new Intent(context, MainActivity.class),
        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    Intent callIntent = new Intent(context, CallbackReminderReceiver.class)
        .setAction(ACTION_CALL_BACK)
        .putExtra(CallbackReminders.EXTRA_ID, id)
        .putExtra(CallbackReminders.EXTRA_NUMBER, number);
    PendingIntent callPendingIntent = PendingIntent.getBroadcast(
        context, id, callIntent,
        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    Notification notification =
        new Notification.Builder(context, NotificationChannelId.DEFAULT)
            .setSmallIcon(R.drawable.quantum_ic_call_vd_theme_24)
            .setContentTitle(context.getString(R.string.callback_reminder_title, who))
            .setContentText(context.getString(R.string.callback_reminder_text))
            .setCategory(Notification.CATEGORY_REMINDER)
            .setColor(context.getColor(R.color.expressive_primary))
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .addAction(new Notification.Action.Builder(
                null, context.getString(R.string.callback_reminder_call), callPendingIntent)
                .build())
            .build();
    context.getSystemService(NotificationManager.class).notify(NOTIFICATION_TAG, id, notification);
  }
}
