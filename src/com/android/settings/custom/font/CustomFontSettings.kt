/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.settings.custom.font

import android.app.Application
import android.app.settings.SettingsEnums
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.android.settings.R
import com.android.settings.core.InstrumentedFragment
import com.android.settings.custom.font.ExternalFontInstaller.Preview
import com.android.settings.custom.font.ExternalFontInstaller.SavedFont
import com.android.settingslib.spa.framework.theme.SettingsTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class CustomFontSettings : InstrumentedFragment() {
    private val model by lazy { ViewModelProvider(this)[FontPickerModel::class.java] }
    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) model.open(uri)
    }

    override fun getMetricsCategory() = SettingsEnums.DISPLAY

    override fun onResume() {
        super.onResume()
        requireActivity().setTitle(R.string.custom_font_title)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = ComposeView(requireContext()).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
            SettingsTheme {
                FontPickerPage(model) {
                    picker.launch(
                        arrayOf(
                            "font/ttf", "font/otf", "application/x-font-ttf",
                            "application/x-font-opentype",
                        )
                    )
                }
            }
        }
    }
}

/** Keep the pending file across rotation and discard it when leaving the page. */
class FontPickerModel(application: Application) : AndroidViewModel(application) {
    private val installer = ExternalFontInstaller(application)
    private var loading: Job? = null
    private var imported: Preview? = null
    var importedName by mutableStateOf<String?>(null)
        private set
    var saved by mutableStateOf(emptyList<SavedFont>())
        private set
    var selected by mutableStateOf<SavedFont?>(null)
        private set
    var preview by mutableStateOf<Preview?>(null)
        private set
    var busy by mutableStateOf(true)
        private set
    var error by mutableStateOf<Int?>(null)
        private set
    var rebootRequested by mutableStateOf(false)
    var appliedName by mutableStateOf(installer.installedFontName)
        private set

    private val initialLoad = viewModelScope.launch {
        saved = installer.savedFonts()
        appliedName = installer.installedFontName
        busy = false
        select(saved.firstOrNull { it.active })
    }

    fun open(uri: Uri) {
        viewModelScope.launch {
            // Activity results can be delivered while the saved list is still loading.
            initialLoad.join()
            if (busy) return@launch
            busy = true
            error = null
            val name = installer.getDisplayName(uri)
            val pending = installer.loadPreview(uri)
            busy = false
            if (pending == null) {
                error = R.string.toast_invalid_font_file
                return@launch
            }
            discardImport()
            imported = pending
            importedName = name ?: pending.postScriptName
            select(null)
        }
    }

    fun select(item: SavedFont?) {
        if (busy) return
        loading?.cancel()
        selected = item
        error = null
        preview = if (item == null) imported else null
        if (item != null) {
            loading = viewModelScope.launch {
                preview = installer.loadSavedPreview(item)
                if (preview == null) error = R.string.toast_invalid_font_file
            }
        }
    }

    fun applySelection() {
        val face = preview ?: return
        val name = selected?.name ?: importedName ?: return
        if (busy || selected?.active == true) return
        busy = true
        error = null
        viewModelScope.launch {
            // The installer owns the temporary file once Apply is confirmed.
            if (face.temporary) imported = null
            val success = installer.installPreview(face, name)
            if (success || face.temporary) discardImport()
            if (success) {
                appliedName = name
                saved = installer.savedFonts()
                busy = false
                select(saved.firstOrNull { it.active })
                rebootRequested = true
            } else {
                busy = false
                if (face.temporary) select(saved.firstOrNull { it.active })
                error = R.string.toast_failed_apply_font
            }
        }
    }

    fun remove(item: SavedFont) {
        if (busy || item.active) return
        busy = true
        viewModelScope.launch {
            val removed = installer.removeSavedFont(item)
            busy = false
            if (removed) {
                saved = saved - item
                if (selected == item) {
                    select(if (imported != null) null else saved.firstOrNull { it.active })
                }
            } else {
                error = R.string.custom_font_remove_failed
            }
        }
    }

    fun reset() {
        if (busy) return
        busy = true
        loading?.cancel()
        viewModelScope.launch {
            if (installer.resetFontUpdates()) {
                discardImport()
                appliedName = null
                saved = installer.savedFonts()
                busy = false
                select(null)
                ExternalFontInstaller.rebootDevice()
            } else {
                busy = false
                error = R.string.toast_failed_apply_font
            }
        }
    }

    private fun discardImport() {
        imported?.file?.delete()
        imported = null
        importedName = null
    }

    override fun onCleared() {
        discardImport()
        super.onCleared()
    }
}

@Composable
private fun FontPickerPage(model: FontPickerModel, onChoose: () -> Unit) {
    var removing by remember { mutableStateOf<SavedFont?>(null) }
    var resetting by remember { mutableStateOf(false) }
    val scroll = rememberLazyListState()
    val selection = model.selected
    val importedName = model.importedName
    val preview = model.preview
    val appliedName = model.appliedName
    val chosen = when {
        selection == null -> importedName
        selection.active -> null
        else -> selection.name
    }

    LaunchedEffect(selection, importedName, model.error) {
        scroll.scrollToItem(0)
    }

    Column(
        modifier = Modifier.fillMaxSize().navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LazyColumn(
            state = scroll,
            modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                FontSample(preview, chosen, appliedName)
            }
            item {
                if (model.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                model.error?.let {
                    Text(stringResource(it), color = MaterialTheme.colorScheme.error)
                }
                Text(
                    text = stringResource(R.string.custom_font_summary),
                    modifier = Modifier.padding(vertical = 12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = onChoose,
                    enabled = !model.busy,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.add_font)) }
            }
            if (model.saved.isNotEmpty()) {
                if (importedName != null) {
                    item {
                        FontRow(
                            name = importedName,
                            selected = selection == null,
                            active = false,
                            enabled = !model.busy,
                            onSelect = { model.select(null) },
                        )
                    }
                }
                item {
                    Text(
                        stringResource(R.string.custom_font_saved),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
                    )
                }
                items(model.saved, key = { it.file.name }) { item ->
                    FontRow(
                        name = item.name,
                        selected = selection == item,
                        active = item.active,
                        enabled = !model.busy,
                        onSelect = { model.select(item) },
                        onRemove = { removing = item },
                    )
                }
            }
            if (appliedName != null) {
                item {
                    TextButton(
                        onClick = { resetting = true },
                        enabled = !model.busy,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.custom_font_restore_default)) }
                }
            }
        }
        if (chosen != null && preview != null) {
            Button(
                onClick = model::applySelection,
                enabled = !model.busy,
                modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) { Text(stringResource(R.string.custom_font_apply)) }
        }
    }

    removing?.let { item ->
        Confirmation(
            stringResource(R.string.custom_font_remove_title, item.name),
            R.string.custom_font_remove_message,
            R.string.custom_font_remove,
            android.R.string.cancel,
            { removing = null },
            { model.remove(item) },
        )
    }
    if (resetting) {
        Confirmation(
            stringResource(R.string.custom_font_reset_title),
            R.string.reset_font_confirmation,
            R.string.custom_font_reset_action,
            android.R.string.cancel,
            { resetting = false },
            model::reset,
        )
    }
    if (model.rebootRequested) {
        Confirmation(
            stringResource(R.string.custom_font_restart_title),
            R.string.custom_font_restart_message,
            R.string.custom_font_restart_now,
            R.string.action_later,
            { model.rebootRequested = false },
            { ExternalFontInstaller.rebootDevice() },
        )
    }
}

@Composable
private fun Confirmation(
    title: String,
    message: Int,
    positive: Int,
    negative: Int,
    dismiss: () -> Unit,
    confirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(title) },
        text = { Text(stringResource(message)) },
        confirmButton = {
            TextButton(onClick = {
                dismiss()
                confirm()
            }) { Text(stringResource(positive)) }
        },
        dismissButton = {
            TextButton(onClick = dismiss) { Text(stringResource(negative)) }
        },
    )
}

@Composable
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun FontSample(preview: Preview?, chosen: String?, applied: String?) {
    val label = when {
        chosen != null -> stringResource(R.string.custom_font_preview_selected, chosen)
        applied != null -> stringResource(R.string.custom_font_applied_summary, applied)
        else -> stringResource(R.string.custom_font_no_font_applied)
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(label, style = MaterialTheme.typography.labelLargeEmphasized, maxLines = 2,
                overflow = TextOverflow.Ellipsis)
            Text(
                text = stringResource(R.string.custom_font_preview_sample),
                fontFamily = preview?.heading?.let { FontFamily(it) },
                style = MaterialTheme.typography.displaySmallEmphasized.copy(
                    fontSynthesis = FontSynthesis.None,
                ),
            )
            Text(
                text = stringResource(R.string.custom_font_preview_body),
                fontFamily = preview?.body?.let { FontFamily(it) },
                style = MaterialTheme.typography.bodyLarge.copy(fontSynthesis = FontSynthesis.None),
                lineHeight = 24.sp,
            )
            if (preview != null) {
                Text(
                    text = if (preview.variableWeight) {
                        stringResource(R.string.custom_font_variable_weight)
                    } else {
                        stringResource(R.string.custom_font_fixed_weight, preview.style.weight)
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun FontRow(
    name: String,
    selected: Boolean,
    active: Boolean,
    enabled: Boolean,
    onSelect: () -> Unit,
    onRemove: (() -> Unit)? = null,
) {
    Surface(
        onClick = onSelect,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().semantics { this.selected = selected },
        shape = MaterialTheme.shapes.large,
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RadioButton(selected = selected, onClick = null, enabled = enabled)
            Column(modifier = Modifier.weight(1f)) {
                Text(name, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (active || onRemove == null) {
                    Text(
                        stringResource(if (active) R.string.custom_font_in_use
                            else R.string.custom_font_selected_file),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
            if (!active && onRemove != null) {
                TextButton(onClick = onRemove, enabled = enabled) {
                    Text(stringResource(R.string.custom_font_remove))
                }
            }
        }
    }
}
