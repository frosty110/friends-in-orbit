package app.orbit.ui.screens.lists

import android.content.res.Configuration
import android.content.res.Resources
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import app.orbit.R
import app.orbit.data.entity.ListType
import app.orbit.ui.components.LocalPrivacyCurtain
import app.orbit.ui.components.OrbitDropdownMenu
import app.orbit.ui.components.OrbitMenuAction
import app.orbit.ui.components.OrbitMenuTone
import app.orbit.ui.components.PhIcon
import app.orbit.ui.theme.OrbitTheme
import app.orbit.ui.util.UiText
import app.orbit.ui.util.asString

/**
 * Reorderable list-row composable for Lists Manager.
 *
 * Layout:
 *   name                            ...
 *   rhythm or rule · count           |
 *                                    +-- overflow ([listRowMenuActions])
 *
 * Press and hold the row to move it: [dragHandleModifier] is the caller's
 * `Modifier.longPressDraggableHandle()` and sits on the whole row (LIST-34).
 * Until 2026-12-30 every row also drew a six-dot drag handle and a "+" for
 * Add people, three small targets side by side; Add people is now the menu's
 * first entry, as on Home's long-press menu, and Move up / Move down stay in
 * the menu for TalkBack and keyboards, which cannot press and hold to drag.
 *
 * The second line ([listRowMeta]) is the list's rhythm as its interval
 * ("Every 14 days", "Every 3 days" for a Late night list, "Every day";
 * LIST-30) or, for a smart list, its rule ("Recently added · 30 days"), the
 * ViewModel deciding which, then how many people are on the list ("Every 14
 * days · 12 people", "No one yet" at zero). That line is what tells a smart
 * list apart, to the eye and to TalkBack alike (LIST-07): the row is one
 * merged node, so TalkBack reads the name and then the line once. The
 * "Smart list" chip that also said so went on 2026-10-08 (the owner: "We
 * don't need this badge"), and with it the large-text branch that stacked
 * the chip under the name. The count was a bare number in an accent pill
 * after the name until the same day, when the owner said "We should just
 * omit badges in general" (rules.md Design 9); the pill was also a second
 * accent beside New list (Design 5). [onConfigure] is the menu's
 * "List settings" and opens List settings, while [onClick] on the row opens
 * the list's deck (LIST-23): two destinations, so the screen wires them to
 * two callbacks.
 *
 * The caller wraps each ReorderableItem content with
 * `Modifier.animateItem()` (NOT the older deprecated placement-animation API).
 */
@Composable
fun ListRow(
    tile: ListTileState,
    isDragging: Boolean,
    modifier: Modifier = Modifier,
    dragHandleModifier: Modifier = Modifier,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onArchive: () -> Unit,
    onConfigure: () -> Unit,
    onToggleNudges: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onAddContacts: (() -> Unit)? = null,
) {
    @Suppress("UNUSED_VARIABLE") val draggingHint = isDragging // reserved for elevation hook
    var menuExpanded by remember { mutableStateOf(false) }
    // PRIV-03: the list's name, text and TalkBack labels alike, reads "List"
    // under the privacy curtain (it showed through on Lists until 2026-10-05).
    val shownName = if (LocalPrivacyCurtain.current) stringResource(R.string.components_curtain_list) else tile.name
    // Resolved here: the semantics blocks below are not composable.
    val moreActionsDescription = stringResource(R.string.lists_row_more_actions, shownName)
    // LIST-34: a press held as long as a long press is the drag's, never a
    // tap. `clickable` fires on release however long the press, so a hold to
    // move a list, let go without moving, opened it. How long the finger was
    // down is read from the pointer events themselves, in the Initial pass,
    // before `clickable` handles the release.
    val longPressMs = LocalViewConfiguration.current.longPressTimeoutMillis
    val press = remember { PressLength() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .then(dragHandleModifier)
            .pointerInput(Unit) { trackPressLength(press) }
            .clickable(onClickLabel = stringResource(R.string.lists_row_open)) {
                if (press.heldMs < longPressMs) onClick()
            }
            // The menu's 16dp dots sit on the 16dp margin: the end padding gives
            // back the space their 48dp target has around them.
            .padding(
                start = OrbitTheme.spacing.x4,
                end = OrbitTheme.spacing.x4 - (OrbitTheme.spacing.tapMin - (OrbitTheme.spacing.x5 - OrbitTheme.spacing.x1)) / 2
            )
            .padding(vertical = OrbitTheme.spacing.x3),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = shownName,
                style = OrbitTheme.type.body.copy(color = OrbitTheme.colors.fg),
            )
            // Always shown: with no rhythm to say, the count is the line.
            Text(
                text = listRowMeta(tile.ruleSummary, tile.memberCount).asString(),
                style = OrbitTheme.type.meta.copy(color = OrbitTheme.colors.fgMuted),
                modifier = Modifier.padding(top = OrbitTheme.spacing.x1 / 2),
            )
        }
        Spacer(Modifier.width(OrbitTheme.spacing.x2))
        // Overflow "..." menu — own touch region, parent row clickable does not consume.
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .defaultMinSize(minWidth = OrbitTheme.spacing.tapMin, minHeight = OrbitTheme.spacing.tapMin)
                // The row's drag covers the dots too: a hold on them lifts
                // the row and must not also open the menu (LIST-34).
                .clickable { if (press.heldMs < longPressMs) menuExpanded = true }
                .semantics { contentDescription = moreActionsDescription },
        ) {
            PhIcon(
                name = "dots-three-vertical",
                size = OrbitTheme.spacing.x5 - OrbitTheme.spacing.x1,
                tint = OrbitTheme.colors.fgSubtle,
            )
            OrbitDropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                actions = listRowMenuActions(
                    resources = LocalContext.current.resources,
                    listName = shownName,
                    notificationsEnabled = tile.notificationsEnabled,
                    // BULK-05: a smart list's people come from its rule, so it
                    // offers no Add people.
                    onAddPeople = onAddContacts?.takeIf { tile.type != ListType.SMART },
                    onRename = onRename,
                    onConfigure = onConfigure,
                    onToggleNudges = onToggleNudges,
                    onMoveUp = onMoveUp,
                    onMoveDown = onMoveDown,
                    onArchive = onArchive,
                ),
            )
        }
    }
}

/** How long the press in progress on a row has been held (LIST-34); 0 between presses. */
internal class PressLength {
    var heldMs: Long = 0L
}

/** Records into [press] how long the press in progress is held, without consuming anything; 0 once it ends. */
internal suspend fun PointerInputScope.trackPressLength(press: PressLength) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        press.heldMs = 0L
        while (true) {
            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
            press.heldMs = change.uptimeMillis - down.uptimeMillis
            if (!change.pressed) break
        }
        // The release's own Final pass, after the row's and the menu's
        // clickables have read it in Main: forget the press, so a click that
        // comes with no touch (TalkBack, a keyboard, Voice Access) is never
        // judged by an earlier hold.
        awaitPointerEvent(PointerEventPass.Final)
        press.heldMs = 0L
    }
}

/**
 * The row's second line: what the list does, then who is on it, in words
 * (rules.md Design 9: a fact the user needs goes on a line the screen
 * already has, not in a pill).
 *
 * | [summary] | Result |
 * |---|---|
 * | a rhythm or rule | "Every 14 days · 12 people", "Recently added · 30 days · 1 person", "Every 7 days · No one yet" |
 * | none (a regular list with no rhythm yet) | "12 people", "No one yet" |
 * | [ListRowSummary.Unreadable.Rhythm] | "Couldn't read this list's rhythm", alone |
 * | [ListRowSummary.Unreadable.Rule] | "Couldn't read this list's rule", alone |
 *
 * "No one yet" is what Home's card says of an empty list, so the two screens
 * agree; the pill said nothing at zero. The count is never joined to the
 * error, where it would read as part of what could not be read. A smart rule
 * that could not be read fell in the "none" row until 2026-11-10, so a list
 * that cannot fill read like a working one.
 */
internal fun listRowMeta(summary: ListRowSummary?, memberCount: Int): UiText {
    val people = if (memberCount > 0) {
        UiText.plural(R.plurals.lists_row_members, memberCount, memberCount)
    } else {
        UiText.res(R.string.lists_row_members_none)
    }
    return when (summary) {
        null -> people
        is ListRowSummary.Readable -> UiText.res(R.string.lists_row_meta, summary.text, people)
        is ListRowSummary.Unreadable -> summary.text
    }
}

/**
 * The active-row overflow menu, as data so the ordering contract is
 * unit-testable (see `ListRowMenuOrderTest`). Labels come from [resources]
 * because [OrbitMenuAction] carries resolved text.
 *
 * 2026-08-15 UAT — "Archive" used to sit second from the top in plain fg,
 * one slip away from a tap meant for "List settings". Everyday actions now
 * lead (rename → settings → nudges → the a11y reorder fallbacks) and Archive
 * sinks below the divider in danger, per the [OrbitMenuTone] contract.
 *
 * "Pause nudges" / "Resume nudges" and the Archive line use Home's strings on
 * purpose: Lists is the full manager and Home the convenience surface for the
 * same list, and the spec holds the two menus to the same labels (LIST-23).
 * Pausing a list's nudges used to be possible from Home but not from here.
 * "Add people" leads for a list you fill by hand, as it does on Home.
 */
internal fun listRowMenuActions(
    resources: Resources,
    listName: String,
    notificationsEnabled: Boolean,
    onAddPeople: (() -> Unit)? = null,
    onRename: () -> Unit,
    onConfigure: () -> Unit,
    onToggleNudges: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onArchive: () -> Unit,
): List<OrbitMenuAction> = listOfNotNull(
    // First, as on Home's long-press menu and with its words (LIST-34); the
    // row's "+" until 2026-12-30.
    onAddPeople?.let { OrbitMenuAction(label = resources.getString(R.string.home_menu_add_people), onClick = it) },
    OrbitMenuAction(label = resources.getString(R.string.lists_menu_rename), onClick = onRename),
    OrbitMenuAction(label = resources.getString(R.string.lists_menu_list_settings), onClick = onConfigure),
    OrbitMenuAction(
        label = resources.getString(
            if (notificationsEnabled) R.string.home_menu_pause_nudges else R.string.home_menu_resume_nudges,
        ),
        onClick = onToggleNudges,
    ),
    // Accessibility fallback for keyboard / TalkBack reorder (UI-SPEC).
    OrbitMenuAction(label = resources.getString(R.string.lists_menu_move_up), onClick = onMoveUp),
    OrbitMenuAction(label = resources.getString(R.string.lists_menu_move_down), onClick = onMoveDown),
    OrbitMenuAction(
        label = resources.getString(R.string.components_action_archive),
        onClick = onArchive,
        tone = OrbitMenuTone.Destructive,
        supporting = resources.getString(R.string.components_menu_archive_supporting, listName),
    ),
)

@Preview(name = "ListRow — light, static")
@Composable
private fun ListRowPreviewLightStatic() {
    app.orbit.ui.theme.OrbitTheme(darkTheme = false) {
        ListRow(
            tile = ListTileState(
                id = 1L,
                name = "Inner orbit",
                memberCount = 12,
                type = ListType.STATIC,
                ruleSummary = ListRowSummary.Readable(UiText.plural(R.plurals.lists_interval_every_days, 7, 7)),
            ),
            isDragging = false,
            onClick = {},
            onRename = {},
            onArchive = {},
            onConfigure = {},
            onToggleNudges = {},
            onMoveUp = {},
            onMoveDown = {},
        )
    }
}

@Preview(uiMode = Configuration.UI_MODE_NIGHT_YES, name = "ListRow — dark, smart")
@Composable
private fun ListRowPreviewDarkSmart() {
    app.orbit.ui.theme.OrbitTheme(darkTheme = true) {
        ListRow(
            tile = ListTileState(
                id = 2L,
                name = "Recently added, not called",
                memberCount = 0,
                type = ListType.SMART,
                ruleSummary = ListRowSummary.Readable(UiText.plural(R.plurals.lists_rule_summary_recently_added, 30, 30)),
                notificationsEnabled = false,
            ),
            isDragging = false,
            onClick = {},
            onRename = {},
            onArchive = {},
            onConfigure = {},
            onToggleNudges = {},
            onMoveUp = {},
            onMoveDown = {},
        )
    }
}
