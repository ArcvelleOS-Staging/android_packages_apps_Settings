/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.custom.spoofing

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.UserHandle
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import com.android.internal.logging.nano.MetricsProto
import com.android.settings.R
import com.android.settings.SettingsPreferenceFragment
import java.net.URL
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

class PlayIntegrityFix : SettingsPreferenceFragment() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val actionSummaries = mapOf(
        "pif_fetch_auto" to R.string.pif_fetch_auto_summary,
        "pif_fetch_beta" to R.string.pif_fetch_pixel_beta_summary,
        "pif_import_config" to R.string.pif_import_config_summary,
        "pif_delete_config" to R.string.pif_delete_config_summary,
    )
    private var inProgress = false
    private var detailsExpanded = false
    private var activeConfigData: Map<String, String> = emptyMap()

    private enum class PifChannel { LATEST_RELEASE, QPR, CANARY }

    private val importLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                scope.launch {
                    val context = requireContext()
                    showProgress("pif_import_config", R.string.pif_importing)
                    try {
                        withContext(Dispatchers.IO) {
                            val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                                input.readNBytes(MAX_IMPORT_BYTES + 1)
                            } ?: throw IllegalArgumentException("Cannot read config file")
                            require(bytes.size <= MAX_IMPORT_BYTES) { "Config file is too large" }
                            val content = StandardCharsets.UTF_8.newDecoder()
                                .onMalformedInput(CodingErrorAction.REPORT)
                                .onUnmappableCharacter(CodingErrorAction.REPORT)
                                .decode(ByteBuffer.wrap(bytes))
                                .toString()
                            val normalized = normalizePifPayload(content)
                            val parsed = JSONObject(normalized)
                            require(parsed.length() > 0) { getString(R.string.pif_not_a_config) }
                            val fp = parsed.optString("FINGERPRINT", "")
                            require(fp.isNotEmpty()) { getString(R.string.pif_not_a_config) }
                            require(FINGERPRINT_REGEX.matches(fp.trim())) {
                                getString(R.string.pif_invalid_fingerprint)
                            }
                            check(
                                Settings.Secure.putString(
                                    context.contentResolver,
                                    PIF_CONFIG_KEY,
                                    normalized
                                )
                            ) { "Could not save profile" }
                        }
                        if (!isAdded) return@launch
                        toast(getString(R.string.pif_imported_as, PIF_CONFIG_NAME))
                        refreshStatus()
                        showWipePlayStoreDialog()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (isAdded) toast(getString(R.string.pif_failed, e.message ?: ""))
                    } finally {
                        if (isAdded) clearProgress()
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        addPreferencesFromResource(R.xml.play_integrity_fix)
        detailsExpanded = savedInstanceState?.getBoolean(STATE_DETAILS_EXPANDED) == true
        findPreference<Preference>("pif_details_toggle")?.setOnPreferenceClickListener {
            detailsExpanded = !detailsExpanded
            populateConfigDetails(activeConfigData)
            true
        }

        findPreference<Preference>("pif_fetch_auto")?.setOnPreferenceClickListener {
            fetchAutomaticProfile()
            true
        }

        findPreference<Preference>("pif_fetch_beta")?.setOnPreferenceClickListener {
            showChannelSelectionDialog()
            true
        }

        findPreference<Preference>("pif_import_config")?.setOnPreferenceClickListener {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            }
            importLauncher.launch(intent)
            true
        }

        findPreference<Preference>("pif_delete_config")?.setOnPreferenceClickListener {
            showDeleteDialog()
            true
        }

        refreshStatus()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_DETAILS_EXPANDED, detailsExpanded)
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }

    private fun showProgress(key: String, message: Int) {
        inProgress = true
        actionSummaries.keys.forEach { findPreference<Preference>(it)?.isEnabled = false }
        // Keep progress readable even though the action cannot be tapped again.
        findPreference<Preference>(key)?.apply {
            shouldDisableView = false
            setSummary(message)
        }
    }

    private fun clearProgress() {
        inProgress = false
        actionSummaries.forEach { (key, summaryRes) ->
            findPreference<Preference>(key)?.apply {
                shouldDisableView = true
                setSummary(summaryRes)
                isEnabled = key != "pif_delete_config" || activeConfigData.isNotEmpty()
            }
        }
    }

    private fun refreshStatus() {
        val content = Settings.Secure.getStringForUser(requireContext().contentResolver,
                        PIF_CONFIG_KEY, UserHandle.USER_CURRENT)
        activeConfigData = if (!content.isNullOrEmpty()) readConfigData(content) else emptyMap()
        val exists = activeConfigData.isNotEmpty()

        val activePref = findPreference<Preference>("pif_active_config")
        if (exists) {
            val model = activeConfigData["MODEL"] ?: ""
            val vendingDisabled = activeConfigData["spoofVendingBuild"]
                ?.let { it == "0" || it.equals("false", ignoreCase = true) } == true &&
                activeConfigData["spoofVendingFinger"]
                    ?.let { it.isNotEmpty() && it != "0" && !it.equals("false", ignoreCase = true) } != true
            val providerSpoofed = activeConfigData["spoofProvider"]
                ?.let { it == "1" || it.equals("true", ignoreCase = true) } == true
            val label = model.trim().lineSequence().first()
            activePref?.summary = buildList {
                add(when {
                    label.isBlank() -> getString(R.string.pif_config_loaded)
                    label.codePointCount(0, label.length) > 48 ->
                        label.substring(0, label.offsetByCodePoints(0, 48)) + "…"
                    else -> label
                })
                if (vendingDisabled) add(getString(R.string.pif_store_warning))
                if (providerSpoofed) add(getString(R.string.pif_provider_warning))
            }.joinToString("\n")
        } else {
            activePref?.summary = getString(
                if (content.isNullOrBlank()) R.string.pif_no_config
                else R.string.pif_no_readable_fields
            )
        }

        findPreference<Preference>("pif_delete_config")?.isEnabled = exists && !inProgress

        populateConfigDetails(activeConfigData)
    }

    private fun populateConfigDetails(data: Map<String, String>) {
        val category = findPreference<PreferenceCategory>("pif_config_details_category") ?: return
        category.removeAll()

        val labels = linkedMapOf(
            "MODEL" to R.string.pif_field_model,
            "MANUFACTURER" to R.string.pif_field_manufacturer,
            "BRAND" to R.string.pif_field_brand,
            "PRODUCT" to R.string.pif_field_product,
            "DEVICE" to R.string.pif_field_device,
            "FINGERPRINT" to R.string.pif_field_fingerprint,
            "SECURITY_PATCH" to R.string.pif_field_patch,
            "ID" to R.string.pif_field_build,
            "RELEASE" to R.string.pif_field_release,
            "DEVICE_INITIAL_SDK_INT" to R.string.pif_field_first_api,
        )
        val fields = labels.keys.filter { it in data } + data.keys.filter {
            it !in labels && !it.startsWith("spoof") && it != "DEBUG" && it != "verboseLogs"
        }
        if (fields.isEmpty()) detailsExpanded = false
        findPreference<Preference>("pif_details_toggle")?.apply {
            isVisible = fields.isNotEmpty()
            setTitle(if (detailsExpanded) R.string.pif_hide_details else R.string.pif_show_details)
        }
        category.isVisible = detailsExpanded
        if (!detailsExpanded) return

        for (key in fields) {
            val label = labels[key]?.let { getString(it) } ?: key
            val value = data.getValue(key).ifBlank { getString(R.string.pif_empty_value) }
            category.addPreference(SpoofingPreference(requireContext()).apply {
                title = label
                summary = value
                isSelectable = false
                isPersistent = false
            })
        }
    }

    private fun showWipePlayStoreDialog() {
        val ctx = context ?: return
        AlertDialog.Builder(ctx)
            .setIcon(R.drawable.ic_storage)
            .setTitle(R.string.pif_wipe_play_store_title)
            .setMessage(R.string.pif_wipe_play_store_message)
            .setPositiveButton(R.string.pif_wipe_play_store) { _, _ ->
                runCatching {
                    ctx.packageManager.clearApplicationUserData("com.android.vending", null)
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun showDeleteDialog() {
        AlertDialog.Builder(requireContext())
            .setIcon(R.drawable.ic_delete)
            .setTitle(getString(R.string.pif_delete_title, PIF_CONFIG_NAME))
            .setMessage(R.string.pif_delete_message)
            .setPositiveButton(R.string.pif_delete) { _, _ ->
                try {
                    check(
                        Settings.Secure.putString(
                            requireContext().contentResolver,
                            PIF_CONFIG_KEY,
                            null
                        )
                    ) { "Could not remove profile" }
                    toast(getString(R.string.pif_deleted, PIF_CONFIG_NAME))
                    refreshStatus()
                } catch (e: Exception) {
                    toast(getString(R.string.pif_failed, e.message ?: ""))
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun fetchAutomaticProfile() {
        showProgress("pif_fetch_auto", R.string.pif_fetching)
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) { fetchAutomaticPif() }
                if (!isAdded) return@launch
                when (result) {
                    is PifFetchResult.Success -> {
                        val existingRaw = Settings.Secure.getStringForUser(
                            requireContext().contentResolver, PIF_CONFIG_KEY, UserHandle.USER_CURRENT)
                        check(Settings.Secure.putString(requireContext().contentResolver,
                            PIF_CONFIG_KEY, mergeFetchedConfig(result.pifData, existingRaw))) {
                            "Could not save profile"
                        }
                        toast(getString(R.string.pif_auto_applied, result.model))
                        refreshStatus()
                        showWipePlayStoreDialog()
                    }
                    is PifFetchResult.Error -> toast(getString(R.string.pif_failed, result.message))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isAdded) toast(getString(R.string.pif_failed, e.message ?: ""))
            } finally {
                if (isAdded) {
                    clearProgress()
                    refreshStatus()
                }
            }
        }
    }

    private fun showChannelSelectionDialog() {
        val channels = arrayOf(
            getString(R.string.pif_channel_latest_release),
            getString(R.string.pif_channel_qpr_release),
            getString(R.string.pif_channel_canary_release)
        )
        AlertDialog.Builder(requireContext())
            .setIcon(R.drawable.ic_download_for_offline)
            .setTitle(R.string.pif_select_channel)
            .setItems(channels) { _, which ->
                val channel = when (which) {
                    0 -> PifChannel.LATEST_RELEASE
                    1 -> PifChannel.QPR
                    else -> PifChannel.CANARY
                }
                fetchDevicesForChannel(channel)
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun fetchDevicesForChannel(channel: PifChannel) {
        showProgress("pif_fetch_beta", R.string.pif_fetching)
        scope.launch {
            try {
                val (devices, apiKey) = withContext(Dispatchers.IO) {
                    when (channel) {
                        PifChannel.LATEST_RELEASE -> fetchAvailableDevices() to null
                        PifChannel.QPR -> fetchAvailableQprDevices() to null
                        PifChannel.CANARY -> fetchAvailableCanaryDevices()
                    }
                }

                if (!isAdded) return@launch

                if (devices.isEmpty()) {
                    toast(getString(R.string.pif_failed, "No devices found"))
                    return@launch
                }

                if (channel == PifChannel.CANARY && apiKey.isNullOrEmpty()) {
                    toast(getString(R.string.pif_failed, "Failed to extract Flash Tool API key"))
                    return@launch
                }

                val modelNames = devices.map { it.model }.toTypedArray()
                val activeDevice = activeConfigData["DEVICE"]
                val selectedIdx = devices.indexOfFirst { it.device == activeDevice }
                    .let { if (it >= 0) it else 0 }

                AlertDialog.Builder(requireContext())
                    .setIcon(R.drawable.ic_devices_other)
                    .setTitle(R.string.pif_select_device)
                    .setSingleChoiceItems(modelNames, selectedIdx) { dialog, which ->
                        dialog.dismiss()
                        generateAndSavePif(devices[which], channel, apiKey)
                    }
                    .setNegativeButton(android.R.string.cancel, null)
                    .show()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isAdded) toast(getString(R.string.pif_failed, e.message ?: ""))
            } finally {
                if (isAdded) clearProgress()
            }
        }
    }

    private fun generateAndSavePif(device: PifDevice, channel: PifChannel, apiKey: String?) {
        showProgress("pif_fetch_beta", R.string.pif_generating)
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    when (channel) {
                        PifChannel.LATEST_RELEASE, PifChannel.QPR -> buildPifFromDevice(device)
                        PifChannel.CANARY -> buildCanaryPifFromDevice(device, apiKey ?: "")
                    }
                }
                if (!isAdded) return@launch
                when (result) {
                    is PifFetchResult.Success -> {
                        val existingRaw = Settings.Secure.getStringForUser(
                            requireContext().contentResolver, PIF_CONFIG_KEY, UserHandle.USER_CURRENT)
                        check(
                            Settings.Secure.putString(
                                requireContext().contentResolver,
                                PIF_CONFIG_KEY,
                                mergeFetchedConfig(result.pifData, existingRaw)
                            )
                        ) { "Could not save profile" }
                        toast(getString(R.string.pif_fetched_model, result.model))
                        refreshStatus()
                        showWipePlayStoreDialog()
                    }
                    is PifFetchResult.Error -> {
                        toast(getString(R.string.pif_failed, result.message))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isAdded) toast(getString(R.string.pif_failed, e.message ?: ""))
            } finally {
                if (isAdded) clearProgress()
            }
        }
    }

    private fun toast(msg: String) {
        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
    }

    override fun getMetricsCategory(): Int = MetricsProto.MetricsEvent.VIEW_UNKNOWN

    companion object {
        private const val STATE_DETAILS_EXPANDED = "pif_details_expanded"
        private const val TAG = "PlayIntegrityFix"
        private const val PIF_CONFIG_KEY = "spoof_pif_config"
        private const val PIF_CONFIG_NAME = "pif.json"
        private const val GOOGLE_URL = "https://developer.android.com"
        private const val FLASH_URL = "https://flash.android.com"
        private const val FLASH_API = "https://content-flashstation-pa.googleapis.com/v1/builds"
        private const val PIXEL_BULLETIN_URL = "https://source.android.com/docs/security/bulletin/pixel"
        private const val MAX_QPR = 4
        private const val MAX_IMPORT_BYTES = 64 * 1024

        private val FINGERPRINT_REGEX =
            Regex("""[^/:\s]+/[^/:\s]+/[^/:\s]+:[^/:\s]+/[^/:\s]+/[^/:\s]+:[^/:\s]+/[^/:\s]+""")

        private val FLAG_KEYS = listOf(
            "spoofBuild", "spoofProps", "spoofProvider", "spoofSignature",
            "spoofVendingBuild", "spoofVendingFinger", "spoofVendingSdk",
            "DEBUG", "verboseLogs"
        )

        private val DEFAULT_SPOOF_FLAGS = linkedMapOf<String, Any>(
            "spoofBuild" to true,
            "spoofProps" to true,
            "spoofProvider" to false,
            "spoofSignature" to false,
            "spoofVendingBuild" to true,
            "spoofVendingSdk" to 0,
            "DEBUG" to false
        )

        private val MAINLINE_AUTO_DEVICES = listOf(
            "kodiak", "grizzly", "cubs",
            "mustang", "blazer", "frankel",
            "komodo", "caiman", "tokay",
            "husky", "shiba", "akita",
            "cheetah", "panther", "lynx"
        )

        private val PICKER_ORDER = listOf(
            "silverback", "sasquatch", "capuchin", "galago",
            "kodiak", "grizzly", "yogi", "cubs", "formosan",
            "mustang", "rango", "blazer", "frankel", "stallion",
            "komodo", "caiman", "comet", "tokay", "tegu",
            "tangorpro",
            "husky", "felix", "shiba", "akita",
            "cheetah", "panther", "lynx",
            "raven", "oriole", "bluejay"
        )

        private val DEVICE_MODEL_MAP = mapOf(
            "oriole" to "Pixel 6",
            "raven" to "Pixel 6 Pro",
            "bluejay" to "Pixel 6a",
            "panther" to "Pixel 7",
            "cheetah" to "Pixel 7 Pro",
            "lynx" to "Pixel 7a",
            "shiba" to "Pixel 8",
            "tangorpro" to "Pixel Tablet",
            "felix" to "Pixel Fold",
            "husky" to "Pixel 8 Pro",
            "akita" to "Pixel 8a",
            "tokay" to "Pixel 9",
            "caiman" to "Pixel 9 Pro",
            "komodo" to "Pixel 9 Pro XL",
            "comet" to "Pixel 9 Pro Fold",
            "tegu" to "Pixel 9a",
            "frankel" to "Pixel 10",
            "blazer" to "Pixel 10 Pro",
            "mustang" to "Pixel 10 Pro XL",
            "rango" to "Pixel 10 Pro Fold",
            "stallion" to "Pixel 10a",
            "cubs" to "Pixel 11",
            "grizzly" to "Pixel 11 Pro",
            "kodiak" to "Pixel 11 Pro XL",
            "yogi" to "Pixel 11 Pro Fold",
            "formosan" to "Pixel 11a",
            "galago" to "Pixel 12",
            "sasquatch" to "Pixel 12 Pro",
            "silverback" to "Pixel 12 Pro XL",
            "capuchin" to "Pixel 12 Pro Fold",
        )

        private val DEVICE_INITIAL_SDK = mapOf(
            "oriole" to 31, "raven" to 31,
            "bluejay" to 32,
            "panther" to 33, "cheetah" to 33, "lynx" to 33, "felix" to 33, "tangorpro" to 33,
            "shiba" to 34, "husky" to 34, "akita" to 34,
            "tokay" to 34, "caiman" to 34, "komodo" to 34, "comet" to 34,
            "tegu" to 35,
            "frankel" to 36, "blazer" to 36, "mustang" to 36, "rango" to 36, "stallion" to 36,
            "cubs" to 37, "grizzly" to 37, "kodiak" to 37, "yogi" to 37, "formosan" to 37,
            "galago" to 38, "sasquatch" to 38, "silverback" to 38, "capuchin" to 38,
        )

        private fun initialSdkIntFor(device: String): String =
            (DEVICE_INITIAL_SDK[device] ?: 32).toString()

        private fun sortDevices(devices: Collection<PifDevice>): List<PifDevice> =
            devices.sortedWith(compareBy(
                { PICKER_ORDER.indexOf(it.device).let { idx -> if (idx < 0) Int.MAX_VALUE else idx } },
                { it.model }
            ))

        private fun mergeFetchedConfig(pifData: JSONObject, existingRaw: String?): String {
            val existing = existingRaw?.takeIf { it.isNotBlank() }?.let { readConfigData(it) }.orEmpty()
            for (key in FLAG_KEYS) {
                val value = existing[key]
                if (!value.isNullOrEmpty() && !pifData.has(key)) {
                    when {
                        value.equals("true", ignoreCase = true) -> pifData.put(key, true)
                        value.equals("false", ignoreCase = true) -> pifData.put(key, false)
                        value.toIntOrNull() != null -> pifData.put(key, value.toInt())
                        else -> pifData.put(key, value)
                    }
                }
            }
            for ((key, value) in DEFAULT_SPOOF_FLAGS) {
                if (!pifData.has(key)) pifData.put(key, value)
            }
            return pifData.toString(2)
        }

        private fun stripLeadingJsonComments(content: String): String {
            var s = content
            while (s.isNotEmpty()) {
                s = when {
                    s.startsWith("//") -> {
                        val nl = s.indexOf('\n')
                        if (nl < 0) "" else s.substring(nl + 1).trim()
                    }
                    s.startsWith("/*") -> {
                        val end = s.indexOf("*/", startIndex = 2)
                        if (end < 0) return s else s.substring(end + 2).trim()
                    }
                    else -> return s
                }
            }
            return s
        }

        private fun stripJsonCommentsAndTrailingCommas(raw: String): String {
            val noComments = StringBuilder(raw.length)
            var inString = false
            var escaped = false
            var i = 0
            while (i < raw.length) {
                val c = raw[i]
                if (inString) {
                    noComments.append(c)
                    if (escaped) {
                        escaped = false
                    } else if (c == '\\') {
                        escaped = true
                    } else if (c == '"') {
                        inString = false
                    }
                    i++
                    continue
                }
                if (c == '"') {
                    inString = true
                    noComments.append(c)
                    i++
                    continue
                }
                if (c == '/' && i + 1 < raw.length && raw[i + 1] == '/') {
                    while (i < raw.length && raw[i] != '\n') i++
                    continue
                }
                if (c == '/' && i + 1 < raw.length && raw[i + 1] == '*') {
                    val end = raw.indexOf("*/", i + 2)
                    i = if (end < 0) raw.length else end + 2
                    continue
                }
                noComments.append(c)
                i++
            }
            val cleaned = noComments.toString()
            val out = StringBuilder(cleaned.length)
            inString = false
            escaped = false
            for (j in cleaned.indices) {
                val c = cleaned[j]
                if (inString) {
                    out.append(c)
                    if (escaped) escaped = false else if (c == '\\') escaped = true else if (c == '"') inString = false
                } else if (c == '"') {
                    inString = true
                    out.append(c)
                } else if (c == ',') {
                    var k = j + 1
                    while (k < cleaned.length && cleaned[k].isWhitespace()) k++
                    if (k < cleaned.length && (cleaned[k] == '}' || cleaned[k] == ']')) continue
                    out.append(c)
                } else {
                    out.append(c)
                }
            }
            return out.toString()
        }

        private fun stripPropValue(rawValue: String): String {
            var value = rawValue.substringBefore('#')
            for (i in 0 until value.length - 1) {
                if (value[i] == '/' && value[i + 1] == '/' &&
                    (i == 0 || value[i - 1].isWhitespace())
                ) {
                    value = value.substring(0, i)
                    break
                }
            }
            value = value.trim()
            if (value.length >= 2) {
                val first = value.first()
                val last = value.last()
                if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
                    value = value.substring(1, value.length - 1)
                }
            }
            return value
        }

        /**
         * Reads the config from a JSON string (stored in Settings.Secure).
         * Also handles legacy prop-format strings in case an old value is present.
         */
        private fun readConfigData(content: String): Map<String, String> {
            return try {
                val result = mutableMapOf<String, String>()
                val trimmed = content.removePrefix("\uFEFF").trim()
                val jsonCandidate = stripLeadingJsonComments(trimmed)
                if (jsonCandidate.startsWith("{")) {
                    val json = JSONObject(stripJsonCommentsAndTrailingCommas(jsonCandidate))
                    json.keys().forEach { key -> result[key] = json.optString(key, "") }
                } else {
                    trimmed.lines().forEach { line ->
                        var l = line.trim()
                        if (l.isNotEmpty() && !l.startsWith("#") && !l.startsWith("//")) {
                            if (l.startsWith("export ")) l = l.removePrefix("export ").trim()
                            val eq = l.indexOf('=')
                            if (eq > 0) {
                                val key = l.substring(0, eq).trim()
                                val value = stripPropValue(l.substring(eq + 1).trim())
                                if (key.isNotEmpty() && value.isNotEmpty()) result[key] = value
                            }
                        }
                    }
                }
                result
            } catch (e: Exception) {
                Log.e(TAG, "Failed to read config", e)
                emptyMap()
            }
        }

        private fun promoteCanonicalPifFields(json: JSONObject) {
            val aliases = mapOf(
                "FINGERPRINT" to listOf("fingerprint", "ro.build.fingerprint", "build.fingerprint"),
                "SECURITY_PATCH" to listOf(
                    "security_patch", "ro.build.version.security_patch",
                    "ro.vendor.build.security_patch"
                ),
                "MODEL" to listOf("model", "ro.product.model"),
                "MANUFACTURER" to listOf("manufacturer", "ro.product.manufacturer"),
                "BRAND" to listOf("brand", "ro.product.brand"),
                "PRODUCT" to listOf("product", "ro.product.name"),
                "DEVICE" to listOf("device", "ro.product.device"),
                "ID" to listOf("id", "ro.build.id"),
                "RELEASE" to listOf("release", "ro.build.version.release"),
                "DEVICE_INITIAL_SDK_INT" to listOf(
                    "device_initial_sdk_int", "api_level",
                    "ro.product.first_api_level", "ro.board.first_api_level"
                ),
            )
            for ((target, candidates) in aliases) {
                if (json.optString(target, "").isNotBlank()) continue
                val promoted = candidates.firstNotNullOfOrNull { key ->
                    json.optString(key, "").trim().takeIf { it.isNotEmpty() }
                }
                if (promoted != null) {
                    json.put(target, promoted)
                }
            }
        }

        /**
         * Normalises an imported PIF payload (JSON, JSONC, or prop-format) to a strict JSON
         * string suitable for storage in Settings.Secure.
         */
        private fun normalizePifPayload(raw: String): String {
            val trimmed = raw.removePrefix("\uFEFF").trim()
            if (trimmed.isEmpty()) return "{}"
            val jsonCandidate = stripLeadingJsonComments(trimmed)
            if (jsonCandidate.startsWith("{")) {
                val json = JSONObject(stripJsonCommentsAndTrailingCommas(jsonCandidate))
                promoteCanonicalPifFields(json)
                return json.toString(2)
            }
            val json = JSONObject()
            trimmed.lines().forEach { line ->
                var stripped = line.trim()
                if (stripped.isEmpty() || stripped.startsWith("#") || stripped.startsWith("//")) return@forEach
                if (stripped.startsWith("export ")) stripped = stripped.removePrefix("export ").trim()
                val eq = stripped.indexOf('=')
                if (eq > 0) {
                    val key = stripped.substring(0, eq).trim()
                    val value = stripPropValue(stripped.substring(eq + 1).trim())
                    if (key.isNotEmpty() && value.isNotEmpty()) json.put(key, value)
                }
            }
            promoteCanonicalPifFields(json)
            return json.toString(2)
        }

        private fun parseAutomaticProfile(raw: String, device: String): PifFetchResult.Success {
            val fields = readConfigData(raw)
            val fingerprint = fields["FINGERPRINT"].orEmpty()
            val parts = Regex(
                """google/(${device}_beta)/($device):(CANARY|DEV|[0-9]+(?:\.[0-9]+)?)/([A-Za-z0-9._-]+)/([A-Za-z0-9._-]+):user/release-keys"""
            ).matchEntire(fingerprint) ?: error("Invalid Pixel fingerprint")
            val model = fields["MODEL"].orEmpty().ifEmpty { DEVICE_MODEL_MAP[device] ?: device }
            require(fields["MANUFACTURER"].equals("Google", ignoreCase = true)) { "Invalid manufacturer" }
            val patch = fields["SECURITY_PATCH"].orEmpty()
            LocalDate.parse(patch)
            val configuredSdk = fields["DEVICE_INITIAL_SDK_INT"]?.toIntOrNull()
            require(configuredSdk != null && configuredSdk in 21..100) { "Invalid initial SDK" }
            val initialSdk = if (device in DEVICE_INITIAL_SDK) initialSdkIntFor(device) else configuredSdk.toString()
            val id = parts.groupValues[4]
            val release = parts.groupValues[3]
            val resolvedRelease = if (release.all { it.isDigit() || it == '.' }) {
                release
            } else {
                releaseForBuildId(id)
            }
            val json = JSONObject().apply {
                put("TYPE", "user")
                put("TAGS", "release-keys")
                put("ID", id)
                put("BRAND", "google")
                put("DEVICE", device)
                put("FINGERPRINT", fingerprint)
                put("MANUFACTURER", "Google")
                put("MODEL", model)
                put("PRODUCT", parts.groupValues[1])
                put("RELEASE", resolvedRelease)
                put("SECURITY_PATCH", patch)
                put("DEVICE_INITIAL_SDK_INT", initialSdk)
            }
            return PifFetchResult.Success(model, json)
        }

        private fun fetchAutomaticPif(): PifFetchResult {
            // JerryManager uses this feed and retries downloads, not integrity verdicts.
            val sources = listOf(
                "https://raw.githubusercontent.com/KOWX712/PlayIntegrityFix/bot/device_prop",
                "https://fastly.jsdelivr.net/gh/KOWX712/PlayIntegrityFix@bot/device_prop"
            )
            for (device in MAINLINE_AUTO_DEVICES.take(5)) {
                for (source in sources) {
                    try {
                        val connection = URL("$source/${device}_beta.prop").openConnection().apply {
                            connectTimeout = 10000
                            readTimeout = 10000
                        }
                        val raw = connection.getInputStream().use { input ->
                            val bytes = input.readNBytes(16385)
                            require(bytes.size <= 16384) { "Profile too large" }
                            String(bytes, StandardCharsets.UTF_8)
                        }
                        return parseAutomaticProfile(raw, device)
                    } catch (_: Exception) {
                        continue
                    }
                }
            }
            val (devices, apiKey) = fetchAvailableCanaryDevices()
            if (!apiKey.isNullOrEmpty()) {
                val ordered = devices.filter { it.device in MAINLINE_AUTO_DEVICES } +
                    devices.filter { it.device !in MAINLINE_AUTO_DEVICES }
                for (device in ordered.take(4)) {
                    val result = buildCanaryPifFromDevice(device, apiKey)
                    if (result is PifFetchResult.Success) {
                        result.pifData.put(
                            "DEVICE_INITIAL_SDK_INT",
                            initialSdkIntFor(device.device)
                        )
                        return result
                    }
                }
            }
            return PifFetchResult.Error("Could not fetch a profile. Current configuration kept.")
        }

        private fun fetchPartialUrl(url: String, maxBytes: Int): String {
            val conn = URL(url).openConnection()
            conn.connectTimeout = 15000
            conn.readTimeout = 15000
            conn.getInputStream().use { input ->
                val buf = ByteArray(512)
                val sb = StringBuilder()
                var total = 0
                while (total < maxBytes) {
                    val read = input.read(buf)
                    if (read == -1) break
                    sb.append(String(buf, 0, read, StandardCharsets.ISO_8859_1))
                    total += read
                }
                return sb.toString()
            }
        }

        data class PifDevice(
            val product: String,
            val device: String,
            val model: String,
            val otaUrl: String,
        )

        private sealed class PifFetchResult {
            data class Success(val model: String, val pifData: JSONObject) : PifFetchResult()
            data class Error(val message: String) : PifFetchResult()
        }

        private fun readUrl(url: String): String {
            val conn = URL(url).openConnection().apply {
                connectTimeout = 10000
                readTimeout = 10000
            }
            return conn.getInputStream().bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
        }

        private fun fetchKnownVersions(): List<Int> {
            val versionsHtml = readUrl("$GOOGLE_URL/about/versions")
            val knownVersions = Regex("""(?:https://developer\.android\.com)?/about/versions/(\d+)""")
                .findAll(versionsHtml).map { it.groupValues[1].toInt() }.toSet().sortedDescending()
            val maxVersion = knownVersions.firstOrNull() ?: return emptyList()
            return listOf(maxVersion + 1) + knownVersions
        }

        private fun fetchOtaDevices(path: String): List<PifDevice>? = try {
            val otaHtml = readUrl("$GOOGLE_URL/about/versions/$path/download-ota")
            val otaList = Regex("""href="(https://dl\.google\.com/[^"]*ota/([^/"]+_beta)[^"]*?)"""")
                .findAll(otaHtml).map { it.groupValues[1] to it.groupValues[2] }.toList()
            if (otaList.isEmpty()) null else {
                val devices = mutableListOf<PifDevice>()
                val seen = mutableSetOf<String>()
                for ((otaUrl, product) in otaList) {
                    val device = product.replace("_beta", "")
                    if (!seen.add(device)) continue
                    val model = DEVICE_MODEL_MAP[device] ?: device
                    devices.add(PifDevice(product, device, model, otaUrl))
                }
                devices.ifEmpty { null }
            }
        } catch (_: Exception) { null }

        /**
         * Phase 1a: Scrape base release beta OTAs, merging older versions for dropped
         * devices such as Pixel 6 / 6 Pro / 6a.
         */
        private fun fetchAvailableDevices(): List<PifDevice> {
            val versions = fetchKnownVersions()
            if (versions.isEmpty()) return emptyList()

            val merged = linkedMapOf<String, PifDevice>()
            var versionsWithDevices = 0
            for (version in versions) {
                val list = fetchOtaDevices("$version") ?: continue
                versionsWithDevices++
                for (d in list) merged.putIfAbsent(d.device, d)
                if ("oriole" in merged || versionsWithDevices >= 2) break
            }
            return sortDevices(merged.values)
        }

        /**
         * Phase 1b: Scrape QPR beta OTAs, merging older versions for dropped devices such as
         * Pixel 6 / 6 Pro / 6a.
         */
        private fun fetchAvailableQprDevices(): List<PifDevice> {
            val versions = fetchKnownVersions()
            if (versions.isEmpty()) return emptyList()

            val merged = linkedMapOf<String, PifDevice>()
            var versionsWithDevices = 0
            for (version in versions) {
                val linkedQpr = try {
                    Regex("""href="/about/versions/$version/qpr(\d+)/download""")
                        .findAll(readUrl("$GOOGLE_URL/about/versions/$version"))
                        .map { it.groupValues[1].toInt() }.toSet()
                } catch (_: Exception) { emptySet() }

                var foundInVersion = false
                for (qpr in (linkedQpr + (1..MAX_QPR)).sortedDescending()) {
                    val list = fetchOtaDevices("$version/qpr$qpr") ?: continue
                    foundInVersion = true
                    for (d in list) merged.putIfAbsent(d.device, d)
                    break
                }
                if (foundInVersion) versionsWithDevices++
                if (merged.isNotEmpty() && ("oriole" in merged || versionsWithDevices >= 2)) break
            }
            return sortDevices(merged.values)
        }

        private fun releaseForBuildId(buildId: String?): String {
            val id = buildId.orEmpty()
            return when {
                listOf("AP1", "AP2", "UP1", "UD1", "UQ1").any { id.startsWith(it) } -> "14"
                listOf("AP3", "AP4", "BP1", "VP1").any { id.startsWith(it) } -> "15"
                listOf("BP2", "BP3", "BP4", "WP1", "WP2").any { id.startsWith(it) } -> "16"
                listOf("DP1", "DP2", "DP3", "DP4").any { id.startsWith(it) } -> "18"
                else -> "17"
            }
        }

        /**
         * Phase 2: Fetch OTA metadata for a specific device and build pif JSON.
         */
        private fun buildPifFromDevice(pifDevice: PifDevice): PifFetchResult {
            try {
                val partial = fetchPartialUrl(pifDevice.otaUrl, 4096)

                val fingerprint = Regex("""post-build=(.*)""").find(partial)?.groupValues?.get(1)?.trim()
                    ?: return PifFetchResult.Error("Could not extract fingerprint")
                val securityPatch = Regex("""security-patch-level=(.*)""").find(partial)?.groupValues?.get(1)?.trim()
                    ?: return PifFetchResult.Error("Could not extract security patch")

                val fpParts = fingerprint.split("/")
                val buildId = fpParts.getOrNull(3) ?: ""
                val fpRelease = fpParts.getOrNull(2)?.substringAfter(":", "").orEmpty()
                val release = if (fpRelease.isNotEmpty()
                    && fpRelease.all { it.isDigit() || it == '.' }
                ) {
                    fpRelease
                } else {
                    releaseForBuildId(buildId)
                }

                val pifJson = JSONObject().apply {
                    put("TYPE", "user")
                    put("TAGS", "release-keys")
                    put("ID", buildId)
                    put("BRAND", "google")
                    put("DEVICE", pifDevice.device)
                    put("FINGERPRINT", fingerprint)
                    put("MANUFACTURER", "Google")
                    put("MODEL", pifDevice.model)
                    put("PRODUCT", pifDevice.product)
                    put("RELEASE", release)
                    put("SECURITY_PATCH", securityPatch)
                    put("DEVICE_INITIAL_SDK_INT", initialSdkIntFor(pifDevice.device))
                }
                return PifFetchResult.Success(pifDevice.model, pifJson)
            } catch (e: Exception) {
                return PifFetchResult.Error("Failed: ${e.message}")
            }
        }

        private fun fetchAvailableCanaryDevices(): Pair<List<PifDevice>, String?> {
            try {
                val versions = fetchKnownVersions()
                if (versions.isEmpty()) return emptyList<PifDevice>() to null

                val rowPattern = Regex(
                    """<tr id="([^"]+)">\s*<td[^>]*>([^<]+)</td>""",
                    RegexOption.DOT_MATCHES_ALL
                )
                val apiKeyRegex = Regex("""AIza[0-9A-Za-z_-]{35}""")

                val merged = linkedMapOf<String, PifDevice>()
                var versionsWithDevices = 0
                var apiKey: String? = null

                for (version in versions) {
                    try {
                        val latestHtml = readUrl("$GOOGLE_URL/about/versions/$version")
                        val pages = Regex(
                            """href="(/about/versions/$version(?:/qpr(\d+))?/download(?:-ota)?)""""
                        ).findAll(latestHtml)
                            .map { it.groupValues[1] to (it.groupValues[2].toIntOrNull() ?: 0) }
                            .toList()
                        if (pages.isEmpty()) continue

                        val newestQpr = pages.maxOf { it.second }
                        val devices = pages.filter { it.second == newestQpr }
                            .map { it.first }
                            .distinct()
                            .mapNotNull { path ->
                                try {
                                    val html = readUrl("$GOOGLE_URL$path")
                                    val list = mutableListOf<PifDevice>()
                                    val seen = mutableSetOf<String>()
                                    rowPattern.findAll(html).forEach { match ->
                                        val device = match.groupValues[1]
                                        if (!seen.add(device)) return@forEach
                                        val model = match.groupValues[2].trim()
                                            .ifEmpty { DEVICE_MODEL_MAP[device] ?: device }
                                        list.add(
                                            PifDevice(
                                                product = "${device}_beta",
                                                device = device,
                                                model = model,
                                                otaUrl = "",
                                            )
                                        )
                                    }
                                    list.ifEmpty { null }
                                } catch (_: Exception) { null }
                            }
                            .maxByOrNull { it.size }
                            .orEmpty()

                        if (devices.isEmpty()) continue
                        versionsWithDevices++
                        for (d in devices) merged.putIfAbsent(d.device, d)

                        if (apiKey == null) {
                            val flashHtml = readUrl(FLASH_URL)
                            val clientConfig = Regex("""data-client-config="([^"]*)"""")
                                .find(flashHtml)?.groupValues?.get(1)
                            apiKey = clientConfig?.let { apiKeyRegex.find(it)?.value }
                                ?: apiKeyRegex.find(flashHtml)?.value
                        }

                        if ("oriole" in merged || versionsWithDevices >= 2) {
                            return sortDevices(merged.values) to apiKey
                        }
                    } catch (_: Exception) { continue }
                }

                return sortDevices(merged.values) to apiKey
            } catch (e: Exception) {
                Log.e(TAG, "Canary device fetch failed", e)
                return emptyList<PifDevice>() to null
            }
        }

        private fun buildCanaryPifFromDevice(pifDevice: PifDevice, apiKey: String): PifFetchResult {
            try {
                if (apiKey.isEmpty()) return PifFetchResult.Error("Flash Tool API key unavailable")

                val buildsUrl = "$FLASH_API?product=${pifDevice.product}&key=$apiKey"
                val buildsConn = URL(buildsUrl).openConnection().apply {
                    setRequestProperty("Referer", FLASH_URL)
                    setRequestProperty("X-Goog-Api-Key", apiKey)
                    connectTimeout = 15000
                    readTimeout = 15000
                }
                val buildsJson = buildsConn.getInputStream().use {
                    it.readBytes().toString(StandardCharsets.UTF_8)
                }

                val root = JSONObject(buildsJson)
                val buildsArray = root.optJSONArray("flashstationBuild")
                    ?: return PifFetchResult.Error("No flashstationBuild array in Flash Tool response")

                var id: String? = null
                var incremental: String? = null
                var canaryId: String? = null
                var bestRank = -1L

                for (i in 0 until buildsArray.length()) {
                    val b = buildsArray.optJSONObject(i) ?: continue
                    val meta = b.optJSONObject("previewMetadata") ?: continue
                    if (!meta.optBoolean("canary")) continue

                    val rc = b.optString("releaseCandidateName")
                    val bid = b.optString("buildId")
                    if (rc.isEmpty() || bid.isEmpty()) continue

                    val rank = bid.toLongOrNull() ?: 0L
                    if (bestRank < 0L || rank > bestRank) {
                        bestRank = rank
                        id = rc
                        incremental = bid
                        canaryId = meta.optString("id").takeIf { it.contains("canary-") }
                    }
                }

                if (id == null || incremental == null) {
                    return PifFetchResult.Error("No canary build found for ${pifDevice.product}")
                }

                val fingerprint =
                    "google/${pifDevice.product}/${pifDevice.device}:CANARY/$id/$incremental:user/release-keys"

                val canaryMonth = canaryId?.let {
                    Regex("""canary-(\d{4})(\d{2})""").find(it)?.let { m ->
                        "${m.groupValues[1]}-${m.groupValues[2]}"
                    }
                } ?: return PifFetchResult.Error("Failed to derive canary month id")

                val securityPatch = try {
                    val bulletinHtml = readUrl(PIXEL_BULLETIN_URL)
                    Regex("""<td>($canaryMonth-\d{2})</td>""").find(bulletinHtml)?.groupValues?.get(1)
                        ?: "$canaryMonth-05"
                } catch (e: Exception) {
                    Log.d(TAG, "Bulletin fetch failed, using estimated patch: ${e.message}")
                    "$canaryMonth-05"
                }

                val pifJson = JSONObject().apply {
                    put("TYPE", "user")
                    put("TAGS", "release-keys")
                    put("ID", id)
                    put("BRAND", "google")
                    put("DEVICE", pifDevice.device)
                    put("FINGERPRINT", fingerprint)
                    put("MANUFACTURER", "Google")
                    put("MODEL", pifDevice.model)
                    put("PRODUCT", pifDevice.product)
                    put("RELEASE", releaseForBuildId(id))
                    put("SECURITY_PATCH", securityPatch)
                    put("DEVICE_INITIAL_SDK_INT", initialSdkIntFor(pifDevice.device))
                }

                return PifFetchResult.Success(pifDevice.model, pifJson)
            } catch (e: Exception) {
                return PifFetchResult.Error("Failed: ${e.message}")
            }
        }
    }
}
