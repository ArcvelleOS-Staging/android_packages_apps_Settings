/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.display;

import android.app.settings.SettingsEnums;
import android.content.ContentResolver;
import android.content.Context;
import android.os.Bundle;
import android.provider.Settings;

import androidx.preference.ListPreference;
import androidx.preference.Preference;

import co.aospa.framework.preference.SecureSettingSwitchPreference;

import com.android.settings.R;
import com.android.settings.dashboard.DashboardFragment;
import com.android.settings.search.BaseSearchIndexProvider;
import com.android.settingslib.core.AbstractPreferenceController;
import com.android.settingslib.search.SearchIndexable;

import java.util.List;

@SearchIndexable(forTarget = SearchIndexable.ALL & ~SearchIndexable.ARC)
public class StatusBarSettings extends DashboardFragment
        implements Preference.OnPreferenceChangeListener {

    private static final String TAG = "StatusBarSettings";
    private static final int UNITS_KILOBYTES = 2;

    private ListPreference mNetTrafficMode;
    private ListPreference mNetTrafficLocation;
    private SecureSettingSwitchPreference mNetTrafficAutohide;
    private ListPreference mNetTrafficUnits;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        mNetTrafficMode = findPreference(Settings.Secure.NETWORK_TRAFFIC_MODE);
        mNetTrafficLocation = findPreference(Settings.Secure.NETWORK_TRAFFIC_LOCATION);
        mNetTrafficAutohide = findPreference(Settings.Secure.NETWORK_TRAFFIC_AUTOHIDE);
        mNetTrafficUnits = findPreference(Settings.Secure.NETWORK_TRAFFIC_UNITS);

        if (mNetTrafficMode != null) {
            mNetTrafficMode.setOnPreferenceChangeListener(this);
        }
        if (mNetTrafficLocation != null) {
            mNetTrafficLocation.setOnPreferenceChangeListener(this);
        }
        if (mNetTrafficUnits != null) {
            mNetTrafficUnits.setOnPreferenceChangeListener(this);
        }

        syncNetworkTrafficPreferences();
    }

    @Override
    public void onResume() {
        super.onResume();
        syncNetworkTrafficPreferences();
    }

    private void syncNetworkTrafficPreferences() {
        final ContentResolver resolver = getContentResolver();
        final int mode = Settings.Secure.getInt(resolver,
                Settings.Secure.NETWORK_TRAFFIC_MODE, 0);
        if (mNetTrafficMode != null) {
            mNetTrafficMode.setValue(String.valueOf(mode));
        }
        if (mNetTrafficLocation != null) {
            final int location = Settings.Secure.getInt(resolver,
                    Settings.Secure.NETWORK_TRAFFIC_LOCATION, 0);
            mNetTrafficLocation.setValue(String.valueOf(location));
        }
        if (mNetTrafficUnits != null) {
            final int units = Settings.Secure.getInt(resolver,
                    Settings.Secure.NETWORK_TRAFFIC_UNITS, UNITS_KILOBYTES);
            mNetTrafficUnits.setValue(String.valueOf(units));
        }
        updateNetworkTrafficEnabledStates(mode);
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        final ContentResolver resolver = getContentResolver();
        if (preference == mNetTrafficMode) {
            final int mode = Integer.parseInt((String) newValue);
            Settings.Secure.putInt(resolver, Settings.Secure.NETWORK_TRAFFIC_MODE, mode);
            updateNetworkTrafficEnabledStates(mode);
            return true;
        } else if (preference == mNetTrafficLocation) {
            final int location = Integer.parseInt((String) newValue);
            Settings.Secure.putInt(resolver, Settings.Secure.NETWORK_TRAFFIC_LOCATION, location);
            return true;
        } else if (preference == mNetTrafficUnits) {
            final int units = Integer.parseInt((String) newValue);
            Settings.Secure.putInt(resolver, Settings.Secure.NETWORK_TRAFFIC_UNITS, units);
            return true;
        }
        return false;
    }

    private void updateNetworkTrafficEnabledStates(int mode) {
        final boolean enabled = mode != 0;
        if (mNetTrafficLocation != null) {
            mNetTrafficLocation.setEnabled(enabled);
        }
        if (mNetTrafficAutohide != null) {
            mNetTrafficAutohide.setEnabled(enabled);
        }
        if (mNetTrafficUnits != null) {
            mNetTrafficUnits.setEnabled(enabled);
        }
    }

    @Override
    public int getMetricsCategory() {
        return SettingsEnums.DISPLAY;
    }

    @Override
    protected String getLogTag() {
        return TAG;
    }

    @Override
    protected int getPreferenceScreenResId() {
        return R.xml.status_bar_settings;
    }

    @Override
    protected List<AbstractPreferenceController> createPreferenceControllers(Context context) {
        return buildPreferenceControllers(context);
    }

    private static List<AbstractPreferenceController> buildPreferenceControllers(Context context) {
        return List.of(new ShowOperatorNamePreferenceController(context));
    }

    public static final BaseSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider(R.xml.status_bar_settings) {
                @Override
                public List<AbstractPreferenceController> createPreferenceControllers(
                        Context context) {
                    return buildPreferenceControllers(context);
                }
            };
}
