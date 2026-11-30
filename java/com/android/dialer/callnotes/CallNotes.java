/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.dialer.callnotes;

import android.content.Context;
import android.content.SharedPreferences;
import android.telephony.PhoneNumberUtils;
import android.text.TextUtils;

import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.android.dialer.R;
import com.android.dialer.location.GeoUtil;

public final class CallNotes {

  public static final int TAG_NONE = 0;
  public static final int TAG_WORK = 1;
  public static final int TAG_PERSONAL = 2;
  public static final int TAG_FAMILY = 3;
  public static final int TAG_IMPORTANT = 4;
  public static final int TAG_DELIVERY = 5;
  public static final int TAG_FOLLOW_UP = 6;

  private static final String PREFS_NAME = "call_notes";
  private static final String PREFIX_TAG = "tag_";
  private static final String PREFIX_TEXT = "text_";

  private CallNotes() {}

  public static int getTag(Context context, @Nullable String number) {
    String key = key(context, number);
    return key == null ? TAG_NONE : prefs(context).getInt(PREFIX_TAG + key, TAG_NONE);
  }

  public static String getText(Context context, @Nullable String number) {
    String key = key(context, number);
    return key == null ? "" : prefs(context).getString(PREFIX_TEXT + key, "");
  }

  public static void save(Context context, @Nullable String number, int tag, String text) {
    String key = key(context, number);
    if (key == null) {
      return;
    }
    SharedPreferences.Editor editor = prefs(context).edit();
    if (tag == TAG_NONE) {
      editor.remove(PREFIX_TAG + key);
    } else {
      editor.putInt(PREFIX_TAG + key, tag);
    }
    if (TextUtils.isEmpty(text)) {
      editor.remove(PREFIX_TEXT + key);
    } else {
      editor.putString(PREFIX_TEXT + key, text);
    }
    editor.apply();
  }

  @Nullable
  public static CharSequence getSummary(Context context, @Nullable String number) {
    int tag = getTag(context, number);
    String text = getText(context, number);
    if (tag == TAG_NONE && TextUtils.isEmpty(text)) {
      return null;
    }
    if (tag == TAG_NONE) {
      return text;
    }
    String label = context.getString(getTagLabel(tag));
    return TextUtils.isEmpty(text)
        ? label
        : context.getString(R.string.call_note_summary, label, text);
  }

  @StringRes
  public static int getTagLabel(int tag) {
    switch (tag) {
      case TAG_WORK:
        return R.string.call_note_tag_work;
      case TAG_PERSONAL:
        return R.string.call_note_tag_personal;
      case TAG_FAMILY:
        return R.string.call_note_tag_family;
      case TAG_IMPORTANT:
        return R.string.call_note_tag_important;
      case TAG_DELIVERY:
        return R.string.call_note_tag_delivery;
      case TAG_FOLLOW_UP:
        return R.string.call_note_tag_follow_up;
      default:
        return R.string.call_note_tag_none;
    }
  }

  @Nullable
  private static String key(Context context, @Nullable String number) {
    if (TextUtils.isEmpty(number)) {
      return null;
    }
    String e164 =
        PhoneNumberUtils.formatNumberToE164(number, GeoUtil.getCurrentCountryIso(context));
    return e164 != null ? e164 : PhoneNumberUtils.normalizeNumber(number);
  }

  private static SharedPreferences prefs(Context context) {
    return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
  }
}
