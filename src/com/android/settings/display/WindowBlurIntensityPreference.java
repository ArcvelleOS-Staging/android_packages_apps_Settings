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

import android.content.Context;
import android.util.AttributeSet;
import android.view.CrossWindowBlurListeners;

import com.android.settings.R;

import java.util.function.Consumer;

import co.aospa.framework.preference.CustomGlobalSeekBarPreference;

/** Keeps the chosen intensity when window blur is temporarily unavailable. */
public class WindowBlurIntensityPreference extends CustomGlobalSeekBarPreference {
    private final Consumer<Boolean> mBlurListener = this::updateAvailability;

    public WindowBlurIntensityPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        updateAvailability(false);
    }

    @Override
    public void onAttached() {
        super.onAttached();
        if (CrossWindowBlurListeners.CROSS_WINDOW_BLUR_SUPPORTED) {
            CrossWindowBlurListeners.getInstance().addListener(
                    getContext().getMainExecutor(), mBlurListener);
        }
    }

    @Override
    public void onDetached() {
        if (CrossWindowBlurListeners.CROSS_WINDOW_BLUR_SUPPORTED) {
            CrossWindowBlurListeners.getInstance().removeListener(mBlurListener);
        }
        super.onDetached();
    }

    private void updateAvailability(boolean enabled) {
        setEnabled(enabled);
        setSummary(enabled ? R.string.window_blur_intensity_summary
                : R.string.window_blur_intensity_unavailable);
    }
}
