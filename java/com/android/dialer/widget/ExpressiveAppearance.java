/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.dialer.widget;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;

public final class ExpressiveAppearance {

  public static final String KEY_PURE_BLACK = "expressive_pure_black";
  public static final String KEY_BACKDROP = "expressive_backdrop";
  public static final String KEY_BACKDROP_MOTION = "expressive_backdrop_motion";
  public static final String KEY_KEY_SHAPE = "expressive_key_shape";
  public static final String KEY_CALLER_COLORS = "expressive_caller_colors";
  public static final String KEY_SHAPE_PILL = "pill";
  public static final String KEY_SHAPE_SQUIRCLE = "squircle";

  private static final String KEY_VERSION = "expressive_appearance_version";

  private ExpressiveAppearance() {}

  public static boolean usePureBlack(Context context) {
    int nightMode =
        context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
    return nightMode == Configuration.UI_MODE_NIGHT_YES
        && prefs(context).getBoolean(KEY_PURE_BLACK, false);
  }

  public static boolean isBackdropEnabled(Context context) {
    return prefs(context).getBoolean(KEY_BACKDROP, true);
  }

  public static boolean isBackdropMotionEnabled(Context context) {
    return prefs(context).getBoolean(KEY_BACKDROP_MOTION, true);
  }

  public static boolean useCallerColors(Context context) {
    return prefs(context).getBoolean(KEY_CALLER_COLORS, true);
  }

  public static boolean useSquircleKeys(Context context) {
    return KEY_SHAPE_SQUIRCLE.equals(prefs(context).getString(KEY_KEY_SHAPE, KEY_SHAPE_PILL));
  }

  public static int getVersion(Context context) {
    return prefs(context).getInt(KEY_VERSION, 0);
  }

  public static void bumpVersion(Context context) {
    SharedPreferences prefs = prefs(context);
    prefs.edit().putInt(KEY_VERSION, prefs.getInt(KEY_VERSION, 0) + 1).apply();
  }

  private static SharedPreferences prefs(Context context) {
    Context storageContext = context.createDeviceProtectedStorageContext();
    return storageContext.getSharedPreferences(
        context.getPackageName() + "_preferences", Context.MODE_PRIVATE);
  }
}
