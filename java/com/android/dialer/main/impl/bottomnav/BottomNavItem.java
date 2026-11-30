/*
 * Copyright (C) 2018 The Android Open Source Project
 * Copyright (C) 2023 The LineageOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License
 */

package com.android.dialer.main.impl.bottomnav;

import android.content.Context;
import android.content.res.ColorStateList;
import android.util.AttributeSet;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.Nullable;
import androidx.annotation.Px;
import androidx.annotation.StringRes;

import com.android.dialer.R;
import com.android.dialer.common.Assert;

/** Navigation item in a bottom nav. */
final class BottomNavItem extends LinearLayout {

  private ImageView image;
  private TextView text;
  private TextView notificationBadge;
  private @DrawableRes int drawableRes;
  private @DrawableRes int drawableResSelected;

  public BottomNavItem(Context context, @Nullable AttributeSet attrs) {
    super(context, attrs);
  }

  @Override
  protected void onFinishInflate() {
    super.onFinishInflate();
    image = findViewById(R.id.bottom_nav_item_image);
    text = findViewById(R.id.bottom_nav_item_text);
    notificationBadge = findViewById(R.id.notification_badge);
  }

  @Override
  public void setSelected(boolean selected) {
    super.setSelected(selected);
    int color = getContext().getColor(selected
            ? R.color.expressive_on_selected_container
            : R.color.expressive_on_surface_variant);
    image.setImageResource(selected ? drawableResSelected : drawableRes);
    image.setImageTintList(ColorStateList.valueOf(color));
    text.setTextColor(color);
    text.setVisibility(selected ? View.VISIBLE : View.GONE);
    setBackgroundResource(selected ? R.drawable.expressive_selected_pill : 0);
    int paddingStart = getResources().getDimensionPixelSize(selected
            ? R.dimen.bottom_nav_item_selected_padding_start
            : R.dimen.bottom_nav_item_padding);
    int paddingEnd = getResources().getDimensionPixelSize(selected
            ? R.dimen.bottom_nav_item_selected_padding_end
            : R.dimen.bottom_nav_item_padding);
    setPaddingRelative(paddingStart, 0, paddingEnd, 0);
  }

  void setup(@StringRes int stringRes, @DrawableRes int drawableRes,
             @DrawableRes int drawableResSelected) {
    this.drawableRes = drawableRes;
    this.drawableResSelected = drawableResSelected;
    text.setText(stringRes);
    setContentDescription(getContext().getString(stringRes));
    image.setImageResource(drawableRes);
  }

  void setNotificationCount(int count) {
    Assert.checkArgument(count >= 0, "Invalid count: " + count);
    if (count == 0) {
      notificationBadge.setVisibility(View.INVISIBLE);
    } else {
      String countString = String.format(Integer.toString(count));

      if (count > 9) {
        countString = getContext().getString(R.string.bottom_nav_count_9_plus);
      }
      notificationBadge.setVisibility(View.VISIBLE);
      notificationBadge.setText(countString);

      @Px int margin;
      if (countString.length() == 1) {
        margin = getContext().getResources().getDimensionPixelSize(R.dimen.badge_margin_length_1);
      } else if (countString.length() == 2) {
        margin = getContext().getResources().getDimensionPixelSize(R.dimen.badge_margin_length_2);
      } else {
        margin = getContext().getResources().getDimensionPixelSize(R.dimen.badge_margin_length_3);
      }

      FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) image.getLayoutParams();
      params.setMarginStart(margin);
      params.setMarginEnd(margin);
      image.setLayoutParams(params);
    }
  }
}
