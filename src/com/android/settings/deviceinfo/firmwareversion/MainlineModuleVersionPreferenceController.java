/*
 * Copyright (C) 2019 The Android Open Source Project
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

package com.android.settings.deviceinfo.firmwareversion;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.PackageInfo;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.util.Log;

import androidx.annotation.VisibleForTesting;
import androidx.preference.Preference;

import com.android.settings.R;
import com.android.settings.core.BasePreferenceController;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.TimeZone;

// LINT.IfChange
public class MainlineModuleVersionPreferenceController extends BasePreferenceController {

    @VisibleForTesting
    static final String MODULE_UPDATE_ACTION = "android.settings.MODULE_UPDATE_SETTINGS";
    @VisibleForTesting
    static final String MODULE_UPDATE_ACTION_V2 = "android.settings.MODULE_UPDATE_VERSIONS";

    private static final String TAG = "MainlineModuleControl";
    private static final List<String> VERSION_NAME_DATE_PATTERNS = Arrays.asList("yyyy-MM-dd",
            "yyyy-MM");

    public MainlineModuleVersionPreferenceController(Context context, String key) {
        super(context, key);
    }

    @Override
    public int getAvailabilityStatus() {
        return getModuleVersion(mContext) != null || getUpdateIntent(mContext) != null
                ? AVAILABLE : UNSUPPORTED_ON_DEVICE;
    }

    // Package replacement can temporarily remove the provider. Retry on the next bind.
    static String getModuleVersion(Context context) {
        final String provider = context.getString(
                com.android.internal.R.string.config_defaultModuleMetadataProvider);
        if (TextUtils.isEmpty(provider)) {
            return null;
        }
        try {
            final PackageInfo info = context.getPackageManager().getPackageInfo(provider, 0);
            final String version = info == null ? null : info.versionName;
            if (TextUtils.isEmpty(version) || "unknown".equalsIgnoreCase(version)
                    || version.matches("[0-9]+")) {
                return null;
            }
            return version;
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    static boolean hasGoogleMetadata(Context context) {
        return "com.google.android.modulemetadata".equals(context.getString(
                com.android.internal.R.string.config_defaultModuleMetadataProvider))
                && getModuleVersion(context) != null;
    }

    static Intent getUpdateIntent(Context context) {
        final String target = context.getString(R.string.config_mainline_module_update_package);
        if (TextUtils.isEmpty(target)) {
            return null;
        }
        final PackageManager pm = context.getPackageManager();
        for (String action : Arrays.asList(MODULE_UPDATE_ACTION_V2, MODULE_UPDATE_ACTION)) {
            final Intent intent = new Intent(action).setPackage(target);
            if (pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) != null) {
                return intent;
            }
        }
        return null;
    }

    @Override
    public void updateState(Preference preference) {
        super.updateState(preference);
        final Intent intent = getUpdateIntent(mContext);
        preference.setIntent(intent);
        preference.setSelectable(intent != null);
        preference.setVisible(intent != null || hasGoogleMetadata(mContext));
        preference.setTitle(intent != null ? R.string.module_version
                : R.string.play_module_metadata_title);
    }

    @Override
    public CharSequence getSummary() {
        return getModuleSummary(mContext, Locale.getDefault());
    }

    static CharSequence getModuleSummary(Context context, Locale locale) {
        final String version = getModuleVersion(context);
        if (version == null) {
            return null;
        }

        final Optional<Date> parsedDate = parseDateFromVersionName(version);
        if (!parsedDate.isPresent()) {
            Log.w(TAG, "Cannot parse the Mainline module version as a date.");
            return version;
        }

        String format = DateFormat.getBestDateTimePattern(locale, "dMMMMyyyy");
        return DateFormat.format(format, parsedDate.get());
    }

    private static Optional<Date> parseDateFromVersionName(String text) {
        for (String pattern : VERSION_NAME_DATE_PATTERNS) {
            try {
                final SimpleDateFormat simpleDateFormat =
                        new SimpleDateFormat(pattern, Locale.ROOT);
                simpleDateFormat.setTimeZone(TimeZone.getDefault());
                return Optional.of(simpleDateFormat.parse(text));
            } catch (ParseException e) {
                // ignore and try next pattern
            }
        }
        return Optional.empty();
    }
}
// LINT.ThenChange(MainlineModuleVersionPreference.kt)
