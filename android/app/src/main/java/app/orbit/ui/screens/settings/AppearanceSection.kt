package app.orbit.ui.screens.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.orbit.R
import app.orbit.ui.components.OrbitFilterChip
import app.orbit.ui.components.OrbitSlider
import app.orbit.ui.theme.OrbitDarkMode
import app.orbit.ui.theme.OrbitTheme
import app.orbit.ui.theme.OrbitThemeId
import app.orbit.ui.theme.OrbitThemes
import app.orbit.ui.theme.deviceAccentHue

/**
 * Settings → Appearance (THEMING 2026-06-22). Three controls:
 *   1. Theme swatches — the curated personality palettes.
 *   2. Light / Dark / System — independent of theme.
 *   3. Accent dial — fine-tune the primary color within accessible bounds.
 *
 * Stateless: reads the current selection, emits choices via callbacks. The
 * accent slider commits on release (onValueChangeFinished) so a drag does not
 * spam DataStore; the whole app retints when the committed value lands.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceSection(
    themeId: OrbitThemeId,
    darkMode: OrbitDarkMode,
    accentHue: Int?,
    onSelectTheme: (OrbitThemeId) -> Unit,
    onSelectDarkMode: (OrbitDarkMode) -> Unit,
    onAccentHue: (Int?) -> Unit
) {
    val isDark = OrbitTheme.colors.isDark
    val context = LocalContext.current
    val deviceHue = remember(context) { deviceAccentHue(context) }
    // The five curated palettes, then Wallpaper: the wallpaper's hue through
    // the same contrast-safe generator (rubric decision 6).
    val themes =
        remember(deviceHue) { OrbitThemes.all + OrbitThemes.def(OrbitThemeId.DEVICE, deviceHue) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = OrbitTheme.spacing.x4, vertical = OrbitTheme.spacing.rowY)
    ) {
        // ---- Theme ----
        // No line under "Theme": the swatches say what it is, and a sentence
        // describing the control was a cost nobody needed to act
        // (design-principles.md, "Every word is a cost").
        Text(
            stringResource(R.string.settings_appearance_theme),
            style = OrbitTheme.type.body,
            color = OrbitTheme.colors.fg
        )
        // SET-16: every theme is in view at once, three to a row (two at
        // large text, so "Wallpaper" stays whole, rubric G3). Until
        // 2026-12-24 the six sat in one sideways-scrolling row whose sixth
        // (Wallpaper) was cut off at the card's edge with nothing saying the
        // row scrolled. A grid has nothing hidden, so it needs no fade.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = OrbitTheme.spacing.x3)
                .selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(OrbitTheme.spacing.x2)
        ) {
            val columns = if (LocalDensity.current.fontScale > LARGE_TEXT_SCALE) 2 else THEME_COLUMNS
            themes.chunked(columns).forEach { rowThemes ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(OrbitTheme.spacing.x2)
                ) {
                    rowThemes.forEach { def ->
                        val swatch = if (isDark) def.dark.accent else def.light.accent
                        ThemeSwatch(
                            label = stringResource(def.id.displayNameRes),
                            color = swatch,
                            selected = def.id == themeId,
                            onClick = { onSelectTheme(def.id) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    // A short last row keeps its cells the same width.
                    repeat(columns - rowThemes.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }

        Spacer(Modifier.size(OrbitTheme.spacing.x5))

        // ---- Light / Dark / System ----
        Text(
            stringResource(R.string.settings_appearance_light_dark),
            style = OrbitTheme.type.body,
            color = OrbitTheme.colors.fg
        )
        // One choice of three, so a radio group of the shared chip
        // (ImportRangeChipGroup's precedent). It was the last stock Material
        // FilterChip in the app, which TalkBack read as three checkboxes.
        Row(
            modifier = Modifier
                .padding(top = OrbitTheme.spacing.x2)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(OrbitTheme.spacing.x2)
        ) {
            OrbitDarkMode.entries.forEach { mode ->
                OrbitFilterChip(
                    label = stringResource(mode.displayNameRes),
                    selected = darkMode == mode,
                    onClick = { onSelectDarkMode(mode) },
                    role = Role.RadioButton
                )
            }
        }

        Spacer(Modifier.size(OrbitTheme.spacing.x5))

        // ---- Accent dial ----
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.settings_appearance_accent),
                style = OrbitTheme.type.body,
                color = OrbitTheme.colors.fg,
                modifier = Modifier.weight(1f)
            )
            if (accentHue != null) {
                // Ink, not accent (rules.md §Design 5), and a full 48dp target
                // (it was about 26dp tall).
                Text(
                    stringResource(R.string.settings_appearance_match_theme),
                    style = OrbitTheme.type.meta,
                    color = OrbitTheme.colors.fg,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(OrbitTheme.shapes.sm)
                        .clickable(role = Role.Button) { onAccentHue(null) }
                        .padding(
                            horizontal = OrbitTheme.spacing.x2,
                            vertical = OrbitTheme.spacing.x1
                        )
                )
            }
        }
        Text(
            if (accentHue == null) {
                stringResource(
                    R.string.settings_appearance_accent_from_theme,
                    stringResource(themeId.displayNameRes)
                )
            } else {
                stringResource(R.string.settings_appearance_accent_custom)
            },
            style = OrbitTheme.type.meta,
            color = OrbitTheme.colors.fgMuted,
            modifier = Modifier.padding(top = OrbitTheme.spacing.hair)
        )

        val seedHue = remember(accentHue, themeId) {
            (accentHue ?: OrbitThemes.defaultHueFor(themeId, deviceHue)).toFloat()
        }
        var liveHue by remember(accentHue, themeId) { mutableStateOf(seedHue) }
        // SET-16: the track shows the hues it chooses from and the thumb is
        // filled with the colour it lands on. Until 2026-12-24 an ink slider
        // sat beside a separate colour dot that looked tappable and did nothing.
        val hueTrack = remember(isDark) {
            Brush.horizontalGradient(
                (0..HUE_TRACK_STOPS).map { i ->
                    OrbitThemes.previewAccent(i * 359 / HUE_TRACK_STOPS, isDark)
                }
            )
        }
        OrbitSlider(
            value = liveHue,
            onValueChange = { liveHue = it },
            onValueChangeFinished = { onAccentHue(liveHue.toInt()) },
            valueRange = 0f..359f,
            label = stringResource(R.string.settings_appearance_accent_slider),
            valueDescription = stringResource(hueName(liveHue)),
            thumbColor = OrbitThemes.previewAccent(liveHue.toInt(), isDark),
            trackBrush = hueTrack,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = OrbitTheme.spacing.x2)
        )
    }
}

/** Themes per row in the grid: six themes make two full rows at phone width. */
private const val THEME_COLUMNS = 3

/**
 * Above this font scale a third of a 360dp card (about 93dp) no longer holds
 * "Wallpaper" on one line, so the grid drops to two columns.
 */
private const val LARGE_TEXT_SCALE = 1.3f

/** Colour stops on the accent track; enough that the gradient reads smooth. */
private const val HUE_TRACK_STOPS = 12

@Composable
private fun ThemeSwatch(
    label: String,
    color: androidx.compose.ui.graphics.Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Resolved here: the semantics block below is not composable. The
    // radio-button role announces "selected" itself, so the name alone.
    val description = stringResource(R.string.settings_appearance_theme_a11y, label)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            // A third of the card (two columns at large text) holds
            // "Wallpaper" on one line (rubric G3, a label never breaks mid-word).
            .clip(OrbitTheme.shapes.md)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = description }
            .padding(vertical = OrbitTheme.spacing.x1)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .then(
                    if (selected) {
                        Modifier.border(2.dp, OrbitTheme.colors.fg, CircleShape)
                    } else {
                        Modifier
                    }
                )
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
        Text(
            text = label,
            style = OrbitTheme.type.micro,
            color = if (selected) OrbitTheme.colors.fg else OrbitTheme.colors.fgMuted,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(top = OrbitTheme.spacing.x1)
        )
    }
}

@PreviewLightDark
@Composable
private fun AppearanceSectionPreview() {
    OrbitTheme {
        AppearanceSection(
            themeId = OrbitThemeId.WARM,
            darkMode = OrbitDarkMode.SYSTEM,
            accentHue = null,
            onSelectTheme = {},
            onSelectDarkMode = {},
            onAccentHue = {}
        )
    }
}

/**
 * A colour name for the accent dial, so TalkBack says "Blue" rather than a
 * number of degrees or a percentage of the track.
 */
@StringRes
private fun hueName(hue: Float): Int = when (((hue % 360f) + 360f) % 360f) {
    in 0f..<15f -> R.string.settings_hue_red
    in 15f..<40f -> R.string.settings_hue_orange
    in 40f..<70f -> R.string.settings_hue_yellow
    in 70f..<160f -> R.string.settings_hue_green
    in 160f..<200f -> R.string.settings_hue_teal
    in 200f..<255f -> R.string.settings_hue_blue
    in 255f..<290f -> R.string.settings_hue_violet
    in 290f..<335f -> R.string.settings_hue_magenta
    else -> R.string.settings_hue_red
}
