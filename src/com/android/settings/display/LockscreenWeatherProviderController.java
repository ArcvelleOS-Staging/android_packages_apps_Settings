/*
 * Copyright (C) 2026 The Android Open Source Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.settings.display;

import android.content.Context;
import android.provider.Settings;

import androidx.preference.ListPreference;
import androidx.preference.Preference;

import com.android.internal.util.lunaris.SmartspaceWeather;
import com.android.settings.R;
import com.android.settings.core.BasePreferenceController;

public class LockscreenWeatherProviderController extends BasePreferenceController {
    private final boolean mSetup;

    public LockscreenWeatherProviderController(Context context, String key) {
        super(context, key);
        mSetup = !SmartspaceWeather.LOCK_SETTING.equals(key);
    }

    @Override
    public int getAvailabilityStatus() {
        SmartspaceWeather sources = new SmartspaceWeather(mContext);
        return (sources.omni || (!mSetup && sources.google)) ? AVAILABLE : UNSUPPORTED_ON_DEVICE;
    }

    @Override
    public void updateState(Preference preference) {
        if (mSetup) return;
        ListPreference list = (ListPreference) preference;
        SmartspaceWeather sources = new SmartspaceWeather(mContext);
        list.setEntries(new CharSequence[] {mContext.getText(R.string.lock_screen_weather_google),
                mContext.getText(R.string.lock_screen_weather_omni)});
        list.setEntryValues(new String[] {SmartspaceWeather.GOOGLE, SmartspaceWeather.OMNI});
        list.setValue(sources.resolve(Settings.Secure.getString(mContext.getContentResolver(),
                SmartspaceWeather.LOCK_SETTING)));
        list.setEnabled(sources.google && sources.omni);
        if (sources.google && sources.omni) {
            list.setSummary(list.getEntry());
        } else {
            list.setSummary(sources.google ? R.string.lock_screen_weather_google_only
                    : R.string.lock_screen_weather_omni_only);
        }
        list.setOnPreferenceChangeListener((p, value) -> {
            String choice = (String) value;
            if (!new SmartspaceWeather(mContext).resolve(choice).equals(choice)) return false;
            if (!Settings.Secure.putString(mContext.getContentResolver(),
                    SmartspaceWeather.LOCK_SETTING, choice)) return false;
            list.setSummary(list.getEntries()[list.findIndexOfValue(choice)]);
            return true;
        });
    }
}
