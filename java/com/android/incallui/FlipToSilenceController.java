/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.incallui;

import android.content.Context;
import android.content.SharedPreferences;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.SystemClock;

import androidx.annotation.Nullable;

import com.android.dialer.telecom.TelecomUtil;
import com.android.incallui.call.CallList;
import com.android.incallui.call.DialerCall;

public final class FlipToSilenceController implements CallList.Listener, SensorEventListener {

  public static final String KEY_FLIP_TO_SILENCE = "flip_to_silence";

  private static final float FACE_UP_Z = 6f;
  private static final float FACE_DOWN_Z = -8f;
  private static final long FACE_DOWN_HOLD_MS = 500;

  private static FlipToSilenceController instance;

  @Nullable private Context context;
  @Nullable private SensorManager sensorManager;
  @Nullable private Sensor accelerometer;
  private boolean listening;
  private boolean faceUpSeen;
  private long faceDownSince;

  public static FlipToSilenceController getInstance() {
    if (instance == null) {
      instance = new FlipToSilenceController();
    }
    return instance;
  }

  private FlipToSilenceController() {}

  public void setUp(Context context) {
    if (this.context != null) {
      return;
    }
    this.context = context.getApplicationContext();
    sensorManager = this.context.getSystemService(SensorManager.class);
    accelerometer =
        sensorManager == null ? null : sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
    CallList.getInstance().addListener(this);
  }

  public void tearDown() {
    stopListening();
    CallList.getInstance().removeListener(this);
    context = null;
  }

  private void update(CallList callList) {
    if (callList.getIncomingCall() != null && isEnabled()) {
      startListening();
    } else {
      stopListening();
    }
  }

  private boolean isEnabled() {
    if (context == null || accelerometer == null) {
      return false;
    }
    SharedPreferences prefs = context.createDeviceProtectedStorageContext()
        .getSharedPreferences(context.getPackageName() + "_preferences", Context.MODE_PRIVATE);
    return prefs.getBoolean(KEY_FLIP_TO_SILENCE, false);
  }

  private void startListening() {
    if (listening || sensorManager == null) {
      return;
    }
    faceUpSeen = false;
    faceDownSince = 0;
    listening = sensorManager.registerListener(
        this, accelerometer, SensorManager.SENSOR_DELAY_UI);
  }

  private void stopListening() {
    if (listening && sensorManager != null) {
      sensorManager.unregisterListener(this);
    }
    listening = false;
  }

  @Override
  public void onSensorChanged(SensorEvent event) {
    float z = event.values[2];
    if (z > FACE_UP_Z) {
      faceUpSeen = true;
      faceDownSince = 0;
      return;
    }
    if (!faceUpSeen || z > FACE_DOWN_Z) {
      faceDownSince = 0;
      return;
    }
    long now = SystemClock.elapsedRealtime();
    if (faceDownSince == 0) {
      faceDownSince = now;
    } else if (now - faceDownSince >= FACE_DOWN_HOLD_MS && context != null) {
      TelecomUtil.silenceRinger(context);
      stopListening();
    }
  }

  @Override
  public void onAccuracyChanged(Sensor sensor, int accuracy) {}

  @Override
  public void onIncomingCall(DialerCall call) {
    update(CallList.getInstance());
  }

  @Override
  public void onCallListChange(CallList callList) {
    update(callList);
  }

  @Override
  public void onDisconnect(DialerCall call) {
    update(CallList.getInstance());
  }

  @Override
  public void onUpgradeToVideo(DialerCall call) {}

  @Override
  public void onSessionModificationStateChange(DialerCall call) {}

  @Override
  public void onWiFiToLteHandover(DialerCall call) {}

  @Override
  public void onHandoverToWifiFailed(DialerCall call) {}

  @Override
  public void onInternationalCallOnWifi(DialerCall call) {}
}
