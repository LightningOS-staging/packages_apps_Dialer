/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.dialer.app.settings;

import android.content.SharedPreferences;
import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.preference.PreferenceFragmentCompat;

import com.android.dialer.R;
import com.android.dialer.widget.ExpressiveAppearance;

public class AppearanceSettingsFragment extends PreferenceFragmentCompat
    implements SharedPreferences.OnSharedPreferenceChangeListener {

  @Override
  public void onCreatePreferences(@Nullable Bundle savedInstanceState, @Nullable String rootKey) {
    getPreferenceManager().setStorageDeviceProtected();
    addPreferencesFromResource(R.xml.appearance_settings);
  }

  @Override
  public void onResume() {
    super.onResume();
    getPreferenceManager().getSharedPreferences().registerOnSharedPreferenceChangeListener(this);
  }

  @Override
  public void onPause() {
    getPreferenceManager().getSharedPreferences().unregisterOnSharedPreferenceChangeListener(this);
    super.onPause();
  }

  @Override
  public void onSharedPreferenceChanged(SharedPreferences prefs, @Nullable String key) {
    if (ExpressiveAppearance.KEY_PURE_BLACK.equals(key)
        || ExpressiveAppearance.KEY_BACKDROP.equals(key)
        || ExpressiveAppearance.KEY_BACKDROP_MOTION.equals(key)
        || ExpressiveAppearance.KEY_KEY_SHAPE.equals(key)) {
      ExpressiveAppearance.bumpVersion(requireContext());
    }
  }
}
