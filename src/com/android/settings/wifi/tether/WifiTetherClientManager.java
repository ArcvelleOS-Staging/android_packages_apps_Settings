/*
 * Copyright (C) 2022 Project Kaleidoscope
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

package com.android.settings.wifi.tether;

import android.annotation.NonNull;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.settings.SettingsEnums;
import android.content.Context;
import android.net.MacAddress;
import android.net.TetheringManager;
import android.net.TetheredClient;
import android.net.wifi.SoftApCapability;
import android.net.wifi.SoftApConfiguration;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.widget.Toast;

import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;

import com.android.settings.R;
import com.android.settings.SettingsPreferenceFragment;
import com.android.settingslib.widget.FooterPreference;
import com.android.settingslib.widget.SliderPreference;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public class WifiTetherClientManager extends SettingsPreferenceFragment implements
        Preference.OnPreferenceChangeListener, Preference.OnPreferenceClickListener,
        WifiManager.SoftApCallback, TetheringManager.TetheringEventCallback {

    private static final String TAG = "WifiTetherClientManager";

    private static final String PREF_KEY_CLIENT_LIMIT = "client_limit";
    private static final String PREF_KEY_BLOCKED_CLIENT_LIST = "blocked_client_list";
    private static final String PREF_KEY_CONNECTED_CLIENT_LIST = "connected_client_list";
    private static final String PREF_KEY_FOOTER = "footer";

    private WifiManager mWifiManager;
    private TetheringManager mTetheringManager;

    private SliderPreference mClientLimitPref;
    private PreferenceCategory mConnectedClientsPref;
    private PreferenceCategory mBlockedClientsPref;
    private FooterPreference mFooterPref;

    private boolean mStarted;
    private boolean mSupportForceDisconnect;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        mWifiManager = getSystemService(WifiManager.class);
        mTetheringManager = getSystemService(TetheringManager.class);

        addPreferencesFromResource(R.xml.hotspot_client_manager);

        getActivity().setTitle(R.string.wifi_hotspot_client_manager_title);

        mClientLimitPref = findPreference(PREF_KEY_CLIENT_LIMIT);
        mConnectedClientsPref = findPreference(PREF_KEY_CONNECTED_CLIENT_LIST);
        mBlockedClientsPref = findPreference(PREF_KEY_BLOCKED_CLIENT_LIST);
        mFooterPref = findPreference(PREF_KEY_FOOTER);

        mClientLimitPref.setOnPreferenceChangeListener(this);
        mClientLimitPref.setHapticFeedbackMode(SliderPreference.HAPTIC_FEEDBACK_MODE_ON_ENDS);

        mClientLimitPref.setVisible(false);
    }

    @Override
    public void onCapabilityChanged(@NonNull SoftApCapability softApCapability) {
        if (!mStarted) return;
        mSupportForceDisconnect =
                softApCapability.areFeaturesSupported(
                    SoftApCapability.SOFTAP_FEATURE_CLIENT_FORCE_DISCONNECT);
        final int maxSupportedClients = softApCapability.getMaxSupportedClients();
        // The slider needs a range with at least two values.
        final boolean canSetClientLimit =
                mSupportForceDisconnect && maxSupportedClients > mClientLimitPref.getMin();
        if (canSetClientLimit) {
            mClientLimitPref.setMax(maxSupportedClients);
            final SoftApConfiguration softApConfiguration = mWifiManager.getSoftApConfiguration();
            final int maxNumberOfClients = softApConfiguration.getMaxNumberOfClients();
            mClientLimitPref.setValue(maxNumberOfClients == 0
                    ? maxSupportedClients : maxNumberOfClients);
            updateClientLimitSummary(mClientLimitPref.getValue());
        }
        mClientLimitPref.setVisible(canSetClientLimit);
        for (int i = 0; i < mConnectedClientsPref.getPreferenceCount(); i++) {
            mConnectedClientsPref.getPreference(i).setSelectable(mSupportForceDisconnect);
        }
        updatePreferenceVisible();
    }

    private void updatePreferenceVisible() {
        if (mBlockedClientsPref == null || mConnectedClientsPref == null || mFooterPref == null) {
            return;
        }
        boolean hasConnectedClient = mConnectedClientsPref.getPreferenceCount() > 0;
        boolean hasBlockedClient = mSupportForceDisconnect
                && mBlockedClientsPref.getPreferenceCount() > 0;
        mBlockedClientsPref.setVisible(hasBlockedClient);
        mConnectedClientsPref.setVisible(hasConnectedClient);
        mFooterPref.setVisible(!hasBlockedClient && !hasConnectedClient);
    }

    private void updateBlockedClients() {
        final SoftApConfiguration softApConfiguration = mWifiManager.getSoftApConfiguration();
        final List<MacAddress> blockedClientList = softApConfiguration.getBlockedClientList();
        mBlockedClientsPref.removeAll();
        for (MacAddress mac : blockedClientList) {
            BlockedClientPreference preference = new BlockedClientPreference(getActivity(), mac);
            preference.setOnPreferenceClickListener(this);
            mBlockedClientsPref.addPreference(preference);
        }
        updatePreferenceVisible();
    }

    @Override
    public void onClientsChanged(Collection<TetheredClient> clients) {
        if (!mStarted) return;
        mConnectedClientsPref.removeAll();
        for (TetheredClient client : clients) {
            if (client.getTetheringType() != TetheringManager.TETHERING_WIFI) {
                continue;
            }
            ConnectedClientPreference preference =
                new ConnectedClientPreference(getActivity(), client);
            preference.setOnPreferenceClickListener(this);
            preference.setSelectable(mSupportForceDisconnect);
            mConnectedClientsPref.addPreference(preference);
        }
        updatePreferenceVisible();
    }

    @Override
    public boolean onPreferenceClick(Preference preference) {
        if (mSupportForceDisconnect) {
            if (preference instanceof ConnectedClientPreference) {
                showBlockClientDialog(
                    ((ConnectedClientPreference)preference).getMacAddress(),
                    preference.getTitle());
                return true;
            } else if (preference instanceof BlockedClientPreference) {
                showUnblockClientDialog(((BlockedClientPreference)preference).getMacAddress());
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        if (!mStarted || preference != mClientLimitPref || !mClientLimitPref.isVisible()
                || !(newValue instanceof Integer value)) {
            return false;
        }
        if (value < mClientLimitPref.getMin() || value > mClientLimitPref.getMax()) {
            return false;
        }
        final SoftApConfiguration softApConfiguration = mWifiManager.getSoftApConfiguration();
        if (!applyConfig(new SoftApConfiguration.Builder(softApConfiguration)
                .setMaxNumberOfClients(value))) {
            return false;
        }
        updateClientLimitSummary(value);
        return true;
    }

    private void updateClientLimitSummary(int value) {
        final String summary = getResources().getQuantityString(
                R.plurals.wifi_hotspot_client_limit_summary, value, value);
        mClientLimitPref.setSummary(summary);
        mClientLimitPref.setSliderStateDescription(summary);
    }

    private boolean applyConfig(SoftApConfiguration.Builder builder) {
        try {
            if (mWifiManager.setSoftApConfiguration(builder.build())) return true;
        } catch (IllegalArgumentException | SecurityException e) {
            Log.w(TAG, "Hotspot configuration rejected", e);
        }
        Toast.makeText(requireContext(), R.string.hotspot_configuration_failed,
                Toast.LENGTH_SHORT).show();
        return false;
    }

    private void blockClient(MacAddress mac, boolean block) {
        if (!mStarted || !mSupportForceDisconnect) return;
        final SoftApConfiguration config = mWifiManager.getSoftApConfiguration();
        final List<MacAddress> blocked = new ArrayList<>(config.getBlockedClientList());
        // A device cannot appear in both lists. Leave managed allowlists alone.
        if (config.isClientControlByUserEnabled() || config.getAllowedClientList().contains(mac)) {
            Toast.makeText(requireContext(), R.string.hotspot_configuration_failed,
                    Toast.LENGTH_SHORT).show();
            return;
        }
        if (blocked.contains(mac) != block) {
            if (block) {
                blocked.add(mac);
            } else {
                blocked.remove(mac);
            }
            if (!applyConfig(new SoftApConfiguration.Builder(config)
                    .setBlockedClientList(blocked))) return;
        }
        updateBlockedClients();
    }

    private void showBlockClientDialog(MacAddress mac, CharSequence deviceName) {
        final Activity activity = getActivity();
        new AlertDialog.Builder(activity)
            .setTitle(R.string.wifi_hotspot_block_client_dialog_title)
            .setMessage(activity.getString(
                R.string.wifi_hotspot_block_client_dialog_text, deviceName))
            .setPositiveButton(android.R.string.ok,
                (dialog, which) -> {
                    blockClient(mac, true);
                })
            .setNegativeButton(android.R.string.cancel, null)
            .create().show();
    }

    private void showUnblockClientDialog(MacAddress mac) {
        final Activity activity = getActivity();
        new AlertDialog.Builder(activity)
            .setTitle(R.string.wifi_hotspot_unblock_client_dialog_title)
            .setMessage(activity.getString(
                R.string.wifi_hotspot_unblock_client_dialog_text, mac.toString()))
            .setPositiveButton(android.R.string.ok,
                (dialog, which) -> {
                    blockClient(mac, false);
                })
            .setNegativeButton(android.R.string.cancel, null)
            .create().show();
    }

    @Override
    public void onStart() {
        super.onStart();
        mStarted = true;
        updateBlockedClients();
        mWifiManager.registerSoftApCallback(getActivity().getMainExecutor(), this);
        mTetheringManager.registerTetheringEventCallback(getActivity().getMainExecutor(), this);
    }

    @Override
    public void onStop() {
        mStarted = false;
        mTetheringManager.unregisterTetheringEventCallback(this);
        mWifiManager.unregisterSoftApCallback(this);
        super.onStop();
    }

    @Override
    public int getMetricsCategory() {
        return SettingsEnums.WIFI_TETHER_SETTINGS;
    }

    private class ConnectedClientPreference extends Preference {
        private MacAddress mMacAddress;

        public ConnectedClientPreference(Context context, TetheredClient client) {
            super(context);
            mMacAddress = client.getMacAddress();

            String hostName = null;
            String macAddress = client.getMacAddress().toString();

            String ip = null;
            for (TetheredClient.AddressInfo info : client.getAddresses()) {
                if (TextUtils.isEmpty(hostName)) hostName = info.getHostname();
                final java.net.InetAddress address = info.getAddress().getAddress();
                if (ip == null || address instanceof java.net.Inet4Address) {
                    ip = address.getHostAddress();
                }
            }

            setKey("connected:" + macAddress);
            if (TextUtils.isEmpty(hostName)) {
                setTitle(macAddress);
                setSummary(ip);
            } else {
                setTitle(android.text.BidiFormatter.getInstance().unicodeWrap(hostName));
                setSummary(ip == null ? macAddress : macAddress + " · " + ip);
            }
        }

        public MacAddress getMacAddress() {
            return mMacAddress;
        }
    }

    private class BlockedClientPreference extends Preference {
        private MacAddress mMacAddress;

        public BlockedClientPreference(Context context, MacAddress mac) {
            super(context);
            mMacAddress = mac;
            setKey("blocked:" + mac);
            setTitle(mac.toString());
        }

        public MacAddress getMacAddress() {
            return mMacAddress;
        }
    }
}
