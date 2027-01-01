/*
 * SPDX-FileCopyrightText: 2026 kenway214
 * SPDX-License-Identifier: Apache-2.0
 */

@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)

package com.android.settings.custom.obscura

import android.app.Activity
import android.app.ActivityManager
import android.app.ObscuraManager
import android.app.role.RoleManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.os.UserHandle
import android.util.Log
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import android.widget.Toolbar
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InvertColors
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.android.internal.logging.nano.MetricsProto
import com.android.settings.R
import com.android.settings.SettingsPreferenceFragment
import com.android.settings.custom.BalancedActions
import com.android.settings.custom.spoofing.APP_ICON_SIZE_CARD
import com.android.settings.custom.spoofing.APP_ICON_SIZE_LIST
import com.android.settings.custom.spoofing.AppIconOrPlaceholder
import com.android.settings.custom.spoofing.SectionLabel
import com.android.settings.custom.spoofing.SpoofingAnimatedVisibility
import com.android.settings.custom.spoofing.SpoofingEmptyState
import com.android.settings.custom.spoofing.SpoofingLoadingBox
import com.android.settings.custom.spoofing.SystemAppBadge
import com.android.settingslib.spa.framework.theme.SettingsTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

private val MANAGED_SPOOF_SETTINGS = setOf(
    "adb_enabled",
    "development_settings_enabled",
    "adb_wifi_enabled",
    "mock_location",
    "hidden_api_policy",
    "package_verifier_user_consent",
    "verify_apps_over_usb",
    "verifier_verify_adb_installs",
    "accessibility_enabled",
    "accessibility_display_inversion_enabled",
    "default_input_method",
)

private fun groupedItemShape(index: Int, count: Int): Shape {
    val outer = 26.dp
    val inner = 5.dp
    return when {
        count <= 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(
            topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner,
        )
        index == count - 1 -> RoundedCornerShape(
            topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer,
        )
        else -> RoundedCornerShape(inner)
    }
}

data class ObscuraAppEntry(
    val packageName: String,
    val label: String,
    val icon: Drawable?,
    val isSystem: Boolean = false,
    val hasLauncherActivity: Boolean = true,
    var isHidden: Boolean = false,
    var isLauncherHidden: Boolean = false,
    var isIsolated: Boolean = false,
    var isPlayStoreDetached: Boolean = false,
    var scopeMode: Int = ObscuraManager.SCOPE_MODE_DISABLED,
    var scopeList: Set<String> = emptySet(),
    var whitelistKeepSystem: Boolean = true,
    var restrictInternet: Boolean = false,
    var restrictStorage: Boolean = false,
    var forceDataIsolation: Boolean = false,
    var spoofAdb: Boolean = false,
    var spoofDevOptions: Boolean = false,
    var spoofWirelessDebug: Boolean = false,
    var spoofMockLocation: Boolean = false,
    var spoofHiddenApiPolicy: Boolean = false,
    var spoofPkgVerifier: Boolean = false,
    var spoofUsbVerify: Boolean = false,
    var spoofAdbInstallVerify: Boolean = false,
    var spoofAccessibility: Boolean = false,
    var spoofInversion: Boolean = false,
    var spoofInputMethod: Boolean = false,
    val extraSpoofSettings: Set<String> = emptySet(),
    val extraRestrictedGids: Set<Int> = emptySet(),
)

private val EXCLUDED_SUFFIXES = listOf(
    ".auto_generated", ".appsearch", ".backup", ".carrier",
    ".cellbroadcast", ".cts", ".federated", ".ims", ".overlay",
    ".qti", ".qualcomm", ".resources", ".systemui.clocks",
    ".systemui.plugin", ".theme", ".iconpack",
)

enum class PresetCategory(val label: String) {
    ALL("All"),
    ROOT("Root & Managers"),
    PRIVACY_MODS("Mods & Privacy"),
    DETECTORS("Detectors"),
    TOOLS("File & Dev Tools"),
    SHIZUKU("Shizuku / Dhizuku"),
}

private val ROOT_MANAGERS_PACKAGES = setOf(
    "com.topjohnwu.magisk",
    "io.github.vvb2060.magisk",
    "io.github.huskydg.magisk",
    "me.weishu.kernelsu",
    "com.rifsxd.ksu",
    "com.rifsxd.ksunext",
    "com.resukisu.resukisu",
    "com.sukisu.ultra",
    "io.github.a13e300.ksuwebui",
    "bmax.apatch",
    "me.bmax.apatch",
    "me.garfieldhan.apatch",
    "org.apatch",
    "com.dergoogler.mmrl",
    "com.fox2code.mmm",
    "org.lsposed.manager",
    "org.lsposed.lspd",
    "org.meowcat.edxposed.manager",
    "de.robv.android.xposed.installer",
    "com.solohsu.android.edxp.manager",
    "com.koushikdutta.superuser",
    "eu.chainfire.supersu",
    "com.noshufou.android.su",
    "me.jsonet.jshook",
    "com.simo.fhook",
    "com.omarea.vtools",
)

private val MODS_PRIVACY_PACKAGES = setOf(
    "com.drdisagree.iconify",
    "com.xayah.databackup",
    "com.machiav3lli.backup",
    "org.adaway",
    "me.itejo443.bindhosts",
    "be.mygod.vpnhotspot",
    "com.jhc.detach",
    "ua.polodarb.gmsflags",
    "ua.polodarb.gmsflags.reborn",
    "mattecarra.accapp",
    "com.softwarebakery.drivedroid",
    "me.twrp.twrpapp",
    "james.dsp",
    "flar2.exkernelmanager",
    "com.franco.kernel",
    "com.smartpack.kernelmanager",
    "com.smartpack.busyboxinstaller",
    "id.xms.xtrakernelmanager",
    "com.rve.rvkernelmanager",
    "ccc71.st.cpu",
    "com.lybxlpsv.kernelmanager",
    "com.html6405.boefflakernelconfig",
    "com.umang96.radon",
    "com.sunilpaulmathew.debloater",
    "com.paget96.lsandroid",
    "org.fdroid.fdroid.privileged",
    "chelpus.hook",
    "com.chelpus.lackypatch",
    "com.dimonvideo.luckypatcher",
    "com.formyhm.hma",
    "org.frknkrc44.hma_oss",
    "powersaver.pro",
    "io.chaldeaprjkt.gamespace",
    "org.droidspaces.app",
    "org.droidspaces",
    "com.ravindu.droidspaces",
    "io.github.ravindu644.droidspaces",
    "com.droidspace",
    "com.droidspaces",
    "com.oasisfeng.island",
    "net.typeblog.shelter",
    "com.lbe.parallel.intl",
    "com.parallel.space.lite",
    "com.valhalla.thor",
    "com.slash.batterychargelimit",
    "com.js.nowakelock",
    "com.mrsep.ttlchanger",
    "web1n.stopapp",
    "com.byyoung.setting",
    "x1125io.initdlight",
    "ru.nsu.bobrofon.easysshfs",
    "org.nuntius35.wrongpinshutdown",
    "com.bartixxx.opflashcontrol",
    "com.gitlab.giwiniswut.rwremount",
    "ca.mudar.fairphone.peaceofmind",
    "ru.evgeniy.dpitunnel",
    "simple.reboot.com",
    "de.buttercookie.simbadroid",
    "com.zinaro.cachecleanerwidget",
    "com.corphish.nightlight.generic",
    "tk.giesecke.phoenix",
    "at.or.at.plugoffairplane",
    "eu.roggstar.luigithehunter.batterycalibrate",
    "io.github.domi04151309.powerapp",
    "eu.roggstar.getmitokens",
    "com.garyodernichts.downgrader",
    "id.kuato.diskhealth",
)

private val DETECTOR_PACKAGES = setOf(
    "icu.nullptr.applistdetector",
    "com.zhenxi.hunter",
    "io.github.vvb2060.packagehunter",
    "io.github.vvb2060.mahoshojo",
    "io.github.huskydg.memorydetector",
    "org.akanework.checker",
    "com.reveny.nativecheck",
    "icu.nullptr.nativetest",
    "io.github.rabehx.securify",
    "com.byxiaorun.detector",
    "com.kimchangyoun.rootbeerFresh.sample",
    "com.androidfung.drminfo",
    "com.atominvention.rootchecker",
    "com.joeykrim.rootcheck",
    "com.longz.detector",
    "com.anycheck.app",
    "by.sheerboy.femboydetector",
    "com.lingqing.detector",
    "com.android.nativetest",
    "com.youhu.laifu",
    "wu.Rookie.Detector",
    "wu.Zygisk.Detector",
    "com.fkjc.zcro",
    "wu.keyChain.test",
    "at.persie0.root_detection_app",
    "at.austriao.fake_gps_detector_app",
    "io.ngankbakaa.lineage.detector",
    "com.dexprotector.detector.envchecks",
    "krypton.tbsafetychecker",
    "gr.nikolasspyr.integritycheck",
    "com.henrikherzig.playintegritychecker",
    "com.thend.integritychecker",
    "com.flinkapps.safteynet",
    "com.bryancandi.knoxcheck",
    "catch_.me_.if_.you_.can_",
    "com.chiteroman",
    "com.kikyps.crackme",
    "org.matrix.demo",
    "com.rem01gaming.disclosure",
    "luna.safe.luna",
    "com.AndroLua",
    "com.detect.mt",
    "io.liankong.riskdetector",
    "com.suisho.rc",
    "com.ahmed.security_tester",
    "id.my.pjm.qbcd_okr_dvii",
)

private val DEV_TOOLS_PACKAGES = setOf(
    "bin.mt.plus",
    "com.speedsoftware.rootexplorer",
    "com.lonelycatgames.Xplore",
    "me.zhanghai.android.files",
    "org.fossify.filemanager",
    "com.amaze.filemanager",
    "berserker.android.apps.sshdroid",
    "org.connectbot",
    "com.iamaner.oneclickfreeze",
    "com.shamanland.privatescreenshots",
    "com.devolutions.remotedesktopmanager",
    "com.anydesk.anydeskandroid",
    "com.carriez.flutter_hbb",
    "com.happymod.apk",
    "com.pd.pdhelper",
    "cm.aptoide.pt",
    "com.mayank.rucky",
    "org.csploit.android",
    "whid.usb.injector",
    "de.tu_darmstadt.seemoo.nexmon",
    "remote.hid.keyboard.client",
    "de.srlabs.snoopsnitch",
    "com.hijacker",
    "su.sniff.cepter",
    "com.rk.taskmanager",
    "com.emanuelef.remote_capture",
    "com.tortel.syslog",
    "com.tester.wpswpatester",
)

private val SHIZUKU_PACKAGES = setOf(
    "moe.shizuku.privileged.api",
    "com.rosan.dhizuku",
)

private fun getAppPresetCategory(packageName: String): PresetCategory? {
    if (ROOT_MANAGERS_PACKAGES.contains(packageName) ||
        packageName.endsWith(".magisk") ||
        packageName.contains(".apatch") ||
        packageName.startsWith("org.lsposed.") ||
        packageName.contains("kernelsu") ||
        packageName.contains(".ksu") ||
        packageName.contains("xposed")
    ) {
        return PresetCategory.ROOT
    }

    if (SHIZUKU_PACKAGES.contains(packageName) || packageName.startsWith("moe.shizuku.")) {
        return PresetCategory.SHIZUKU
    }

    if (DETECTOR_PACKAGES.contains(packageName) ||
        packageName.startsWith("me.garfieldhan.") ||
        packageName.contains("chunqiu") ||
        packageName.contains("chuqniu") ||
        packageName.endsWith(".duckdetector") ||
        packageName.endsWith(".keyattestation")
    ) {
        return PresetCategory.DETECTORS
    }

    if (DEV_TOOLS_PACKAGES.contains(packageName) ||
        packageName.startsWith("bin.mt.") ||
        packageName.startsWith("com.mixplorer") ||
        packageName.startsWith("nextapp.fx") ||
        packageName.startsWith("ru.zdevs.") ||
        packageName.startsWith("com.termux") ||
        packageName.startsWith("com.offsec.") ||
        packageName.startsWith("com.ghisler.")
    ) {
        return PresetCategory.TOOLS
    }

    if (MODS_PRIVACY_PACKAGES.contains(packageName) ||
        packageName.startsWith("dev.ukanth.ufirewall") ||
        packageName.endsWith(".viper4android") ||
        packageName.endsWith(".viperfx") ||
        packageName.startsWith("xzr.") ||
        packageName.startsWith("moe.xzr.") ||
        packageName.contains(".busybox") ||
        packageName.startsWith("com.drdisagree.iconify") ||
        packageName.startsWith("com.xayah.databackup") ||
        packageName.startsWith("com.smartpack.") ||
        packageName.contains("luckypatcher") ||
        packageName.contains("droidspace") ||
        packageName.contains("droidspaces")
    ) {
        return PresetCategory.PRIVACY_MODS
    }

    return null
}

private val ObscuraAppEntry.managedSpoofCount: Int
    get() = listOf(
        spoofAdb,
        spoofDevOptions,
        spoofWirelessDebug,
        spoofMockLocation,
        spoofHiddenApiPolicy,
        spoofPkgVerifier,
        spoofUsbVerify,
        spoofAdbInstallVerify,
        spoofAccessibility,
        spoofInversion,
        spoofInputMethod,
    ).count { it }

val ObscuraAppEntry.spoofCount: Int
    get() = managedSpoofCount + extraSpoofSettings.size

private val ObscuraAppEntry.spoofProgress: String
    get() = buildString {
        append(managedSpoofCount)
        append('/')
        append(MANAGED_SPOOF_SETTINGS.size)
        if (extraSpoofSettings.isNotEmpty()) {
            append(" +")
            append(extraSpoofSettings.size)
        }
    }

val ObscuraAppEntry.hasSpoof: Boolean
    get() = spoofCount > 0

val ObscuraAppEntry.isProtected: Boolean
    get() = scopeMode != ObscuraManager.SCOPE_MODE_DISABLED ||
        isIsolated ||
        isHidden ||
        isLauncherHidden ||
        isPlayStoreDetached ||
        hasSpoof ||
        extraRestrictedGids.isNotEmpty()

val ObscuraAppEntry.isConfigured: Boolean
    get() = isProtected ||
        scopeList.isNotEmpty() ||
        !whitelistKeepSystem ||
        restrictInternet ||
        restrictStorage ||
        forceDataIsolation

class ObscuraAppSettings : SettingsPreferenceFragment() {

    private val reloadTrigger = mutableStateOf(0)
    private val mutationMutex = Mutex()
    private var detailBackAction: (() -> Unit)? = null
    private var detailResetAction: (() -> Unit)? = null

    private val exportLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) performExport(uri)
    }

    private val importLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            androidx.appcompat.app.AlertDialog.Builder(requireContext())
                .setTitle(R.string.obscura_backup_menu_import)
                .setMessage(R.string.obscura_import_confirm)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.obscura_backup_menu_import) { _, _ -> performImport(uri) }
                .show()
        }
    }

    private fun readTextFromUri(uri: Uri): String {
        val input = requireContext().contentResolver.openInputStream(uri)
            ?: error("Unable to open backup")
        return input.bufferedReader(Charsets.UTF_8).use { reader ->
            val text = StringBuilder()
            val buffer = CharArray(8192)
            while (true) {
                val count = reader.read(buffer)
                if (count < 0) break
                require(text.length + count <= 1024 * 1024) { "Backup is too large" }
                text.append(buffer, 0, count)
            }
            text.toString()
        }
    }

    private fun performExport(uri: Uri) {
        val context = requireContext()
        lifecycleScope.launch {
            val success = withContext(Dispatchers.IO) {
                mutationMutex.withLock {
                    runCatching {
                        val manager = context.getSystemService(ObscuraManager::class.java)
                            ?: error("Obscura is unavailable")
                        val config = manager.config
                        val formatted = JSONObject(config).toString(2).toByteArray(Charsets.UTF_8)
                        val output = context.contentResolver.openOutputStream(uri, "wt")
                            ?: error("Unable to open destination")
                        output.use { it.write(formatted) }
                    }.isSuccess
                }
            }
            if (isAdded) {
                Toast.makeText(
                    context,
                    if (success) R.string.obscura_backup_export_success
                    else R.string.obscura_backup_export_failed,
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    private fun performImport(uri: Uri) {
        val context = requireContext()
        lifecycleScope.launch {
            val success = withContext(Dispatchers.IO) {
                mutationMutex.withLock {
                    runCatching {
                        val manager = context.getSystemService(ObscuraManager::class.java)
                            ?: error("Obscura is unavailable")
                        manager.importConfig(readTextFromUri(uri))
                    }.isSuccess
                }
            }
            if (success) reloadTrigger.value += 1
            if (isAdded) {
                Toast.makeText(
                    context,
                    if (success) R.string.obscura_backup_import_success
                    else R.string.obscura_backup_import_failed,
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requireActivity().title = getString(R.string.obscura_title)
        setHasOptionsMenu(true)
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        if (detailBackAction != null) {
            if (detailResetAction != null) {
                menu.add(0, 3, 0, R.string.obscura_reset_app)
                    .setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER)
            }
        } else {
            menu.add(0, 1, 0, R.string.obscura_backup_menu_import)
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER)
            menu.add(0, 2, 0, R.string.obscura_backup_menu_export)
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER)
        }
        super.onCreateOptionsMenu(menu, inflater)
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            android.R.id.home -> {
                val back = detailBackAction
                if (back != null) {
                    back()
                    true
                } else {
                    super.onOptionsItemSelected(item)
                }
            }
            1 -> {
                importLauncher.launch(arrayOf("application/json", "*/*"))
                true
            }
            2 -> {
                exportLauncher.launch("obscura_backup.json")
                true
            }
            3 -> {
                detailResetAction?.invoke()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    override fun getMetricsCategory() = MetricsProto.MetricsEvent.VIEW_UNKNOWN

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = ComposeView(requireContext()).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
            SettingsTheme {
                ObscuraAppSettingsContent(
                    context = requireContext(),
                    activityProvider = { activity },
                    reloadKey = reloadTrigger.value,
                    saveMutex = mutationMutex,
                    onBindDetailBar = { back, reset ->
                        detailBackAction = back
                        detailResetAction = reset
                        activity?.invalidateOptionsMenu()
                    },
                )
            }
        }
    }
}

private enum class ObscuraListFilter(val label: String) {
    ALL("All"),
    PROTECTED("Protected"),
    CONFIGURED("Configured"),
    SCOPED("Scoped"),
    SPOOFED("Spoofed"),
    HIDDEN("Hidden"),
}

private enum class ObscuraDetailTab(
    val label: String,
    val icon: ImageVector,
) {
    SCOPE("Scope", Icons.Rounded.VisibilityOff),
    SPOOF("Spoof", Icons.Rounded.Security),
    SANDBOX("Sandbox", Icons.Rounded.Shield),
    CONCEAL("Conceal", Icons.Rounded.Lock),
}

@Composable
private fun ObscuraAppSettingsContent(
    context: Context,
    activityProvider: () -> Activity? = { null },
    reloadKey: Int = 0,
    saveMutex: Mutex,
    onBindDetailBar: ((() -> Unit)?, (() -> Unit)?) -> Unit = { _, _ -> },
) {
    val scope = rememberCoroutineScope()
    var refreshKey by remember { mutableStateOf(0) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showSystemApps by rememberSaveable { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }
    var selectedAppPackage by rememberSaveable { mutableStateOf<String?>(null) }
    var allApps by remember { mutableStateOf<List<ObscuraAppEntry>>(emptyList()) }

    val obscuraManager = remember {
        context.getSystemService(Context.OBSCURA_SERVICE) as? ObscuraManager
    }

    fun saveEntry(rawEntry: ObscuraAppEntry) {
        // Keep child isolation fields synchronized with AppControlController.setAppConfig().
        val entry = if (rawEntry.isIsolated) rawEntry else rawEntry.copy(
            restrictInternet = false,
            restrictStorage = false,
            forceDataIsolation = false,
            extraRestrictedGids = emptySet(),
        )
        val previous = allApps.firstOrNull { it.packageName == entry.packageName }
        if (previous == entry) return
        allApps = allApps.map { if (it.packageName == entry.packageName) entry else it }
        if (obscuraManager == null) return
        scope.launch {
            try {
                saveMutex.withLock {
                    withContext(Dispatchers.IO) {
                        val gids = buildList {
                            if (entry.isIsolated) {
                                addAll(entry.extraRestrictedGids)
                                if (entry.restrictInternet) add(ObscuraManager.GID_INET)
                                if (entry.restrictStorage) addAll(ObscuraManager.STORAGE_GIDS.toList())
                            }
                        }
                        val spoofs = buildList {
                            addAll(entry.extraSpoofSettings)
                            if (entry.spoofAdb) add("adb_enabled")
                            if (entry.spoofDevOptions) add("development_settings_enabled")
                            if (entry.spoofWirelessDebug) add("adb_wifi_enabled")
                            if (entry.spoofMockLocation) add("mock_location")
                            if (entry.spoofHiddenApiPolicy) add("hidden_api_policy")
                            if (entry.spoofPkgVerifier) add("package_verifier_user_consent")
                            if (entry.spoofUsbVerify) add("verify_apps_over_usb")
                            if (entry.spoofAdbInstallVerify) add("verifier_verify_adb_installs")
                            if (entry.spoofAccessibility) add("accessibility_enabled")
                            if (entry.spoofInversion) add("accessibility_display_inversion_enabled")
                            if (entry.spoofInputMethod) add("default_input_method")
                        }
                        obscuraManager.setAppConfig(
                            entry.packageName,
                            entry.isHidden,
                            entry.isLauncherHidden,
                            entry.isPlayStoreDetached,
                            entry.isIsolated,
                            gids.toIntArray(),
                            entry.isIsolated && entry.forceDataIsolation,
                            entry.scopeMode,
                            entry.scopeList.toList(),
                            spoofs,
                            entry.whitelistKeepSystem,
                        )

                        forceStopPackage(context, entry.packageName)
                        if (previous?.isHidden != entry.isHidden ||
                            previous?.isLauncherHidden != entry.isLauncherHidden
                        ) {
                            forceStopDefaultLauncher(context)
                        }
                        if (previous?.isPlayStoreDetached != entry.isPlayStoreDetached ||
                            previous?.isHidden != entry.isHidden
                        ) {
                            forceStopPackage(context, "com.android.vending")
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("Obscura", "Unable to save app configuration", e)
                refreshKey += 1
                Toast.makeText(context, R.string.obscura_save_failed, Toast.LENGTH_LONG).show()
            }
        }
    }

    LaunchedEffect(reloadKey, refreshKey) {
        isLoading = true
        try {
            val installed = withContext(Dispatchers.IO) {
                saveMutex.withLock {
                    checkNotNull(obscuraManager) { "Obscura is unavailable" }
                    val pm = context.packageManager
                    val launcherApps = context.getSystemService(LauncherApps::class.java)
                    val userHandle = UserHandle.of(context.userId)
                    val config = JSONObject(obscuraManager.config)
                    fun packageSet(key: String): Set<String> {
                        val values = config.optJSONArray(key) ?: return emptySet()
                        return (0 until values.length()).map { values.getString(it) }.toSet()
                    }
                    fun packageList(key: String, pkg: String): Set<String> {
                        val values = config.optJSONObject(key)?.optJSONArray(pkg) ?: return emptySet()
                        return (0 until values.length()).map { values.getString(it) }.toSet()
                    }
                    val hidden = packageSet("hidden_pkgs")
                    val launcherHidden = packageSet("launcher_hidden_pkgs")
                    val detached = packageSet("detached_pkgs")
                    val isolated = packageSet("isolated_pkgs")
                    val dataIsolation = packageSet("data_isolation_pkgs")
                    val whitelistHideSystem = packageSet("whitelist_hide_system_pkgs")
                    pm.getInstalledApplications(PackageManager.GET_META_DATA)
                        .map { app ->
                            val isSystem = (app.flags and ApplicationInfo.FLAG_SYSTEM != 0) &&
                                (app.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP == 0)
                            val hasLauncher = launcherApps?.let {
                                runCatching { it.getActivityList(app.packageName, userHandle).isNotEmpty() }
                                    .getOrDefault(false)
                            } ?: (pm.getLaunchIntentForPackage(app.packageName) != null)
                            val scopeMode = config.optJSONObject("app_scope_modes")
                                ?.optInt(app.packageName, ObscuraManager.SCOPE_MODE_DISABLED)
                                ?: ObscuraManager.SCOPE_MODE_DISABLED
                            val scopeList = packageList("app_scope_lists", app.packageName)
                            val enabledSpoofs = packageList("spoof_settings_map", app.packageName)
                            val gids = config.optJSONObject("gid_restrictions")
                                ?.optJSONArray(app.packageName)
                            val restrictedGids = gids?.let { values ->
                                (0 until values.length()).map { values.getInt(it) }.toSet()
                            }.orEmpty()
                            val isIsolatedApp = app.packageName in isolated

                            ObscuraAppEntry(
                                packageName = app.packageName,
                                label = runCatching { app.loadLabel(pm).toString() }
                                    .getOrDefault(app.packageName),
                                icon = runCatching { app.loadIcon(pm) }.getOrNull(),
                                isSystem = isSystem,
                                hasLauncherActivity = hasLauncher,
                                isHidden = app.packageName in hidden,
                                isLauncherHidden = app.packageName in launcherHidden,
                                isIsolated = isIsolatedApp,
                                isPlayStoreDetached = app.packageName in detached,
                                scopeMode = scopeMode,
                                scopeList = scopeList,
                                whitelistKeepSystem = app.packageName !in whitelistHideSystem,
                                restrictInternet = isIsolatedApp && ObscuraManager.GID_INET in restrictedGids,
                                restrictStorage = isIsolatedApp && restrictedGids.any {
                                    it in ObscuraManager.STORAGE_GIDS
                                },
                                forceDataIsolation = isIsolatedApp && app.packageName in dataIsolation,
                                spoofAdb = "adb_enabled" in enabledSpoofs,
                                spoofDevOptions = "development_settings_enabled" in enabledSpoofs,
                                spoofWirelessDebug = "adb_wifi_enabled" in enabledSpoofs,
                                spoofMockLocation = "mock_location" in enabledSpoofs,
                                spoofHiddenApiPolicy = "hidden_api_policy" in enabledSpoofs,
                                spoofPkgVerifier = "package_verifier_user_consent" in enabledSpoofs,
                                spoofUsbVerify = "verify_apps_over_usb" in enabledSpoofs,
                                spoofAdbInstallVerify = "verifier_verify_adb_installs" in enabledSpoofs,
                                spoofAccessibility = "accessibility_enabled" in enabledSpoofs,
                                spoofInversion = "accessibility_display_inversion_enabled" in enabledSpoofs,
                                spoofInputMethod = "default_input_method" in enabledSpoofs,
                                extraSpoofSettings = enabledSpoofs - MANAGED_SPOOF_SETTINGS,
                                extraRestrictedGids = if (isIsolatedApp) {
                                    restrictedGids - (ObscuraManager.STORAGE_GIDS.toSet() + ObscuraManager.GID_INET)
                                } else {
                                    emptySet()
                                },
                            )
                        }
                        .filter { entry ->
                            !entry.isSystem || entry.isConfigured ||
                                EXCLUDED_SUFFIXES.none { entry.packageName.contains(it) }
                        }
                        .sortedWith(
                            compareBy(
                                { !it.isProtected },
                                { !it.isConfigured },
                                { it.isSystem },
                                { it.label.lowercase() },
                            )
                        )
                }
            }
            allApps = installed
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Obscura", "Unable to load app configuration", e)
            Toast.makeText(context, R.string.obscura_load_failed, Toast.LENGTH_LONG).show()
        } finally {
            isLoading = false
        }
    }

    val listState = rememberLazyListState()
    val selectedApp = allApps.find { it.packageName == selectedAppPackage }
    var listFilter by rememberSaveable { mutableStateOf(ObscuraListFilter.ALL) }

    // Keep toolbar ownership outside Crossfade so a departing page cannot reset the new one.
    var requestResetTrigger by remember(selectedApp?.packageName) { mutableStateOf(0) }
    if (selectedApp != null) {
        val detail = selectedApp
        BackHandler { selectedAppPackage = null }
        DisposableEffect(detail.packageName, detail.label, detail.isConfigured) {
            val act = activityProvider()
            val prevTitle = act?.title
            val toolbar = act?.findViewById<Toolbar>(R.id.action_bar)
            act?.title = detail.label
            toolbar?.setNavigationOnClickListener { selectedAppPackage = null }
            onBindDetailBar(
                { selectedAppPackage = null },
                if (detail.isConfigured) ({ requestResetTrigger += 1 }) else null,
            )
            onDispose {
                onBindDetailBar(null, null)
                act?.title = prevTitle ?: context.getString(R.string.obscura_title)
                toolbar?.setNavigationOnClickListener { act.onNavigateUp() }
            }
        }
    }

    Crossfade(
        targetState = selectedApp?.packageName,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "obscura_screen_transition",
    ) { packageName ->
        val detail = when (packageName) {
            null -> null
            selectedApp?.packageName -> selectedApp
            else -> allApps.find { it.packageName == packageName }
        }
        if (detail != null) {
            ObscuraAppDetailScreen(
                app = detail,
                allApps = allApps,
                externalResetTrigger =
                    if (packageName == selectedApp?.packageName) requestResetTrigger else 0,
                onUpdate = { updated ->
                    if (!isLoading && updated.packageName == selectedAppPackage) saveEntry(updated)
                },
            )
        } else {
            ObscuraAppListScreen(
                listState = listState,
                allApps = allApps,
                searchQuery = searchQuery,
                onSearchQueryChange = { searchQuery = it },
                showSystemApps = showSystemApps,
                onToggleShowSystemApps = { showSystemApps = !showSystemApps },
                listFilter = listFilter,
                onSelectListFilter = { listFilter = it },
                isLoading = isLoading,
                onSelectApp = { selectedAppPackage = it.packageName },
            )
        }
    }
}

@Composable
private fun ObscuraSearchPill(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        TextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.clear_search),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            singleLine = true,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                disabledContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
            ),
        )
    }
}

@Composable
private fun ObscuraAppListScreen(
    listState: LazyListState,
    allApps: List<ObscuraAppEntry>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    showSystemApps: Boolean,
    onToggleShowSystemApps: () -> Unit,
    listFilter: ObscuraListFilter,
    onSelectListFilter: (ObscuraListFilter) -> Unit,
    isLoading: Boolean,
    onSelectApp: (ObscuraAppEntry) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val filteredApps = remember(searchQuery, allApps, showSystemApps, listFilter) {
        val query = searchQuery.trim().lowercase()
        allApps.filter { app ->
            if (!showSystemApps && app.isSystem && !app.isConfigured) return@filter false
            when (listFilter) {
                ObscuraListFilter.ALL -> Unit
                ObscuraListFilter.PROTECTED -> if (!app.isProtected) return@filter false
                ObscuraListFilter.CONFIGURED -> if (!app.isConfigured) return@filter false
                ObscuraListFilter.SCOPED -> if (app.scopeMode == ObscuraManager.SCOPE_MODE_DISABLED) return@filter false
                ObscuraListFilter.SPOOFED -> if (!app.hasSpoof) return@filter false
                ObscuraListFilter.HIDDEN -> if (!app.isHidden && !app.isLauncherHidden) return@filter false
            }
            if (query.isNotEmpty() &&
                !app.label.lowercase().contains(query) &&
                !app.packageName.lowercase().contains(query)
            ) {
                return@filter false
            }
            true
        }
    }

    val protectedCount = remember(allApps) { allApps.count { it.isProtected } }
    val scopedCount = remember(allApps) {
        allApps.count { it.scopeMode != ObscuraManager.SCOPE_MODE_DISABLED }
    }
    val spoofedCount = remember(allApps) { allApps.count { it.hasSpoof } }
    val hiddenCount = remember(allApps) {
        allApps.count { it.isHidden || it.isLauncherHidden }
    }
    val configuredCount = remember(allApps) { allApps.count { it.isConfigured } }

    Scaffold(containerColor = Color.Transparent) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(innerPadding).imePadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            item(key = "obscura_overview_header") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(28.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (protectedCount > 0) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(15.dp))
                                        .background(
                                            if (protectedCount > 0) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.surfaceContainerHighest,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = if (protectedCount > 0) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (protectedCount > 0) {
                                            "Protecting $protectedCount app${if (protectedCount == 1) "" else "s"}"
                                        } else {
                                            "Protection ready"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "Filter by status or choose an app to edit its rules.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            ObscuraControlGrid(
                                items = listOf(
                                    ObscuraListFilter.PROTECTED,
                                    ObscuraListFilter.SCOPED,
                                    ObscuraListFilter.SPOOFED,
                                    ObscuraListFilter.HIDDEN,
                                ),
                                spacing = 4.dp,
                                minCellWidth = 76.dp,
                            ) { filter, _, _ ->
                                val colors = MaterialTheme.colorScheme
                                val (count, container, content) = when (filter) {
                                    ObscuraListFilter.PROTECTED -> Triple(
                                        protectedCount, colors.primaryContainer, colors.onPrimaryContainer,
                                    )
                                    ObscuraListFilter.SCOPED -> Triple(
                                        scopedCount, colors.secondaryContainer, colors.onSecondaryContainer,
                                    )
                                    ObscuraListFilter.SPOOFED -> Triple(
                                        spoofedCount, colors.tertiaryContainer, colors.onTertiaryContainer,
                                    )
                                    else -> if (hiddenCount > 0) {
                                        Triple(hiddenCount, colors.errorContainer, colors.onErrorContainer)
                                    } else {
                                        Triple(0, colors.surfaceContainerHighest, colors.onSurfaceVariant)
                                    }
                                }
                                SummaryStatPill(
                                    label = filter.label,
                                    value = count.toString(),
                                    selected = listFilter == filter,
                                    containerColor = container,
                                    contentColor = content,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectListFilter(
                                            if (listFilter == filter) ObscuraListFilter.ALL else filter
                                        )
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    ObscuraSearchPill(
                        query = searchQuery,
                        onQueryChange = onSearchQueryChange,
                        placeholder = stringResource(R.string.search_apps),
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    BalancedActions {
                        FilterChip(
                            selected = listFilter == ObscuraListFilter.ALL,
                            onClick = { onSelectListFilter(ObscuraListFilter.ALL) },
                            shape = CircleShape,
                            label = {
                                Text(
                                    "All apps",
                                    style = MaterialTheme.typography.labelMedium,
                                    textAlign = TextAlign.Center,
                                )
                            },
                            leadingIcon = {
                                ObscuraFilterIcon(
                                    isSelected = listFilter == ObscuraListFilter.ALL,
                                    icon = Icons.Rounded.Apps,
                                )
                            },
                        )
                        FilterChip(
                            selected = listFilter == ObscuraListFilter.CONFIGURED,
                            onClick = {
                                onSelectListFilter(
                                    if (listFilter == ObscuraListFilter.CONFIGURED) ObscuraListFilter.ALL
                                    else ObscuraListFilter.CONFIGURED
                                )
                            },
                            shape = CircleShape,
                            label = {
                                Text(
                                    "Configured ($configuredCount)",
                                    style = MaterialTheme.typography.labelMedium,
                                    textAlign = TextAlign.Center,
                                )
                            },
                            leadingIcon = {
                                ObscuraFilterIcon(
                                    isSelected = listFilter == ObscuraListFilter.CONFIGURED,
                                    icon = Icons.Rounded.Tune,
                                )
                            },
                        )
                        FilterChip(
                            selected = showSystemApps,
                            onClick = onToggleShowSystemApps,
                            shape = CircleShape,
                            label = {
                                Text(
                                    "System apps",
                                    style = MaterialTheme.typography.labelMedium,
                                    textAlign = TextAlign.Center,
                                )
                            },
                            leadingIcon = {
                                ObscuraFilterIcon(
                                    isSelected = showSystemApps,
                                    icon = Icons.Rounded.DeveloperMode,
                                )
                            },
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
            if (isLoading) {
                item { SpoofingLoadingBox(modifier = Modifier.padding(vertical = 48.dp)) }
            } else if (filteredApps.isEmpty()) {
                item {
                    SpoofingEmptyState(
                        icon = Icons.Rounded.Apps,
                        title = "No matching apps",
                        description = if (listFilter != ObscuraListFilter.ALL) {
                            "Try another filter or reset to All apps."
                        } else {
                            "Try a different search or include system apps."
                        },
                    )
                }
            } else {
                itemsIndexed(
                    items = filteredApps,
                    key = { _, app -> app.packageName },
                ) { index, app ->
                    ObscuraAppListItem(
                        entry = app,
                        shape = groupedItemShape(index, filteredApps.size),
                        onClick = { onSelectApp(app) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ObscuraFilterIcon(isSelected: Boolean, icon: ImageVector) {
    Icon(
        imageVector = if (isSelected) Icons.Rounded.Check else icon,
        contentDescription = null,
        modifier = Modifier.size(FilterChipDefaults.IconSize),
    )
}

// Keep each group balanced as available width and the user's font scale change.
@Composable
private fun <T> ObscuraControlGrid(
    items: List<T>,
    spacing: Dp,
    minCellWidth: Dp = 90.dp,
    cell: @Composable RowScope.(T, Int, Int) -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val cellWidth = minCellWidth * LocalDensity.current.fontScale.coerceAtLeast(1f)
        val columns = when {
            maxWidth >= cellWidth * 4 + spacing * 3 -> 4
            maxWidth >= cellWidth * 2 + spacing -> 2
            else -> 1
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items.chunked(columns).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                ) {
                    row.forEachIndexed { index, item -> cell(item, index, row.size) }
                }
            }
        }
    }
}

@Composable
private fun SummaryStatPill(
    label: String,
    value: String,
    selected: Boolean,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(if (selected) 14.dp else 20.dp)
    Surface(
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(shape)
            .semantics { this.selected = selected }
            .clickable(role = Role.Button, onClick = onClick),
        shape = shape,
        color = containerColor,
        border = if (selected) {
            androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        } else null,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = contentColor,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.88f),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ObscuraAppListItem(
    entry: ObscuraAppEntry,
    shape: Shape,
    onClick: () -> Unit,
) {
    val isScoped = entry.scopeMode != ObscuraManager.SCOPE_MODE_DISABLED
    val isProtected = entry.isProtected

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = if (isProtected) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIconOrPlaceholder(
                packageName = entry.packageName,
                icon = entry.icon,
                sizeDp = APP_ICON_SIZE_CARD,
            )

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = entry.label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (entry.isSystem) {
                        SystemAppBadge()
                    }
                }
                Text(
                    text = entry.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (entry.isConfigured) {
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (!isProtected) {
                            StatusBadge(
                                text = "Saved rules",
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (isScoped) {
                            val isWhitelist = entry.scopeMode == ObscuraManager.SCOPE_MODE_WHITELIST
                            val isEmptyWhitelist = isWhitelist && entry.scopeList.isEmpty()
                            val modeLabel = when {
                                isEmptyWhitelist -> "Whitelist (empty)"
                                isWhitelist -> "Whitelist (${entry.scopeList.size})"
                                else -> "Blacklist (${entry.scopeList.size})"
                            }
                            StatusBadge(
                                text = modeLabel,
                                containerColor = if (isEmptyWhitelist) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                },
                                contentColor = if (isEmptyWhitelist) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                },
                            )
                        }
                        if (entry.hasSpoof) {
                            StatusBadge(
                                text = "Spoof (${entry.spoofProgress})",
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                        if (entry.isIsolated) {
                            StatusBadge(
                                text = "Sandbox",
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                        if (entry.isPlayStoreDetached && !entry.isHidden) {
                            StatusBadge(
                                text = "Detached",
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (entry.isHidden) {
                            StatusBadge(
                                text = "Hidden",
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        } else if (entry.isLauncherHidden) {
                            StatusBadge(
                                text = "No Launcher",
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun StatusBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
) {
    Surface(
        color = containerColor,
        shape = CircleShape,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun ObscuraAppDetailScreen(
    app: ObscuraAppEntry,
    allApps: List<ObscuraAppEntry>,
    externalResetTrigger: Int = 0,
    onUpdate: (ObscuraAppEntry) -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var activeTab by rememberSaveable(app.packageName) { mutableStateOf(ObscuraDetailTab.SCOPE) }
    var showTargetPickerSheet by remember { mutableStateOf(false) }
    var showPresetDialog by remember { mutableStateOf(false) }
    var showRestartDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }

    LaunchedEffect(externalResetTrigger) {
        if (externalResetTrigger > 0) showResetDialog = true
    }

    val otherApps = remember(allApps, app.packageName) {
        allApps
            .filter { it.packageName != app.packageName }
            .sortedWith(compareBy({ it.isSystem }, { it.label.lowercase() }))
    }

    val allManagedSpoofsEnabled = app.managedSpoofCount == MANAGED_SPOOF_SETTINGS.size

    val sandboxCount = if (app.isIsolated) {
        listOf(app.restrictInternet, app.restrictStorage, app.forceDataIsolation).count { it }
    } else 0
    val concealCount = listOf(app.isLauncherHidden, app.isPlayStoreDetached, app.isHidden).count { it }

    Scaffold(containerColor = Color.Transparent) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Hero Identity & Action Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppIconOrPlaceholder(
                            packageName = app.packageName,
                            icon = app.icon,
                            sizeDp = APP_ICON_SIZE_CARD,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (app.isSystem) SystemAppBadge()
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(
                                        role = Role.Button,
                                        onClickLabel = stringResource(android.R.string.copy),
                                    ) {
                                        context.getSystemService(ClipboardManager::class.java)
                                            ?.setPrimaryClip(ClipData.newPlainText(app.label, app.packageName))
                                    }
                                    .heightIn(min = 48.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = app.packageName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            StatusBadge(
                                text = when {
                                    app.isProtected -> "Protection active"
                                    app.isConfigured -> "Saved rules"
                                    else -> "Unrestricted"
                                },
                                containerColor = if (app.isProtected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                },
                                contentColor = if (app.isProtected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    BalancedActions(minCellWidth = 92.dp) {
                        if (app.hasLauncherActivity && (app.isHidden || app.isLauncherHidden)) {
                            Button(
                                onClick = { launchApp(context, app.packageName) },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Launch", textAlign = TextAlign.Center)
                            }
                        }
                        FilledTonalButton(
                            onClick = {
                                forceStopPackage(context, app.packageName)
                                Toast.makeText(
                                    context,
                                    "Force stopped ${app.label}",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        ) {
                            Icon(Icons.Rounded.Close, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Force stop", textAlign = TextAlign.Center)
                        }
                        OutlinedButton(
                            onClick = { showResetDialog = true },
                            enabled = app.isConfigured,
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        ) {
                            Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Reset", textAlign = TextAlign.Center)
                        }
                    }
                }
            }

            ObscuraControlGrid(
                items = ObscuraDetailTab.entries,
                spacing = ButtonGroupDefaults.ConnectedSpaceBetween,
                minCellWidth = 78.dp,
            ) { tab, index, rowSize ->
                val selected = activeTab == tab
                val shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    rowSize - 1 -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                }
                val badge = when (tab) {
                    ObscuraDetailTab.SCOPE -> when (app.scopeMode) {
                        ObscuraManager.SCOPE_MODE_BLACKLIST -> "Black (${app.scopeList.size})"
                        ObscuraManager.SCOPE_MODE_WHITELIST -> "White (${app.scopeList.size})"
                        else -> "Off"
                    }
                    ObscuraDetailTab.SPOOF -> app.spoofProgress
                    ObscuraDetailTab.SANDBOX -> if (app.isIsolated) "${sandboxCount.coerceAtLeast(1)} on" else "Off"
                    ObscuraDetailTab.CONCEAL -> if (concealCount > 0) "$concealCount on" else "Off"
                }
                ToggleButton(
                    checked = selected,
                    onCheckedChange = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        activeTab = tab
                    },
                    modifier = Modifier.weight(1f),
                    shapes = shapes,
                    colors = ToggleButtonDefaults.tonalToggleButtonColors(),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 7.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(tab.icon, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall.copy(
                                textDirection = TextDirection.ContentOrLtr,
                            ),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            // Active Pane Content
            val tabEnterSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
            val tabExitSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    fadeIn(tabEnterSpec) togetherWith fadeOut(tabExitSpec)
                },
                label = "obscura_detail_tab",
            ) { tab ->
                when (tab) {
                    ObscuraDetailTab.SCOPE -> ObscuraScopePane(
                        app = app,
                        otherApps = otherApps,
                        onUpdate = onUpdate,
                        onOpenPicker = { showTargetPickerSheet = true },
                        onOpenPresets = { showPresetDialog = true },
                    )
                    ObscuraDetailTab.SPOOF -> ObscuraSpoofPane(
                        app = app,
                        allManagedSpoofsEnabled = allManagedSpoofsEnabled,
                        onUpdate = onUpdate,
                    )
                    ObscuraDetailTab.SANDBOX -> ObscuraSandboxPane(
                        app = app,
                        onUpdate = onUpdate,
                    )
                    ObscuraDetailTab.CONCEAL -> ObscuraConcealPane(
                        app = app,
                        onUpdate = onUpdate,
                        onRequestRestart = { showRestartDialog = true },
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showTargetPickerSheet) {
        ObscuraTargetPickerSheet(
            app = app,
            otherApps = otherApps,
            onDismiss = { showTargetPickerSheet = false },
            onUpdate = onUpdate,
            onOpenPresets = { showPresetDialog = true },
        )
    }

    if (showPresetDialog) {
        PresetPickerDialog(
            otherApps = otherApps,
            currentScope = app.scopeList,
            onDismiss = { showPresetDialog = false },
            onApply = { selectedFromPreset ->
                onUpdate(app.copy(scopeList = app.scopeList + selectedFromPreset))
            },
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            shape = RoundedCornerShape(28.dp),
            icon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
            title = { Text(stringResource(R.string.obscura_reset_app)) },
            text = { Text(stringResource(R.string.obscura_reset_app_message, app.label)) },
            confirmButton = {
                Button(
                    onClick = {
                        showResetDialog = false
                        onUpdate(
                            ObscuraAppEntry(
                                packageName = app.packageName,
                                label = app.label,
                                icon = app.icon,
                                isSystem = app.isSystem,
                                hasLauncherActivity = app.hasLauncherActivity,
                            )
                        )
                        if (app.isHidden || app.isPlayStoreDetached) showRestartDialog = true
                    },
                    shape = CircleShape,
                ) {
                    Text(stringResource(R.string.obscura_reset_app))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    if (showRestartDialog) {
        AlertDialog(
            onDismissRequest = { showRestartDialog = false },
            shape = RoundedCornerShape(28.dp),
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp),
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.obscura_reboot_dialog_title),
                    fontWeight = FontWeight.Bold,
                )
            },
            text = { Text(text = stringResource(R.string.obscura_reboot_dialog_message)) },
            confirmButton = {
                Button(
                    onClick = {
                        showRestartDialog = false
                        rebootDevice(context)
                    },
                    shape = CircleShape,
                ) {
                    Text(stringResource(R.string.obscura_reboot_dialog_button_now))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestartDialog = false }) {
                    Text(stringResource(R.string.obscura_reboot_dialog_button_later))
                }
            },
        )
    }
}

@Composable
private fun ObscuraScopePane(
    app: ObscuraAppEntry,
    otherApps: List<ObscuraAppEntry>,
    onUpdate: (ObscuraAppEntry) -> Unit,
    onOpenPicker: () -> Unit,
    onOpenPresets: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val modeOptions = listOf(
        ObscuraManager.SCOPE_MODE_DISABLED to "Disabled",
        ObscuraManager.SCOPE_MODE_BLACKLIST to "Blacklist",
        ObscuraManager.SCOPE_MODE_WHITELIST to "Whitelist",
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceBright),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SectionLabel("PACKAGE DISCOVERY MODE", includeBottomPadding = false)
                BalancedActions(minCellWidth = 88.dp, spacing = 4.dp) {
                    modeOptions.forEach { (mode, label) ->
                        ToggleButton(
                            checked = app.scopeMode == mode,
                            onCheckedChange = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onUpdate(app.copy(scopeMode = mode))
                            },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                            colors = ToggleButtonDefaults.tonalToggleButtonColors(),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                if (app.scopeMode == ObscuraManager.SCOPE_MODE_DISABLED) {
                    InlineCalloutBanner(
                        icon = Icons.Rounded.Info,
                        text = if (app.scopeList.isNotEmpty()) {
                            "Saved scope (${app.scopeList.size} apps) is kept while disabled. Choose Blacklist for banking/UPI apps, or Whitelist for strict hiding."
                        } else {
                            "Choose Blacklist for banking & daily apps (hides only selected root/detector tools), or Whitelist for strict hiding."
                        },
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                SpoofingAnimatedVisibility(visible = app.scopeMode != ObscuraManager.SCOPE_MODE_DISABLED) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        val isBlacklist = app.scopeMode == ObscuraManager.SCOPE_MODE_BLACKLIST
                        val presetsInScopeCount = remember(app.scopeList) {
                            app.scopeList.count { getAppPresetCategory(it) != null }
                        }

                        InlineCalloutBanner(
                            icon = Icons.Rounded.Info,
                            text = when {
                                isBlacklist ->
                                    "Blacklist hides ${app.scopeList.size} selected app(s) from ${app.label} while leaving system providers untouched."
                                app.whitelistKeepSystem ->
                                    "Whitelist hides user apps except ${app.scopeList.size} selected app(s). System apps & providers stay visible."
                                else ->
                                    "Strict Whitelist hides all non-core apps (including system apps) except ${app.scopeList.size} selected app(s)."
                            },
                            containerColor = if (isBlacklist) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
                            },
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        )

                        if (!isBlacklist) {
                            ExpressiveSwitchTile(
                                icon = Icons.Rounded.Security,
                                title = "Keep system apps",
                                subtitle = "Keep Contacts, Play Services & keyboard visible",
                                checked = app.whitelistKeepSystem,
                                shape = RoundedCornerShape(18.dp),
                                onCheckedChange = {
                                    onUpdate(app.copy(whitelistKeepSystem = it))
                                },
                            )
                            if (app.scopeList.isEmpty()) {
                                InlineCalloutBanner(
                                    icon = Icons.Rounded.Warning,
                                    text = "Whitelist is empty — add at least one allowed app before hiding takes effect.",
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                        }

                        BalancedActions(minCellWidth = 104.dp) {
                            if (isBlacklist) {
                                FilledTonalButton(
                                    onClick = onOpenPresets,
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                ) {
                                    Icon(Icons.Rounded.Shield, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        "Presets",
                                        style = MaterialTheme.typography.labelLarge,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            } else {
                                val nonPresetUserPkgs = remember(otherApps) {
                                    otherApps
                                        .filter { !it.isSystem && getAppPresetCategory(it.packageName) == null }
                                        .map { it.packageName }
                                        .toSet()
                                }
                                FilledTonalButton(
                                    onClick = { onUpdate(app.copy(scopeList = app.scopeList + nonPresetUserPkgs)) },
                                    enabled = !nonPresetUserPkgs.all { it in app.scopeList },
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                ) {
                                    Icon(Icons.Rounded.Apps, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        "All user apps",
                                        style = MaterialTheme.typography.labelLarge,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                                if (presetsInScopeCount > 0) {
                                    OutlinedButton(
                                        onClick = {
                                            val cleaned = app.scopeList
                                                .filter { getAppPresetCategory(it) == null }
                                                .toSet()
                                            onUpdate(app.copy(scopeList = cleaned))
                                        },
                                        shape = CircleShape,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                    ) {
                                        Icon(Icons.Rounded.DeleteSweep, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            "Remove presets ($presetsInScopeCount)",
                                            style = MaterialTheme.typography.labelMedium,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }

                            if (app.scopeList.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { onUpdate(app.copy(scopeList = emptySet())) },
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                ) {
                                    Icon(Icons.Rounded.DeleteSweep, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        "Clear",
                                        style = MaterialTheme.typography.labelLarge,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = onOpenPicker,
                            modifier = Modifier.fillMaxWidth(),
                            shape = CircleShape,
                            contentPadding = PaddingValues(vertical = 12.dp),
                        ) {
                            Icon(Icons.Rounded.Tune, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isBlacklist) {
                                    "Choose Hidden Apps (${app.scopeList.size})"
                                } else {
                                    "Choose Allowed Apps (${app.scopeList.size})"
                                },
                                fontWeight = FontWeight.SemiBold,
                            )
                        }

                        if (app.scopeList.isNotEmpty()) {
                            val previewApps = remember(app.scopeList, otherApps) {
                                otherApps.filter { it.packageName in app.scopeList }.take(8)
                            }
                            if (previewApps.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = if (app.scopeList.size > previewApps.size) {
                                            "Selected (${previewApps.size} of ${app.scopeList.size} shown)"
                                        } else {
                                            "Selected (${app.scopeList.size})"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        previewApps.forEach { target ->
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .clickable {
                                                        onUpdate(app.copy(scopeList = app.scopeList - target.packageName))
                                                    },
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    Text(
                                                        text = target.label,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = "Remove ${target.label}",
                                                        modifier = Modifier.size(13.dp),
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ObscuraTargetPickerSheet(
    app: ObscuraAppEntry,
    otherApps: List<ObscuraAppEntry>,
    onDismiss: () -> Unit,
    onUpdate: (ObscuraAppEntry) -> Unit,
    onOpenPresets: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var scopeSearchQuery by rememberSaveable { mutableStateOf("") }
    var scopeSelectedOnly by remember { mutableStateOf(false) }
    var scopeShowSystem by remember { mutableStateOf(true) }

    val filteredOtherApps = remember(otherApps, scopeSearchQuery, scopeSelectedOnly, scopeShowSystem, app.scopeList) {
        val query = scopeSearchQuery.trim().lowercase()
        otherApps.filter { candidate ->
            if (scopeSelectedOnly && candidate.packageName !in app.scopeList) return@filter false
            if (!scopeShowSystem && candidate.isSystem && candidate.packageName !in app.scopeList) {
                return@filter false
            }
            query.isEmpty() ||
                candidate.label.lowercase().contains(query) ||
                candidate.packageName.lowercase().contains(query)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .imePadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (app.scopeMode == ObscuraManager.SCOPE_MODE_BLACKLIST) {
                                    "Hide from ${app.label}"
                                } else {
                                    "Allow for ${app.label}"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${app.scopeList.size} selected",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Button(onClick = onDismiss, shape = CircleShape) {
                            Text("Done")
                        }
                    }

                    ObscuraSearchPill(
                        query = scopeSearchQuery,
                        onQueryChange = { scopeSearchQuery = it },
                        placeholder = stringResource(R.string.search_apps),
                    )

                    BalancedActions(minCellWidth = 100.dp) {
                        FilterChip(
                            selected = scopeSelectedOnly,
                            onClick = { scopeSelectedOnly = !scopeSelectedOnly },
                            shape = CircleShape,
                            label = { Text("Selected (${app.scopeList.size})", textAlign = TextAlign.Center) },
                            leadingIcon = {
                                ObscuraFilterIcon(
                                    isSelected = scopeSelectedOnly,
                                    icon = Icons.Rounded.DoneAll,
                                )
                            },
                        )
                        FilterChip(
                            selected = scopeShowSystem,
                            onClick = { scopeShowSystem = !scopeShowSystem },
                            shape = CircleShape,
                            label = { Text("System apps", textAlign = TextAlign.Center) },
                            leadingIcon = {
                                ObscuraFilterIcon(
                                    isSelected = scopeShowSystem,
                                    icon = Icons.Rounded.DeveloperMode,
                                )
                            },
                        )
                        if (app.scopeMode == ObscuraManager.SCOPE_MODE_BLACKLIST) {
                            FilterChip(
                                selected = false,
                                onClick = onOpenPresets,
                                shape = CircleShape,
                                label = { Text("Presets", textAlign = TextAlign.Center) },
                                leadingIcon = { Icon(Icons.Rounded.Shield, null, Modifier.size(FilterChipDefaults.IconSize)) },
                            )
                        }
                    }
                }
            }
            if (filteredOtherApps.isEmpty()) {
                item {
                    Text(
                        text = "No matching apps found",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            } else {
                itemsIndexed(
                    items = filteredOtherApps,
                    key = { _, item -> item.packageName },
                ) { index, candidate ->
                    val isChecked = candidate.packageName in app.scopeList
                    val shape = groupedItemShape(index, filteredOtherApps.size)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .clickable {
                                val newScope = if (isChecked) {
                                    app.scopeList - candidate.packageName
                                } else {
                                    app.scopeList + candidate.packageName
                                }
                                onUpdate(app.copy(scopeList = newScope))
                            },
                        shape = shape,
                        colors = CardDefaults.cardColors(
                            containerColor = if (isChecked) {
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.48f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppIconOrPlaceholder(
                                packageName = candidate.packageName,
                                icon = candidate.icon,
                                sizeDp = APP_ICON_SIZE_LIST,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = candidate.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (candidate.isSystem) SystemAppBadge()
                                }
                                Text(
                                    text = candidate.packageName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = null,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ObscuraSpoofPane(
    app: ObscuraAppEntry,
    allManagedSpoofsEnabled: Boolean,
    onUpdate: (ObscuraAppEntry) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ExpressiveSwitchTile(
            icon = Icons.Rounded.DoneAll,
            title = stringResource(R.string.obscura_managed_title, MANAGED_SPOOF_SETTINGS.size),
            subtitle = stringResource(
                R.string.obscura_managed_summary,
                app.managedSpoofCount,
                MANAGED_SPOOF_SETTINGS.size,
                app.label,
            ),
            checked = allManagedSpoofsEnabled,
            shape = RoundedCornerShape(24.dp),
            onCheckedChange = { next ->
                onUpdate(
                    app.copy(
                        spoofAdb = next,
                        spoofDevOptions = next,
                        spoofWirelessDebug = next,
                        spoofMockLocation = next,
                        spoofHiddenApiPolicy = next,
                        spoofPkgVerifier = next,
                        spoofUsbVerify = next,
                        spoofAdbInstallVerify = next,
                        spoofAccessibility = next,
                        spoofInversion = next,
                        spoofInputMethod = next,
                    )
                )
            },
        )

        val debugTiles = listOf(
            Triple(Icons.Rounded.Code, "ADB Debugging" to "Reports USB debugging as off", app.spoofAdb) to { v: Boolean -> onUpdate(app.copy(spoofAdb = v)) },
            Triple(Icons.Rounded.DeveloperMode, "Developer Options" to "Hides Developer options availability", app.spoofDevOptions) to { v: Boolean -> onUpdate(app.copy(spoofDevOptions = v)) },
            Triple(Icons.Rounded.Wifi, "Wireless Debugging" to "Reports ADB over Wi-Fi as off", app.spoofWirelessDebug) to { v: Boolean -> onUpdate(app.copy(spoofWirelessDebug = v)) },
            Triple(
                Icons.Rounded.Public,
                stringResource(R.string.obscura_mock_location_title) to
                    stringResource(R.string.obscura_mock_location_summary),
                app.spoofMockLocation,
            ) to { v: Boolean -> onUpdate(app.copy(spoofMockLocation = v)) },
            Triple(
                Icons.Rounded.Tune,
                stringResource(R.string.obscura_hidden_api_policy_title) to
                    stringResource(R.string.obscura_hidden_api_policy_summary),
                app.spoofHiddenApiPolicy,
            ) to { v: Boolean -> onUpdate(app.copy(spoofHiddenApiPolicy = v)) },
        )

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            SectionLabel("DEBUGGING SIGNALS")
            debugTiles.forEachIndexed { index, (meta, handler) ->
                val (icon, textPair, checked) = meta
                ExpressiveSwitchTile(
                    icon = icon,
                    title = textPair.first,
                    subtitle = textPair.second,
                    checked = checked,
                    shape = groupedItemShape(index, debugTiles.size),
                    onCheckedChange = handler,
                )
            }
        }

        val securityTiles = listOf(
            Triple(Icons.Rounded.VerifiedUser, "Package Verifier" to "Masks Play Protect install verifier check", app.spoofPkgVerifier) to { v: Boolean -> onUpdate(app.copy(spoofPkgVerifier = v)) },
            Triple(Icons.Rounded.Usb, "USB App Verification" to "Masks USB APK verification flag", app.spoofUsbVerify) to { v: Boolean -> onUpdate(app.copy(spoofUsbVerify = v)) },
            Triple(
                Icons.Rounded.Security,
                stringResource(R.string.obscura_adb_install_verifier_title) to
                    stringResource(R.string.obscura_adb_install_verifier_summary),
                app.spoofAdbInstallVerify,
            ) to { v: Boolean -> onUpdate(app.copy(spoofAdbInstallVerify = v)) },
            Triple(Icons.Rounded.AccessibilityNew, "Accessibility & Listeners" to "Hides active accessibility & notification listeners", app.spoofAccessibility) to { v: Boolean -> onUpdate(app.copy(spoofAccessibility = v)) },
            Triple(Icons.Rounded.InvertColors, "Color Inversion" to "Masks display color inversion state", app.spoofInversion) to { v: Boolean -> onUpdate(app.copy(spoofInversion = v)) },
            Triple(
                Icons.Rounded.Apps,
                stringResource(R.string.obscura_input_method_title) to
                    stringResource(R.string.obscura_input_method_summary),
                app.spoofInputMethod,
            ) to { v: Boolean -> onUpdate(app.copy(spoofInputMethod = v)) },
        )

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            SectionLabel("VERIFICATION & ACCESSIBILITY")
            securityTiles.forEachIndexed { index, (meta, handler) ->
                val (icon, textPair, checked) = meta
                ExpressiveSwitchTile(
                    icon = icon,
                    title = textPair.first,
                    subtitle = textPair.second,
                    checked = checked,
                    shape = groupedItemShape(index, securityTiles.size),
                    onCheckedChange = handler,
                )
            }
        }

        InlineCalloutBanner(
            icon = Icons.Rounded.Info,
            text = "Disable USB debugging in Developer options if a banking app inspects native USB system properties directly.",
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (app.extraSpoofSettings.isNotEmpty()) {
            InlineCalloutBanner(
                icon = Icons.Rounded.Info,
                text = "Additional saved keys: ${app.extraSpoofSettings.sorted().joinToString(", ")}",
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

@Composable
private fun ObscuraSandboxPane(
    app: ObscuraAppEntry,
    onUpdate: (ObscuraAppEntry) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            ExpressiveSwitchTile(
                icon = Icons.Rounded.Shield,
                title = "App isolation sandbox",
                subtitle = "Restrict network, shared storage, or data directories",
                checked = app.isIsolated,
                shape = groupedItemShape(0, if (app.isIsolated) 4 else 1),
                onCheckedChange = { enabled ->
                    onUpdate(
                        if (enabled) app.copy(isIsolated = true)
                        else app.copy(
                            isIsolated = false,
                            restrictInternet = false,
                            restrictStorage = false,
                            forceDataIsolation = false,
                            extraRestrictedGids = emptySet(),
                        )
                    )
                },
            )
            SpoofingAnimatedVisibility(visible = app.isIsolated) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    ExpressiveSwitchTile(
                        icon = Icons.Rounded.Public,
                        title = "Restrict internet access",
                        subtitle = "Remove network socket access (GID_INET)",
                        checked = app.restrictInternet,
                        shape = groupedItemShape(1, 4),
                        onCheckedChange = { onUpdate(app.copy(restrictInternet = it)) },
                    )
                    ExpressiveSwitchTile(
                        icon = Icons.Rounded.FolderOff,
                        title = "Restrict storage access",
                        subtitle = "Remove shared storage and media access groups",
                        checked = app.restrictStorage,
                        shape = groupedItemShape(2, 4),
                        onCheckedChange = { onUpdate(app.copy(restrictStorage = it)) },
                    )
                    ExpressiveSwitchTile(
                        icon = Icons.Rounded.Security,
                        title = "Force data isolation",
                        subtitle = "Isolate internal application data directory",
                        checked = app.forceDataIsolation,
                        shape = groupedItemShape(3, 4),
                        onCheckedChange = { onUpdate(app.copy(forceDataIsolation = it)) },
                    )
                }
            }
        }

        InlineCalloutBanner(
            icon = if (app.isIsolated) Icons.Rounded.Warning else Icons.Rounded.Info,
            text = if (app.isIsolated) {
                "Avoid restricting internet or storage on banking, UPI, or messaging apps."
            } else {
                "Turn on App isolation only for untrusted or offline apps you want cut off from network or shared storage."
            },
            containerColor = if (app.isIsolated) {
                MaterialTheme.colorScheme.errorContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            contentColor = if (app.isIsolated) {
                MaterialTheme.colorScheme.onErrorContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

@Composable
private fun ObscuraConcealPane(
    app: ObscuraAppEntry,
    onUpdate: (ObscuraAppEntry) -> Unit,
    onRequestRestart: () -> Unit,
) {
    val canHideLauncher = app.hasLauncherActivity || app.isLauncherHidden
    val canHideGlobally = app.hasLauncherActivity || app.isHidden

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            ExpressiveSwitchTile(
                icon = Icons.Rounded.VisibilityOff,
                title = "Hide from launcher",
                subtitle = when {
                    app.isHidden -> "Included in Hide App Globally"
                    !canHideLauncher -> "No launcher activity available"
                    else -> "Remove icon from home screen and app drawer"
                },
                checked = app.isHidden || app.isLauncherHidden,
                enabled = !app.isHidden && canHideLauncher,
                shape = groupedItemShape(0, 3),
                onCheckedChange = { onUpdate(app.copy(isLauncherHidden = it)) },
            )
            ExpressiveSwitchTile(
                icon = Icons.Rounded.PlayArrow,
                title = stringResource(R.string.obscura_detach_playstore_title),
                subtitle = if (app.isHidden) {
                    "Included in Hide App Globally"
                } else {
                    stringResource(R.string.obscura_detach_playstore_summary)
                },
                checked = app.isHidden || app.isPlayStoreDetached,
                enabled = !app.isHidden,
                shape = groupedItemShape(1, 3),
                onCheckedChange = { newState ->
                    if (!newState && app.isPlayStoreDetached) {
                        onUpdate(app.copy(isPlayStoreDetached = false))
                        onRequestRestart()
                    } else {
                        onUpdate(app.copy(isPlayStoreDetached = newState))
                    }
                },
            )
            ExpressiveSwitchTile(
                icon = Icons.Rounded.Lock,
                title = "Hide app globally",
                subtitle = if (!canHideGlobally) {
                    "No launcher activity available"
                } else {
                    "Hide package from other applications"
                },
                checked = app.isHidden,
                enabled = canHideGlobally,
                shape = groupedItemShape(2, 3),
                onCheckedChange = { newState ->
                    if (!newState && app.isHidden) {
                        onUpdate(app.copy(isHidden = false))
                        onRequestRestart()
                    } else {
                        onUpdate(app.copy(isHidden = newState))
                    }
                },
            )
        }

        InlineCalloutBanner(
            icon = Icons.Rounded.NotificationsOff,
            text = "Hide App Globally also suppresses notifications while hidden. Disabling Play Store Detach or Global Hide prompts a Restart System.",
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun InlineCalloutBanner(
    icon: ImageVector,
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = containerColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = contentColor,
            )
        }
    }
}

@Composable
private fun ExpressiveSwitchTile(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    shape: Shape,
    onCheckedChange: (Boolean) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val alpha = if (enabled) 1f else 0.38f
    val colors = MaterialTheme.colorScheme
    val active = checked && enabled
    val background by animateColorAsState(
        targetValue = if (active) colors.secondaryContainer else colors.surfaceContainerLow,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "obscura_tile",
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = { value ->
                    haptic.performHapticFeedback(
                        if (value) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff
                    )
                    onCheckedChange(value)
                },
            ),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(if (active) 18.dp else 12.dp))
                    .background(
                        if (active) {
                            colors.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = (if (active) {
                        colors.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }).copy(alpha = alpha),
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = (if (active) colors.onSecondaryContainer else colors.onSurface)
                        .copy(alpha = alpha),
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha),
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = checked,
                enabled = enabled,
                onCheckedChange = null,
                thumbContent = {
                    Crossfade(
                        targetState = checked,
                        animationSpec = MaterialTheme.motionScheme.slowEffectsSpec(),
                        label = "obscura_switch_thumb",
                    ) { on ->
                        if (on) Icon(Icons.Rounded.Check, null, Modifier.size(16.dp))
                        else Icon(Icons.Rounded.Close, null, Modifier.size(16.dp))
                    }
                },
            )
        }
    }
}

private fun getDefaultLauncher(context: Context): String {
    val roleManager = context.getSystemService(RoleManager::class.java)
    return roleManager?.getRoleHolders(RoleManager.ROLE_HOME)?.firstOrNull() ?: ""
}

private fun forceStopDefaultLauncher(context: Context) {
    try {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
        val launcher = getDefaultLauncher(context)
        if (launcher.isNotEmpty()) {
            am.forceStopPackageAsUser(launcher, context.userId)
        }
    } catch (e: Exception) {
        Log.e("Obscura", "Error force stopping launcher", e)
    }
}

private fun forceStopPackage(context: Context, packageName: String) {
    try {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
        am.forceStopPackageAsUser(packageName, context.userId)
    } catch (e: Exception) {
        Log.e("Obscura", "Error force stopping $packageName", e)
    }
}

private fun launchApp(context: Context, packageName: String) {
    try {
        val obscuraManager = context.getSystemService(Context.OBSCURA_SERVICE) as? ObscuraManager
            ?: error("Obscura is unavailable")
        obscuraManager.launchHiddenApp(packageName)
    } catch (e: Exception) {
        Log.e("Obscura", "Error launching $packageName", e)
        Toast.makeText(context, "Unable to launch app", Toast.LENGTH_SHORT).show()
    }
}

private fun rebootDevice(context: Context) {
    try {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        pm?.reboot(null)
    } catch (e: Exception) {
        Log.e("Obscura", "Error rebooting device", e)
    }
}

@Composable
private fun PresetPickerDialog(
    otherApps: List<ObscuraAppEntry>,
    currentScope: Set<String>,
    onDismiss: () -> Unit,
    onApply: (Set<String>) -> Unit,
) {
    val presetMatchedApps = remember(otherApps) {
        otherApps.mapNotNull { app ->
            getAppPresetCategory(app.packageName)?.let { app to it }
        }
    }

    var selectedCategory by remember { mutableStateOf(PresetCategory.ALL) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    // Only pre-select matches that are not already present in the current scope.
    val selectedPackages = remember(presetMatchedApps, currentScope) {
        mutableStateListOf<String>().apply {
            addAll(
                presetMatchedApps
                    .map { it.first.packageName }
                    .filter { it !in currentScope }
            )
        }
    }

    val filteredApps = remember(presetMatchedApps, selectedCategory, searchQuery) {
        val query = searchQuery.trim().lowercase()
        presetMatchedApps.filter { (app, cat) ->
            (selectedCategory == PresetCategory.ALL || cat == selectedCategory) &&
                (query.isEmpty() ||
                    app.label.lowercase().contains(query) ||
                    app.packageName.lowercase().contains(query))
        }
    }

    val totalMatchedCount = presetMatchedApps.size
    val alreadyAddedCount = presetMatchedApps.count { it.first.packageName in currentScope }
    val selectableVisible = filteredApps
        .map { it.first.packageName }
        .filter { it !in currentScope }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Root & Privacy Presets",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = when {
                        totalMatchedCount == 0 -> "No known root or privacy apps detected on device"
                        alreadyAddedCount > 0 -> "$totalMatchedCount detected • $alreadyAddedCount already in scope"
                        else -> "$totalMatchedCount matching apps detected on your device"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (totalMatchedCount > 0) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ObscuraSearchPill(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                placeholder = stringResource(R.string.search_apps),
                            )

                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "${selectedPackages.size} selected",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                BalancedActions {
                                    TextButton(
                                        onClick = {
                                            selectableVisible.forEach { pkg ->
                                                if (pkg !in selectedPackages) selectedPackages.add(pkg)
                                            }
                                        },
                                        enabled = selectableVisible.isNotEmpty(),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    ) {
                                        Text("Select All", style = MaterialTheme.typography.labelSmall)
                                    }
                                    TextButton(
                                        onClick = { selectedPackages.removeAll(selectableVisible.toSet()) },
                                        enabled = selectableVisible.any { it in selectedPackages },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    ) {
                                        Text("Clear", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                PresetCategory.entries.forEach { cat ->
                                    val catCount = if (cat == PresetCategory.ALL) totalMatchedCount
                                    else presetMatchedApps.count { it.second == cat }

                                    if (cat == PresetCategory.ALL || catCount > 0) {
                                        FilterChip(
                                            selected = selectedCategory == cat,
                                            onClick = { selectedCategory = cat },
                                            shape = RoundedCornerShape(50),
                                            label = {
                                                Text(
                                                    "${cat.label} ($catCount)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                )
                                            },
                                        )
                                    }
                                }
                            }

                            HorizontalDivider()
                        }
                    }

                    if (filteredApps.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "No apps match current filter",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        itemsIndexed(
                            items = filteredApps,
                            key = { _, item -> item.first.packageName },
                        ) { index, (targetApp, category) ->
                            val alreadyAdded = targetApp.packageName in currentScope
                            val isChecked = alreadyAdded || targetApp.packageName in selectedPackages
                            val rowShape = groupedItemShape(index, filteredApps.size)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(rowShape)
                                    .background(
                                        if (alreadyAdded) {
                                            MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerLow
                                        },
                                    )
                                    .clickable(enabled = !alreadyAdded) {
                                        if (targetApp.packageName in selectedPackages) {
                                            selectedPackages.remove(targetApp.packageName)
                                        } else {
                                            selectedPackages.add(targetApp.packageName)
                                        }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    enabled = !alreadyAdded,
                                    onCheckedChange = { checked ->
                                        if (checked) {
                                            if (targetApp.packageName !in selectedPackages) {
                                                selectedPackages.add(targetApp.packageName)
                                            }
                                        } else {
                                            selectedPackages.remove(targetApp.packageName)
                                        }
                                    },
                                )
                                Spacer(Modifier.width(4.dp))
                                AppIconOrPlaceholder(
                                    packageName = targetApp.packageName,
                                    icon = targetApp.icon,
                                    sizeDp = APP_ICON_SIZE_LIST,
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = targetApp.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = targetApp.packageName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    if (alreadyAdded) {
                                        StatusBadge(
                                            text = "Added",
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                    } else {
                                        Surface(
                                            color = when (category) {
                                                PresetCategory.ROOT -> MaterialTheme.colorScheme.errorContainer
                                                PresetCategory.DETECTORS -> MaterialTheme.colorScheme.tertiaryContainer
                                                PresetCategory.SHIZUKU -> MaterialTheme.colorScheme.secondaryContainer
                                                PresetCategory.TOOLS -> MaterialTheme.colorScheme.surfaceVariant
                                                else -> MaterialTheme.colorScheme.primaryContainer
                                            },
                                            shape = RoundedCornerShape(50),
                                        ) {
                                            Text(
                                                text = category.label.split(" ").first(),
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "No known root tools, modules, or detectors are installed on your device.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onApply(selectedPackages.toSet())
                    onDismiss()
                },
                enabled = selectedPackages.isNotEmpty(),
                shape = RoundedCornerShape(50),
            ) {
                Text("Add Selected (${selectedPackages.size})")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
