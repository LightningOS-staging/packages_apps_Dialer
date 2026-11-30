/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.dialer.spam;

import android.content.Context;
import android.content.SharedPreferences;
import android.telephony.PhoneNumberUtils;
import android.text.TextUtils;

import androidx.annotation.Nullable;

import com.android.dialer.location.GeoUtil;

import java.util.HashSet;
import java.util.Set;

public final class SpamNumbers {

  private static final String PREFS_NAME = "spam_numbers";
  private static final String KEY_NUMBERS = "numbers";

  private SpamNumbers() {}

  public static boolean isSpam(Context context, @Nullable String number) {
    if (TextUtils.isEmpty(number)) {
      return false;
    }
    Set<String> numbers = getNumbers(context);
    if (numbers.isEmpty()) {
      return false;
    }
    return numbers.contains(number) || numbers.contains(normalize(context, number));
  }

  public static void add(Context context, @Nullable String number) {
    if (TextUtils.isEmpty(number)) {
      return;
    }
    Set<String> numbers = new HashSet<>(getNumbers(context));
    numbers.add(number);
    numbers.add(normalize(context, number));
    save(context, numbers);
  }

  public static void remove(Context context, @Nullable String number) {
    if (TextUtils.isEmpty(number)) {
      return;
    }
    String normalized = normalize(context, number);
    Set<String> numbers = new HashSet<>();
    for (String stored : getNumbers(context)) {
      if (!stored.equals(number) && !normalize(context, stored).equals(normalized)) {
        numbers.add(stored);
      }
    }
    save(context, numbers);
  }

  public static Set<String> getNumbers(Context context) {
    return prefs(context).getStringSet(KEY_NUMBERS, new HashSet<>());
  }

  private static void save(Context context, Set<String> numbers) {
    prefs(context).edit().putStringSet(KEY_NUMBERS, numbers).apply();
  }

  private static String normalize(Context context, String number) {
    String e164 =
        PhoneNumberUtils.formatNumberToE164(number, GeoUtil.getCurrentCountryIso(context));
    return e164 != null ? e164 : PhoneNumberUtils.normalizeNumber(number);
  }

  private static SharedPreferences prefs(Context context) {
    return context.createDeviceProtectedStorageContext()
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
  }
}
