/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.flex.theme

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import org.mozilla.fenix.flex.ui.FlexAlertDialog
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import java.util.UUID
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Provides the active Kustom theme's CSS `border-radius` override (in [Dp]) across Flex chrome,
 * or `null` when using the default theme shapes.
 */
val LocalFlexKustomCornerRadius = staticCompositionLocalOf<Dp?> { null }

/**
 * Provides the active Kustom theme's background texture modifier (velvet/grain/stardust) so
 * inner containers can draw textures on top of their [Surface] background color.
 */
val LocalFlexKustomTextureModifier = staticCompositionLocalOf<Modifier> { Modifier }

/**
 * User-authored Kustom theme for Canover Flex, supporting custom hex colors and
 * standard CSS declarations (e.g. `texture: grain; intensity: 0.25; border-radius: 20px;`).
 */
@Serializable
data class FlexKustomTheme(
    val id: String,
    val name: String,
    val primaryHex: String = "#3A5BFF",
    val surfaceHex: String = "#161822",
    val backgroundHex: String = "#10121A",
    val codeAttributes: String = "texture: none;\nintensity: 0.25;\nborder-radius: 18px;",
) {
    /**
     * Parses CSS `property: value;` declarations (stripping CSS comments and optional `{ ... }`
     * blocks). Also accepts legacy `key=value` entries for backward compatibility.
     */
    fun parsedAttributes(): Map<String, String> {
        val noComments = codeAttributes.replace(Regex("/\\*[\\s\\S]*?\\*/"), "")
        val body = if (noComments.contains('{') && noComments.contains('}')) {
            noComments.substringAfter('{').substringBeforeLast('}')
        } else {
            noComments
        }
        return body
            .split(';', '\n')
            .mapNotNull { raw ->
                val line = raw.trim()
                if (line.isEmpty()) return@mapNotNull null
                val sepIdx = line.indexOf(':').takeIf { it > 0 } ?: line.indexOf('=').takeIf { it > 0 } ?: return@mapNotNull null
                val key = line.substring(0, sepIdx).trim().lowercase()
                val value = line.substring(sepIdx + 1).trim()
                if (key.isNotEmpty() && value.isNotEmpty()) key to value else null
            }
            .toMap()
    }

    /** Resolved CSS `texture` value (`velvet`, `grain`, `stardust`, or `none`). */
    fun cssTexture(): String = parsedAttributes()["texture"]?.lowercase() ?: "none"

    /** Resolved CSS `intensity` / `texture-intensity` clamped to `0f..1f`. */
    fun cssTextureIntensity(): Float {
        val attrs = parsedAttributes()
        val raw = attrs["intensity"] ?: attrs["texture-intensity"] ?: return 0.25f
        return raw.removeSuffix("%").toFloatOrNull()?.let { v ->
            if (raw.endsWith("%")) (v / 100f).coerceIn(0f, 1f) else v.coerceIn(0f, 1f)
        } ?: 0.25f
    }

    /** Resolved CSS `border-radius` in dp (supports `px`, `dp`, or bare numbers; clamped `0..32`). */
    fun cssBorderRadiusDp(): Float? {
        val raw = parsedAttributes()["border-radius"] ?: parsedAttributes()["cornerradius"] ?: return null
        return raw.lowercase().removeSuffix("px").removeSuffix("dp").trim().toFloatOrNull()?.coerceIn(0f, 32f)
    }
}

class FlexKustomThemeStore(
    private val prefs: SharedPreferences,
) {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
    )

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun getAll(): List<FlexKustomTheme> {
        val raw = prefs.getString(KEY_THEMES, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<FlexKustomTheme>>(raw) }.getOrDefault(emptyList())
    }

    var activeThemeId: String?
        get() = prefs.getString(KEY_ACTIVE_ID, null)
        set(value) {
            prefs.edit { putString(KEY_ACTIVE_ID, value) }
            themeRevision.intValue += 1
        }

    fun getActiveTheme(): FlexKustomTheme? {
        val id = activeThemeId ?: return null
        return getAll().firstOrNull { it.id == id }
    }

    fun save(theme: FlexKustomTheme): FlexKustomTheme {
        val existing = getAll()
        val updated = if (existing.any { it.id == theme.id }) {
            existing.map { if (it.id == theme.id) theme else it }
        } else {
            existing + theme
        }
        prefs.edit { putString(KEY_THEMES, json.encodeToString(updated)) }
        themeRevision.intValue += 1
        return theme
    }

    fun delete(id: String) {
        val updated = getAll().filterNot { it.id == id }
        prefs.edit { putString(KEY_THEMES, json.encodeToString(updated)) }
        if (activeThemeId == id) {
            prefs.edit { putString(KEY_ACTIVE_ID, null) }
        }
        themeRevision.intValue += 1
    }

    data class ResolvedKustomColors(
        val primaryArgb: Int,
        val onPrimaryArgb: Int,
        val surfaceArgb: Int,
        val surfaceContainerArgb: Int,
        val backgroundArgb: Int,
        val onBackgroundArgb: Int,
        val onSurfaceArgb: Int,
        val onSurfaceVariantArgb: Int,
        val outlineVariantArgb: Int,
        val isDarkSurface: Boolean,
        val isDarkBackground: Boolean,
        val texture: String,
        val intensity: Float,
        val cornerRadiusDp: Float?,
    )

    companion object {
        const val PREFS_NAME = "canover_flex_kustom_themes"
        private const val KEY_THEMES = "kustom_themes_json"
        private const val KEY_ACTIVE_ID = "kustom_active_theme_id"

        /** Global Compose revision counter bumped on every Kustom theme change. */
        val themeRevision = mutableIntStateOf(0)

        fun resolveArgbColors(theme: FlexKustomTheme): ResolvedKustomColors {
            val css = theme.parsedAttributes()
            val primary = parseHexColor(
                css["accent-color"] ?: css["primary-color"] ?: css["primary"] ?: theme.primaryHex,
                Color(0xFF3A5BFF),
            )
            val surface = parseHexColor(
                css["surface-color"] ?: css["surface"] ?: theme.surfaceHex,
                Color(0xFF161822),
            )
            val background = parseHexColor(
                css["background-color"] ?: css["background"] ?: theme.backgroundHex,
                Color(0xFF10121A),
            )
            val explicitText = (css["text-color"] ?: css["color"])
                ?.let { parseHexColor(it, Color.Unspecified) }
                ?.takeIf { it != Color.Unspecified }
            val onSurface = explicitText ?: contrastingContentColor(surface)
            val onBackground = explicitText ?: contrastingContentColor(background)
            val onSurfaceVariant = onSurface.copy(alpha = 0.72f)
            val onPrimary = contrastingContentColor(primary)
            val surfaceLiftTarget = if (surface.luminance() < 0.45f) Color.White else Color.Black
            val surfaceContainer = lerp(surface, surfaceLiftTarget, 0.10f)
            val outlineVariant = onSurface.copy(alpha = 0.22f)
            return ResolvedKustomColors(
                primaryArgb = primary.toArgb(),
                onPrimaryArgb = onPrimary.toArgb(),
                surfaceArgb = surface.toArgb(),
                surfaceContainerArgb = surfaceContainer.toArgb(),
                backgroundArgb = background.toArgb(),
                onBackgroundArgb = onBackground.toArgb(),
                onSurfaceArgb = onSurface.toArgb(),
                onSurfaceVariantArgb = onSurfaceVariant.toArgb(),
                outlineVariantArgb = outlineVariant.toArgb(),
                isDarkSurface = surface.luminance() < 0.45f,
                isDarkBackground = background.luminance() < 0.45f,
                texture = theme.cssTexture(),
                intensity = theme.cssTextureIntensity(),
                cornerRadiusDp = theme.cssBorderRadiusDp(),
            )
        }

        private val NAMED_COLORS = mapOf(
            "black" to Color(0xFF000000),
            "white" to Color(0xFFFFFFFF),
            "red" to Color(0xFFE53935),
            "green" to Color(0xFF43A047),
            "blue" to Color(0xFF1E88E5),
            "cyan" to Color(0xFF00ACC1),
            "magenta" to Color(0xFFD81B60),
            "yellow" to Color(0xFFFDD835),
            "orange" to Color(0xFFFB8C00),
            "purple" to Color(0xFF8E24AA),
            "pink" to Color(0xFFEC407A),
            "gray" to Color(0xFF757575),
            "grey" to Color(0xFF757575),
        )

        fun parseHexColor(hex: String, fallback: Color): Color {
            val trimmed = hex.trim()
            NAMED_COLORS[trimmed.lowercase()]?.let { return it }
            val clean = trimmed.removePrefix("#")
            val parsed = when (clean.length) {
                3 -> {
                    val expanded = buildString(6) {
                        clean.forEach { ch -> append(ch).append(ch) }
                    }
                    expanded.toLongOrNull(16)?.let { 0xFF000000L or it }
                }
                6 -> clean.toLongOrNull(16)?.let { 0xFF000000L or it }
                8 -> clean.toLongOrNull(16)
                else -> null
            } ?: return fallback
            return Color(parsed)
        }

        private fun contrastingContentColor(container: Color): Color =
            if (container.luminance() < 0.45f) Color(0xFFF2F4FA) else Color(0xFF14161F)

        fun applyToColorScheme(base: ColorScheme, theme: FlexKustomTheme?): ColorScheme {
            if (theme == null) return base
            val css = theme.parsedAttributes()
            val primary = parseHexColor(
                css["accent-color"] ?: css["primary-color"] ?: css["primary"] ?: theme.primaryHex,
                base.primary,
            )
            val surface = parseHexColor(
                css["surface-color"] ?: css["surface"] ?: theme.surfaceHex,
                base.surface,
            )
            val background = parseHexColor(
                css["background-color"] ?: css["background"] ?: theme.backgroundHex,
                base.background,
            )
            val explicitText = (css["text-color"] ?: css["color"])?.let { parseHexColor(it, Color.Unspecified) }
                ?.takeIf { it != Color.Unspecified }
            val surfaceAlpha = css["opacity"]?.toFloatOrNull()?.coerceIn(0.3f, 1f) ?: 1f

            val onBackground = explicitText ?: contrastingContentColor(background)
            val onSurface = explicitText ?: contrastingContentColor(surface)
            val onSurfaceVariant = onSurface.copy(alpha = 0.72f)
            val onPrimary = contrastingContentColor(primary)

            val surfaceContainerLow = lerp(background, surface, 0.45f)
            val surfaceLiftTarget = if (surface.luminance() < 0.45f) Color.White else Color.Black
            val surfaceContainerHigh = lerp(surface, surfaceLiftTarget, 0.12f).copy(alpha = surfaceAlpha)
            val primaryContainer = lerp(surface, primary, 0.30f)
            val onPrimaryContainer = contrastingContentColor(primaryContainer)
            val secondaryContainer = lerp(surface, primary, 0.22f)
            val onSecondaryContainer = contrastingContentColor(secondaryContainer)

            return base.copy(
                primary = primary,
                onPrimary = onPrimary,
                primaryContainer = primaryContainer,
                onPrimaryContainer = onPrimaryContainer,
                secondary = primary,
                onSecondary = onPrimary,
                secondaryContainer = secondaryContainer,
                onSecondaryContainer = onSecondaryContainer,
                background = background,
                onBackground = onBackground,
                surface = surface,
                onSurface = onSurface,
                surfaceTint = primary,
                surfaceVariant = surfaceContainerHigh,
                onSurfaceVariant = onSurfaceVariant,
                surfaceContainerLowest = background,
                surfaceContainerLow = surfaceContainerLow,
                surfaceContainer = surface,
                surfaceContainerHigh = surfaceContainerHigh,
                surfaceContainerHighest = lerp(surface, surfaceLiftTarget, 0.18f),
                outline = onSurface.copy(alpha = 0.35f),
                outlineVariant = onSurface.copy(alpha = 0.18f),
            )
        }
    }
}

@Composable
fun FlexKustomThemesDialog(
    themes: List<FlexKustomTheme>,
    activeThemeId: String?,
    onSaveAndApply: (FlexKustomTheme) -> Unit,
    onSelectTheme: (String?) -> Unit,
    onDeleteTheme: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var hasUnsavedChanges by remember { mutableStateOf(false) }
    var saveCurrentAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    FlexAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kustom themes") },
        text = {
            FlexKustomThemesEditorContent(
                themes = themes,
                activeThemeId = activeThemeId,
                onSaveAndApply = onSaveAndApply,
                onSelectTheme = onSelectTheme,
                onDeleteTheme = onDeleteTheme,
                onEditorDirtyStateChanged = { dirty, saveNow ->
                    hasUnsavedChanges = dirty
                    saveCurrentAction = saveNow
                },
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .testTag("flex_kustom_themes_dialog"),
            )
        },
        dismissButton = if (hasUnsavedChanges) {
            {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("flex_kustom_discard"),
                ) {
                    Text("Discard")
                }
            }
        } else {
            null
        },
        confirmButton = {
            if (hasUnsavedChanges) {
                TextButton(
                    onClick = {
                        saveCurrentAction?.invoke()
                        onDismiss()
                    },
                    modifier = Modifier.testTag("flex_kustom_save_and_close"),
                ) {
                    Text("Save & close")
                }
            } else {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("flex_kustom_close"),
                ) {
                    Text("Close")
                }
            }
        },
    )
}

/**
 * Shared Kustom themes list + live editor used by both `||| > Kustom themes` ([FlexKustomThemesDialog])
 * and `Settings > Customize > Kustom themes` ([FlexKustomThemesScreen]).
 *
 * - Selecting a saved theme immediately loads its exact name, hex colors, and CSS attributes into
 *   the editor AND applies it live.
 * - Editing updates the currently selected theme in place without touching or renaming other themes.
 * - `+ New Kustom theme` starts a clean blank theme (`texture: none;`, no Velvet leakage).
 */
@Composable
fun FlexKustomThemesEditorContent(
    themes: List<FlexKustomTheme>,
    activeThemeId: String?,
    onSaveAndApply: (FlexKustomTheme) -> Unit,
    onSelectTheme: (String?) -> Unit,
    onDeleteTheme: (String) -> Unit,
    modifier: Modifier = Modifier,
    onEditorDirtyStateChanged: ((hasUnsavedChanges: Boolean, saveNow: () -> Unit) -> Unit)? = null,
) {
    val defaultPrimary = "#3A5BFF"
    val defaultSurface = "#1A1D2B"
    val defaultBackground = "#11131C"
    val defaultCss = "texture: none;\nintensity: 0.55;\nborder-radius: 20px;"

    var editingThemeId by remember { mutableStateOf(activeThemeId) }
    val initialEditing = themes.firstOrNull { it.id == editingThemeId }
    var name by remember { mutableStateOf(initialEditing?.name ?: "") }
    var primaryHex by remember { mutableStateOf(initialEditing?.primaryHex ?: defaultPrimary) }
    var surfaceHex by remember { mutableStateOf(initialEditing?.surfaceHex ?: defaultSurface) }
    var backgroundHex by remember { mutableStateOf(initialEditing?.backgroundHex ?: defaultBackground) }
    var codeAttrs by remember { mutableStateOf(initialEditing?.codeAttributes ?: defaultCss) }

    fun loadThemeIntoEditor(theme: FlexKustomTheme?) {
        editingThemeId = theme?.id
        name = theme?.name ?: ""
        primaryHex = theme?.primaryHex ?: defaultPrimary
        surfaceHex = theme?.surfaceHex ?: defaultSurface
        backgroundHex = theme?.backgroundHex ?: defaultBackground
        codeAttrs = theme?.codeAttributes ?: defaultCss
    }

    // If the currently edited theme was deleted externally, reset editor cleanly
    LaunchedEffect(themes, editingThemeId) {
        if (editingThemeId != null && themes.none { it.id == editingThemeId }) {
            loadThemeIntoEditor(null)
        }
    }

    val previewTheme = remember(name, primaryHex, surfaceHex, backgroundHex, codeAttrs) {
        FlexKustomTheme(
            id = editingThemeId ?: "preview",
            name = name.ifBlank { "Preview" },
            primaryHex = primaryHex,
            surfaceHex = surfaceHex,
            backgroundHex = backgroundHex,
            codeAttributes = codeAttrs,
        )
    }
    val previewScheme = FlexKustomThemeStore.applyToColorScheme(MaterialTheme.colorScheme, previewTheme)

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier,
    ) {
        OutlinedButton(
            onClick = {
                onSelectTheme(null)
                loadThemeIntoEditor(null)
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("flex_kustom_select_default"),
        ) {
            Text("Default theme" + if (activeThemeId == null) " ✓" else "")
        }

        themes.forEach { t ->
            val swatchPrimary = FlexKustomThemeStore.parseHexColor(t.primaryHex, MaterialTheme.colorScheme.primary)
            val swatchBg = FlexKustomThemeStore.parseHexColor(t.backgroundHex, MaterialTheme.colorScheme.background)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(swatchBg)
                        .border(2.dp, swatchPrimary, CircleShape),
                )
                TextButton(
                    onClick = {
                        onSelectTheme(t.id)
                        loadThemeIntoEditor(t)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("flex_kustom_select_${t.id}"),
                ) {
                    Text(t.name + if (t.id == activeThemeId) " ✓" else "")
                }
                TextButton(
                    onClick = {
                        if (editingThemeId == t.id) {
                            loadThemeIntoEditor(null)
                        }
                        onDeleteTheme(t.id)
                    },
                    modifier = Modifier.testTag("flex_kustom_delete_${t.id}"),
                ) { Text("×") }
            }
        }

        OutlinedButton(
            onClick = { loadThemeIntoEditor(null) },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("flex_kustom_new_button"),
        ) {
            Text("+ New Kustom theme")
        }

        val editingExisting = themes.firstOrNull { it.id == editingThemeId }

        fun saveCurrentEdits() {
            val targetId = editingExisting?.id ?: UUID.randomUUID().toString()
            val resolvedName = name.trim().ifEmpty {
                editingExisting?.name ?: "Kustom ${themes.size + 1}"
            }
            val saved = FlexKustomTheme(
                id = targetId,
                name = resolvedName,
                primaryHex = primaryHex.trim(),
                surfaceHex = surfaceHex.trim(),
                backgroundHex = backgroundHex.trim(),
                codeAttributes = codeAttrs.trim(),
            )
            editingThemeId = saved.id
            name = saved.name
            onSaveAndApply(saved)
        }

        val hasUnsavedChanges = if (editingExisting != null) {
            name.trim() != editingExisting.name ||
                primaryHex.trim() != editingExisting.primaryHex ||
                surfaceHex.trim() != editingExisting.surfaceHex ||
                backgroundHex.trim() != editingExisting.backgroundHex ||
                codeAttrs.trim() != editingExisting.codeAttributes
        } else {
            name.isNotBlank() ||
                primaryHex.trim() != defaultPrimary ||
                surfaceHex.trim() != defaultSurface ||
                backgroundHex.trim() != defaultBackground ||
                codeAttrs.trim() != defaultCss
        }

        LaunchedEffect(hasUnsavedChanges, editingThemeId, name, primaryHex, surfaceHex, backgroundHex, codeAttrs, themes) {
            onEditorDirtyStateChanged?.invoke(hasUnsavedChanges) { saveCurrentEdits() }
        }

        Text(
            text = if (editingExisting != null) {
                "Editing: ${editingExisting.name}"
            } else {
                "Create new Kustom theme"
            },
            style = MaterialTheme.typography.titleSmall,
        )

        // Live preview strip showing resolved background, surface, accent, and border radius
        val previewRadius = (previewTheme.cssBorderRadiusDp() ?: 14f).dp
        Surface(
            shape = RoundedCornerShape(previewRadius),
            color = previewScheme.background,
            border = BorderStroke(1.5.dp, previewScheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("flex_kustom_preview_card"),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(previewScheme.primary),
                )
                Surface(
                    shape = RoundedCornerShape((previewRadius.value * 0.6f).dp),
                    color = previewScheme.surface,
                    modifier = Modifier
                        .weight(1f)
                        .height(26.dp),
                ) {
                    Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.padding(horizontal = 8.dp)) {
                        Text(
                            text = "Preview • ${previewTheme.cssTexture()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = previewScheme.onSurface,
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Theme name") },
            placeholder = { Text("e.g. Midnight Slate") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("flex_kustom_name_input"),
        )
        OutlinedTextField(
            value = primaryHex,
            onValueChange = { primaryHex = it },
            label = { Text("Accent / Primary hex") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("flex_kustom_primary_input"),
        )
        OutlinedTextField(
            value = surfaceHex,
            onValueChange = { surfaceHex = it },
            label = { Text("Surface hex") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("flex_kustom_surface_input"),
        )
        OutlinedTextField(
            value = backgroundHex,
            onValueChange = { backgroundHex = it },
            label = { Text("Background hex") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("flex_kustom_bg_input"),
        )
        OutlinedTextField(
            value = codeAttrs,
            onValueChange = { codeAttrs = it },
            label = { Text("CSS attributes (texture: none|shiny|matte|fuzzy|grain|velvet|stardust; intensity: 0.55; border-radius: 20px;)") },
            maxLines = 4,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("flex_kustom_css_input"),
        )
        OutlinedButton(
            onClick = { saveCurrentEdits() },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("flex_kustom_save_button"),
        ) {
            Text(if (editingExisting != null) "Save & apply changes" else "Save & apply Kustom theme")
        }
    }
}
