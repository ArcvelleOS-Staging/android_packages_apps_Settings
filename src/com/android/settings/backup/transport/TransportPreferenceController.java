/*
 * Copyright (C) 2020 The Calyx Institute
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
 * limitations under the License
 */

package com.android.settings.backup.transport;

import android.content.Context;
import android.widget.Toast;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;
import com.android.settings.R;
import com.android.settingslib.core.AbstractPreferenceController;
import com.android.settingslib.utils.ThreadUtils;
import com.android.settings.backup.BackupSettingsHelper;
import android.content.Intent;
import androidx.appcompat.app.AlertDialog;

public class TransportPreferenceController extends AbstractPreferenceController {

    interface OnTransportChangedListener {
        void onTransportChanged(String transportName);
    }

    private final OnTransportChangedListener listener;
    private final TransportHelper transportHelper;

    public TransportPreferenceController(Context context, OnTransportChangedListener listener) {
        super(context);
        this.listener = listener;
        transportHelper = new TransportHelper(context);
    }

    @Override
    public void displayPreference(PreferenceScreen screen) {
        screen.removeAll();
        Intent local = BackupSettingsHelper.localBackup(mContext);
        if (local != null) {
            Preference row = new Preference(mContext);
            row.setKey("local_backup");
            row.setPersistent(false);
            row.setTitle(R.string.local_backup_title);
            row.setSummary(R.string.local_backup_summary);
            row.setOnPreferenceClickListener(pref -> {
                Intent target = BackupSettingsHelper.localBackup(mContext);
                if (target != null) {
                    try {
                        mContext.startActivity(target);
                        return true;
                    } catch (android.content.ActivityNotFoundException | SecurityException ignored) {
                        // The package can be disabled while this screen is open.
                    }
                }
                Toast.makeText(mContext, R.string.backup_provider_unavailable,
                        Toast.LENGTH_SHORT).show();
                return true;
            });
            screen.addPreference(row);
        }
        if (local != null && new BackupSettingsHelper(mContext).isBackupServiceActive()) {
            for (Transport transport : transportHelper.getTransports()) {
                Preference row = new Preference(mContext);
                row.setKey(transport.name);
                row.setPersistent(false);
                row.setTitle(R.string.backup_provider_google);
                row.setSummary(R.string.cloud_backup_summary);
                row.setOnPreferenceClickListener(pref -> {
                    if (transport.name.equals(transportHelper.getCurrentTransport())) {
                        listener.onTransportChanged(transport.name);
                    } else {
                        new AlertDialog.Builder(mContext)
                                .setTitle(R.string.use_google_backup)
                                .setMessage(R.string.confirm_google_backup)
                                .setNegativeButton(android.R.string.cancel, null)
                                .setPositiveButton(R.string.backup_provider_google,
                                        (dialog, which) -> selectTransport(screen, transport.name))
                                .show();
                    }
                    return true;
                });
                screen.addPreference(row);
            }
        }
        if (screen.getPreferenceCount() == 0) {
            Preference empty = new Preference(mContext);
            empty.setTitle(R.string.backup_provider_unavailable);
            empty.setSelectable(false);
            screen.addPreference(empty);
        }
    }

    private void selectTransport(PreferenceScreen screen, String name) {
        if (!screen.isEnabled()) return;
        screen.setEnabled(false);
        ThreadUtils.postOnBackgroundThread(() -> {
            boolean selected = transportHelper.selectTransport(name);
            ThreadUtils.postOnMainThread(() -> {
                screen.setEnabled(true);
                if (selected) {
                    listener.onTransportChanged(name);
                } else {
                    displayPreference(screen);
                    Toast.makeText(mContext, R.string.backup_provider_change_failed,
                            Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    /**
     * Returns true if preference is available (should be displayed)
     */
    @Override
    public boolean isAvailable() {
        return true;
    }

    /**
     * Returns the key for this preference.
     */
    @Override
    public String getPreferenceKey() {
        return null;
    }
}
