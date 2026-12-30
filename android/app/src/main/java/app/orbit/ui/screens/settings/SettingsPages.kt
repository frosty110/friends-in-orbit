package app.orbit.ui.screens.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.orbit.BuildConfig
import app.orbit.R
import app.orbit.data.PickerThresholds
import app.orbit.ui.components.ImportRangeChipGroup
import app.orbit.ui.components.OrbitButton
import app.orbit.ui.components.OrbitButtonVariant
import app.orbit.ui.components.PhIcon
import app.orbit.ui.components.dayLandmark
import app.orbit.ui.theme.OrbitDarkMode
import app.orbit.ui.theme.OrbitTheme
import app.orbit.ui.theme.OrbitThemeId
import app.orbit.ui.theme.orbitCardShadow
import app.orbit.ui.util.asString
import app.orbit.ui.util.formatRelativeFine
import java.time.Instant

/**
 * SET-18: the pages Settings opens from its index. Until 2026-12-24 Settings
 * was one page four and a half screens long; the owner asked for "no overly
 * long pages". The index is one screen of five rows, each with a line that
 * says where it stands, and each row opens one short page. Groups when adding
 * people opens from Contacts and calls, so Back from it returns there.
 *
 * The open page is screen-local UI state with one owner, the
 * `rememberSaveable` in [SettingsContent] (rules.md Code 7), not a nav route:
 * every page shares the one SettingsViewModel and the permission and file
 * launchers the screen registers, and a route per page would have needed six
 * copies of them.
 */
enum class SettingsPage(@StringRes val titleRes: Int) {
    Appearance(R.string.settings_section_appearance),
    Permissions(R.string.settings_section_permissions),
    ContactsAndCalls(R.string.settings_section_contacts_calls),
    Groups(R.string.settings_thresholds_title),
    Data(R.string.settings_section_data),
    About(R.string.settings_section_about)
    ;

    /** Where Back goes from this page: Groups to Contacts and calls, the rest to the index. */
    val parent: SettingsPage? get() = if (this == Groups) ContactsAndCalls else null
}

/** A card of rows with no label above it: a page's title already names it. */
@Composable
internal fun SettingsCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = OrbitTheme.spacing.x4)
            .orbitCardShadow(OrbitTheme.shapes.lg, OrbitTheme.colors.isDark)
            .clip(OrbitTheme.shapes.lg)
            .background(OrbitTheme.colors.surface),
        content = content
    )
}

@Composable
internal fun SettingsDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(OrbitTheme.colors.lineSoft)
    )
}

// ---------------------------------------------------------------------------
// Index
// ---------------------------------------------------------------------------

/**
 * The index: a notice when a permission needs the user, then five rows. Each
 * row's line is its page's state in a few words, so most visits end here
 * without opening anything.
 */
@Composable
internal fun SettingsIndex(
    themeId: OrbitThemeId,
    darkMode: OrbitDarkMode,
    allowedPermissions: Int,
    lastCallSyncAtMs: Long,
    lastContactsSyncAtMs: Long,
    now: Instant,
    onOpen: (SettingsPage) -> Unit
) {
    val missing = PERMISSION_COUNT - allowedPermissions
    if (missing > 0) {
        AttentionNotice(
            text = pluralStringResource(R.plurals.settings_index_attention, missing, missing),
            onClick = { onOpen(SettingsPage.Permissions) }
        )
    }
    SettingsCard {
        SettingsNavRow(
            title = stringResource(R.string.settings_section_appearance),
            subtitle = stringResource(
                when (darkMode) {
                    OrbitDarkMode.SYSTEM -> R.string.settings_index_appearance_system
                    OrbitDarkMode.LIGHT -> R.string.settings_index_appearance_light
                    OrbitDarkMode.DARK -> R.string.settings_index_appearance_dark
                },
                stringResource(themeId.displayNameRes)
            ),
            onClick = { onOpen(SettingsPage.Appearance) }
        )
        SettingsDivider()
        SettingsNavRow(
            title = stringResource(R.string.settings_section_permissions),
            subtitle = if (missing == 0) {
                stringResource(R.string.settings_index_permissions_all)
            } else {
                pluralStringResource(
                    R.plurals.settings_index_permissions_some,
                    allowedPermissions,
                    allowedPermissions,
                    PERMISSION_COUNT
                )
            },
            onClick = { onOpen(SettingsPage.Permissions) }
        )
        SettingsDivider()
        // The newer of the two reads: the line answers "is Orbit up to date?",
        // and the page itself says each source's time.
        val lastSync = maxOf(lastCallSyncAtMs, lastContactsSyncAtMs)
        SettingsNavRow(
            title = stringResource(R.string.settings_section_contacts_calls),
            subtitle = if (lastSync <= 0L) {
                stringResource(R.string.settings_sync_never)
            } else {
                stringResource(
                    R.string.settings_sync_last,
                    formatRelativeFine(Instant.ofEpochMilli(lastSync), now).asString()
                )
            },
            onClick = { onOpen(SettingsPage.ContactsAndCalls) }
        )
        SettingsDivider()
        SettingsNavRow(
            title = stringResource(R.string.settings_section_data),
            subtitle = stringResource(R.string.settings_index_data_sub),
            onClick = { onOpen(SettingsPage.Data) }
        )
        SettingsDivider()
        SettingsNavRow(
            title = stringResource(R.string.settings_section_about),
            subtitle = stringResource(R.string.settings_about_version, BuildConfig.VERSION_NAME),
            onClick = { onOpen(SettingsPage.About) }
        )
    }
}

/** Contacts, call log, notifications. */
internal const val PERMISSION_COUNT = 3

/**
 * The one thing on the index that asks for the user: a tinted row with the
 * same exclamation icon the Permissions page uses (in ink here, on the warning tint), one tap to that page.
 */
@Composable
internal fun AttentionNotice(text: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OrbitTheme.spacing.x3),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = OrbitTheme.spacing.x4)
            .clip(OrbitTheme.shapes.lg)
            .background(OrbitTheme.colors.warningTint)
            .clickable(role = Role.Button, onClick = onClick)
            .defaultMinSize(minHeight = OrbitTheme.spacing.tapMin)
            .padding(horizontal = OrbitTheme.spacing.x4, vertical = OrbitTheme.spacing.rowY)
    ) {
        PhIcon(name = "warning-circle", size = 22.dp, tint = OrbitTheme.colors.fg)
        Text(
            text = text,
            style = OrbitTheme.type.body.copy(color = OrbitTheme.colors.fg),
            modifier = Modifier.weight(1f)
        )
        PhIcon(name = "caret-right", size = 16.dp, tint = OrbitTheme.colors.fgMuted)
    }
}

// ---------------------------------------------------------------------------
// Permissions
// ---------------------------------------------------------------------------

@Composable
internal fun PermissionsPage(
    contacts: PermissionStatus,
    callLog: PermissionStatus,
    notifications: PermissionStatus,
    onRequestContacts: () -> Unit,
    onRequestCallLog: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenAndroidSettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit
) {
    SettingsCard {
        PermissionsRow(
            label = stringResource(R.string.settings_perm_contacts),
            status = contacts,
            onRequestPermission = onRequestContacts,
            onOpenAndroidSettings = onOpenAndroidSettings
        )
        SettingsDivider()
        PermissionsRow(
            label = stringResource(R.string.settings_perm_call_log),
            status = callLog,
            onRequestPermission = onRequestCallLog,
            onOpenAndroidSettings = onOpenAndroidSettings
        )
        SettingsDivider()
        PermissionsRow(
            label = stringResource(R.string.settings_perm_notifications),
            status = notifications,
            onRequestPermission = onRequestNotifications,
            onOpenAndroidSettings = onOpenNotificationSettings
        )
    }
    Text(
        text = stringResource(R.string.settings_perm_why),
        style = OrbitTheme.type.meta.copy(color = OrbitTheme.colors.fgMuted),
        modifier = Modifier.padding(horizontal = OrbitTheme.spacing.x2)
    )
}

// ---------------------------------------------------------------------------
// Contacts and calls
// ---------------------------------------------------------------------------

@Composable
internal fun ContactsAndCallsPage(
    lastCallSyncAtMs: Long,
    lastContactsSyncAtMs: Long,
    now: Instant,
    syncInFlight: Boolean,
    syncEnabled: Boolean,
    onSyncNow: () -> Unit,
    importDays: Int,
    onImportDaysChanged: (Int) -> Unit,
    ignoredCount: Int,
    onOpenCallHistory: () -> Unit,
    onOpenGroups: () -> Unit,
    onOpenIgnored: () -> Unit,
    missingPermissions: Int = 0,
    onOpenPermissions: () -> Unit
) {
    // The same notice as the index: Call history's "Open settings" (LOG-05)
    // returns to this page when it was opened from here, so the way to the
    // missing grant has to be on it too.
    if (missingPermissions > 0) {
        AttentionNotice(
            text = pluralStringResource(R.plurals.settings_index_attention, missingPermissions, missingPermissions),
            onClick = onOpenPermissions
        )
    }
    SettingsCard {
        SyncBothRow(
            callsLastSyncedAtMs = lastCallSyncAtMs,
            contactsLastSyncedAtMs = lastContactsSyncAtMs,
            now = now,
            inFlight = syncInFlight,
            enabled = syncEnabled,
            onSyncNow = onSyncNow
        )
        SettingsDivider()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = OrbitTheme.spacing.x4, vertical = OrbitTheme.spacing.rowY)
        ) {
            Text(
                stringResource(R.string.settings_import_range),
                style = OrbitTheme.type.body,
                color = OrbitTheme.colors.fg
            )
            Text(
                stringResource(R.string.settings_import_range_sub),
                style = OrbitTheme.type.meta,
                color = OrbitTheme.colors.fgMuted,
                modifier = Modifier.padding(top = OrbitTheme.spacing.hair)
            )
            // The radio group onboarding's sync step draws, so the setting
            // looks, reads and announces the same on both screens.
            ImportRangeChipGroup(
                selectedDays = importDays,
                onSelect = onImportDaysChanged,
                modifier = Modifier.padding(top = OrbitTheme.spacing.x2)
            )
        }
    }
    SettingsCard {
        SettingsNavRow(
            title = stringResource(R.string.settings_call_history_title),
            subtitle = stringResource(R.string.settings_call_history_sub),
            onClick = onOpenCallHistory
        )
        SettingsDivider()
        SettingsNavRow(
            title = stringResource(R.string.settings_thresholds_title),
            subtitle = stringResource(R.string.settings_thresholds_row_sub),
            onClick = onOpenGroups
        )
        SettingsDivider()
        // "{N} ignored" or "No one ignored": sentence case, people not
        // contacts (IGNORE-10 voice gate).
        SettingsNavRow(
            title = stringResource(R.string.settings_ignored_title),
            subtitle = if (ignoredCount > 0) {
                pluralStringResource(R.plurals.settings_ignored_count, ignoredCount, ignoredCount)
            } else {
                stringResource(R.string.settings_ignored_none)
            },
            onClick = onOpenIgnored
        )
    }
}

// ---------------------------------------------------------------------------
// Groups when adding people
// ---------------------------------------------------------------------------

private val PickerThresholdsSaver = listSaver<PickerThresholds, Int>(
    save = { listOf(it.commonlyTopPct, it.rarelyBottomPct, it.recentlyAddedDays, it.longGapDays) },
    restore = { PickerThresholds(it[0], it[1], it[2], it[3]) }
)

/**
 * PICK-07 / SET-10: the four group boundaries as a page of number wheels
 * ([ThresholdWheelRow], ADR 0011). Until 2026-12-24 this was a dialog taller
 * than the screen with Save and Cancel; as a page it saves as you go, like
 * every other setting in Settings.
 *
 * A value is written when its wheel settles (the wheel's commit), not each
 * time a number passes the centre mid-turn. A wheel still turning when the
 * page is left writes the number it shows then ([ThresholdWheelRow]). While the two percentages
 * overlap nothing is written, and the line under them says so: the last values
 * that fit stay in force (rules.md Code 3: never a silent fallback). The draft
 * is `rememberSaveable`, so a rotation keeps the edits.
 */
@Composable
internal fun GroupsPage(
    saved: PickerThresholds,
    onCommit: (PickerThresholds) -> Unit
) {
    var commonlyTop by rememberSaveable { mutableIntStateOf(saved.commonlyTopPct) }
    var rarelyBottom by rememberSaveable { mutableIntStateOf(saved.rarelyBottomPct) }
    var recentlyAdded by rememberSaveable { mutableIntStateOf(saved.recentlyAddedDays) }
    var longGap by rememberSaveable { mutableIntStateOf(saved.longGapDays) }
    // A stored set that changes while the page is shown (a write that lands
    // after the draft was restored, as when a wheel saves on a rotation
    // mid-turn) becomes the draft, so the page never shows, or later writes
    // back, an older number than is saved. Only a change: the stored set the
    // draft last matched is saved with it, so after a rotation an unsaved
    // overlapping edit is kept, while a write that landed during the rotation
    // (a wheel still turning saves as it leaves) still replaces the draft.
    // Bumped by Back to the usual groups, which stops any wheel still turning.
    var restores by remember { mutableIntStateOf(0) }
    // A wheel could settle in the frame between the press and the
    // recomposition that drops it (ThresholdWheelRow's resetKey); its commit
    // then carries the old generation and is ignored. Compose does not promise
    // which runs first, and the tests cannot provoke that order, so this is a
    // defence rather than a tested path (SettingsPagesTest says so too).
    val generation = restores
    var seenSaved by rememberSaveable(stateSaver = PickerThresholdsSaver) { mutableStateOf(saved) }
    LaunchedEffect(saved) {
        if (saved != seenSaved) {
            seenSaved = saved
            commonlyTop = saved.commonlyTopPct
            rarelyBottom = saved.rarelyBottomPct
            recentlyAdded = saved.recentlyAddedDays
            longGap = saved.longGapDays
        }
    }
    val draft = PickerThresholds(commonlyTop, rarelyBottom, recentlyAdded, longGap)
    val contradictionLine = thresholdsContradictionLine(commonlyTop, rarelyBottom)

    val commit by rememberUpdatedState(onCommit)
    // Reads the state itself, not this composition's `draft`, so a value set
    // a moment ago in the same callback is the one written. No "unchanged"
    // check: the stored value can lag a write still in flight, and the four
    // writes are idempotent.
    val saveIfItFits: () -> Unit = {
        val now = PickerThresholds(commonlyTop, rarelyBottom, recentlyAdded, longGap)
        if (thresholdsContradictionLine(now.commonlyTopPct, now.rarelyBottomPct) == null) {
            commit(now)
        }
    }

    Text(
        text = stringResource(R.string.settings_thresholds_body),
        style = OrbitTheme.type.meta.copy(color = OrbitTheme.colors.fgMuted),
        modifier = Modifier.padding(
            start = OrbitTheme.spacing.x2,
            end = OrbitTheme.spacing.x2,
            bottom = OrbitTheme.spacing.x3
        )
    )
    SettingsCard {
        ThresholdWheelRow(
            label = { stringResource(R.string.settings_thresholds_commonly, it) },
            name = stringResource(R.string.settings_thresholds_commonly_name),
            helper = stringResource(R.string.settings_thresholds_percent_helper),
            value = commonlyTop,
            range = 5..50,
            resetKey = restores,
            onCommit = {
                if (generation == restores) {
                    commonlyTop = it
                    saveIfItFits()
                }
            }
        )
        SettingsDivider()
        ThresholdWheelRow(
            label = { stringResource(R.string.settings_thresholds_rarely, it) },
            name = stringResource(R.string.settings_thresholds_rarely_name),
            helper = stringResource(R.string.settings_thresholds_percent_helper),
            value = rarelyBottom,
            range = 10..90,
            resetKey = restores,
            onCommit = {
                if (generation == restores) {
                    rarelyBottom = it
                    saveIfItFits()
                }
            }
        )
        if (contradictionLine != null) {
            Text(
                text = stringResource(contradictionLine),
                style = OrbitTheme.type.meta.copy(color = OrbitTheme.colors.danger),
                modifier = Modifier.padding(
                    start = OrbitTheme.spacing.x4,
                    end = OrbitTheme.spacing.x4,
                    bottom = OrbitTheme.spacing.x3
                )
            )
        }
        SettingsDivider()
        ThresholdWheelRow(
            label = { pluralStringResource(R.plurals.settings_thresholds_recently_added, it, it) },
            name = stringResource(R.string.settings_thresholds_recently_added_name),
            helper = stringResource(R.string.settings_thresholds_recently_added_helper),
            value = recentlyAdded,
            range = 1..3650,
            resetKey = restores,
            onCommit = {
                if (generation == restores) {
                    recentlyAdded = it
                    saveIfItFits()
                }
            },
            caption = { d -> dayLandmark(d) }
        )
        SettingsDivider()
        ThresholdWheelRow(
            label = { pluralStringResource(R.plurals.settings_thresholds_long_gap, it, it) },
            name = stringResource(R.string.settings_thresholds_long_gap_name),
            helper = stringResource(R.string.settings_thresholds_long_gap_helper),
            value = longGap,
            range = 1..3650,
            resetKey = restores,
            onCommit = {
                if (generation == restores) {
                    longGap = it
                    saveIfItFits()
                }
            },
            caption = { d -> dayLandmark(d) }
        )
    }
    // Always present, disabled at the defaults: a button that vanished on its
    // own press dropped TalkBack's focus to nowhere.
    OrbitButton(
        text = stringResource(R.string.settings_thresholds_restore),
        onClick = {
            val d = PickerThresholds.DEFAULT
            restores++
            commonlyTop = d.commonlyTopPct
            rarelyBottom = d.rarelyBottomPct
            recentlyAdded = d.recentlyAddedDays
            longGap = d.longGapDays
            saveIfItFits()
        },
        variant = OrbitButtonVariant.Ghost,
        enabled = draft != PickerThresholds.DEFAULT
    )
}

/**
 * Contradiction check for the two percentile bands. The picker computes
 * "commonly called" as the TOP [commonlyTopPct]% of called contacts and
 * "rarely called" as the BOTTOM [rarelyBottomPct]% (see
 * `ContactPickerViewModel`); if the two sum past 100 the bands overlap and a
 * contact could be both at once. Returns the line to render (a string
 * resource id), or null when the values are consistent. Pure + internal so
 * the unit test can pin the boundary.
 */
@StringRes
internal fun thresholdsContradictionLine(commonlyTopPct: Int, rarelyBottomPct: Int): Int? =
    if (commonlyTopPct + rarelyBottomPct > 100) R.string.settings_thresholds_overlap else null

// ---------------------------------------------------------------------------
// Data
// ---------------------------------------------------------------------------

/**
 * Export and Import in one card; Reset alone in a second card below, so the
 * one row that erases everything is set apart from the two that keep it safe.
 * The rows' busy and waiting lines are SET-05 / SET-06 (SettingsDataRowsTest).
 */
@Composable
internal fun DataPage(
    enabled: Boolean,
    exportSubtitle: String,
    importSubtitle: String,
    resetSubtitle: String,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onReset: () -> Unit
) {
    SettingsCard {
        SettingsNavRow(
            title = stringResource(R.string.settings_export_title),
            subtitle = exportSubtitle,
            onClick = onExport,
            enabled = enabled
        )
        SettingsDivider()
        SettingsNavRow(
            title = stringResource(R.string.settings_import_title),
            subtitle = importSubtitle,
            onClick = onImport,
            enabled = enabled
        )
    }
    SettingsCard {
        ResetDataRow(onClick = onReset, enabled = enabled, subtitle = resetSubtitle)
    }
}
