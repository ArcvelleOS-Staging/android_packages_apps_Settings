/*
 * Copyright (C) 2019 The LineageOS Project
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

package com.android.settings.notification.app;

import android.content.Context;
import android.provider.Settings;

import androidx.preference.Preference;

import com.android.server.notification.Flags;
import com.android.settings.R;
import com.android.settings.RestrictedListPreference;
import com.android.settings.core.PreferenceControllerMixin;
import com.android.settings.notification.NotificationBackend;

public class SoundTimeoutPreferenceController extends NotificationPreferenceController
        implements PreferenceControllerMixin, Preference.OnPreferenceChangeListener {

    private static final String TAG = "SoundTimeoutPreferenceController";
    private static final String KEY_SOUND_TIMEOUT = "sound_timeout";

    public SoundTimeoutPreferenceController(Context context,
            NotificationBackend backend) {
        super(context, backend);
    }

    @Override
    public String getPreferenceKey() {
        return KEY_SOUND_TIMEOUT;
    }

    @Override
    public boolean isAvailable() {
        if (!super.isAvailable()) {
            return false;
        }
        if (mAppRow == null) {
            return false;
        }
        return true;
    }

    @Override
    boolean isIncludedInFilter() {
        return false;
    }

    @Override
    public void updateState(Preference preference) {
        if (mAppRow != null) {
            if (preference.getParent() != null) {
                preference.getParent().setVisible(true);
            }
            RestrictedListPreference pref = (RestrictedListPreference) preference;
            pref.setDisabledByAdmin(mAdmin);
            final String value = Long.toString(mAppRow.soundTimeout);
            pref.setValue(value);
            updateSummary(pref, value);
        }
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        if (mAppRow == null || mAdmin != null || !(newValue instanceof String value)) {
            return false;
        }
        RestrictedListPreference pref = (RestrictedListPreference) preference;
        if (pref.findIndexOfValue(value) < 0) {
            return false;
        }
        final long timeout = Long.parseLong(value);
        if (!mBackend.setNotificationSoundTimeout(mAppRow.pkg, mAppRow.uid, timeout)) {
            return false;
        }
        mAppRow.soundTimeout = timeout;
        updateSummary(pref, value);
        return true;
    }

    private boolean isNotificationCooldownEnabled() {
        if (!Flags.politeNotifications()) {
            return false;
        }
        if (Settings.System.getInt(mContext.getContentResolver(),
                Settings.System.NOTIFICATION_COOLDOWN_ENABLED, 1) == 0) {
            return false;
        }
        return Settings.System.getIntForUser(mContext.getContentResolver(),
                Settings.System.NOTIFICATION_COOLDOWN_ENABLED, 1, mAppRow.userId) != 0;
    }

    private void updateSummary(RestrictedListPreference pref, String value) {
        final boolean cooldownEnabled = isNotificationCooldownEnabled();
        if (mAppRow.soundTimeout == 0L) {
            pref.setSummary(mContext.getString(cooldownEnabled
                    ? R.string.app_notification_sound_timeout_value_none_cooldown
                    : R.string.app_notification_sound_timeout_value_none));
            return;
        }
        final int index = pref.findIndexOfValue(value);
        final CharSequence[] entries = pref.getEntries();
        if (index >= 0 && entries != null && index < entries.length) {
            pref.setSummary(mContext.getString(cooldownEnabled
                    ? R.string.app_notification_sound_timeout_summary_cooldown_override
                    : R.string.app_notification_sound_timeout_summary_template,
                    entries[index]));
        } else {
            pref.setSummary("%s");
        }
    }
}
