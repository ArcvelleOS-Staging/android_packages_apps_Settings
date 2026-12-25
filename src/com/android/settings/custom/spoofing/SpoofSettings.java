/*
 * SPDX-FileCopyrightText: 2026 kenway214
 * SPDX-License-Identifier: Apache-2.0
 */


package com.android.settings.custom.spoofing;

import android.app.ActivityManager;
import android.app.settings.SettingsEnums;
import android.content.Context;
import android.os.Bundle;
import android.provider.SearchIndexableResource;

import androidx.preference.Preference;

import com.android.settings.R;
import com.android.settings.dashboard.DashboardFragment;
import com.android.settings.search.BaseSearchIndexProvider;
import com.android.settingslib.search.SearchIndexable;

import java.util.Arrays;
import java.util.List;

@SearchIndexable
public class SpoofSettings extends DashboardFragment {
    private static final String TAG = "SpoofSettings";

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Preference photos = findPreference("spoof_pif_photos");
        if (photos != null) {
            photos.setOnPreferenceChangeListener((preference, newValue) -> {
                ActivityManager am = requireContext().getSystemService(ActivityManager.class);
                for (String pkg : Arrays.asList("com.google.android.apps.photos", "com.android.vending")) {
                    try {
                        am.forceStopPackage(pkg);
                    } catch (SecurityException e) {
                        android.util.Log.w(TAG, "Unable to refresh " + pkg, e);
                    }
                }
                return true;
            });
        }
    }

    @Override
    public int getMetricsCategory() {
        return SettingsEnums.SETTINGS_SYSTEM_CATEGORY;
    }

    @Override
    protected String getLogTag() {
        return TAG;
    }

    @Override
    protected int getPreferenceScreenResId() {
        return R.xml.spoofing_settings;
    }

    public static final BaseSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider() {
                @Override
                public List<SearchIndexableResource> getXmlResourcesToIndex(
                        Context context, boolean enabled) {
                    final SearchIndexableResource sir = new SearchIndexableResource(context);
                    sir.xmlResId = R.xml.spoofing_settings;
                    return Arrays.asList(sir);
                }
            };
}
