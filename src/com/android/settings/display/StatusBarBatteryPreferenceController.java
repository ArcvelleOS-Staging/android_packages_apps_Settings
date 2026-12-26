/*
 * SPDX-FileCopyrightText: 2026 ArcvelleOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.display;

import static android.provider.Settings.System.SHOW_BATTERY_ICON;
import static android.provider.Settings.System.SHOW_BATTERY_PERCENT;

import android.annotation.Nullable;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.ArraySet;

import androidx.preference.ListPreference;
import androidx.preference.Preference;

import com.android.settings.core.BasePreferenceController;

import java.util.Arrays;

public class StatusBarBatteryPreferenceController extends BasePreferenceController
        implements Preference.OnPreferenceChangeListener {

    private static final String ICON_BLACKLIST = "icon_blacklist";
    private static final String PERCENT_ONLY = "percent_only";
    private static final String PERCENT = "percent";
    private static final String DEFAULT = "default";
    private static final String DISABLED = "disabled";

    private final String mBatterySlot;

    public StatusBarBatteryPreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
        mBatterySlot = context.getString(com.android.internal.R.string.status_bar_battery);
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
    }

    @Override
    public void updateState(Preference preference) {
        super.updateState(preference);
        if (!(preference instanceof ListPreference listPreference)) {
            return;
        }
        final ContentResolver resolver = mContext.getContentResolver();
        final ArraySet<String> hideList = getIconHideList(resolver);
        listPreference.setEnabled(hideList != null);
        if (hideList == null) {
            return;
        }
        final boolean defaultPercent = mContext.getResources().getBoolean(
                com.android.internal.R.bool.config_defaultBatteryPercentageSetting);
        final boolean hasPercent = Settings.System.getInt(
                resolver, SHOW_BATTERY_PERCENT, defaultPercent ? 1 : 0) != 0;
        final boolean hasIcon = Settings.System.getInt(resolver, SHOW_BATTERY_ICON, 1) != 0;

        final String value;
        if (hideList.contains(mBatterySlot)) {
            value = DISABLED;
        } else if (hasPercent) {
            value = hasIcon ? PERCENT : PERCENT_ONLY;
        } else {
            value = DEFAULT;
        }
        listPreference.setValue(value);
        listPreference.setSummary(listPreference.getEntry());
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        final String value = String.valueOf(newValue);
        final ContentResolver resolver = mContext.getContentResolver();
        final boolean showPercent = PERCENT.equals(value) || PERCENT_ONLY.equals(value);
        final boolean showIcon = !PERCENT_ONLY.equals(value);

        final ArraySet<String> hideList = getIconHideList(resolver);
        if (hideList == null) {
            return false;
        }
        final boolean changed = DISABLED.equals(value)
                ? hideList.add(mBatterySlot) : hideList.remove(mBatterySlot);
        if (changed && !Settings.Secure.putString(
                resolver, ICON_BLACKLIST, TextUtils.join(",", hideList))) {
            return false;
        }
        Settings.System.putInt(resolver, SHOW_BATTERY_PERCENT, showPercent ? 1 : 0);
        Settings.System.putInt(resolver, SHOW_BATTERY_ICON, showIcon ? 1 : 0);

        if (preference instanceof ListPreference listPreference) {
            final int index = listPreference.findIndexOfValue(value);
            if (index >= 0) {
                listPreference.setSummary(listPreference.getEntries()[index]);
            }
        }
        return true;
    }

    @Nullable
    private ArraySet<String> getIconHideList(ContentResolver resolver) {
        final String raw = Settings.Secure.getString(resolver, ICON_BLACKLIST);
        if (raw != null) {
            return new ArraySet<>(Arrays.asList(TextUtils.split(raw, ",")));
        }

        // Match SystemUI's device defaults until the user explicitly edits the list.
        final ComponentName service = ComponentName.unflattenFromString(
                mContext.getString(com.android.internal.R.string.config_systemUIServiceComponent));
        if (service == null) {
            return null;
        }
        final String pkg = service.getPackageName();
        try {
            final Resources res = mContext.getPackageManager().getResourcesForApplication(pkg);
            final int id = res.getIdentifier("config_statusBarIconsToExclude", "array", pkg);
            if (id != 0) {
                return new ArraySet<>(Arrays.asList(res.getStringArray(id)));
            }
        } catch (PackageManager.NameNotFoundException | Resources.NotFoundException e) {
            // Never replace an unavailable SystemUI configuration with an empty list.
        }
        return null;
    }
}
