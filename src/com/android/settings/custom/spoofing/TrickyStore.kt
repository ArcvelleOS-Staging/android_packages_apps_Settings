/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.custom.spoofing

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.UserHandle
import android.provider.Settings
import android.util.Base64
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import androidx.preference.Preference
import com.android.internal.logging.nano.MetricsProto
import com.android.settings.R
import com.android.settings.SettingsPreferenceFragment
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class TrickyStore : SettingsPreferenceFragment() {

    private var rkpController: DuckRkpPreferenceController? = null

    private val keyboxPicker = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                lifecycleScope.launch {
                    val context = requireContext()
                    val imported = withContext(Dispatchers.IO) {
                        runCatching {
                            val bytes = context.contentResolver.openInputStream(uri)?.use {
                                it.readNBytes(1024 * 1024 + 1)
                            } ?: throw IllegalArgumentException("Cannot read keybox")
                            require(bytes.size <= 1024 * 1024) { "Keybox is too large" }
                            ActivityManager.getService().setSpoofTrickyStoreKeyBox(
                                Base64.encodeToString(bytes, Base64.NO_WRAP))
                        }
                    }
                    if (!isAdded) return@launch
                    imported.fold(
                        onSuccess = {
                            killGms()
                            toast(getString(R.string.ts_keybox_imported))
                            refreshStatus()
                        },
                        onFailure = { toast(getString(R.string.ts_failed, it.message ?: "")) }
                    )
                }
            }
        }
    }

    private val targetPicker = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                lifecycleScope.launch {
                    val context = requireContext()
                    try {
                        withContext(Dispatchers.IO) {
                            val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                                input.readNBytes(MAX_TARGETS_BYTES + 1)
                            } ?: throw IllegalArgumentException("Cannot read target list")
                            require(bytes.size <= MAX_TARGETS_BYTES) { "Target list is too large" }
                            val text = StandardCharsets.UTF_8.newDecoder()
                                .onMalformedInput(CodingErrorAction.REPORT)
                                .onUnmappableCharacter(CodingErrorAction.REPORT)
                                .decode(ByteBuffer.wrap(bytes))
                                .toString()
                            check(
                                Settings.Secure.putString(
                                    context.contentResolver,
                                    TARGET_KEY,
                                    text
                                )
                            ) { "Could not save target list" }
                        }
                        if (!isAdded) return@launch
                        toast(getString(R.string.ts_target_list_imported))
                        refreshStatus()
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (isAdded) toast(getString(R.string.ts_failed, e.message ?: ""))
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        addPreferencesFromResource(R.xml.tricky_store)
        rkpController = DuckRkpPreferenceController(this) { refreshStatus() }.also { it.start() }
        findPreference<Preference>("ts_import_keybox")?.isEnabled =
            UserHandle.myUserId() == UserHandle.USER_SYSTEM

        findPreference<Preference>("ts_import_keybox")?.setOnPreferenceClickListener {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            }
            keyboxPicker.launch(intent)
            true
        }

        findPreference<Preference>("ts_delete_keybox")?.setOnPreferenceClickListener {
            showDeleteKeyboxDialog()
            true
        }

        findPreference<Preference>("ts_security_patch")?.setOnPreferenceClickListener {
            showPatchDateDialog()
            true
        }

        findPreference<Preference>("ts_import_targets")?.setOnPreferenceClickListener {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "text/*"
            }
            targetPicker.launch(intent)
            true
        }

        refreshStatus()
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    private fun refreshStatus() {
        val keyboxExists = !Settings.Secure.getString(
            requireContext().contentResolver, KEYBOX_KEY
        ).isNullOrEmpty() || rkpController?.hasKeybox == true

        val targetContent = Settings.Secure.getString(requireContext().contentResolver, TARGET_KEY)
        val targets = TrickyStoreAppSettings.parseTargetList(targetContent)
        val targetCount = targets.size

        findPreference<Preference>("ts_import_keybox")?.summary =
            when {
                rkpController?.hasGeneratedKeybox == true -> getString(
                    if (rkpController?.isRkpActive == true) R.string.ts_rkp_keybox_stored
                    else R.string.ts_rkp_keybox_stored_inactive
                )
                keyboxExists -> getString(R.string.ts_keybox_installed)
                else -> getString(R.string.ts_no_keybox)
            }

        findPreference<Preference>("ts_delete_keybox")?.isEnabled =
            keyboxExists && UserHandle.myUserId() == UserHandle.USER_SYSTEM

        findPreference<Preference>("ts_manage_targets")?.summary =
            if (targetCount > 0) getString(R.string.ts_target_apps_count, targetCount)
            else getString(R.string.ts_no_targets)

        val patchDate = Settings.Secure.getString(requireContext().contentResolver, PATCH_KEY)
        findPreference<Preference>("ts_security_patch")?.summary =
            if (!patchDate.isNullOrEmpty()) patchDate
            else getString(R.string.ts_no_patch)

        findPreference<Preference>("ts_verification_mode")?.summary = buildVerificationSummary()
    }

    private fun buildVerificationSummary(): String {
        val content = Settings.Secure.getString(
            requireContext().contentResolver, TARGET_KEY
        ) ?: return getString(R.string.ts_verification_mode_auto)

        val targets = TrickyStoreAppSettings.parseTargetList(content)
        if (targets.isEmpty()) return getString(R.string.ts_verification_mode_auto)

        val counts = targets.values.groupingBy { it }.eachCount()
        return buildList {
            counts[TargetMode.AUTO]?.let { add(getString(R.string.ts_verification_auto_count, it)) }
            counts[TargetMode.CERT_GEN]?.let { add(getString(R.string.ts_verification_cert_count, it)) }
            counts[TargetMode.LEAF_HACK]?.let { add(getString(R.string.ts_verification_leaf_count, it)) }
            counts[TargetMode.SKIP]?.let { add(getString(R.string.ts_verification_skip_count, it)) }
        }.joinToString(" · ")
    }

    private fun showDeleteKeyboxDialog() {
        AlertDialog.Builder(requireContext())
            .setIcon(R.drawable.ic_delete)
            .setTitle(R.string.ts_delete_keybox_title)
            .setMessage(R.string.ts_delete_keybox_message)
            .setPositiveButton(R.string.delete) { _, _ ->
                lifecycleScope.launch {
                    val deleted = withContext(Dispatchers.IO) {
                        runCatching { ActivityManager.getService().setSpoofTrickyStoreKeyBox("") }
                    }
                    if (!isAdded) return@launch
                    deleted.fold(
                        onSuccess = {
                            killGms()
                            toast(getString(R.string.ts_keybox_deleted))
                            refreshStatus()
                        },
                        onFailure = { toast(getString(R.string.ts_failed, it.message ?: "")) }
                    )
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun showPatchDateDialog() {
        val current = Settings.Secure.getString(requireContext().contentResolver, PATCH_KEY) ?: ""
        val input = android.widget.EditText(requireContext()).apply {
            setText(current)
            hint = getString(R.string.ts_patch_date_hint)
            inputType = android.text.InputType.TYPE_CLASS_TEXT
            val inset = (16 * resources.displayMetrics.density).toInt()
            setPaddingRelative(inset, inset / 2, inset, inset / 2)
        }
        val dialog = AlertDialog.Builder(requireContext())
            .setIcon(R.drawable.ic_settings_about_device)
            .setTitle(R.string.ts_security_patch)
            .setView(input)
            .setPositiveButton(android.R.string.ok, null)
            .setNegativeButton(android.R.string.cancel, null)
            .setNeutralButton(R.string.delete) { _, _ ->
                if (!Settings.Secure.putString(
                        requireContext().contentResolver, PATCH_KEY, "")) {
                    toast(getString(R.string.ts_failed, "Could not clear patch date"))
                    return@setNeutralButton
                }
                refreshStatus()
            }
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val value = input.text.toString().trim()
                if (value.isNotEmpty() && !value.matches(Regex("""\d{4}-\d{2}-\d{2}"""))) {
                    toast(getString(R.string.ts_invalid_patch_date))
                    return@setOnClickListener
                }
                if (!Settings.Secure.putString(
                        requireContext().contentResolver, PATCH_KEY, value)) {
                    toast(getString(R.string.ts_failed, "Could not save patch date"))
                    return@setOnClickListener
                }
                refreshStatus()
                dialog.dismiss()
            }
            if (current.isEmpty()) {
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).isEnabled = false
            }
        }

        dialog.show()
    }

    private fun killGms() {
        try {
            val am = requireContext().getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            am.forceStopPackage(VENDING_PACKAGE)
            am.forceStopPackage(DROIDGUARD_PACKAGE)
            am.forceStopPackage(GMS_PACKAGE)
            am.forceStopPackage(RKPD_PACKAGE)
            // Clear Play Store's cached attestation results so the new
            // keybox/config takes effect immediately (mirrors Specter's gms.sh).
            requireContext().packageManager.clearApplicationUserData(
                VENDING_PACKAGE, null)
        } catch (_: Exception) {}
    }

    private fun toast(msg: String) =
        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()

    override fun getMetricsCategory(): Int = MetricsProto.MetricsEvent.VIEW_UNKNOWN

    companion object {
        private const val KEYBOX_KEY = "spoof_trickystore_keybox"
        private const val TARGET_KEY = TrickyStoreAppSettings.TARGET_KEY
        internal const val PATCH_KEY = "spoof_trickystore_patch"
        private const val VENDING_PACKAGE = "com.android.vending"
        private const val DROIDGUARD_PACKAGE = "com.google.android.gms.unstable"
        private const val GMS_PACKAGE = "com.google.android.gms"
        private const val RKPD_PACKAGE = "com.google.android.rkpdapp"
        private const val MAX_TARGETS_BYTES = 256 * 1024
    }
}
