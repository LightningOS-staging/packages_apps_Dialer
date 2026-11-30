/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.incallui.answer.impl.answermethod;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.HapticFeedbackConstants;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.android.dialer.R;
import com.android.dialer.reminder.CallbackReminders;
import com.android.dialer.telecom.TelecomUtil;
import com.android.incallui.call.CallList;
import com.android.incallui.call.DialerCall;

public class GlassTrackMethod extends AnswerMethod {

  private static final String STATE_HINT_TEXT = "hintText";
  private static final String STATE_INCOMING_WILL_DISCONNECT = "incomingWillDisconnect";
  private static final float COMMIT_FRACTION = 0.7f;
  private static final int MODE_NONE = 0;
  private static final int MODE_ANSWER = 1;
  private static final int MODE_DECLINE = 2;
  private static final int REMIND_MINUTES = 30;

  private View track;
  private View fill;
  private View answerButton;
  private View declineButton;
  private View startChevrons;
  private View endChevrons;
  private TextView hintTextView;
  private GradientDrawable fillDrawable;
  @Nullable private ValueAnimator settleAnimator;
  private CharSequence hintText;
  private boolean incomingWillDisconnect;
  private boolean finished;
  private boolean tracking;
  private boolean armed;
  private int mode = MODE_NONE;
  private float downX;
  private float fraction;

  @Override
  public void onCreate(@Nullable Bundle bundle) {
    super.onCreate(bundle);
    if (bundle != null) {
      incomingWillDisconnect = bundle.getBoolean(STATE_INCOMING_WILL_DISCONNECT);
      hintText = bundle.getCharSequence(STATE_HINT_TEXT);
    }
  }

  @Override
  public void onSaveInstanceState(Bundle bundle) {
    super.onSaveInstanceState(bundle);
    bundle.putBoolean(STATE_INCOMING_WILL_DISCONNECT, incomingWillDisconnect);
    bundle.putCharSequence(STATE_HINT_TEXT, hintText);
  }

  @SuppressLint("ClickableViewAccessibility")
  @Nullable
  @Override
  public View onCreateView(
      LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle bundle) {
    View view = inflater.inflate(R.layout.glass_track_method, container, false);
    track = view.findViewById(R.id.answer_track);
    fill = view.findViewById(R.id.answer_track_fill);
    answerButton = view.findViewById(R.id.answer_track_answer);
    declineButton = view.findViewById(R.id.answer_track_decline);
    startChevrons = view.findViewById(R.id.answer_track_chevrons_start);
    endChevrons = view.findViewById(R.id.answer_track_chevrons_end);
    hintTextView = view.findViewById(R.id.answer_track_hint);

    fillDrawable = new GradientDrawable();
    fillDrawable.setCornerRadius(getResources().getDimension(R.dimen.expressive_pill_radius));
    fill.setBackground(fillDrawable);

    if (getParent().isVideoCall() || getParent().isVideoUpgradeRequest()) {
      ((ImageView) view.findViewById(R.id.answer_track_answer_icon))
          .setImageResource(R.drawable.quantum_ic_videocam_vd_white_24);
    }

    view.findViewById(R.id.answer_track_silence)
        .setOnClickListener(v -> TelecomUtil.silenceRinger(requireContext()));
    view.findViewById(R.id.answer_track_remind).setOnClickListener(v -> remindAndDecline());

    track.setOnTouchListener(this::onTrackTouch);
    updateHintText();
    return view;
  }

  @Override
  public void onDestroyView() {
    if (settleAnimator != null) {
      settleAnimator.cancel();
    }
    super.onDestroyView();
  }

  private boolean onTrackTouch(View view, MotionEvent event) {
    if (finished) {
      return true;
    }
    switch (event.getActionMasked()) {
      case MotionEvent.ACTION_DOWN:
        if (settleAnimator != null) {
          settleAnimator.cancel();
        }
        downX = event.getX();
        mode = downX < view.getWidth() / 2f ? MODE_DECLINE : MODE_ANSWER;
        tracking = false;
        armed = false;
        return true;
      case MotionEvent.ACTION_MOVE:
        float dx = event.getX() - downX;
        float travel = mode == MODE_ANSWER ? -dx : dx;
        if (!tracking && travel > ViewConfiguration.get(getContext()).getScaledTouchSlop()) {
          tracking = true;
          view.getParent().requestDisallowInterceptTouchEvent(true);
        }
        if (tracking) {
          float max = maxTravel(mode);
          setFraction(mode, max > 0 ? Math.max(0f, Math.min(1f, travel / max)) : 0f);
          boolean nowArmed = fraction >= COMMIT_FRACTION;
          if (nowArmed != armed) {
            armed = nowArmed;
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
          }
        }
        return true;
      case MotionEvent.ACTION_UP:
        if (tracking && fraction >= COMMIT_FRACTION) {
          finish(mode == MODE_ANSWER);
        } else {
          settle();
        }
        tracking = false;
        return true;
      case MotionEvent.ACTION_CANCEL:
        tracking = false;
        settle();
        return true;
      default:
        return false;
    }
  }

  private float maxTravel(int forMode) {
    float inner = track.getWidth() - track.getPaddingLeft() - track.getPaddingRight();
    View button = forMode == MODE_ANSWER ? answerButton : declineButton;
    return Math.max(0f, inner - button.getWidth());
  }

  private void setFraction(int forMode, float value) {
    fraction = value;
    boolean answering = forMode == MODE_ANSWER;
    float offset = value * maxTravel(forMode);
    View moving = answering ? answerButton : declineButton;
    View other = answering ? declineButton : answerButton;
    moving.setTranslationX(answering ? -offset : offset);
    moving.setScaleX(1f + value * 0.06f);
    moving.setScaleY(1f + value * 0.06f);
    other.setTranslationX(0f);
    other.setScaleX(1f - value * 0.15f);
    other.setScaleY(1f - value * 0.15f);
    other.setAlpha(1f - value * 0.8f);

    float inner = track.getWidth() - track.getPaddingLeft() - track.getPaddingRight();
    fillDrawable.setColor(requireContext().getColor(
        answering ? R.color.expressive_call_accent : R.color.expressive_hang_up));
    fill.setPivotX(answering ? fill.getWidth() : 0);
    fill.setScaleX(inner > 0 ? Math.min(1f, (offset + moving.getWidth()) / inner) : 1f);
    fill.setAlpha(value == 0f ? 0f : 0.2f + value * 0.35f);
    startChevrons.setAlpha(1f - value);
    endChevrons.setAlpha(1f - value);
    getParent().onAnswerProgressUpdate(answering ? value : -value);
  }

  private void settle() {
    final int settleMode = mode;
    settleAnimator = ValueAnimator.ofFloat(fraction, 0f);
    settleAnimator.setDuration(380);
    settleAnimator.setInterpolator(new PathInterpolator(0.34f, 1.36f, 0.64f, 1f));
    settleAnimator.addUpdateListener(
        a -> setFraction(settleMode, Math.max(0f, (float) a.getAnimatedValue())));
    settleAnimator.start();
    armed = false;
    getParent().resetAnswerProgress();
  }

  private void finish(boolean answer) {
    finished = true;
    if (answer) {
      getParent().answerFromMethod();
    } else {
      getParent().rejectFromMethod();
    }
  }

  private void remindAndDecline() {
    if (finished) {
      return;
    }
    DialerCall call = CallList.getInstance().getIncomingCall();
    if (call != null && !TextUtils.isEmpty(call.getNumber())) {
      CallbackReminders.schedule(requireContext(), call.getNumber(), "",
          CallbackReminders.timeInMinutes(REMIND_MINUTES));
    }
    finish(false);
  }

  @Override
  public void setHintText(@Nullable CharSequence hintText) {
    this.hintText = hintText;
    updateHintText();
  }

  @Override
  public void setShowIncomingWillDisconnect(boolean incomingWillDisconnect) {
    this.incomingWillDisconnect = incomingWillDisconnect;
    updateHintText();
  }

  private void updateHintText() {
    if (hintTextView == null) {
      return;
    }
    if (!TextUtils.isEmpty(hintText)) {
      hintTextView.setText(hintText);
      hintTextView.animate().alpha(1f).start();
    } else if (incomingWillDisconnect) {
      hintTextView.setText(R.string.call_incoming_will_disconnect);
      hintTextView.animate().alpha(1f).start();
    } else {
      hintTextView.animate().alpha(0f).start();
    }
  }
}
