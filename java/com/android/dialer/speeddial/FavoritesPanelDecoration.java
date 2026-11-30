/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.dialer.speeddial;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.android.dialer.R;

final class FavoritesPanelDecoration extends RecyclerView.ItemDecoration {

  private final Drawable panel;
  private final int horizontalInset;
  private final int verticalInset;

  FavoritesPanelDecoration(Context context) {
    panel = context.getDrawable(R.drawable.expressive_glass_surface_strong);
    float density = context.getResources().getDisplayMetrics().density;
    horizontalInset = (int) (12 * density);
    verticalInset = (int) (6 * density);
  }

  @Override
  public void onDraw(
      @NonNull Canvas canvas, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
    int top = Integer.MAX_VALUE;
    int bottom = Integer.MIN_VALUE;
    for (int i = 0; i < parent.getChildCount(); i++) {
      View child = parent.getChildAt(i);
      if (parent.getChildViewHolder(child) instanceof FavoritesViewHolder) {
        top = Math.min(top, child.getTop());
        bottom = Math.max(bottom, child.getBottom());
      }
    }
    if (top >= bottom) {
      return;
    }
    panel.setBounds(
        parent.getPaddingLeft() + horizontalInset,
        top - verticalInset,
        parent.getWidth() - parent.getPaddingRight() - horizontalInset,
        bottom + verticalInset);
    panel.draw(canvas);
  }
}
