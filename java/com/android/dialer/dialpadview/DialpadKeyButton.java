/*
 * Copyright (C) 2012 The Android Open Source Project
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
 * limitations under the License.
 */

package com.android.dialer.dialpadview;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;

import com.android.dialer.R;
import com.android.dialer.widget.ExpressiveAppearance;
import com.android.dialer.widget.MaterialShape;

/**
 * Custom class for dialpad buttons.
 *
 * <p>When touch exploration mode is enabled for accessibility, this class implements the
 * lift-to-type interaction model:
 *
 * <ul>
 * <li>Hovering over the button will cause it to gain accessibility focus
 * <li>Removing the hover pointer while inside the bounds of the button will perform a click action
 * <li>If long-click is supported, hovering over the button for a longer period of time will switch
 *     to the long-click action
 * <li>Moving the hover pointer outside of the bounds of the button will restore to the normal click
 *     action
 *     <ul>
 */
public class DialpadKeyButton extends FrameLayout {

  /** Accessibility manager instance used to check touch exploration state. */
  private AccessibilityManager accessibilityManager;

  /** Bounds used to filter HOVER_EXIT events. */
  private final RectF hoverBounds = new RectF();

  /** Alternate content description for long-hover state. */
  private CharSequence longHoverContentDesc;

  /** Backup of clickable property. Used for accessibility. */
  private boolean wasClickable;

  /** Backup of long-clickable property. Used for accessibility. */
  private boolean wasLongClickable;

  private OnPressedListener onPressedListener;

  private final ArgbEvaluator colorEvaluator = new ArgbEvaluator();
  private GradientDrawable keyShape;
  private RippleDrawable keyBackground;
  private ValueAnimator pressAnimator;
  private float pressProgress;
  private float restRadius;
  private float pressedRadius;
  private boolean squircle;
  private int restColor;
  private int pressedColor;

  public DialpadKeyButton(Context context, AttributeSet attrs) {
    super(context, attrs);
    initForAccessibility(context);
    initKeyBackground(context);
  }

  public DialpadKeyButton(Context context, AttributeSet attrs, int defStyle) {
    super(context, attrs, defStyle);
    initForAccessibility(context);
    initKeyBackground(context);
  }

  private void initKeyBackground(Context context) {
    float density = context.getResources().getDisplayMetrics().density;
    restColor =
        MaterialShape.fill(
            context.getColor(R.color.expressive_glass),
            context.getColor(R.color.expressive_background));
    pressedColor = context.getColor(R.color.expressive_primary_container);
    pressedRadius = 20 * density;
    squircle = ExpressiveAppearance.useSquircleKeys(context);
    MaterialShape shape = new MaterialShape();
    shape.setStroke(
        Math.max(1, Math.round(density)), context.getColor(R.color.expressive_glass_stroke));
    shape.apply(
        context.getResources(),
        context.getColor(R.color.expressive_glass),
        context.getColor(R.color.expressive_background));
    keyShape = shape;
    keyBackground =
        new RippleDrawable(
            ColorStateList.valueOf(context.getColor(R.color.expressive_glass_pressed)),
            keyShape,
            null);
    setBackground(keyBackground);
  }

  public void setRippleColor(ColorStateList color) {
    keyBackground.setColor(color);
  }

  private void animatePress(boolean pressed) {
    float target = pressed ? 1f : 0f;
    if (pressAnimator != null) {
      pressAnimator.cancel();
    }
    pressAnimator = ValueAnimator.ofFloat(pressProgress, target);
    pressAnimator.setDuration(pressed ? 120 : 420);
    pressAnimator.setInterpolator(
        pressed
            ? new PathInterpolator(0.2f, 0f, 0f, 1f)
            : new PathInterpolator(0.34f, 1.56f, 0.64f, 1f));
    pressAnimator.addUpdateListener(
        animation -> {
          pressProgress = (float) animation.getAnimatedValue();
          applyPressProgress();
        });
    pressAnimator.start();
  }

  private void applyPressProgress() {
    float progress = Math.max(0f, Math.min(1f, pressProgress));
    keyShape.setCornerRadius(Math.max(0f, restRadius + (pressedRadius - restRadius) * pressProgress));
    keyShape.setColor((int) colorEvaluator.evaluate(progress, restColor, pressedColor));
  }

  public void setOnPressedListener(OnPressedListener onPressedListener) {
    this.onPressedListener = onPressedListener;
  }

  private void initForAccessibility(Context context) {
    accessibilityManager =
        (AccessibilityManager) context.getSystemService(Context.ACCESSIBILITY_SERVICE);
  }

  public void setLongHoverContentDescription(CharSequence contentDescription) {
    longHoverContentDesc = contentDescription;
  }

  @Override
  public void setPressed(boolean pressed) {
    boolean changed = pressed != isPressed();
    super.setPressed(pressed);
    if (changed && keyShape != null) {
      animatePress(pressed);
    }
    if (onPressedListener != null) {
      onPressedListener.onPressed(this, pressed);
    }
  }

  @Override
  public void onSizeChanged(int w, int h, int oldw, int oldh) {
    super.onSizeChanged(w, h, oldw, oldh);

    hoverBounds.left = getPaddingLeft();
    hoverBounds.right = w - getPaddingRight();
    hoverBounds.top = getPaddingTop();
    hoverBounds.bottom = h - getPaddingBottom();

    float density = getResources().getDisplayMetrics().density;
    int insetY = Math.round(3 * density);
    int keyHeight = Math.max(0, h - insetY * 2);
    int keyWidth = (int) Math.min(w - 4 * density, keyHeight * 1.35f);
    int insetX = Math.max(0, (w - keyWidth) / 2);
    keyBackground.setLayerInset(0, insetX, insetY, insetX, insetY);
    if (squircle) {
      restRadius = 22 * density;
      pressedRadius = keyHeight / 2f;
    } else {
      restRadius = keyHeight / 2f;
      pressedRadius = 20 * density;
    }
    applyPressProgress();
  }

  @Override
  public boolean performAccessibilityAction(int action, Bundle arguments) {
    if (action == AccessibilityNodeInfo.ACTION_CLICK) {
      simulateClickForAccessibility();
      return true;
    }

    return super.performAccessibilityAction(action, arguments);
  }

  @Override
  public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
    super.onInitializeAccessibilityNodeInfo(info);
    // If the button has a long hover description, ask talkback to announce the action follow by
    // the description (for example "double tap and hold to call voicemail").
    if (!TextUtils.isEmpty(longHoverContentDesc)) {
      AccessibilityAction longClickAction =
          new AccessibilityAction(AccessibilityNodeInfo.ACTION_LONG_CLICK, longHoverContentDesc);
      info.addAction(longClickAction);
    }
  }

  @Override
  public boolean onHoverEvent(MotionEvent event) {
    // When touch exploration is turned on, lifting a finger while inside
    // the button's hover target bounds should perform a click action.
    if (accessibilityManager.isEnabled() && accessibilityManager.isTouchExplorationEnabled()) {
      switch (event.getActionMasked()) {
        case MotionEvent.ACTION_HOVER_ENTER:
          // Lift-to-type temporarily disables double-tap activation.
          wasClickable = isClickable();
          wasLongClickable = isLongClickable();
          setClickable(false);
          setLongClickable(false);
          break;
        case MotionEvent.ACTION_HOVER_EXIT:
          if (hoverBounds.contains(event.getX(), event.getY())) {
            simulateClickForAccessibility();
          }

          setClickable(wasClickable);
          setLongClickable(wasLongClickable);
          break;
        default: // No-op
          break;
      }
    }

    return super.onHoverEvent(event);
  }

  /**
   * When accessibility is on, simulate press and release to preserve the semantic meaning of
   * performClick(). Required for Braille support.
   */
  private void simulateClickForAccessibility() {
    // Checking the press state prevents double activation.
    if (isPressed()) {
      return;
    }

    setPressed(true);

    // Stay consistent with performClick() by sending the event after
    // setting the pressed state but before performing the action.
    sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_CLICKED);

    setPressed(false);
  }

  public interface OnPressedListener {

    void onPressed(View view, boolean pressed);
  }
}
