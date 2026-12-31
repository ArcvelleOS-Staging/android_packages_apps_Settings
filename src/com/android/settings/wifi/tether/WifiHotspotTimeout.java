/*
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

import android.net.wifi.SoftApConfiguration;
import android.net.wifi.WifiManager;
import android.util.Log;

import androidx.annotation.Nullable;

/** Shared timeout handling for both hotspot preference implementations. */
final class WifiHotspotTimeout {
    private static final String TAG = "WifiHotspotTimeout";
    // The platform default (-1) is enabled. Only the Settings entry 0 means never.
    private static final long NEVER = 0L;

    private WifiHotspotTimeout() {}

    @Nullable
    private static SoftApConfiguration current(@Nullable WifiManager manager) {
        try {
            return manager == null ? null : manager.getSoftApConfiguration();
        } catch (SecurityException e) {
            Log.w(TAG, "Cannot read hotspot configuration", e);
            return null;
        }
    }

    @Nullable
    static Long read(@Nullable WifiManager manager) {
        SoftApConfiguration config = current(manager);
        if (config == null) return null;
        return config.isAutoShutdownEnabled() ? config.getShutdownTimeoutMillis() : NEVER;
    }

    static void apply(SoftApConfiguration.Builder builder, long timeout) {
        builder.setAutoShutdownEnabled(timeout != NEVER);
        if (timeout != NEVER) builder.setShutdownTimeoutMillis(timeout);
    }

    static boolean save(@Nullable WifiManager manager, long timeout, boolean updateSecondary) {
        if (manager == null || timeout < SoftApConfiguration.DEFAULT_TIMEOUT) return false;
        SoftApConfiguration config = current(manager);
        if (config == null) return false;
        try {
            SoftApConfiguration.Builder builder = new SoftApConfiguration.Builder(config);
            apply(builder, timeout);
            if (updateSecondary) {
                builder.setBridgedModeOpportunisticShutdownEnabled(timeout != NEVER);
            }
            return manager.setSoftApConfiguration(builder.build());
        } catch (IllegalArgumentException | SecurityException e) {
            Log.w(TAG, "Hotspot timeout rejected", e);
            return false;
        }
    }
}
