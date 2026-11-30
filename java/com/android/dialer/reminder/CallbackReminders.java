/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.dialer.reminder;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.text.TextUtils;

import java.util.Calendar;
import java.util.HashSet;
import java.util.Set;

public final class CallbackReminders {

  static final String EXTRA_ID = "reminder_id";
  static final String EXTRA_NUMBER = "reminder_number";
  static final String EXTRA_NAME = "reminder_name";

  private static final String PREFS_NAME = "callback_reminders";
  private static final String KEY_ENTRIES = "entries";
  private static final String SEPARATOR = "\u001f";

  private CallbackReminders() {}

  public static long timeInMinutes(int minutes) {
    return System.currentTimeMillis() + minutes * 60_000L;
  }

  public static long tomorrowMorning() {
    Calendar calendar = Calendar.getInstance();
    calendar.add(Calendar.DAY_OF_YEAR, 1);
    calendar.set(Calendar.HOUR_OF_DAY, 9);
    calendar.set(Calendar.MINUTE, 0);
    calendar.set(Calendar.SECOND, 0);
    calendar.set(Calendar.MILLISECOND, 0);
    return calendar.getTimeInMillis();
  }

  public static void schedule(Context context, String number, String name, long triggerAt) {
    int id = (int) (System.currentTimeMillis() & 0x7fffffff);
    Set<String> entries = new HashSet<>(getEntries(context));
    entries.add(serialize(id, triggerAt, number, name));
    prefs(context).edit().putStringSet(KEY_ENTRIES, entries).apply();
    setAlarm(context, id, number, name, triggerAt);
  }

  static void remove(Context context, int id) {
    Set<String> entries = new HashSet<>();
    for (String entry : getEntries(context)) {
      String[] parts = entry.split(SEPARATOR, -1);
      if (parts.length == 4 && !parts[0].equals(String.valueOf(id))) {
        entries.add(entry);
      }
    }
    prefs(context).edit().putStringSet(KEY_ENTRIES, entries).apply();
  }

  static void rescheduleAll(Context context) {
    long now = System.currentTimeMillis();
    for (String entry : getEntries(context)) {
      String[] parts = entry.split(SEPARATOR, -1);
      if (parts.length != 4) {
        continue;
      }
      try {
        int id = Integer.parseInt(parts[0]);
        long triggerAt = Math.max(Long.parseLong(parts[1]), now + 5_000L);
        setAlarm(context, id, parts[2], parts[3], triggerAt);
      } catch (NumberFormatException e) {
        continue;
      }
    }
  }

  private static void setAlarm(
      Context context, int id, String number, String name, long triggerAt) {
    Intent intent = new Intent(context, CallbackReminderReceiver.class)
        .setAction(CallbackReminderReceiver.ACTION_REMIND)
        .putExtra(EXTRA_ID, id)
        .putExtra(EXTRA_NUMBER, number)
        .putExtra(EXTRA_NAME, name);
    PendingIntent pendingIntent = PendingIntent.getBroadcast(
        context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    AlarmManager alarmManager = context.getSystemService(AlarmManager.class);
    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent);
  }

  private static Set<String> getEntries(Context context) {
    return prefs(context).getStringSet(KEY_ENTRIES, new HashSet<>());
  }

  private static String serialize(int id, long triggerAt, String number, String name) {
    return id + SEPARATOR + triggerAt + SEPARATOR + number + SEPARATOR
        + (TextUtils.isEmpty(name) ? "" : name.replace(SEPARATOR, " "));
  }

  private static SharedPreferences prefs(Context context) {
    return context.createDeviceProtectedStorageContext()
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
  }
}
