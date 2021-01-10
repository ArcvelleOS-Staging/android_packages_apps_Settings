/*
 * Copyright (C) 2026 The ArcvelleOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.gestures;

import android.content.Context;
import android.hardware.display.AmbientDisplayConfiguration;
import android.provider.Settings;

import com.android.settings.R;
import com.android.settings.core.TogglePreferenceController;

public class DoubleTapAmbientPreferenceController extends TogglePreferenceController {
    public DoubleTapAmbientPreferenceController(Context context, String key) {
        super(context, key);
    }

    @Override
    public int getAvailabilityStatus() {
        AmbientDisplayConfiguration ambient = new AmbientDisplayConfiguration(mContext);
        if (mContext.getResources().getInteger(
                com.android.internal.R.integer.config_doubleTapKeyCode) <= 0
                || ambient.doubleTapSensorAvailable() || !ambient.pulseOnNotificationAvailable()) {
            return UNSUPPORTED_ON_DEVICE;
        }
        int action = Settings.System.getInt(mContext.getContentResolver(),
                Settings.System.GESTURE_DOUBLE_TAP, mContext.getResources().getInteger(
                        com.android.internal.R.integer.config_doubleTapDefault));
        return action == 1 && Settings.System.getInt(mContext.getContentResolver(),
                Settings.System.GESTURES_ENABLED, 1) != 0
                ? AVAILABLE : DISABLED_DEPENDENT_SETTING;
    }

    @Override
    public boolean isChecked() {
        return Settings.System.getInt(mContext.getContentResolver(),
                Settings.System.DOZE_TRIGGER_DOUBLETAP, 0) == 1;
    }

    @Override
    public boolean setChecked(boolean checked) {
        return Settings.System.putInt(mContext.getContentResolver(),
                Settings.System.DOZE_TRIGGER_DOUBLETAP, checked ? 1 : 0);
    }

    @Override
    public int getSliceHighlightMenuRes() {
        return R.string.menu_key_system;
    }
}
