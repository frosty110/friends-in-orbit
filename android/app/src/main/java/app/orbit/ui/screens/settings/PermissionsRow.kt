package app.orbit.ui.screens.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.orbit.R
import app.orbit.ui.components.PhIcon
import app.orbit.ui.theme.OrbitTheme

/**
 * SET-07 / SET-17 — one permission's row on Settings > Permissions.
 *
 * The row leads with its state as a mark, so a glance down the page says
 * whether anything needs doing without reading three status lines:
 *
 *   - [PermissionStatus.Granted] — a check in positiveText, "Allowed", and no
 *     press. There is nothing to do; a button here was noise.
 *   - [PermissionStatus.Denied] — an exclamation in warning, "Not allowed",
 *     and the whole row is one tap that fires the runtime launcher
 *     (`shouldShowRequestPermissionRationale` is true, so the system dialog
 *     can still show). The trailing word says what the tap does: "Allow".
 *   - [PermissionStatus.PermanentlyDenied] — the same exclamation, "Off in
 *     your phone's settings", and the row opens the phone's settings, the only
 *     honest action once the OS auto-denies a request. This shows only after
 *     the OS has been asked once (SET-12), and for Notifications also when the
 *     app's notifications are switched off (SET-14), which is why
 *     [onOpenAndroidSettings] is per row.
 *
 * Until 2026-12-24 the state was a coloured word and the action a small ghost
 * button at the row's end; the owner asked for a mark that says "fine" or
 * "fix this", with the fix one tap away. The mark is a status, not decoration,
 * so it is the one leading icon in Settings (SET-15 keeps the rest bare).
 *
 * Reused for all three permissions. The call-log permission still uses
 * [app.orbit.calllog.CallLogPermissionState] at the VM layer for back-compat
 * with the ContentObserverController plumbing; the screen maps it onto
 * [PermissionStatus] before rendering this row.
 */
@Composable
fun PermissionsRow(
    label: String,
    status: PermissionStatus,
    onRequestPermission: () -> Unit,
    onOpenAndroidSettings: () -> Unit
) {
    val action = status.rowAction()
    val onClick: (() -> Unit)? = when (action) {
        PermissionRowAction.None -> null
        PermissionRowAction.Request -> onRequestPermission
        PermissionRowAction.OpenSettings -> onOpenAndroidSettings
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OrbitTheme.spacing.x3),
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        role = Role.Button,
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            )
            .defaultMinSize(minHeight = OrbitTheme.spacing.tapMin)
            .padding(horizontal = OrbitTheme.spacing.x4, vertical = OrbitTheme.spacing.rowY)
    ) {
        // The mark repeats the status line in shape, for a glance; TalkBack
        // reads the line, so the mark itself is silent.
        PhIcon(
            name = if (status == PermissionStatus.Granted) "check-circle" else "warning-circle",
            size = 22.dp,
            tint = if (status == PermissionStatus.Granted) OrbitTheme.colors.positiveText else OrbitTheme.colors.warning
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = label,
                style = OrbitTheme.type.body.copy(color = OrbitTheme.colors.fg)
            )
            Text(
                text = stringResource(status.labelRes),
                style = OrbitTheme.type.meta.copy(color = OrbitTheme.colors.fgMuted),
                modifier = Modifier.padding(top = OrbitTheme.spacing.hair)
            )
        }
        if (action != PermissionRowAction.None) {
            Text(
                text = stringResource(
                    if (action == PermissionRowAction.Request) {
                        R.string.settings_perm_allow
                    } else {
                        R.string.components_action_open_phone_settings
                    }
                ),
                style = OrbitTheme.type.meta.copy(color = OrbitTheme.colors.fg)
            )
            PhIcon(name = "caret-right", size = 16.dp, tint = OrbitTheme.colors.fgSubtle)
        }
    }
}

/**
 * SET-07 — three-state per-permission status used by Contacts and
 * Notifications rows. The Call log permission stays on
 * [app.orbit.calllog.CallLogPermissionState] so the existing
 * ContentObserverController plumbing keeps compiling unchanged.
 *
 * `PermanentlyDenied.labelRes` names the recovery path explicitly because the
 * "Open phone settings" button is the only way out of that state. Labels are
 * string resources (strings_settings.xml).
 */
enum class PermissionStatus(@StringRes val labelRes: Int) {
    Granted(R.string.settings_perm_status_allowed),
    Denied(R.string.settings_perm_status_not_allowed),
    PermanentlyDenied(R.string.settings_perm_status_off)
}

/** What the trailing slot of a [PermissionsRow] should do. */
enum class PermissionRowAction { None, Request, OpenSettings }

/**
 * Pure status→action mapping, extracted so the row's
 * behavior contract is unit-testable without composition.
 */
internal fun PermissionStatus.rowAction(): PermissionRowAction = when (this) {
    PermissionStatus.Granted -> PermissionRowAction.None
    PermissionStatus.Denied -> PermissionRowAction.Request
    PermissionStatus.PermanentlyDenied -> PermissionRowAction.OpenSettings
}

@PreviewLightDark
@Composable
private fun PermissionsRowPreview() {
    OrbitTheme {
        Column {
            PermissionsRow(
                label = stringResource(R.string.settings_perm_contacts),
                status = PermissionStatus.Granted,
                onRequestPermission = {},
                onOpenAndroidSettings = {}
            )
            PermissionsRow(
                label = stringResource(R.string.settings_perm_call_log),
                status = PermissionStatus.Denied,
                onRequestPermission = {},
                onOpenAndroidSettings = {}
            )
            PermissionsRow(
                label = stringResource(R.string.settings_perm_notifications),
                status = PermissionStatus.PermanentlyDenied,
                onRequestPermission = {},
                onOpenAndroidSettings = {}
            )
        }
    }
}
