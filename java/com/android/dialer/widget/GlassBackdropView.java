/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.dialer.widget;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

import androidx.annotation.Nullable;

import com.android.dialer.R;

public class GlassBackdropView extends View {

  private static final int STYLE_APP = 0;
  private static final int STYLE_CALL = 1;

  private static final long CYCLE_DURATION_MS = 40_000L;

  private static final float[][] APP_LAYOUT = {
    {0.08f, 0.11f, 0.92f, 1f},
    {0.92f, 0.36f, 0.77f, -1f},
    {0.20f, 0.70f, 0.62f, 1f},
  };

  private static final float[][] CALL_LAYOUT = {
    {0.10f, 0.15f, 1.08f, 1f},
    {0.95f, 0.53f, 0.87f, -1f},
    {0.23f, 0.93f, 0.92f, 1f},
  };

  private final Drawable[] blobs = new Drawable[3];
  private final float[][] layout;
  private final float driftPx;
  private final boolean showShapes;
  private final boolean animateShapes;
  private final boolean pureBlack;

  @Nullable private ValueAnimator animator;
  private float progress;

  public GlassBackdropView(Context context) {
    this(context, null);
  }

  public GlassBackdropView(Context context, @Nullable AttributeSet attrs) {
    super(context, attrs);
    TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.GlassBackdropView);
    int style = a.getInt(R.styleable.GlassBackdropView_backdropStyle, STYLE_APP);
    a.recycle();

    boolean call = style == STYLE_CALL;
    showShapes = ExpressiveAppearance.isBackdropEnabled(context);
    animateShapes = showShapes && ExpressiveAppearance.isBackdropMotionEnabled(context);
    pureBlack = !call && ExpressiveAppearance.usePureBlack(context);
    layout = call ? CALL_LAYOUT : APP_LAYOUT;
    int[] colors =
        call
            ? new int[] {
              R.color.expressive_call_blob_secondary,
              R.color.expressive_call_blob_tertiary,
              R.color.expressive_call_blob_primary
            }
            : new int[] {
              R.color.expressive_blob_primary,
              R.color.expressive_blob_secondary,
              R.color.expressive_blob_tertiary
            };
    int[] shapes = {
      R.drawable.expressive_shape_cookie,
      R.drawable.expressive_shape_clover,
      R.drawable.expressive_shape_sunny
    };
    for (int i = 0; i < blobs.length; i++) {
      Drawable blob = context.getDrawable(shapes[i]).mutate();
      blob.setTint(context.getColor(colors[i]));
      blob.setAlpha(call ? 210 : pureBlack ? 150 : 255);
      blobs[i] = blob;
    }

    driftPx = getResources().getDisplayMetrics().density * 24;
    float blur = getResources().getDimension(R.dimen.expressive_backdrop_blur_radius);
    setRenderEffect(RenderEffect.createBlurEffect(
        blur, blur, pureBlack ? Shader.TileMode.CLAMP : Shader.TileMode.DECAL));
    setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    setForceDarkAllowed(false);
    if (!showShapes && !pureBlack) {
      setVisibility(GONE);
    }
  }

  @Override
  protected void onDraw(Canvas canvas) {
    super.onDraw(canvas);
    int width = getWidth();
    int height = getHeight();
    if (width == 0 || height == 0) {
      return;
    }
    if (pureBlack) {
      canvas.drawColor(Color.BLACK);
    }
    if (!showShapes) {
      return;
    }
    double angle = progress * Math.PI * 2;
    for (int i = 0; i < blobs.length; i++) {
      float[] spec = layout[i];
      int half = (int) (spec[2] * width / 2);
      float drift = (float) Math.sin(angle + i) * driftPx;
      canvas.save();
      canvas.translate(spec[0] * width + drift, spec[1] * height - drift);
      canvas.rotate(progress * 360f * spec[3] + i * 40f);
      blobs[i].setBounds(-half, -half, half, half);
      blobs[i].draw(canvas);
      canvas.restore();
    }
  }

  @Override
  public void onVisibilityAggregated(boolean isVisible) {
    super.onVisibilityAggregated(isVisible);
    if (isVisible) {
      startAnimation();
    } else {
      stopAnimation();
    }
  }

  @Override
  protected void onDetachedFromWindow() {
    stopAnimation();
    super.onDetachedFromWindow();
  }

  private void startAnimation() {
    if (animator != null || !animateShapes) {
      return;
    }
    animator = ValueAnimator.ofFloat(0f, 1f);
    animator.setDuration(CYCLE_DURATION_MS);
    animator.setRepeatCount(ValueAnimator.INFINITE);
    animator.setInterpolator(new LinearInterpolator());
    animator.addUpdateListener(
        animation -> {
          progress = (float) animation.getAnimatedValue();
          invalidate();
        });
    animator.start();
  }

  private void stopAnimation() {
    if (animator != null) {
      animator.cancel();
      animator = null;
    }
  }
}
