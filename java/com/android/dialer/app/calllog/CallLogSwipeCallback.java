/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.dialer.app.calllog;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;

import com.android.dialer.R;
import com.android.dialer.util.DialerUtils;

final class CallLogSwipeCallback extends ItemTouchHelper.SimpleCallback {

  private final Context context;
  private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final RectF bounds = new RectF();
  private final Drawable callIcon;
  private final Drawable messageIcon;
  private final float radius;
  private final int iconMargin;
  private float lastDx;

  CallLogSwipeCallback(Context context) {
    super(0, ItemTouchHelper.START | ItemTouchHelper.END);
    this.context = context;
    callIcon = context.getDrawable(R.drawable.quantum_ic_call_vd_theme_24).mutate();
    callIcon.setTint(context.getColor(R.color.expressive_on_primary_container));
    messageIcon = context.getDrawable(R.drawable.quantum_ic_message_vd_theme_24).mutate();
    messageIcon.setTint(context.getColor(R.color.expressive_on_tertiary_container));
    radius = context.getResources().getDimension(R.dimen.expressive_row_outer_radius);
    iconMargin = (int) (24 * context.getResources().getDisplayMetrics().density);
  }

  @Override
  public int getSwipeDirs(
      @NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder) {
    if (viewHolder instanceof CallLogListItemViewHolder
        && ((CallLogListItemViewHolder) viewHolder).canSwipe()) {
      return super.getSwipeDirs(recyclerView, viewHolder);
    }
    return 0;
  }

  @Override
  public boolean onMove(
      @NonNull RecyclerView recyclerView,
      @NonNull RecyclerView.ViewHolder viewHolder,
      @NonNull RecyclerView.ViewHolder target) {
    return false;
  }

  @Override
  public float getSwipeThreshold(@NonNull RecyclerView.ViewHolder viewHolder) {
    return 0.35f;
  }

  @Override
  public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
    CallLogListItemViewHolder holder = (CallLogListItemViewHolder) viewHolder;
    boolean call = isCallSide(holder.itemView, lastDx);
    IntentProvider provider = call
        ? IntentProvider.getReturnCallIntentProvider(holder.number)
        : IntentProvider.getSendSmsIntentProvider(holder.number);
    DialerUtils.startActivityWithErrorToast(context, provider.getClickIntent(context));
    RecyclerView.Adapter<?> adapter = holder.getBindingAdapter();
    int position = holder.getBindingAdapterPosition();
    if (adapter != null && position != RecyclerView.NO_POSITION) {
      adapter.notifyItemChanged(position);
    }
  }

  @Override
  public void onSelectedChanged(RecyclerView.ViewHolder viewHolder, int actionState) {
    if (viewHolder instanceof CallLogListItemViewHolder) {
      getDefaultUIUtil().onSelected(((CallLogListItemViewHolder) viewHolder).getSwipeView());
    }
  }

  @Override
  public void clearView(
      @NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder) {
    getDefaultUIUtil().clearView(((CallLogListItemViewHolder) viewHolder).getSwipeView());
  }

  @Override
  public void onChildDraw(
      @NonNull Canvas canvas,
      @NonNull RecyclerView recyclerView,
      @NonNull RecyclerView.ViewHolder viewHolder,
      float dX,
      float dY,
      int actionState,
      boolean isCurrentlyActive) {
    View swipeView = ((CallLogListItemViewHolder) viewHolder).getSwipeView();
    if (isCurrentlyActive) {
      lastDx = dX;
    }
    if (dX != 0) {
      drawBackground(canvas, viewHolder.itemView, swipeView, dX);
    }
    getDefaultUIUtil().onDraw(
        canvas, recyclerView, swipeView, dX, dY, actionState, isCurrentlyActive);
  }

  private void drawBackground(Canvas canvas, View itemView, View swipeView, float dX) {
    float left = itemView.getLeft();
    float top = itemView.getTop() + itemView.getTranslationY();
    View view = swipeView;
    while (view != itemView && view != null) {
      left += view.getLeft();
      top += view.getTop();
      view = (View) view.getParent();
    }
    bounds.set(left, top, left + swipeView.getWidth(), top + swipeView.getHeight());
    boolean call = isCallSide(itemView, dX);
    paint.setColor(context.getColor(call
        ? R.color.expressive_primary_container
        : R.color.expressive_tertiary_container));
    canvas.drawRoundRect(bounds, radius, radius, paint);

    Drawable icon = call ? callIcon : messageIcon;
    int size = icon.getIntrinsicWidth();
    int iconTop = (int) (bounds.centerY() - size / 2f);
    int iconLeft = dX > 0
        ? (int) bounds.left + iconMargin
        : (int) bounds.right - iconMargin - size;
    icon.setBounds(iconLeft, iconTop, iconLeft + size, iconTop + size);
    float progress = Math.min(1f, Math.abs(dX) / (bounds.width() * 0.35f));
    icon.setAlpha((int) (255 * progress));
    icon.draw(canvas);
  }

  private static boolean isCallSide(View itemView, float dX) {
    boolean rtl = itemView.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
    return (dX > 0) != rtl;
  }
}
