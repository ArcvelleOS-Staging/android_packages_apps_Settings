/*
 * Copyright (C) 2026 VoltageOS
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

package com.android.settings.fuelgauge;

import android.content.ContentResolver;
import android.content.Context;
import android.provider.Settings;

import androidx.preference.ListPreference;
import androidx.preference.Preference;

import com.android.settings.core.BasePreferenceController;

public class BatteryInfoNotificationPreferenceController extends BasePreferenceController
        implements Preference.OnPreferenceChangeListener {

    private static final String SHOW_DETAILS = "battery_info_notification_details";

    public BatteryInfoNotificationPreferenceController(Context context, String key) {
        super(context, key);
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
    }

    @Override
    public void updateState(Preference preference) {
        final ListPreference list = (ListPreference) preference;
        final ContentResolver resolver = mContext.getContentResolver();
        final boolean enabled = Settings.System.getInt(
                resolver, Settings.System.BATTERY_INFO_NOTIFICATION, 0) == 1;
        final boolean detailed = Settings.Secure.getInt(resolver, SHOW_DETAILS, 0) == 1;
        list.setValue(enabled ? (detailed ? "detailed" : "compact") : "off");
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object value) {
        final ContentResolver resolver = mContext.getContentResolver();
        final String master = Settings.System.BATTERY_INFO_NOTIFICATION;
        if ("off".equals(value)) return Settings.System.putInt(resolver, master, 0);
        if (!"compact".equals(value) && !"detailed".equals(value)) return false;

        // Keep both legacy settings. Publish the style before enabling notifications.
        final int previous = Settings.Secure.getInt(resolver, SHOW_DETAILS, 0);
        final int style = "detailed".equals(value) ? 1 : 0;
        if (style != previous && !Settings.Secure.putInt(resolver, SHOW_DETAILS, style)) {
            return false;
        }
        if (Settings.System.getInt(resolver, master, 0) == 1
                || Settings.System.putInt(resolver, master, 1)) {
            return true;
        }
        if (style != previous) Settings.Secure.putInt(resolver, SHOW_DETAILS, previous);
        return false;
    }
}
