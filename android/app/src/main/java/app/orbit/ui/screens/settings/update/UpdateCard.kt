package app.orbit.ui.screens.settings.update

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.orbit.R
import app.orbit.ui.components.OrbitButton
import app.orbit.ui.components.OrbitButtonVariant
import app.orbit.ui.screens.settings.SettingsCard
import app.orbit.ui.theme.OrbitTheme
import app.orbit.update.UpdateFailure
import app.orbit.update.UpdateState

/** The five things the update card's one button can do. */
@Immutable
data class UpdateActions(
    val onUpdate: () -> Unit = {},
    val onCancel: () -> Unit = {},
    val onConfirm: () -> Unit = {},
    val onOpenInstallSettings: () -> Unit = {},
    val onOpenReleases: () -> Unit = {},
)

/**
 * SET-19: "Update Orbit" under Settings' index. One line that says where the
 * update stands over one button that does the next thing.
 *
 * Secondary, not Primary, like Sync now: upkeep, not what the screen is for
 * (rules.md Design 5).
 */
@Composable
internal fun UpdateCard(state: UpdateState, actions: UpdateActions) {
    // Everything but the download announces itself: its line changes with every
    // megabyte, and TalkBack would read out all 80.
    val announce = state !is UpdateState.Downloading
    SettingsCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = OrbitTheme.spacing.x4, vertical = OrbitTheme.spacing.rowY)
        ) {
            Text(
                text = state.line(),
                style = OrbitTheme.type.meta.copy(color = OrbitTheme.colors.fgMuted),
                modifier = if (announce) {
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                } else {
                    Modifier
                }
            )
            val (label, onClick) = state.action(actions)
            OrbitButton(
                text = stringResource(label),
                onClick = onClick ?: {},
                enabled = onClick != null,
                variant = OrbitButtonVariant.Secondary,
                modifier = Modifier.padding(top = OrbitTheme.spacing.x3)
            )
        }
    }
}

@Composable
private fun UpdateState.line(): String = when (this) {
    UpdateState.Idle -> stringResource(R.string.settings_update_idle)
    UpdateState.Checking -> stringResource(R.string.settings_update_checking)
    UpdateState.UpToDate -> stringResource(R.string.settings_update_newest)
    is UpdateState.NeedsPermission -> stringResource(R.string.settings_update_needs_permission, build)
    is UpdateState.DifferentKey -> stringResource(R.string.settings_update_different_key, build)
    is UpdateState.Downloading -> stringResource(R.string.settings_update_downloading, build, doneMb, totalMb)
    is UpdateState.Installing -> stringResource(R.string.settings_update_installing, build)
    is UpdateState.NeedsConfirm -> stringResource(R.string.settings_update_confirm, build)
    is UpdateState.Failed -> stringResource(
        when (reason) {
            UpdateFailure.Check -> R.string.settings_update_failed_check
            UpdateFailure.Download -> R.string.settings_update_failed_download
            UpdateFailure.NoSpace -> R.string.settings_update_failed_space
            UpdateFailure.Install -> R.string.settings_update_failed_install
        }
    )
}

/** The button's label and what it does; no action while Android is installing. */
private fun UpdateState.action(actions: UpdateActions): Pair<Int, (() -> Unit)?> = when (this) {
    UpdateState.Idle,
    UpdateState.UpToDate -> R.string.settings_update_action to actions.onUpdate
    is UpdateState.Failed -> R.string.components_error_retry to actions.onUpdate
    UpdateState.Checking,
    is UpdateState.Downloading -> R.string.components_action_cancel to actions.onCancel
    is UpdateState.NeedsPermission ->
        R.string.components_action_open_phone_settings to actions.onOpenInstallSettings
    is UpdateState.DifferentKey -> R.string.settings_update_action_releases to actions.onOpenReleases
    is UpdateState.Installing -> R.string.settings_update_action to null
    is UpdateState.NeedsConfirm -> R.string.settings_update_action_install to actions.onConfirm
}

@PreviewLightDark
@Composable
private fun UpdateCardPreview() {
    OrbitTheme { UpdateCard(UpdateState.Idle, UpdateActions()) }
}

@PreviewLightDark
@Composable
private fun UpdateCardDownloadingPreview() {
    OrbitTheme { UpdateCard(UpdateState.Downloading(33, 12, 82), UpdateActions()) }
}

@PreviewLightDark
@Composable
private fun UpdateCardDifferentKeyPreview() {
    OrbitTheme { UpdateCard(UpdateState.DifferentKey(33), UpdateActions()) }
}
