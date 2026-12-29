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

import android.app.backup.IBackupManager;
import android.content.Context;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.os.UserHandle;
import android.util.Log;

import com.android.settings.R;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Helper class for {@link TransportActivity} that interacts with {@link IBackupManager}.
 */
public class TransportHelper {
    private static final String TAG = "TransportHelper";
    private static final String GOOGLE = "com.google.android.gms/.backup.BackupTransportService";
    private static final String GOOGLE_FULL =
            "com.google.android.gms/com.google.android.gms.backup.BackupTransportService";

    private static final String GOOGLE_RESTORE =
            "com.google.android.apps.restore/.transport.BackupTransportService";
    private static final String GOOGLE_RESTORE_FULL =
            "com.google.android.apps.restore/com.google.android.apps.restore.transport.BackupTransportService";

    private static boolean isGoogleBackup(String name) {
        return GOOGLE.equals(name) || GOOGLE_FULL.equals(name)
                || GOOGLE_RESTORE.equals(name) || GOOGLE_RESTORE_FULL.equals(name);
    }

    private final IBackupManager mBackupManager;
    private final String[] mIgnored;

    public TransportHelper(Context context) {
        this(IBackupManager.Stub.asInterface(ServiceManager.getService(Context.BACKUP_SERVICE)),
                context.getResources().getStringArray(R.array.config_ignored_backup_transports));
    }

    TransportHelper(IBackupManager manager, String[] ignored) {
        mBackupManager = manager;
        mIgnored = ignored;
    }

    public boolean isCurrentProviderAvailable() {
        return getAvailableNames().contains(getCurrentTransport());
    }

    private Set<String> getAvailableNames() {
        Set<String> names = new LinkedHashSet<>();
        if (mBackupManager == null) return names;
        try {
            String[] registered = mBackupManager.listAllTransports();
            if (registered != null) {
                for (String name : registered) {
                    if (isGoogleBackup(name)) {
                        names.add(name);
                    }
                }
                names.removeAll(Arrays.asList(mIgnored));
            }
        } catch (RemoteException | SecurityException e) {
            Log.w(TAG, "Cannot list backup providers", e);
        }
        return names;
    }

    List<Transport> getTransports() {
        List<Transport> transports = new ArrayList<>();
        Set<String> names = getAvailableNames();
        // Some GApps bundles register both the legacy and the new cloud service.
        // Display a single Google row, and prefer the active service if there is one.
        String current = getCurrentTransport();
        String cloud = names.contains(current) && isGoogleBackup(current) ? current : null;
        if (cloud == null) {
            for (String candidate : new String[] {GOOGLE, GOOGLE_FULL,
                    GOOGLE_RESTORE, GOOGLE_RESTORE_FULL}) {
                if (names.contains(candidate)) {
                    cloud = candidate;
                    break;
                }
            }
        }
        for (String name : names) {
            if (isGoogleBackup(name) && !name.equals(cloud)) continue;
            CharSequence label = getLabelFromBackupTransport(name);
            if (label != null && label.length() == 0) label = null;
            transports.add(new Transport(name, label, getSummaryFromBackupTransport(name)));
        }
        return transports;
    }

    String getCurrentTransport() {
        if (mBackupManager == null) return null;
        try {
            return mBackupManager.getCurrentTransport();
        } catch (RemoteException | SecurityException e) {
            Log.w(TAG, "Cannot read current backup provider", e);
            return null;
        }
    }

    boolean selectTransport(String name) {
        Set<String> names = getAvailableNames();
        if (!names.contains(name)) return false;
        try {
            if (!name.equals(mBackupManager.getCurrentTransport())) {
                // selectBackupTransport returns the old provider, which may be null.
                mBackupManager.selectBackupTransport(name);
            }
            return name.equals(mBackupManager.getCurrentTransport());
        } catch (RemoteException | SecurityException e) {
            Log.w(TAG, "Cannot change backup provider", e);
            return false;
        }
    }

    private CharSequence getLabelFromBackupTransport(String transport) {
        try {
            return mBackupManager.getDataManagementLabelForUser(
                    UserHandle.myUserId(), transport);
        } catch (RemoteException | SecurityException e) {
            Log.e(TAG, "Error getting data management label for " + transport, e);
        }
        return null;
    }

    private String getSummaryFromBackupTransport(String transport) {
        try {
            return mBackupManager.getDestinationString(transport);
        } catch (RemoteException | SecurityException e) {
            Log.e(TAG, "Error getting data management summary", e);
        }
        return null;
    }
}
