/*
 * Copyright (C) 2026 The Android Open Source Project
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

package com.android.settings.notification;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.Preference;

import com.android.settings.R;
import com.android.settingslib.PixelNowPlaying;
import com.android.settings.core.BasePreferenceController;

public class NowPlayingPreferenceController extends BasePreferenceController {

    public NowPlayingPreferenceController(@NonNull Context context, @NonNull String key) {
        super(context, key);
    }

    @Override
    public int getAvailabilityStatus() {
        return getPixelNowPlayingLaunchIntent() != null ? AVAILABLE : UNSUPPORTED_ON_DEVICE;
    }

    @Override
    @NonNull
    public CharSequence getSummary() {
        return mContext.getText(R.string.now_playing_main_switch_title);
    }

    @Override
    public boolean handlePreferenceTreeClick(Preference preference) {
        if (!TextUtils.equals(preference.getKey(), getPreferenceKey())) {
            return super.handlePreferenceTreeClick(preference);
        }
        final Intent launchIntent = getPixelNowPlayingLaunchIntent();
        if (launchIntent != null) {
            try {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                mContext.startActivity(launchIntent);
                return true;
            } catch (ActivityNotFoundException | SecurityException e) {
                // The companion can be disabled with the dashboard still open.
            }
        }
        preference.setVisible(false);
        return true;
    }

    @Nullable
    private Intent getPixelNowPlayingLaunchIntent() {
        return PixelNowPlaying.launchIntent(mContext);
    }
}
