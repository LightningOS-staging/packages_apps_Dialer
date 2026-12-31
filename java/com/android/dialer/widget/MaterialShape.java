/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.dialer.widget;

import android.content.ContentResolver;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.provider.Settings;
import android.util.AttributeSet;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import java.io.IOException;

public class MaterialShape extends GradientDrawable {

  public static final int SOLID = 0;
  public static final int FROSTED = 1;
  public static final int LIQUID = 2;

  private static final int DENSE_ALPHA = 0xC0;

  private static ContentResolver sResolver;

  private final Paint mRim = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Path mPath = new Path();
  private final RectF mRect = new RectF();
  private float mRimWidth;

  public static void init(Context context) {
    sResolver = context.getApplicationContext().getContentResolver();
  }

  public static int material() {
    if (sResolver == null) {
      return FROSTED;
    }
    try {
      int material = Settings.System.getInt(sResolver, "lightning_ui_material", SOLID);
      return material == FROSTED || material == LIQUID ? material : SOLID;
    } catch (RuntimeException e) {
      return SOLID;
    }
  }

  public static int fill(int color, int base) {
    int alpha = Color.alpha(color);
    switch (material()) {
      case SOLID:
        if (alpha >= 0x40) {
          return color | 0xFF000000;
        }
        float mix = alpha / 255f;
        return Color.rgb(
            Math.round(Color.red(color) * mix + Color.red(base) * (1 - mix)),
            Math.round(Color.green(color) * mix + Color.green(base) * (1 - mix)),
            Math.round(Color.blue(color) * mix + Color.blue(base) * (1 - mix)));
      case LIQUID:
        return alpha < DENSE_ALPHA
            ? (color & 0x00FFFFFF) | (Math.round(alpha * 0.65f) << 24)
            : color;
      default:
        return color;
    }
  }

  @Override
  public void inflate(Resources r, XmlPullParser parser, AttributeSet attrs, Resources.Theme theme)
      throws XmlPullParserException, IOException {
    super.inflate(r, parser, attrs, theme);
    ColorStateList color = getColor();
    if (color != null) {
      apply(r, color.getDefaultColor(), r.getColor(com.android.dialer.R.color.expressive_call_background, null));
    }
  }

  public void apply(Resources r, int color, int base) {
    int material = material();
    if (material == FROSTED) {
      setColor(color);
      return;
    }
    setColor(fill(color, base));
    setStroke(0, Color.TRANSPARENT);
    mRimWidth = material == LIQUID ? 1.5f * r.getDisplayMetrics().density : 0;
  }

  @Override
  public Drawable.ConstantState getConstantState() {
    return null;
  }

  @Override
  protected void onBoundsChange(Rect bounds) {
    super.onBoundsChange(bounds);
    mRim.setShader(
        new LinearGradient(
            bounds.left,
            bounds.top,
            bounds.right,
            bounds.bottom,
            new int[] {0xB3FFFFFF, 0x1AFFFFFF, 0x66FFFFFF},
            null,
            Shader.TileMode.CLAMP));
  }

  @Override
  public void draw(Canvas canvas) {
    super.draw(canvas);
    if (mRimWidth == 0 || getBounds().isEmpty()) {
      return;
    }
    mRect.set(getBounds());
    mRect.inset(mRimWidth / 2, mRimWidth / 2);
    float limit = Math.min(mRect.width(), mRect.height()) / 2;
    float[] radii = getCornerRadii();
    if (radii == null) {
      radii = new float[8];
      java.util.Arrays.fill(radii, getCornerRadius());
    }
    for (int i = 0; i < radii.length; i++) {
      radii[i] = Math.min(radii[i], limit);
    }
    mPath.rewind();
    mPath.addRoundRect(mRect, radii, Path.Direction.CW);
    mRim.setStyle(Paint.Style.STROKE);
    mRim.setStrokeWidth(mRimWidth);
    mRim.setAlpha(getAlpha());
    canvas.drawPath(mPath, mRim);
  }
}
