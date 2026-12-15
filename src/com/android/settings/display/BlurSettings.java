/*
 * Copyright (C) 2026 Paranoid Android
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

package com.android.settings.display;

import android.app.settings.SettingsEnums;
import android.content.BroadcastReceiver;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.ContentObserver;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.CrossWindowBlurListeners;

import androidx.preference.SwitchPreferenceCompat;

import com.android.settings.R;
import com.android.settings.dashboard.DashboardFragment;
import com.android.settings.search.BaseSearchIndexProvider;
import com.android.settingslib.search.SearchIndexable;

import java.util.function.Consumer;

@SearchIndexable
public class BlurSettings extends DashboardFragment {
    private static final String REDUCE_BLUR = Settings.Global.DISABLE_WINDOW_BLURS;
    private static final boolean SUPPORTED = CrossWindowBlurListeners.CROSS_WINDOW_BLUR_SUPPORTED;

    private SwitchPreferenceCompat mReduceBlur;
    private WindowBlurIntensityPreference mIntensity;
    private boolean mStarted;

    private final Consumer<Boolean> mBlurListener = enabled -> refresh();
    private final ContentObserver mObserver = new ContentObserver(new Handler(Looper.getMainLooper())) {
        @Override
        public void onChange(boolean selfChange) {
            refresh();
        }
    };

    // Battery Saver can change while Reduce blur already has window blur disabled.
    private final BroadcastReceiver mPowerReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refresh();
        }
    };

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mReduceBlur = findPreference("reduce_window_blur");
        mIntensity = findPreference("window_blur_intensity");
        mReduceBlur.setOnPreferenceChangeListener((preference, value) -> {
            boolean reduce = (boolean) value;
            if (!mStarted || !preference.isEnabled() || !Settings.Global.putInt(
                    requireContext().getContentResolver(), REDUCE_BLUR, reduce ? 1 : 0)) {
                return false;
            }
            // Block input immediately, but wait for WindowManager before enabling it again.
            if (reduce) {
                mIntensity.setEnabled(false);
            }
            return true;
        });
        mIntensity.setOnPreferenceChangeListener((preference, value) ->
                mStarted && preference.isEnabled());
    }

    @Override
    public void onStart() {
        super.onStart();
        mStarted = true;
        Context context = requireContext();
        ContentResolver resolver = context.getContentResolver();
        resolver.registerContentObserver(Settings.Global.getUriFor(REDUCE_BLUR), false, mObserver);
        resolver.registerContentObserver(
                Settings.Global.getUriFor(mIntensity.getKey()), false, mObserver);
        context.registerReceiver(mPowerReceiver,
                new IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED));
        if (SUPPORTED) {
            CrossWindowBlurListeners.getInstance().addListener(
                    context.getMainExecutor(), mBlurListener);
        }
        refresh();
    }

    @Override
    public void onStop() {
        mStarted = false;
        if (SUPPORTED) {
            CrossWindowBlurListeners.getInstance().removeListener(mBlurListener);
        }
        Context context = requireContext();
        context.unregisterReceiver(mPowerReceiver);
        context.getContentResolver().unregisterContentObserver(mObserver);
        super.onStop();
    }

    private void refresh() {
        if (!mStarted) {
            return;
        }
        Context context = requireContext();
        boolean reduced = Settings.Global.getInt(context.getContentResolver(), REDUCE_BLUR, 0) != 0;
        boolean saver = context.getSystemService(PowerManager.class).isPowerSaveMode();
        mReduceBlur.setChecked(reduced);
        mReduceBlur.setEnabled(SUPPORTED && !saver);
        mReduceBlur.setSummary(saver ? R.string.blur_switch_disabled_summary
                : R.string.blur_switch_summary);

        boolean enabled = SUPPORTED && !reduced && !saver
                && CrossWindowBlurListeners.getInstance().isCrossWindowBlurEnabled();
        mIntensity.reload();
        mIntensity.setEnabled(enabled);
        mIntensity.setSummary(enabled ? null
                : context.getText(R.string.window_blur_intensity_unavailable));
    }

    @Override
    protected String getLogTag() {
        return "BlurSettings";
    }

    @Override
    public int getMetricsCategory() {
        return SettingsEnums.DISPLAY;
    }

    @Override
    protected int getPreferenceScreenResId() {
        return R.xml.blur_settings;
    }

    public static final BaseSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider(R.xml.blur_settings);
}
