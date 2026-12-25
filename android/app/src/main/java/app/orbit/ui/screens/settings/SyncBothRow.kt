package app.orbit.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.orbit.R
import app.orbit.ui.components.OrbitButton
import app.orbit.ui.components.OrbitButtonVariant
import app.orbit.ui.theme.OrbitTheme
import app.orbit.ui.util.asString
import app.orbit.ui.util.formatRelativeFine
import java.time.Instant

/**
 * SET-04: the one sync row on Settings > Contacts and calls. Two lines say
 * when each source was last read ("Call log  Last synced 5 minutes ago",
 * "Contacts  Never synced"), over one "Sync now" that reads both.
 *
 * Until 2026-12-24 Settings drew this row twice, once under Contacts and once
 * under Call history, so the page had two identical "Sync now" buttons a
 * screen apart. One button now runs both workers; each still no-ops without
 * its permission (SettingsViewModel.onManualResync / onManualContactsResync),
 * so the button is enabled when either source is readable.
 *
 * Secondary, not Primary: a sync is maintenance, not the one action the
 * screen exists for (rules.md Design 5).
 *
 * The times are worded by [formatRelativeFine], the app's one time formatter
 * (voice.md glossary), against the [now] the ViewModel put in the state: no
 * clock is read in composition, so the row is a pure projection.
 */
@Composable
fun SyncBothRow(
    callsLastSyncedAtMs: Long,
    contactsLastSyncedAtMs: Long,
    now: Instant,
    inFlight: Boolean,
    enabled: Boolean,
    onSyncNow: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = OrbitTheme.spacing.x4, vertical = OrbitTheme.spacing.rowY)
    ) {
        SyncLine(stringResource(R.string.settings_perm_call_log), callsLastSyncedAtMs, now)
        SyncLine(
            stringResource(R.string.settings_perm_contacts),
            contactsLastSyncedAtMs,
            now,
            modifier = Modifier.padding(top = OrbitTheme.spacing.hair)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OrbitTheme.spacing.x3),
            modifier = Modifier.padding(top = OrbitTheme.spacing.x3)
        ) {
            OrbitButton(
                text = stringResource(
                    if (inFlight) R.string.settings_syncing else R.string.settings_sync_now
                ),
                onClick = onSyncNow,
                enabled = enabled && !inFlight,
                variant = OrbitButtonVariant.Secondary
            )
            if (inFlight) {
                CircularProgressIndicator(
                    color = OrbitTheme.colors.accent,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/** "Call log    Last synced 5 minutes ago": the source in ink, its time muted. */
@Composable
private fun SyncLine(
    source: String,
    lastSyncedAtMs: Long,
    now: Instant,
    modifier: Modifier = Modifier
) {
    val rel = if (lastSyncedAtMs <= 0L) {
        stringResource(R.string.settings_sync_never)
    } else {
        // "Last synced {5 minutes ago}": the formatter's UiText is the argument.
        stringResource(
            R.string.settings_sync_last,
            formatRelativeFine(Instant.ofEpochMilli(lastSyncedAtMs), now).asString()
        )
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(OrbitTheme.spacing.x2)
    ) {
        Text(text = source, style = OrbitTheme.type.meta.copy(color = OrbitTheme.colors.fg))
        Text(text = rel, style = OrbitTheme.type.meta.copy(color = OrbitTheme.colors.fgMuted))
    }
}
