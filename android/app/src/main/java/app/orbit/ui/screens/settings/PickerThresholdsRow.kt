package app.orbit.ui.screens.settings

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import app.orbit.R
import app.orbit.ui.theme.OrbitTheme

/**
 * PICK-07 — Settings nav row that opens [PickerThresholdsDialog]. The shared
 * [SettingsNavRow]; the title is functional copy (SET-10, "Groups when adding
 * people"), not a list name, so the privacy curtain (PRIV-03) doesn't apply.
 */
@Composable
fun PickerThresholdsRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Plain words (rubric D7): the row used to read "Picker thresholds /
    // Edit chip-match thresholds".
    SettingsNavRow(
        title = stringResource(R.string.settings_thresholds_title),
        subtitle = stringResource(R.string.settings_thresholds_row_sub),
        onClick = onClick,
        modifier = modifier,
    )
}

@Preview(name = "PickerThresholdsRow — light", showBackground = true)
@Composable
private fun PickerThresholdsRowLightPreview() {
    OrbitTheme(darkTheme = false) {
        PickerThresholdsRow(onClick = {})
    }
}

@Preview(
    name = "PickerThresholdsRow — dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun PickerThresholdsRowDarkPreview() {
    OrbitTheme(darkTheme = true) {
        PickerThresholdsRow(onClick = {})
    }
}
