/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.dialer.app.settings;

import android.annotation.SuppressLint;
import android.content.res.ColorStateList;
import android.graphics.Rect;
import android.view.View;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceGroupAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.android.dialer.R;

final class ExpressivePreferenceGroups extends RecyclerView.ItemDecoration {

  private final int gap;

  private ExpressivePreferenceGroups(int gap) {
    this.gap = gap;
  }

  static void apply(RecyclerView list) {
    float density = list.getResources().getDisplayMetrics().density;
    list.setClipToPadding(false);
    list.setPadding(list.getPaddingLeft(), Math.round(8 * density), list.getPaddingRight(),
        Math.round(32 * density));
    list.addItemDecoration(new ExpressivePreferenceGroups(
        list.getResources().getDimensionPixelSize(R.dimen.expressive_row_gap)));
  }

  @SuppressLint("RestrictedApi")
  @Override
  public void getItemOffsets(@NonNull Rect outRect, @NonNull View view,
      @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
    int position = parent.getChildAdapterPosition(view);
    if (position == RecyclerView.NO_POSITION
        || !(parent.getAdapter() instanceof PreferenceGroupAdapter)) {
      return;
    }
    PreferenceGroupAdapter adapter = (PreferenceGroupAdapter) parent.getAdapter();
    Preference preference = adapter.getItem(position);
    if (preference == null || preference instanceof PreferenceCategory) {
      return;
    }
    boolean first = position == 0 || isBreak(adapter.getItem(position - 1));
    boolean last = position == adapter.getItemCount() - 1
        || isBreak(adapter.getItem(position + 1));
    int background;
    if (first && last) {
      background = R.drawable.expressive_glass_row_single;
    } else if (first) {
      background = R.drawable.expressive_glass_row_top;
    } else if (last) {
      background = R.drawable.expressive_glass_row_bottom;
    } else {
      background = R.drawable.expressive_glass_row_middle;
    }
    Object current = view.getTag(R.id.expressive_row_background);
    if (!(current instanceof Integer) || (Integer) current != background) {
      view.setBackgroundResource(background);
      view.setTag(R.id.expressive_row_background, background);
      view.setClipToOutline(true);
    }
    ImageView icon = view.findViewById(android.R.id.icon);
    if (icon != null) {
      int section = 0;
      for (int i = 1; i <= position; i++) {
        if (isBreak(adapter.getItem(i))) {
          section++;
        }
      }
      int[] containers = {
        R.color.expressive_tertiary_container,
        R.color.expressive_primary_container,
        R.color.expressive_secondary_container
      };
      icon.setBackgroundTintList(
          ColorStateList.valueOf(view.getContext().getColor(containers[section % containers.length])));
    }
    outRect.top = first ? 0 : gap;
  }

  private static boolean isBreak(Preference preference) {
    return preference == null || preference instanceof PreferenceCategory;
  }
}
