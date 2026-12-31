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

package com.android.settings.fuelgauge.batteryusage;

import static com.google.common.truth.Truth.assertThat;

import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.os.BatteryManager;
import android.os.Looper;
import android.widget.LinearLayout;
import android.util.TypedValue;
import android.widget.TextView;

import com.android.settings.R;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.GraphicsMode;

/** Checks that the Battery monitor header shows the whole battery level. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public final class BatteryMonitorHeaderTest {

    private LinearLayout mTiles;
    private TextView mState;
    private TextView mLevel;

    @Test
    public void level_defaultFontSize_isNotClipped() {
        showHeader();

        assertLevelIsFullyVisible();
    }

    @Test
    public void level_largestFontSize_isNotClipped() {
        RuntimeEnvironment.setFontScale(2f);
        showHeader();

        assertLevelIsFullyVisible();
    }

    @Test
    public void header_rightToLeft_allTextStartsOnTheRight() {
        RuntimeEnvironment.setQualifiers("+ar-ldrtl");
        showHeader();

        assertLevelIsFullyVisible();
        assertThat(mState.getLayout().getLineRight(0)).isEqualTo((float) mState.getWidth());
        assertThat(mLevel.getLayout().getLineRight(0)).isEqualTo((float) mLevel.getWidth());
    }

    @Test
    public void narrowPane_stacksReadings() {
        RuntimeEnvironment.setQualifiers("+w320dp");
        RuntimeEnvironment.setFontScale(2f);
        showHeader();
        assertThat(mTiles.getOrientation()).isEqualTo(LinearLayout.VERTICAL);
        assertThat(mTiles.getChildAt(0).getWidth()).isGreaterThan(0);
        assertThat(mTiles.getChildAt(1).getTop()).isAtLeast(mTiles.getChildAt(0).getBottom());
    }

    @Test
    public void regularPane_keepsReadingsSideBySide() {
        RuntimeEnvironment.setQualifiers("+w360dp");
        showHeader();
        assertThat(mTiles.getOrientation()).isEqualTo(LinearLayout.HORIZONTAL);
        assertThat(mTiles.getChildAt(0).getWidth()).isGreaterThan(0);
        assertThat(mTiles.getChildAt(1).getWidth()).isGreaterThan(0);
        assertThat(mTiles.getChildAt(0).getTop()).isEqualTo(mTiles.getChildAt(1).getTop());
    }

    @Test
    public void batteryReading_rejectsInvalidScaleAndUnavailableCurrent() {
        assertThat(DetailedBatteryStats.readPercent(3, 4)).isEqualTo(75);
        assertThat(DetailedBatteryStats.readPercent(0, 100)).isEqualTo(0);
        assertThat(DetailedBatteryStats.readPercent(1, 0)).isEqualTo(-1);
        assertThat(DetailedBatteryStats.readPercent(101, 100)).isEqualTo(-1);
        assertThat(DetailedBatteryStats.batteryWatts(Long.MIN_VALUE, 4000)).isNaN();
        assertThat(DetailedBatteryStats.batteryWatts(500000, 0)).isNaN();
        assertThat(DetailedBatteryStats.batteryWatts(-500000, 4000)).isEqualTo(2d);
    }

    @Test
    public void pluggedDoesNotAlwaysMeanCharging() {
        assertThat(DetailedBatteryStats.statusLabel(BatteryManager.BATTERY_STATUS_NOT_CHARGING, 1))
                .isEqualTo(R.string.monitor_paused);
        assertThat(DetailedBatteryStats.statusLabel(BatteryManager.BATTERY_STATUS_DISCHARGING, 1))
                .isEqualTo(R.string.monitor_connected_drain);
        assertThat(DetailedBatteryStats.statusLabel(BatteryManager.BATTERY_STATUS_FULL, 0))
                .isEqualTo(R.string.monitor_discharging);
    }

    /** Lays the header out empty, then fills it in, as DetailedBatteryStats does. */
    private void showHeader() {
        final Activity activity = Robolectric.setupActivity(Activity.class);
        activity.setContentView(R.layout.battery_monitor_header);
        shadowOf(Looper.getMainLooper()).idle();

        mTiles = activity.findViewById(R.id.monitor_tiles);
        mState = activity.findViewById(R.id.monitor_state);
        mLevel = activity.findViewById(R.id.monitor_level);
        mState.setText(R.string.monitor_discharging);
        mLevel.setText("100%");
        shadowOf(Looper.getMainLooper()).idle();
    }

    private void assertLevelIsFullyVisible() {
        assertThat(mLevel.getHeight()).isAtLeast(mLevel.getLayout().getHeight());
        assertThat(mLevel.getTextSize()).isWithin(1f).of(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP, 40, mLevel.getResources().getDisplayMetrics()));
        assertThat(mLevel.getLineCount()).isEqualTo(1);
    }
}
