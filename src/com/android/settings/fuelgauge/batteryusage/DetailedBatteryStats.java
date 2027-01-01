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

import android.content.BroadcastReceiver;
import android.content.SharedPreferences;
import android.app.AlertDialog;
import android.app.settings.SettingsEnums;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.AggregateBatteryConsumer;
import android.os.BatteryConsumer;
import android.os.BatteryStatsManager;
import android.os.BatterySummaryStats;
import android.os.BatteryUsageStats;
import android.os.SuspendStats;
import android.os.UidAlarmStats;
import android.os.UidWakelockStats;
import android.os.WakeupSourceStats;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.UserHandle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import android.content.Intent;
import android.content.IntentFilter;
import com.android.settingslib.widget.LayoutPreference;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.annotation.NonNull;
import androidx.annotation.WorkerThread;
import androidx.core.view.MenuProvider;
import androidx.lifecycle.Lifecycle;
import androidx.preference.Preference;
import androidx.preference.PreferenceGroup;

import com.android.settings.R;
import com.android.settings.core.SubSettingLauncher;
import com.android.settings.dashboard.DashboardFragment;
import com.android.settings.fuelgauge.BatteryUtils;
import com.android.settings.search.BaseSearchIndexProvider;
import com.android.settingslib.core.AbstractPreferenceController;
import com.android.settingslib.search.SearchIndexable;
import com.android.settingslib.utils.ThreadUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.text.DateFormat;
import java.util.Date;
import java.util.concurrent.atomic.AtomicBoolean;

/** Detailed since-last-charge battery, wakeup, and suspend stats. */
@SearchIndexable(forTarget = SearchIndexable.ALL & ~SearchIndexable.ARC)
public class DetailedBatteryStats extends DashboardFragment {
    private static final String ARG_DETAILS = "show_monitor_details";

    private static final String TAG = "DetailedBatteryStats";
    private static final int MENU_RESET_STATS = 1;
    private static final int MENU_REFRESH = 2;
    private static final String SESSION_PREFS = "detailed_battery_session";
    private static final String PREF_SCREEN_ON_MS       = "prev_screen_on_ms";
    private static final String PREF_SCREEN_ON_PCT      = "prev_screen_on_pct";
    private static final String PREF_SCREEN_ON_MAH      = "prev_screen_on_mah";
    private static final String PREF_SCREEN_OFF_MS      = "prev_screen_off_ms";
    private static final String PREF_SCREEN_OFF_PCT     = "prev_screen_off_pct";
    private static final String PREF_SCREEN_OFF_MAH     = "prev_screen_off_mah";
    private static final String PREF_DEEP_SLEEP_MS      = "prev_deep_sleep_ms";
    private static final String PREF_RESET_TIME         = "prev_reset_time_ms";

    private static final String KEY_SCREEN_ON_HEADER = "screen_on_header";
    private static final String KEY_SCREEN_OFF_HEADER = "screen_off_header";
    private static final String KEY_SCREEN_ON_DURATION = "screen_on_duration";
    private static final String KEY_SCREEN_ON_DRAIN = "screen_on_drain";
    private static final String KEY_SCREEN_ON_DRAIN_RATE = "screen_on_drain_rate";
    private static final String KEY_SCREEN_OFF_DURATION = "screen_off_duration";
    private static final String KEY_SCREEN_OFF_DRAIN = "screen_off_drain";
    private static final String KEY_SCREEN_OFF_DEEP_SLEEP = "screen_off_deep_sleep";
    private static final String KEY_SCREEN_OFF_AWAKE = "screen_off_awake";
    private static final String KEY_SCREEN_OFF_DRAIN_RATE = "screen_off_drain_rate";
    private static final String KEY_LEARNED_CAPACITY = "learned_capacity";
    private static final String KEY_ESTIMATED_CAPACITY = "estimated_capacity";
    private static final String KEY_TIME_ON_BATTERY = "time_on_battery";
    private static final String KEY_BATTERY_UPTIME = "battery_uptime";
    private static final String KEY_SUSPEND_ATTEMPTS = "suspend_attempts";
    private static final String KEY_SUSPEND_TIME = "suspend_time";
    private static final String KEY_SUSPEND_OVERHEAD = "suspend_overhead";
    private static final String KEY_SUSPEND_SLEEP_TIME = "suspend_sleep_time";

    private static final String KEY_COMPONENT_POWER_HEADER = "component_power_header";
    private static final String KEY_KERNEL_WAKEUP_HEADER = "kernel_wakeup_header";
    private static final String KEY_UID_WAKELOCK_HEADER = "uid_wakelock_header";
    private static final String KEY_UID_ALARM_HEADER = "uid_alarm_header";
    private static final String KEY_WAKEUP_REASON_HEADER = "wakeup_reason_header";
    private static final String KEY_RAW_STATS_HEADER = "raw_stats_header";
    private static final String KEY_SUSPEND_STATS_HEADER = "suspend_stats_header";

    private static final String KEY_PREV_SESSION_HEADER      = "prev_session_header";
    private static final String KEY_PREV_SESSION_TOTAL       = "prev_session_total";
    private static final String KEY_PREV_SESSION_SCREEN_ON   = "prev_session_screen_on";
    private static final String KEY_PREV_SESSION_SCREEN_OFF  = "prev_session_screen_off";
    private static final String KEY_PREV_SESSION_RECORDED_AT = "prev_session_recorded_at";

    private BatteryStatsManager mBatteryStatsManager;
    private PackageManager mPackageManager;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final AtomicBoolean mResetting = new AtomicBoolean();
    private volatile int mGeneration;
    private boolean mLoading;
    private int mReadingId;
    private final BroadcastReceiver mBatteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (isResumed()) requestReading(intent);
        }
    };
    private final Runnable mRefresh = () -> refreshStats();

    private final MenuProvider mMenuProvider = new MenuProvider() {
        @Override
        public void onCreateMenu(@NonNull android.view.Menu menu,
                @NonNull android.view.MenuInflater inflater) {
            menu.add(android.view.Menu.NONE, MENU_REFRESH,
                    android.view.Menu.NONE, R.string.monitor_refresh);
            if (UserHandle.myUserId() == UserHandle.USER_SYSTEM) {
                menu.add(android.view.Menu.NONE, MENU_RESET_STATS,
                        android.view.Menu.NONE, R.string.battery_stats_reset);
            }
        }

        @Override
        public boolean onMenuItemSelected(@NonNull android.view.MenuItem item) {
            if (item.getItemId() == MENU_REFRESH) {
                refreshStats();
                return true;
            }
            if (item.getItemId() != MENU_RESET_STATS) return false;
            new AlertDialog.Builder(requireContext())
                    .setTitle(R.string.battery_stats_reset)
                    .setMessage(R.string.battery_stats_reset_confirm)
                    .setPositiveButton(R.string.battery_stats_reset, (d, w) -> resetSession())
                    .setNegativeButton(android.R.string.cancel, null)
                    .show();
            return true;
        }
    };

    private void resetSession() {
        if (!isResumed() || !mResetting.compareAndSet(false, true)) return;
        final Context context = requireContext().getApplicationContext();
        cancelRefresh();
        ThreadUtils.postOnBackgroundThread(() -> {
            boolean saved = false;
            try {
                final BatterySummaryStats snapshot = mBatteryStatsManager.getBatterySummaryStats();
                if (snapshot != null) {
                    mBatteryStatsManager.resetStatistics();
                    saveCurrentSessionToPrefs(context, snapshot);
                    saved = true;
                }
            } catch (RuntimeException e) {
                Log.w(TAG, "Unable to reset statistics", e);
            }
            final boolean success = saved;
            mHandler.post(() -> {
                mResetting.set(false);
                if (!isResumed()) return;
                if (!success) {
                    Toast.makeText(context, R.string.monitor_reset_error, Toast.LENGTH_SHORT).show();
                }
                if (showingDetails()) loadPreviousSession();
                refreshStats();
            });
        });
    }

    @Override
    public void onAttach(Context context) {
        super.onAttach(context);
        mBatteryStatsManager = context.getSystemService(BatteryStatsManager.class);
        mPackageManager = context.getPackageManager();
    }

    @Override
    public void onViewCreated(@NonNull android.view.View view,
            @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        final Preference details = findPreference("monitor_insights");
        if (details != null) {
            details.setOnPreferenceClickListener(preference -> {
                final Bundle args = new Bundle();
                args.putBoolean(ARG_DETAILS, true);
                new SubSettingLauncher(requireContext())
                        .setDestination(DetailedBatteryStats.class.getName())
                        .setArguments(args)
                        .setTitleRes(R.string.monitor_details)
                        .setSourceMetricsCategory(getMetricsCategory())
                        .launch();
                return true;
            });
        }
        requireActivity().addMenuProvider(mMenuProvider, getViewLifecycleOwner(),
                Lifecycle.State.RESUMED);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (showingDetails()) {
            loadPreviousSession();
        } else {
            requireContext().registerReceiver(mBatteryReceiver,
                    new IntentFilter(Intent.ACTION_BATTERY_CHANGED), Context.RECEIVER_NOT_EXPORTED);
        }
        refreshStats();
    }

    @Override
    public void onPause() {
        if (!showingDetails()) requireContext().unregisterReceiver(mBatteryReceiver);
        ++mReadingId;
        cancelRefresh();
        super.onPause();
    }

    private void cancelRefresh() {
        mGeneration++;
        mHandler.removeCallbacks(mRefresh);
        mLoading = false;
    }

    @Override
    public int getMetricsCategory() {
        return SettingsEnums.FUELGAUGE_BATTERY_HISTORY_DETAIL;
    }

    @Override
    protected String getLogTag() {
        return TAG;
    }

    private boolean showingDetails() {
        final Bundle args = getArguments();
        return args != null && args.getBoolean(ARG_DETAILS, false);
    }

    @Override
    protected int getPreferenceScreenResId() {
        return showingDetails() ? R.xml.battery_monitor_details : R.xml.detailed_battery_stats;
    }

    @Override
    protected List<AbstractPreferenceController> createPreferenceControllers(Context context) {
        return new ArrayList<>();
    }

    private void refreshStats() {
        if (!isResumed() || mLoading || mResetting.get()) return;
        mHandler.removeCallbacks(mRefresh);
        final int generation = ++mGeneration;
        final boolean details = showingDetails();
        if (!details) requestReading(null);
        mLoading = true;
        ThreadUtils.postOnBackgroundThread(() -> {
            try {
                fetchSummary(generation);
                if (!details || generation != mGeneration) return;
                fetchComponentStats(generation);
                if (generation != mGeneration) return;
                fetchKernelWakeupStats(generation);
                fetchUidWakelockStats(generation);
                fetchUidAlarmStats(generation);
                fetchWakeupReasonStats(generation);
                fetchSuspendStats(generation);
            } catch (RuntimeException e) {
                Log.w(TAG, "Unable to finish collecting battery statistics", e);
            } finally {
                mHandler.post(() -> {
                    if (generation != mGeneration || !isResumed()) return;
                    mLoading = false;
                    mHandler.postDelayed(mRefresh, 30_000);
                });
            }
        });
    }

    // A cable or battery event updates only the live card, never the expensive wakeup lists.
    private void requestReading(@Nullable Intent event) {
        final int request = ++mReadingId;
        final Context context = requireContext().getApplicationContext();
        ThreadUtils.postOnBackgroundThread(() -> {
            Intent battery = event;
            long current = Long.MIN_VALUE;
            try {
                if (battery == null) {
                    battery = context.registerReceiver(null,
                            new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                }
                final BatteryManager manager = context.getSystemService(BatteryManager.class);
                if (manager != null) {
                    current = manager.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
                }
            } catch (RuntimeException e) {
                Log.w(TAG, "Battery reading unavailable", e);
            }
            final Intent result = battery;
            final long currentUa = current;
            mHandler.post(() -> {
                if (request == mReadingId && isResumed()) bindReading(result, currentUa);
            });
        });
    }

    static int statusLabel(int status, int plugged) {
        if (plugged < 0) return R.string.battery_stats_unavailable;
        if (plugged == 0) return R.string.monitor_discharging;
        return switch (status) {
            case BatteryManager.BATTERY_STATUS_CHARGING -> R.string.monitor_charging;
            case BatteryManager.BATTERY_STATUS_FULL -> R.string.monitor_full;
            case BatteryManager.BATTERY_STATUS_NOT_CHARGING -> R.string.monitor_paused;
            case BatteryManager.BATTERY_STATUS_DISCHARGING -> R.string.monitor_connected_drain;
            default -> R.string.monitor_plugged;
        };
    }

    static int readPercent(int level, int scale) {
        if (level < 0 || scale <= 0 || level > scale) return -1;
        return (int) Math.round(level * 100d / scale);
    }

    static double batteryWatts(long currentUa, int mv) {
        if (currentUa < -30_000_000L || currentUa > 30_000_000L || mv <= 0) {
            return Double.NaN;
        }
        return Math.abs((double) currentUa) * mv / 1_000_000_000d;
    }

    private void bindReading(@Nullable Intent battery, long currentUa) {
        final LayoutPreference header = findPreference("monitor_header");
        if (header == null) return;
        if (battery == null || !battery.getBooleanExtra(BatteryManager.EXTRA_PRESENT, true)) {
            battery = new Intent();
        }
        final int status = battery.getIntExtra(BatteryManager.EXTRA_STATUS, 0);
        final int plugged = battery.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1);
        final int level = readPercent(battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1),
                battery.getIntExtra(BatteryManager.EXTRA_SCALE, 0));
        final int temp = battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Integer.MIN_VALUE);
        final double watts = batteryWatts(currentUa,
                battery.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0));
        final TextView state = header.findViewById(R.id.monitor_state);
        final TextView percent = header.findViewById(R.id.monitor_level);
        final TextView power = header.findViewById(R.id.monitor_power);
        final TextView temperature = header.findViewById(R.id.monitor_temperature);
        final ProgressBar gauge = header.findViewById(R.id.monitor_level_track);
        state.setText(statusLabel(status, plugged));
        final TextView session = header.findViewById(R.id.monitor_session_title);
        session.setText(plugged > 0 ? R.string.monitor_unplugged_use : R.string.monitor_session);
        percent.setVisibility(level >= 0 ? View.VISIBLE : View.GONE);
        gauge.setVisibility(level >= 0 ? View.VISIBLE : View.GONE);
        header.findViewById(R.id.monitor_missing_level)
                .setVisibility(level >= 0 ? View.GONE : View.VISIBLE);
        if (level >= 0) {
            percent.setText(java.text.NumberFormat.getPercentInstance().format(level / 100d));
            gauge.setProgress(level, gauge.isLaidOut());
        }
        final String unavailable = getString(R.string.battery_stats_unavailable);
        power.setText(Double.isNaN(watts) ? unavailable : getString(R.string.monitor_watts, watts));
        temperature.setText(temp == Integer.MIN_VALUE ? unavailable
                : getString(R.string.monitor_temp, temp / 10d));
    }

    private String shortDuration(long ms) {
        if (ms < 60_000) return formatDuration(ms);
        return BatteryUtils.formatElapsedTimeWithoutComma(requireContext(), ms,
                /* withSeconds= */ false, /* collapseTimeUnit= */ false).toString();
    }

    private void updateHeader(@Nullable BatterySummaryStats stats) {
        final LayoutPreference header = findPreference("monitor_header");
        if (header == null) return;
        final TextView runtime = header.findViewById(R.id.monitor_runtime);
        final ProgressBar track = header.findViewById(R.id.monitor_track);
        final TextView ratio = header.findViewById(R.id.monitor_ratio);
        final boolean ready = stats != null && stats.batteryRealtimeMs > 0
                && stats.screenOnTimeMs >= 0 && stats.screenOffTimeMs >= 0
                && stats.screenOnTimeMs <= stats.batteryRealtimeMs
                && stats.screenOffTimeMs <= stats.batteryRealtimeMs;
        ratio.setVisibility(ready ? View.VISIBLE : View.GONE);
        track.setVisibility(ready ? View.VISIBLE : View.GONE);
        if (!ready) {
            runtime.setText(stats != null && stats.batteryRealtimeMs == 0
                    ? R.string.monitor_collecting : R.string.battery_stats_unavailable);
            return;
        }
        runtime.setText(getString(R.string.monitor_time_on_battery,
                shortDuration(stats.batteryRealtimeMs)));
        final double share = Math.min(1d, Math.max(0d,
                (double) stats.screenOnTimeMs / stats.batteryRealtimeMs));
        track.setProgress((int) Math.round(share * 100), track.isLaidOut());
        ratio.setText(getString(R.string.monitor_screen_ratio,
                java.text.NumberFormat.getPercentInstance().format(share)));
    }

    @WorkerThread
    private void fetchSummary(int generation) {
        BatterySummaryStats summary = null;
        try {
            summary = mBatteryStatsManager.getBatterySummaryStats();
        } catch (RuntimeException e) {
            Log.w(TAG, "getBatterySummaryStats failed", e);
        }
        final BatterySummaryStats s = summary;
        mHandler.post(() -> {
            if (generation != mGeneration || !isResumed()) return;
            if (s != null) updateSummaryStats(s);
            else {
                updateHeader(null);
                showSummaryUnavailable();
            }
        });
    }

    @WorkerThread
    private void fetchComponentStats(int generation) {
        BatteryUsageStats usageStats = null;
        boolean available = false;
        final List<ComponentPowerEntry> entries = new ArrayList<>();
        try {
            usageStats = mBatteryStatsManager.getBatteryUsageStats();
            final AggregateBatteryConsumer consumer = usageStats.getAggregateBatteryConsumer(
                    BatteryUsageStats.AGGREGATE_BATTERY_CONSUMER_SCOPE_DEVICE);
            for (int componentId : consumer.getPowerComponentIds()) {
                if (componentId == BatteryConsumer.POWER_COMPONENT_BASE
                        || componentId
                                == BatteryConsumer.POWER_COMPONENT_REATTRIBUTED_TO_OTHER_CONSUMERS) {
                    continue;
                }
                final double powerMah = consumer.getConsumedPower(componentId);
                if (powerMah > 0) {
                    entries.add(new ComponentPowerEntry(
                            componentTitle(consumer.getPowerComponentName(componentId)),
                            powerMah));
                }
            }
            available = true;
        } catch (RuntimeException e) {
            Log.w(TAG, "getBatteryUsageStats failed", e);
        } finally {
            if (usageStats != null) {
                try { usageStats.close(); } catch (Exception ignored) { }
            }
        }
        entries.sort(Comparator.comparingDouble(
                (ComponentPowerEntry e) -> e.powerMah).reversed());
        final List<ComponentPowerEntry> finalEntries = entries;
        final boolean hasStats = available;
        mHandler.post(() -> {
            if (generation != mGeneration || !isResumed()) return;
            final PreferenceGroup cat = findPreference(KEY_COMPONENT_POWER_HEADER);
            if (cat == null) return;
            cat.removeAll();
            if (!hasStats) {
                showListUnavailable(cat, KEY_COMPONENT_POWER_HEADER);
                return;
            }
            addComponentEntries(cat, finalEntries);
            double totalMah = 0;
            for (ComponentPowerEntry e : finalEntries) {
                totalMah += e.powerMah;
            }
            setSummary(KEY_COMPONENT_POWER_HEADER,
                    getString(R.string.battery_stats_components_total, totalMah));
        });
    }

    @WorkerThread
    private void fetchKernelWakeupStats(int generation) {
        WakeupSourceStats[] stats = null;
        try {
            stats = mBatteryStatsManager.getKernelWakeupStats();
        } catch (RuntimeException e) {
            Log.w(TAG, "getKernelWakeupStats failed", e);
        }
        final WakeupSourceStats[] finalStats = stats;
        mHandler.post(() -> {
            if (generation != mGeneration || !isResumed()) return;
            updateKernelWakeupStats(finalStats);
        });
    }

    @WorkerThread
    private void fetchUidWakelockStats(int generation) {
        UidWakelockStats[] stats = null;
        try {
            stats = mBatteryStatsManager.getUidWakelockStats();
        } catch (RuntimeException e) {
            Log.w(TAG, "getUidWakelockStats failed", e);
        }
        final String[] labels = new String[stats == null ? 0 : stats.length];
        for (int i = 0; i < labels.length; i++) {
            labels[i] = resolveUidLabel(stats[i].uid);
        }
        final UidWakelockStats[] finalStats = stats;
        mHandler.post(() -> {
            if (generation != mGeneration || !isResumed()) return;
            updateUidWakelockStats(finalStats, labels);
        });
    }

    @WorkerThread
    private void fetchUidAlarmStats(int generation) {
        UidAlarmStats[] stats = null;
        try {
            stats = mBatteryStatsManager.getUidAlarmStats();
        } catch (RuntimeException e) {
            Log.w(TAG, "getUidAlarmStats failed", e);
        }
        final String[] labels = new String[stats == null ? 0 : stats.length];
        for (int i = 0; i < labels.length; i++) {
            labels[i] = resolvePackageLabel(stats[i].packageName);
        }
        final UidAlarmStats[] finalStats = stats;
        mHandler.post(() -> {
            if (generation != mGeneration || !isResumed()) return;
            updateUidAlarmStats(finalStats, labels);
        });
    }

    @WorkerThread
    private void fetchWakeupReasonStats(int generation) {
        WakeupSourceStats[] stats = null;
        try {
            stats = mBatteryStatsManager.getWakeupReasonStats();
        } catch (RuntimeException e) {
            Log.w(TAG, "getWakeupReasonStats failed", e);
        }
        final WakeupSourceStats[] finalStats = stats;
        mHandler.post(() -> {
            if (generation != mGeneration || !isResumed()) return;
            updateWakeupReasonStats(finalStats);
        });
    }

    @WorkerThread
    private void fetchSuspendStats(int generation) {
        SuspendStats stats = null;
        try {
            stats = mBatteryStatsManager.getSystemSuspendStats();
        } catch (RuntimeException e) {
            Log.w(TAG, "getSystemSuspendStats failed", e);
        }
        final SuspendStats finalStats = stats;
        mHandler.post(() -> {
            if (generation != mGeneration || !isResumed()) return;
            updateSuspendStats(finalStats);
        });
    }

    private void updateSummaryStats(@NonNull BatterySummaryStats stats) {
        if (showingDetails()) {
            updateCapacity(stats);
            return;
        }
        updateHeader(stats);
        setSummary(KEY_SCREEN_ON_HEADER, usageSummary(stats.screenOnTimeMs,
                stats.screenOnDischargePercent, stats.screenOnDischargeMah));
        setSummary(KEY_SCREEN_OFF_HEADER, usageSummary(stats.screenOffTimeMs,
                stats.screenOffDischargePercent, stats.screenOffDischargeMah));

        final double capMah = stats.learnedBatteryCapacityUah > 0
                ? stats.learnedBatteryCapacityUah / 1000.0
                : stats.estimatedBatteryCapacityMah;
        setSummary(KEY_SCREEN_ON_DURATION, formatDuration(stats.screenOnTimeMs));
        setSummary(KEY_SCREEN_ON_DRAIN,
                formatDrainPctAndMah(stats.screenOnDischargePercent, stats.screenOnDischargeMah));
        setSummary(KEY_SCREEN_ON_DRAIN_RATE,
                formatDrainRate(stats.screenOnDischargeMah, stats.screenOnTimeMs, capMah));
        setSummary(KEY_SCREEN_OFF_DURATION, formatDuration(stats.screenOffTimeMs));
        setSummary(KEY_SCREEN_OFF_DRAIN,
                formatDrainPctAndMah(stats.screenOffDischargePercent,
                        stats.screenOffDischargeMah));
        setSummary(KEY_SCREEN_OFF_DEEP_SLEEP,
                formatDurationAndPercent(stats.deepSleepTimeMs, stats.screenOffTimeMs));
        setSummary(KEY_SCREEN_OFF_AWAKE,
                formatDurationAndPercent(stats.screenOffAwakeTimeMs, stats.screenOffTimeMs));
        setSummary(KEY_SCREEN_OFF_DRAIN_RATE,
                formatDrainRate(stats.screenOffDischargeMah, stats.screenOffTimeMs, capMah));
    }

    private void updateCapacity(@NonNull BatterySummaryStats stats) {
        setSummary(KEY_LEARNED_CAPACITY, formatCapacity(stats.learnedBatteryCapacityUah / 1000));
        setSummary(KEY_ESTIMATED_CAPACITY, formatCapacity(stats.estimatedBatteryCapacityMah));
        setSummary(KEY_TIME_ON_BATTERY, formatDuration(stats.batteryRealtimeMs));
        setSummary(KEY_BATTERY_UPTIME, formatDuration(stats.batteryUptimeMs));
        setSummary(KEY_RAW_STATS_HEADER, stats.estimatedBatteryCapacityMah > 0
                ? getString(R.string.battery_stats_raw_total, stats.estimatedBatteryCapacityMah)
                : getString(R.string.battery_stats_unavailable));
    }

    private void addComponentEntries(
            @NonNull PreferenceGroup category,
            @NonNull List<ComponentPowerEntry> entries) {
        if (entries.isEmpty()) {
            addStaticPreference(category, "component_empty", R.string.battery_stats_no_data, null);
            return;
        }
        for (int i = 0; i < entries.size(); i++) {
            final ComponentPowerEntry entry = entries.get(i);
            addStaticPreference(category, "component_" + i, entry.title,
                    getString(R.string.battery_stats_power_mah, entry.powerMah));
        }
    }

    private void showListUnavailable(PreferenceGroup category, String headerKey) {
        setSummary(headerKey, R.string.battery_stats_unavailable);
        addStaticPreference(category, headerKey + "_unavailable",
                R.string.battery_stats_unavailable, null);
    }

    private void updateKernelWakeupStats(WakeupSourceStats[] stats) {
        final PreferenceGroup cat = findPreference(KEY_KERNEL_WAKEUP_HEADER);
        if (cat == null) return;
        cat.removeAll();
        if (stats == null) {
            showListUnavailable(cat, KEY_KERNEL_WAKEUP_HEADER);
            return;
        }
        long kTotalCount = 0, kTotalTimeMs = 0;
        for (WakeupSourceStats s : stats) {
            kTotalCount += s.count;
            kTotalTimeMs += s.totalTimeMs;
        }
        setSummary(KEY_KERNEL_WAKEUP_HEADER,
                getString(R.string.battery_stats_kernel_total,
                        kTotalCount, shortDuration(kTotalTimeMs)));
        if (stats.length == 0) {
            addStaticPreference(cat, "kwakeup_empty", R.string.battery_stats_no_data, null);
            return;
        }
        for (int i = 0; i < stats.length; i++) {
            final WakeupSourceStats s = stats[i];
            addStaticPreference(cat, "kwakeup_" + i, s.name,
                    getString(R.string.battery_stats_count_time,
                            s.count, formatDuration(s.totalTimeMs)));
        }
    }

    private void updateUidWakelockStats(UidWakelockStats[] stats, String[] labels) {
        final PreferenceGroup cat = findPreference(KEY_UID_WAKELOCK_HEADER);
        if (cat == null) return;
        cat.removeAll();
        if (stats == null) {
            showListUnavailable(cat, KEY_UID_WAKELOCK_HEADER);
            return;
        }
        long wTotalTimeMs = 0;
        for (UidWakelockStats s : stats) wTotalTimeMs += s.partialTimeMs;
        setSummary(KEY_UID_WAKELOCK_HEADER,
                getString(R.string.battery_stats_wakelocks_total,
                        stats.length, shortDuration(wTotalTimeMs)));
        if (stats.length == 0) {
            addStaticPreference(cat, "uwakelock_empty", R.string.battery_stats_no_data, null);
            return;
        }
        for (int i = 0; i < stats.length; i++) {
            final UidWakelockStats s = stats[i];
            final String title = labels[i] + " / " + s.wakelockName;
            final String summary = getString(R.string.battery_stats_wakelock_summary,
                    formatDuration(s.partialTimeMs), s.count);
            addStaticPreference(cat, "uwakelock_" + i, title, summary);
        }
    }

    private void updateUidAlarmStats(UidAlarmStats[] stats, String[] labels) {
        final PreferenceGroup cat = findPreference(KEY_UID_ALARM_HEADER);
        if (cat == null) return;
        cat.removeAll();
        if (stats == null) {
            showListUnavailable(cat, KEY_UID_ALARM_HEADER);
            return;
        }
        long aTotalWakeups = 0;
        for (UidAlarmStats s : stats) aTotalWakeups += s.count;
        setSummary(KEY_UID_ALARM_HEADER,
                getString(R.string.battery_stats_alarms_total,
                        stats.length, aTotalWakeups));
        if (stats.length == 0) {
            addStaticPreference(cat, "ualarm_empty", R.string.battery_stats_no_data, null);
            return;
        }
        for (int i = 0; i < stats.length; i++) {
            final UidAlarmStats s = stats[i];
            final String appLabel = labels[i];
            final String title = appLabel + " / " + s.tag;
            final String summary = getString(R.string.battery_stats_alarm_wakeups, s.count);
            addStaticPreference(cat, "ualarm_" + i, title, summary);
        }
    }

    private void updateWakeupReasonStats(WakeupSourceStats[] stats) {
        final PreferenceGroup cat = findPreference(KEY_WAKEUP_REASON_HEADER);
        if (cat == null) return;
        cat.removeAll();
        if (stats == null) {
            showListUnavailable(cat, KEY_WAKEUP_REASON_HEADER);
            return;
        }
        long rTotalCount = 0;
        for (WakeupSourceStats s : stats) rTotalCount += s.count;
        setSummary(KEY_WAKEUP_REASON_HEADER,
                getString(R.string.battery_stats_reasons_total,
                        stats.length, rTotalCount));
        if (stats.length == 0) {
            addStaticPreference(cat, "wreason_empty", R.string.battery_stats_no_data, null);
            return;
        }
        for (int i = 0; i < stats.length; i++) {
            final WakeupSourceStats s = stats[i];
            addStaticPreference(cat, "wreason_" + i, s.name,
                    getString(R.string.battery_stats_count_time,
                            s.count, formatDuration(s.totalTimeMs)));
        }
    }

    private void updateSuspendStats(SuspendStats stats) {
        if (stats == null || !stats.available) {
            setSummary(KEY_SUSPEND_STATS_HEADER,
                    getString(R.string.battery_stats_unavailable));
            setSummary(KEY_SUSPEND_ATTEMPTS, R.string.battery_stats_unavailable);
            setSummary(KEY_SUSPEND_TIME, R.string.battery_stats_unavailable);
            setSummary(KEY_SUSPEND_OVERHEAD, R.string.battery_stats_unavailable);
            setSummary(KEY_SUSPEND_SLEEP_TIME, R.string.battery_stats_unavailable);
            return;
        }
        setSummary(KEY_SUSPEND_STATS_HEADER,
                getString(R.string.battery_stats_suspend_summary,
                        stats.suspendAttemptCount,
                        stats.failedSuspendCount,
                        stats.shortSuspendCount));
        setSummary(KEY_SUSPEND_ATTEMPTS,
                getString(R.string.battery_stats_suspend_summary,
                        stats.suspendAttemptCount,
                        stats.failedSuspendCount,
                        stats.shortSuspendCount));
        setSummary(KEY_SUSPEND_TIME, formatDuration(stats.suspendTimeMillis));
        setSummary(KEY_SUSPEND_OVERHEAD,
                formatDuration(stats.suspendOverheadTimeMillis
                        + stats.failedSuspendOverheadTimeMillis));
        setSummary(KEY_SUSPEND_SLEEP_TIME, formatDuration(stats.sleepTimeMillis));
    }

    private void showSummaryUnavailable() {
        final String unavailable = getString(R.string.battery_stats_unavailable);
        setSummary(KEY_SCREEN_ON_HEADER, unavailable);
        setSummary(KEY_SCREEN_OFF_HEADER, unavailable);
        setSummary(KEY_RAW_STATS_HEADER, unavailable);
        setSummary(KEY_SCREEN_ON_DURATION, R.string.battery_stats_unavailable);
        setSummary(KEY_SCREEN_ON_DRAIN, R.string.battery_stats_unavailable);
        setSummary(KEY_SCREEN_ON_DRAIN_RATE, R.string.battery_stats_unavailable);
        setSummary(KEY_SCREEN_OFF_DURATION, R.string.battery_stats_unavailable);
        setSummary(KEY_SCREEN_OFF_DRAIN, R.string.battery_stats_unavailable);
        setSummary(KEY_SCREEN_OFF_DEEP_SLEEP, R.string.battery_stats_unavailable);
        setSummary(KEY_SCREEN_OFF_AWAKE, R.string.battery_stats_unavailable);
        setSummary(KEY_SCREEN_OFF_DRAIN_RATE, R.string.battery_stats_unavailable);
        setSummary(KEY_LEARNED_CAPACITY, R.string.battery_stats_unavailable);
        setSummary(KEY_ESTIMATED_CAPACITY, R.string.battery_stats_unavailable);
        setSummary(KEY_TIME_ON_BATTERY, R.string.battery_stats_unavailable);
        setSummary(KEY_BATTERY_UPTIME, R.string.battery_stats_unavailable);
    }

    private void setSummary(String key, int resId) {
        setSummary(key, getString(resId));
    }

    private void setSummary(String key, CharSequence summary) {
        final Preference preference = findPreference(key);
        if (preference != null) {
            preference.setSummary(summary);
        }
    }

    private void addStaticPreference(
            PreferenceGroup category, String key, int titleResId, CharSequence summary) {
        addStaticPreference(category, key, getString(titleResId), summary);
    }

    private void addStaticPreference(
            PreferenceGroup category, String key, CharSequence title, CharSequence summary) {
        final Preference preference = new Preference(category.getContext());
        preference.setKey(key);
        preference.setTitle(title);
        preference.setSummary(summary);
        preference.setSelectable(false);
        category.addPreference(preference);
    }

    private String formatDuration(long durationMs) {
        if (durationMs < 0) {
            return getString(R.string.battery_stats_unavailable);
        }
        return BatteryUtils.formatElapsedTimeWithoutComma(
                getContext(), durationMs, /* withSeconds= */ true,
                /* collapseTimeUnit= */ false).toString();
    }

    private String formatDurationAndPercent(long durationMs, long totalMs) {
        if (totalMs <= 0 || durationMs < 0 || durationMs > totalMs) {
            return getString(R.string.battery_stats_unavailable);
        }
        final String duration = formatDuration(durationMs);
        final double percent = durationMs * 100.0 / totalMs;
        return getString(R.string.battery_stats_time_percent,
                duration, String.format(Locale.getDefault(), "%.1f%%", percent));
    }

    private String formatDrainRate(long drainMah, long durationMs, double capacityMah) {
        if (drainMah <= 0 || durationMs < 60_000 || capacityMah <= 0) {
            return getString(R.string.battery_stats_unavailable);
        }
        final double hours = durationMs / (60.0 * 60.0 * 1000.0);
        final double rate = (drainMah / capacityMah) * 100.0 / hours;
        return getString(R.string.battery_stats_drain_rate, rate);
    }

    private String formatCapacity(int capacityMah) {
        return capacityMah > 0
                ? getString(R.string.battery_stats_capacity_mah, capacityMah)
                : getString(R.string.battery_stats_unavailable);
    }

    private String usageSummary(long durationMs, int pct, long mah) {
        if (durationMs < 0) return formatDrainPctAndMah(pct, mah);
        if (mah <= 0 && pct < 0) return shortDuration(durationMs);
        // Discharge is cumulative across top-ups. Keep the percentage in the details.
        final String used = mah > 0 ? getString(R.string.battery_stats_capacity_mah, mah)
                : getString(R.string.battery_stats_percent, pct);
        return getString(R.string.monitor_screen_summary, shortDuration(durationMs), used);
    }

    private String formatDrainPctAndMah(int pct, long mah) {
        if (pct < 0) {
            return mah > 0 ? getString(R.string.battery_stats_capacity_mah, mah)
                    : getString(R.string.battery_stats_unavailable);
        }
        if (mah > 0) {
            return getString(R.string.battery_stats_drain_pct_mah, pct, mah);
        }
        return getString(R.string.battery_stats_percent, pct);
    }

    @WorkerThread
    private static void saveCurrentSessionToPrefs(Context context, BatterySummaryStats snap) {
        context.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putLong(PREF_SCREEN_ON_MS,   snap.screenOnTimeMs)
                .putInt (PREF_SCREEN_ON_PCT,  snap.screenOnDischargePercent)
                .putLong(PREF_SCREEN_ON_MAH,  snap.screenOnDischargeMah)
                .putLong(PREF_SCREEN_OFF_MS,  snap.screenOffTimeMs)
                .putInt (PREF_SCREEN_OFF_PCT, snap.screenOffDischargePercent)
                .putLong(PREF_SCREEN_OFF_MAH, snap.screenOffDischargeMah)
                .putLong(PREF_DEEP_SLEEP_MS,  snap.deepSleepTimeMs)
                .putLong(PREF_RESET_TIME,     System.currentTimeMillis())
                .apply();
    }

    private void loadPreviousSession() {
        if (!isAdded()) return;
        final SharedPreferences prefs =
                requireContext().getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE);
        final long resetTime = prefs.getLong(PREF_RESET_TIME, 0L);
        final Preference previous = findPreference(KEY_PREV_SESSION_HEADER);
        if (previous != null) previous.setVisible(resetTime != 0L);
        if (resetTime == 0L) return;

        final long screenOnMs  = prefs.getLong(PREF_SCREEN_ON_MS, -1);
        final int  screenOnPct = prefs.getInt (PREF_SCREEN_ON_PCT, -1);
        final long screenOnMah = prefs.getLong(PREF_SCREEN_ON_MAH, -1);
        final long screenOffMs  = prefs.getLong(PREF_SCREEN_OFF_MS, -1);
        final int  screenOffPct = prefs.getInt (PREF_SCREEN_OFF_PCT, -1);
        final long screenOffMah = prefs.getLong(PREF_SCREEN_OFF_MAH, -1);

        final String screenOnSummary = getString(R.string.battery_stats_session_row,
                formatDuration(screenOnMs),
                formatDrainPctAndMah(screenOnPct, screenOnMah));
        final String screenOffSummary = getString(R.string.battery_stats_session_row,
                formatDuration(screenOffMs),
                formatDrainPctAndMah(screenOffPct, screenOffMah));
        final String recordedAt = DateFormat.getDateTimeInstance(
                DateFormat.SHORT, DateFormat.SHORT).format(new Date(resetTime));

        setSummary(KEY_PREV_SESSION_SCREEN_ON,   screenOnSummary);
        setSummary(KEY_PREV_SESSION_SCREEN_OFF,  screenOffSummary);
        setSummary(KEY_PREV_SESSION_RECORDED_AT, recordedAt);
        setSummary("prev_session_sleep", formatDurationAndPercent(
                prefs.getLong(PREF_DEEP_SLEEP_MS, -1), screenOffMs));

        final long totalMs = screenOnMs < 0 || screenOffMs < 0 ? -1 : screenOnMs + screenOffMs;
        final int totalPct = screenOnPct < 0 || screenOffPct < 0 ? -1 : screenOnPct + screenOffPct;
        final long totalMah = screenOnMah < 0 || screenOffMah < 0 ? -1 : screenOnMah + screenOffMah;
        setSummary(KEY_PREV_SESSION_TOTAL, formatDrainPctAndMah(totalPct, totalMah));
        setSummary(KEY_PREV_SESSION_HEADER, usageSummary(totalMs, totalPct, totalMah));
    }

    /**
     * Returns a human-readable label for a UID: app label if resolvable, else "uid/<n>".
     * Intentionally cheap — only called for the top-N entries shown.
     */
    private String resolveUidLabel(int uid) {
        if (mPackageManager == null) return "uid/" + uid;
        final String[] packages;
        try {
            packages = mPackageManager.getPackagesForUid(uid);
        } catch (SecurityException e) {
            return "uid/" + uid;
        }
        if (packages == null || packages.length == 0) return "uid/" + uid;
        return resolvePackageLabel(packages[0]);
    }

    /**
     * Returns the app label for a package name, or the package name itself if not resolvable.
     */
    private String resolvePackageLabel(String packageName) {
        if (mPackageManager == null || packageName == null) return packageName;
        try {
            final ApplicationInfo info = mPackageManager.getApplicationInfo(packageName, 0);
            final CharSequence label = info.loadSafeLabel(mPackageManager);
            return label != null ? label.toString() : packageName;
        } catch (PackageManager.NameNotFoundException | SecurityException e) {
            return packageName;
        }
    }

    private static String componentTitle(String componentName) {
        if (componentName == null || componentName.isEmpty()) return "—";
        final String[] parts = componentName.split("_");
        final StringBuilder title = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) continue;
            if (title.length() > 0) title.append(' ');
            title.append(part.substring(0, 1).toUpperCase(Locale.ROOT));
            if (part.length() > 1) title.append(part.substring(1));
        }
        return title.toString();
    }


    public static final BaseSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider(R.xml.detailed_battery_stats);

    private static final class ComponentPowerEntry {
        final String title;
        final double powerMah;

        ComponentPowerEntry(String title, double powerMah) {
            this.title = title;
            this.powerMah = powerMah;
        }
    }
}
