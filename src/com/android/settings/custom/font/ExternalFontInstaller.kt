/*
 * Copyright (C) 2025 AxionOS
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
package com.android.settings.custom.font

import android.content.Context
import android.graphics.Typeface
import android.graphics.fonts.Font
import android.graphics.fonts.FontFamily
import android.graphics.fonts.FontFamilyUpdateRequest
import android.graphics.fonts.FontFileUpdateRequest
import android.graphics.fonts.FontFileUtil
import android.graphics.fonts.FontManager
import android.graphics.fonts.FontStyle
import android.graphics.fonts.FontVariationAxis
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.os.ServiceManager
import android.provider.OpenableColumns
import android.util.Log
import com.android.internal.statusbar.IStatusBarService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

class ExternalFontInstaller(private val context: Context) {

    companion object {
        private const val TAG = "ExternalFontInstaller"
        private const val CUSTOM_FONT_FILE = "cust_font.ttf"
        private const val MAX_FONT_BYTES = 32L * 1024L * 1024L
        private const val FONT_PREFERENCES = "custom_font_preferences"
        private const val KEY_INSTALLED_FONT_NAME = "installed_font_name"
        private const val ACTIVE_ID = "active_id"
        private const val NAME_PREFIX = "saved_name_"
        private val libraryLock = Any()
        const val DEFAULT_FONT_FAMILY = "sans-serif"

        fun rebootDevice() {
            runCatching {
                val binder = ServiceManager.getService("statusbar")
                val statusBarService = IStatusBarService.Stub.asInterface(binder)
                statusBarService.reboot(false, "system_font_change")
            }.onFailure {
                Log.e(TAG, "Failed to reboot device via statusbar service", it)
            }
        }
    }

    private val fontManager: FontManager = context.getSystemService(FontManager::class.java)

    private val prefs = context.getSharedPreferences(FONT_PREFERENCES, Context.MODE_PRIVATE)
    private val directory = File(context.noBackupFilesDir, "saved_fonts")

    val installedFontName: String?
        get() = prefs.getString(KEY_INSTALLED_FONT_NAME, null)

    data class SavedFont(val file: File, val name: String, val active: Boolean)

    suspend fun savedFonts(): List<SavedFont> = withContext(Dispatchers.IO) {
        synchronized(libraryLock) {
            migrateLegacyFont()
            val active = prefs.getString(ACTIVE_ID, null)
            directory.listFiles().orEmpty()
                .filter { it.isFile && it.extension == "font" }
                .sortedByDescending { it.lastModified() }
                .mapNotNull { file ->
                    val name = prefs.getString(NAME_PREFIX + file.name, null)
                        ?: return@mapNotNull null
                    SavedFont(file, name, active == file.name)
                }
        }
    }

    suspend fun removeSavedFont(saved: SavedFont): Boolean = withContext(Dispatchers.IO) {
        synchronized(libraryLock) {
            val file = saved.file
            if (file.parentFile != directory || file.extension != "font" ||
                prefs.getString(ACTIVE_ID, null) == file.name
            ) return@synchronized false
            if (file.exists() && !file.delete()) return@synchronized false
            prefs.edit().remove(NAME_PREFIX + file.name).apply()
            true
        }
    }

    suspend fun getDisplayName(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }?.substringBeforeLast('.', missingDelimiterValue = "")
                ?.trim()
                ?.take(128)
                ?.takeIf { it.isNotBlank() }
        }.onFailure {
            Log.w(TAG, "Failed to read font display name", it)
        }.getOrNull()
    }

    data class Preview(
        val file: File,
        val postScriptName: String,
        val style: FontStyle,
        val variableWeight: Boolean,
        val heading: Typeface,
        val body: Typeface,
        val temporary: Boolean = false,
    )

    suspend fun loadPreview(uri: Uri): Preview? {
        var pending: File? = null
        try {
            val result = withContext(Dispatchers.IO) {
                val file = copyUriToCache(uri) ?: return@withContext null
                pending = file
                readPreview(file)?.copy(temporary = true)
            }
            if (result != null) pending = null
            return result
        } finally {
            // Also runs if the page is closed while the provider is returning data.
            pending?.delete()
        }
    }

    suspend fun loadSavedPreview(saved: SavedFont): Preview? = withContext(Dispatchers.IO) {
        if (saved.file.parentFile != directory || !saved.file.isFile) return@withContext null
        readPreview(saved.file)
    }

    private fun readPreview(file: File): Preview? = runCatching {
        require(file.length() in 1L..MAX_FONT_BYTES)
        val font = Font.Builder(file).build()
        val buffer = font.buffer
        require(FontFileUtil.isCollectionFont(buffer) == 0)
        val name = requireNotNull(FontFileUtil.getPostScriptName(buffer, 0))
        require(name.isNotBlank())
        val supported = FontFileUtil.getSupportedAxes(buffer, 0)
        val variable = FontVariationAxis.makeTag("wght") in supported

        // Match displaySmallEmphasized and bodyLarge without forcing unsupported axes.
        fun sample(weight: Int, size: Float, rounding: Float): Typeface {
            val axes = listOf(
                FontVariationAxis("wght", weight.toFloat()),
                FontVariationAxis("opsz", size),
                FontVariationAxis("ROND", rounding),
                FontVariationAxis("wdth", 100f),
                FontVariationAxis("GRAD", 0f),
            ).filter { it.openTypeTagValue in supported }
            val face = if (axes.isEmpty()) font else Font.Builder(font)
                .setFontVariationSettings(axes.toTypedArray())
                .setWeight(if (variable) weight else font.style.weight)
                .build()
            return Typeface.CustomFallbackBuilder(FontFamily.Builder(face).build())
                .setStyle(face.style)
                .build()
        }
        Preview(file, name, font.style, variable, sample(500, 36f, 100f), sample(400, 16f, 0f))
    }.onFailure {
        Log.w(TAG, "Cannot preview this font", it)
    }.getOrNull()

    suspend fun installPreview(preview: Preview, displayName: String): Boolean =
        withContext(Dispatchers.IO + NonCancellable) {
            try {
                synchronized(libraryLock) {
                    saveFont(preview.file, displayName) { file ->
                        applyFontToSystem(preview.copy(file = file))
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Could not save custom font", e)
                false
            } finally {
                if (preview.temporary) preview.file.delete()
            }
        }

    // The old picker only kept its last selection. Import that copy before it is replaced.
    private fun migrateLegacyFont() {
        val name = installedFontName ?: return
        if (prefs.contains(ACTIVE_ID)) return
        val old = listOf(context.filesDir, context.cacheDir)
            .map { File(it, CUSTOM_FONT_FILE) }.firstOrNull { it.isFile } ?: return
        runCatching {
            if (saveFont(old, name) { true }) old.delete()
        }.onFailure { Log.w(TAG, "Could not migrate the installed font", it) }
    }

    // File names come from the bytes, never from a document provider. Re-importing the
    // same file reuses its copy, while two different files can share a display name.
    private fun saveFont(source: File, name: String, apply: (File) -> Boolean): Boolean {
        require(source.length() in 1L..MAX_FONT_BYTES)
        check(directory.isDirectory || directory.mkdirs())
        val digest = MessageDigest.getInstance("SHA-256")
        source.inputStream().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        val id = digest.digest().joinToString("") { "%02x".format(it) } + ".font"
        val target = File(directory, id)
        val existing = target.isFile && prefs.contains(NAME_PREFIX + id)
        if (!existing) {
            val pending = File.createTempFile("saving-", ".tmp", directory)
            try {
                source.inputStream().use { input ->
                    pending.outputStream().use { output ->
                        input.copyTo(output)
                        output.fd.sync()
                    }
                }
                check(pending.renameTo(target))
            } finally {
                pending.delete()
            }
        }
        var installed = false
        try {
            installed = apply(target)
            if (!installed) return false
            target.setLastModified(System.currentTimeMillis())
            prefs.edit()
                .putString(NAME_PREFIX + id, name)
                .putString(KEY_INSTALLED_FONT_NAME, name)
                .putString(ACTIVE_ID, id)
                .apply()
            return true
        } finally {
            if (!installed && !existing) target.delete()
        }
    }

    suspend fun resetFontUpdates(): Boolean = withContext(Dispatchers.IO) {
        synchronized(libraryLock) {
            runCatching {
                migrateLegacyFont()
                if (installedFontName != null && !prefs.contains(ACTIVE_ID)) {
                    val legacy = File(context.filesDir, CUSTOM_FONT_FILE)
                    val cached = File(context.cacheDir, CUSTOM_FONT_FILE)
                    check(!legacy.isFile && !cached.isFile) { "Could not save the previous font" }
                }
                fontManager.clearUpdates()
                prefs.edit().remove(KEY_INSTALLED_FONT_NAME).remove(ACTIVE_ID).apply()
                true
            }.onFailure {
                Log.e(TAG, "Failed to reset system font", it)
            }.getOrDefault(false)
        }
    }

    private fun copyUriToCache(uri: Uri): File? {
        var pending: File? = null
        return try {
            val file = File.createTempFile("font-preview-", ".tmp", context.cacheDir)
            pending = file
            requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
                file.outputStream().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var total = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        require(count > 0)
                        total += count
                        require(total <= MAX_FONT_BYTES)
                        output.write(buffer, 0, count)
                    }
                }
            }
            file
        } catch (e: Exception) {
            pending?.delete()
            Log.w(TAG, "Failed to copy font", e)
            null
        }
    }

    private fun applyFontToSystem(preview: Preview): Boolean {
        return runCatching {
            ParcelFileDescriptor.open(preview.file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                val fontFileUpdateRequest = FontFileUpdateRequest(pfd, ByteArray(0))
                val updateRequestBuilder = FontFamilyUpdateRequest.Builder()
                    .addFontFileUpdateRequest(fontFileUpdateRequest)

                val config = fontManager.fontConfig
                val aliases = config.aliases.mapTo(mutableSetOf()) { it.name }
                activeFontFamilyNames().filterNot { it in aliases }.forEach { familyName ->
                    val font = FontFamilyUpdateRequest.Font.Builder(
                        preview.postScriptName,
                        if (preview.variableWeight) FontStyle() else preview.style,
                    ).build()
                    val family = FontFamilyUpdateRequest.FontFamily.Builder(
                        familyName,
                        listOf(font),
                    ).build()
                    updateRequestBuilder.addFontFamily(family)
                }

                fontManager.updateFontFamily(
                    updateRequestBuilder.build(),
                    config.configVersion,
                ) == FontManager.RESULT_SUCCESS
            }
        }.onFailure {
            Log.e(TAG, "Failed to update system font", it)
        }.getOrDefault(false)
    }

    private fun activeFontFamilyNames(): Set<String> {
        val names = linkedSetOf(DEFAULT_FONT_FAMILY)
        val configFamilyIds = intArrayOf(
            com.android.internal.R.string.config_bodyFontFamily,
            com.android.internal.R.string.config_bodyFontFamilyMedium,
            com.android.internal.R.string.config_headlineFontFamily,
            com.android.internal.R.string.config_headlineFontFamilyMedium,
        )
        configFamilyIds.forEach { resourceId ->
            runCatching { context.resources.getString(resourceId).trim() }
                .getOrNull()
                ?.takeIf { it.isNotEmpty() && it != "google-sans-flex" }
                ?.let(names::add)
        }
        return names
    }
}
