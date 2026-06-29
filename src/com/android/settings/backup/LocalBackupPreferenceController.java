// SPDX-License-Identifier: Apache-2.0
package com.android.settings.backup;

import android.content.Context;

import com.android.settings.core.BasePreferenceController;

public final class LocalBackupPreferenceController extends BasePreferenceController {
    public LocalBackupPreferenceController(Context context, String key) {
        super(context, key);
    }

    @Override
    public int getAvailabilityStatus() {
        return BackupSettingsHelper.localBackup(mContext) == null
                ? UNSUPPORTED_ON_DEVICE : AVAILABLE;
    }
}
