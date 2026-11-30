/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.dialer.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.util.AttributeSet;
import android.widget.FrameLayout;

import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.core.graphics.PathParser;

import com.android.dialer.R;

public class ExpressiveShapeLayout extends FrameLayout {

  public static final int SHAPE_CIRCLE = 0;
  public static final int SHAPE_COOKIE = 1;
  public static final int SHAPE_CLOVER = 2;
  public static final int SHAPE_SUNNY = 3;

  private static final float VIEWPORT = 100f;

  private final Path sourcePath = new Path();
  private final Path clipPath = new Path();
  private final Matrix scaleMatrix = new Matrix();
  private final Paint maskPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

  private int shape;

  public ExpressiveShapeLayout(Context context) {
    this(context, null);
  }

  public ExpressiveShapeLayout(Context context, @Nullable AttributeSet attrs) {
    super(context, attrs);
    TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.ExpressiveShapeLayout);
    shape = a.getInt(R.styleable.ExpressiveShapeLayout_expressiveShape, SHAPE_CIRCLE);
    a.recycle();
    maskPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
    setWillNotDraw(false);
    updateSourcePath();
  }

  public static int shapeForKey(@Nullable String key) {
    if (key == null || key.isEmpty()) {
      return SHAPE_CIRCLE;
    }
    return Math.floorMod(key.hashCode(), 4);
  }

  public int getShape() {
    return shape;
  }

  public void setShape(int shape) {
    if (this.shape == shape) {
      return;
    }
    this.shape = shape;
    updateSourcePath();
    updateClipPath(getWidth(), getHeight());
    invalidate();
  }

  @Override
  protected void onSizeChanged(int w, int h, int oldw, int oldh) {
    super.onSizeChanged(w, h, oldw, oldh);
    updateClipPath(w, h);
  }

  @Override
  public void draw(Canvas canvas) {
    if (getWidth() == 0 || getHeight() == 0) {
      super.draw(canvas);
      return;
    }
    int save = canvas.saveLayer(0, 0, getWidth(), getHeight(), null);
    super.draw(canvas);
    canvas.drawPath(clipPath, maskPaint);
    canvas.restoreToCount(save);
  }

  private void updateSourcePath() {
    sourcePath.reset();
    if (shape == SHAPE_CIRCLE) {
      sourcePath.addCircle(VIEWPORT / 2, VIEWPORT / 2, VIEWPORT / 2, Path.Direction.CW);
    } else {
      sourcePath.set(PathParser.createPathFromPathData(getContext().getString(pathFor(shape))));
    }
  }

  private void updateClipPath(int width, int height) {
    scaleMatrix.setScale(width / VIEWPORT, height / VIEWPORT);
    sourcePath.transform(scaleMatrix, clipPath);
    clipPath.setFillType(Path.FillType.INVERSE_WINDING);
  }

  @StringRes
  private static int pathFor(int shape) {
    switch (shape) {
      case SHAPE_CLOVER:
        return R.string.expressive_path_clover;
      case SHAPE_SUNNY:
        return R.string.expressive_path_sunny;
      case SHAPE_COOKIE:
      default:
        return R.string.expressive_path_cookie;
    }
  }
}
