/*
 * Copyright (C) 2017 The Android Open Source Project
 * Copyright (C) 2022 Project Kaleidoscope
 * Copyright (C) 2022 FlamingoOS Project
 * Copyright (C) 2024 crDroid Android Project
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

package com.android.settings.wifi.tether;

import android.content.Context;
import android.net.wifi.SoftApConfiguration;
import android.net.wifi.WifiManager;

import androidx.annotation.VisibleForTesting;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.android.settings.R;
import com.android.settings.core.BasePreferenceController;
import com.android.settings.overlay.FeatureFactory;
import com.android.settings.wifi.repository.WifiHotspotRepository;

public class WifiTetherAutoOffPreferenceController extends BasePreferenceController implements
        Preference.OnPreferenceChangeListener {

    private final WifiManager mWifiManager;
    @VisibleForTesting
    boolean mNeedShutdownSecondarySap;

    private ListPreference mPreference;

    public WifiTetherAutoOffPreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
        WifiHotspotRepository wifiHotspotRepository = FeatureFactory.getFeatureFactory()
                .getWifiFeatureProvider().getWifiHotspotRepository();
        if (wifiHotspotRepository.isSpeedFeatureAvailable() && wifiHotspotRepository.isDualBand()) {
            mNeedShutdownSecondarySap = true;
        }
        mWifiManager = context.getSystemService(WifiManager.class);
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
    }

    @Override
    public void displayPreference(PreferenceScreen screen) {
        super.displayPreference(screen);
        mPreference = screen.findPreference(getPreferenceKey());
        updateDisplay();
    }

    @Override
    public void updateState(Preference preference) {
        if (preference instanceof ListPreference list) {
            mPreference = list;
            updateDisplay();
        }
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        final long timeout;
        try {
            if (!(newValue instanceof String value)
                    || !(preference instanceof ListPreference list)
                    || list.findIndexOfValue(value) < 0) {
                return false;
            }
            timeout = Long.parseLong(value);
        } catch (NumberFormatException e) {
            return false;
        }
        if (!WifiHotspotTimeout.save(mWifiManager, timeout, mNeedShutdownSecondarySap)) {
            return false;
        }
        updateDisplay(timeout);
        return true;
    }

    public void updateConfig(SoftApConfiguration.Builder builder) {
        if (builder == null) return;
        Long timeout = WifiHotspotTimeout.read(mWifiManager);
        if (timeout != null) WifiHotspotTimeout.apply(builder, timeout);
    }

    public void updateDisplay() {
        Long timeout = WifiHotspotTimeout.read(mWifiManager);
        if (timeout != null) updateDisplay(timeout);
    }

    private void updateDisplay(long timeout) {
        if (mPreference != null) {
            mPreference.setValue(String.valueOf(timeout));
            final int index = mPreference.findIndexOfValue(String.valueOf(timeout));
            if (index >= 0) {
                mPreference.setSummary(mPreference.getEntries()[index]);
            } else {
                mPreference.setSummary(mContext.getResources().getString(
                    R.string.wifi_hotspot_auto_off_summary));
            }
        }
    }
}
