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

import android.content.Context;
import android.util.AttributeSet;
import android.widget.LinearLayout;

/** Stacks the two live readings when the actual preference pane is narrow. */
public final class BatteryMonitorTiles extends LinearLayout {
    public BatteryMonitorTiles(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        // Each compact reading needs 120dp for its label and value, plus spacing.
        final float minWidth = 256 * getResources().getDisplayMetrics().density
                * Math.max(1f, getResources().getConfiguration().fontScale);
        final boolean stacked = MeasureSpec.getMode(widthSpec) == MeasureSpec.UNSPECIFIED
                || MeasureSpec.getSize(widthSpec) < minWidth;
        setOrientation(stacked ? VERTICAL : HORIZONTAL);
        for (int i = 0; i < getChildCount(); i++) {
            final LayoutParams params = (LayoutParams) getChildAt(i).getLayoutParams();
            params.width = stacked ? LayoutParams.MATCH_PARENT : 0;
            params.height = stacked ? LayoutParams.WRAP_CONTENT : LayoutParams.MATCH_PARENT;
            params.weight = stacked ? 0 : 1;
        }
        super.onMeasure(widthSpec, heightSpec);
    }
}
