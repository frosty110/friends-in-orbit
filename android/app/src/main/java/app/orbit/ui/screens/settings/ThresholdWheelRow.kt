package app.orbit.ui.screens.settings

import android.content.res.Configuration
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import app.orbit.R
import app.orbit.ui.components.OrbitWheelPicker
import app.orbit.ui.theme.OrbitTheme

/**
 * PICK-07: one row on the Groups when adding people page ([GroupsPage]).
 *
 * Layout: the whole sentence on top ("Commonly called: the top 20%"), the
 * number wheel beneath it ([OrbitWheelPicker], ADR 0011), the helper line
 * (meta, fgMuted) under that. The sentence carries the value as an argument
 * so a translator can put the number anywhere in it (voice.md: keep a
 * sentence whole); [label] words it from the centred number, so it follows
 * the wheel as it turns.
 *
 * [value] is the chosen number and [onCommit] fires once the wheel settles
 * on a new one, or, if the row leaves while the wheel is still turning, with
 * the number it shows then. A new [resetKey] stops a turning wheel without
 * saving it. The live, centred number stays inside this row: fed back to
 * the caller as [value] mid-turn, it told the wheel the turn had already been
 * saved, so it never committed (found 2026-12-24, when the groups dialog
 * became a page that saves as you go).
 *
 * It was a [−] value [+] stepper, one unit a tap, over ranges that run to
 * 3650 days: taking "Recently added" from 30 days to a year was 335 taps. The
 * wheel keeps what the stepper was chosen for (whole numbers, a precise
 * value, no fuzzy drag) and crosses the range in a flick.
 *
 * TalkBack hears [name] ("Recently added") as the control and the sentence as
 * its value, and adjusts it one unit per swipe.
 *
 * [range] is also the write-time clamp's window in AppPrefs; a value outside
 * it widens the wheel rather than being moved.
 */
@Composable
fun ThresholdWheelRow(
    label: @Composable (Int) -> String,
    name: String,
    helper: String,
    value: Int,
    range: IntRange,
    onCommit: (Int) -> Unit,
    modifier: Modifier = Modifier,
    caption: @Composable (Int) -> String? = { null },
    resetKey: Any? = null,
) {
    var live by remember(value, resetKey) { mutableIntStateOf(value) }
    // Left mid-turn (Back while the wheel coasts): the wheel's own commit
    // runs in a coroutine that leaving cancels, so the number it was showing
    // is handed over here instead of being dropped.
    val latestLive by rememberUpdatedState(live)
    val latestValue by rememberUpdatedState(value)
    val latestOnCommit by rememberUpdatedState(onCommit)
    DisposableEffect(Unit) {
        onDispose { if (latestLive != latestValue) latestOnCommit(latestLive) }
    }
    Column(
        modifier = modifier.padding(
            horizontal = OrbitTheme.spacing.x4,
            vertical = OrbitTheme.spacing.x3,
        ),
    ) {
        Text(
            text = label(live),
            style = OrbitTheme.type.body.copy(color = OrbitTheme.colors.fg),
            modifier = Modifier.fillMaxWidth(),
        )
        // A new [resetKey] (Back to the usual groups) starts the wheel afresh
        // at [value]: one still coasting is dropped with its coroutines, so it
        // cannot settle afterwards and save its own number over the reset.
        key(resetKey) { OrbitWheelPicker(
            value = value,
            range = minOf(range.first, value)..maxOf(range.last, value),
            // Live: the sentence above follows the centre. Settled: the value
            // the user chose, which the Groups page saves (values only passed
            // over mid-drag are never written).
            onValueChange = { live = it },
            onValueCommit = {
                live = it
                onCommit(it)
            },
            label = name,
            valueDescription = { label(it) },
            caption = caption,
            modifier = Modifier.padding(top = OrbitTheme.spacing.x2),
        ) }
        Text(
            text = helper,
            style = OrbitTheme.type.meta.copy(color = OrbitTheme.colors.fgMuted),
            modifier = Modifier.padding(top = OrbitTheme.spacing.x2),
        )
    }
}

@Preview(name = "ThresholdWheelRow, light", showBackground = true)
@Composable
private fun ThresholdWheelRowLightPreview() {
    OrbitTheme(darkTheme = false) {
        ThresholdWheelRow(
            label = { stringResource(R.string.settings_thresholds_commonly, it) },
            name = stringResource(R.string.settings_thresholds_commonly_name),
            helper = stringResource(R.string.settings_thresholds_percent_helper),
            value = 20,
            range = 5..50,
            onCommit = {},
        )
    }
}

@Preview(
    name = "ThresholdWheelRow, dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun ThresholdWheelRowDarkPreview() {
    OrbitTheme(darkTheme = true) {
        ThresholdWheelRow(
            label = { pluralStringResource(R.plurals.settings_thresholds_recently_added, it, it) },
            name = stringResource(R.string.settings_thresholds_recently_added_name),
            helper = stringResource(R.string.settings_thresholds_recently_added_helper),
            value = 30,
            range = 1..3650,
            onCommit = {},
        )
    }
}
