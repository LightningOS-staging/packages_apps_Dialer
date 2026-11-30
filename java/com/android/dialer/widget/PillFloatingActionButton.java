/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.dialer.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.util.AttributeSet;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.floatingactionbutton.FloatingActionButton;

public class PillFloatingActionButton extends FloatingActionButton {

  public PillFloatingActionButton(@NonNull Context context) {
    super(context);
  }

  public PillFloatingActionButton(@NonNull Context context, @Nullable AttributeSet attrs) {
    super(context, attrs);
  }

  @Override
  protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
    super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.EXACTLY) {
      int width = Math.max(MeasureSpec.getSize(widthMeasureSpec), getMeasuredHeight());
      setMeasuredDimension(width, getMeasuredHeight());
    }
  }

  @Override
  protected void onDraw(Canvas canvas) {
    float offset = (getWidth() - getHeight()) / 2f;
    if (offset <= 0) {
      super.onDraw(canvas);
      return;
    }
    int save = canvas.save();
    canvas.translate(offset, 0);
    super.onDraw(canvas);
    canvas.restoreToCount(save);
  }
}
