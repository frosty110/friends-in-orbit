package app.orbit.ui.screens.lists

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewFontScale
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import app.orbit.R
import app.orbit.data.entity.ListType
import app.orbit.ui.components.OrbitAppBar
import app.orbit.ui.components.OrbitButton
import app.orbit.ui.components.OrbitIconButton
import app.orbit.ui.components.OrbitListSkeleton
import app.orbit.ui.components.OrbitScreen
import app.orbit.ui.components.OrbitScreenMessage
import app.orbit.ui.components.OrbitSnackbarHost
import app.orbit.ui.components.PhIcon
import app.orbit.ui.screens.home.HomeSnackbarEvent
import app.orbit.ui.theme.LocalReducedMotion
import app.orbit.ui.theme.OrbitTheme
import app.orbit.ui.theme.orbitCardShadow
import app.orbit.ui.util.UiText
import app.orbit.ui.util.asString
import kotlinx.coroutines.flow.collectLatest
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * Lists Manager screen.
 *
 * Two-layer composable:
 *   - outer ([ListsManagerScreen]) wires Hilt + lifecycle-aware collection +
 *     SnackbarHost + the snackbar-triggered VM dispatches (archive/restore
 *     produce toast feedback per the copywriting contract).
 *   - inner ([ListsManagerContent]) is stateless — all event callbacks flow in,
 *     all state flows in, rendering only.
 *
 * Layout per the Lists Manager layout spec:
 *   AppBar + reorderable LazyColumn over `state.active` + ArchivedSectionHeader
 *   (only when something is archived, LIST-33) + (when expanded)
 *   `state.archived` rows + footer hint (only with two lists or more,
 *   LIST-33), plus an
 *   ExtendedFloatingActionButton anchored bottom-right.
 *
 * Archive filter lives in `HomeViewModel`, not here. This screen is the only
 * surface that ever displays archived rows.
 *
 * Every `ReorderableItem` content carries `Modifier.animateItem()` — the older
 * deprecated placement-animation API is not used.
 */
/**
 * Two destinations leave this screen for one list, so it takes two callbacks
 * (LIST-23):
 *  - [onOpenList]: a tap on a row opens the list's deck (`Routes.card`), as
 *    the same tap does on Home.
 *  - [onOpenListSettings]: the row menu's "List settings" and the archived
 *    row's settings control open List settings (`Routes.listConfig`). Until
 *    2026-10-06 the screen had only [onOpenList], so both opened the deck
 *    (and so did a list just made with the create sheet, which opened List
 *    settings from here until LIST-28 replaced the sheet).
 *  It defaults to [onOpenList] so the NavHost keeps compiling until it passes
 *  the settings route; the NavHost is the only caller that knows routes.
 *
 * LIST-28: "New list" (the floating button, or the centred one when there
 * are no lists) opens New list, the step-by-step flow, through
 * [onCreateList]. It is a screen of its own, not a sheet here, so Home opens
 * it too and Create returns to whichever screen opened it, with "Created
 * {name}." and the new list in place, scrolled into view here (see
 * ReadyContent).
 *
 * BULK-05 wiring: each regular list's row menu leads with "Add people"
 * (LIST-34; a "+" on the row until 2026-12-30), which routes via
 * [onAddContacts] → `Routes.pickContacts(listId)`. The NavHost is the only
 * caller that knows about routes, so this screen just surfaces the callback.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListsManagerScreen(
    onBack: () -> Unit,
    onOpenList: (listId: String) -> Unit,
    onOpenListSettings: (listId: String) -> Unit = onOpenList,
    onAddContacts: (listId: String) -> Unit = {}, // BULK-05 — entry to ContactPickerScreen
    onCreateList: () -> Unit = {},
    vm: ListsManagerViewModel = hiltViewModel()
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current

    // H4 fix — surface VM mutation failures via the same SnackbarHostState.
    // The collector mirrors the ContactPickerScreen / ContactDetailScreen
    // pattern; `actionLabel` is now nullable so failure-only events display
    // without a forced action button.
    //
    // LOW polish (Group 5) — archive Undo lifecycle: the previous screen-side
    // `scope.launch { showSnackbar(...) }` died on screen leave, so the Undo
    // work was lost. We now ride VM-emitted events that carry the listId via
    // `HomeSnackbarEvent.payloadListId`; tapping Undo dispatches back into the VM
    // (which is bound to viewModelScope, surviving navigation animations).
    //
    // repeatOnLifecycle gates the collect by STARTED. Snackbar emissions while
    // the screen is backgrounded drop on the floor (replay = 0).
    //
    // Same contract as HomeScreen's collector (features/home/README.md,
    // "swallowed-toast trap"): collectLatest + Short so an Undo snackbar never
    // blocks the next event, and the `finally` commits a deferred delete when
    // its snackbar is dismissed, superseded, or the screen is left. The commit
    // is a no-op for a delete that was just undone.
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            vm.snackbarEvents.collectLatest { event ->
                try {
                    val result = snackbarHostState.showSnackbar(
                        message = event.message.asString(context),
                        actionLabel = event.actionLabel?.asString(context),
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        when (event.kind) {
                            HomeSnackbarEvent.Kind.ARCHIVE_UNDO -> event.payloadListId?.let(
                                vm::onUndoArchive
                            )
                            HomeSnackbarEvent.Kind.DELETE_UNDO -> event.payloadListId?.let(
                                vm::undoDelete
                            )
                            HomeSnackbarEvent.Kind.PLAIN -> Unit
                        }
                    }
                } finally {
                    if (event.kind == HomeSnackbarEvent.Kind.DELETE_UNDO) {
                        event.payloadListId?.let(vm::commitDelete)
                    }
                }
            }
        }
    }

    ListsManagerContent(
        onRetry = vm::onRetry,
        state = state,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onOpenList = onOpenList,
        onOpenListSettings = onOpenListSettings,
        onAddContacts = onAddContacts,
        onCreate = onCreateList,
        onMove = vm::moveList,
        // LOW polish (Group 5) — VM owns the snackbar event + Undo dispatch
        // (see archiveList + onUndoArchive). Screen no longer races
        // navigation-on-snackbar.
        onArchive = vm::archiveList,
        onDelete = vm::deleteList,
        // F-11 — quick rename surfaced from the manager overflow menu;
        // delegates to ListRepository.updateName via vm::renameList without
        // forcing a drill into List Configuration.
        onRename = vm::renameList,
        // "List restored." comes from the VM once the write is in, through the
        // same collector as every other event. The screen used to show it
        // itself, before the write resolved and whether or not it succeeded.
        onRestore = vm::unarchiveList,
        onToggleNudges = vm::toggleNudges,
        onToggleArchived = vm::toggleArchivedExpanded
    )
}

// Internal, not private, so ListsManagerScreenTest can drive the stateless
// layer with a Ready fixture and assert which callback each control fires.
@Composable
internal fun ListsManagerContent(
    onRetry: () -> Unit = {},
    state: ListsManagerUiState,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onOpenList: (listId: String) -> Unit,
    onOpenListSettings: (listId: String) -> Unit,
    onAddContacts: (listId: String) -> Unit,
    onCreate: () -> Unit,
    onMove: (Int, Int) -> Unit,
    onArchive: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onRename: (Long, String) -> Unit,
    onRestore: (Long) -> Unit,
    onToggleNudges: (Long) -> Unit,
    onToggleArchived: () -> Unit
) {
    OrbitScreen {
        // LIST-20: one create control per state (rubric D2). The floating "New list"
        // button when lists exist, the centred button when there are none.
        // The app bar's "+" was a third, duplicate way in.
        OrbitAppBar(
            title = stringResource(R.string.lists_title),
            leading = {
                OrbitIconButton("arrow-left", onBack, contentDescription = stringResource(R.string.components_action_back))
            },
        )

        Box(modifier = Modifier.fillMaxSize()) {
            when (state) {
                is ListsManagerUiState.Loading -> {
                    // The first emission waits on a cold Room query, so this is
                    // the list-screen rule (Browse, Call history): a static
                    // skeleton shaped like the rows, never a blank body and
                    // never "No lists yet" before the lists are known. Home and
                    // Settings keep quiet chrome because their feeds render
                    // cached data synchronously (ADR 0006, as amended).
                    OrbitListSkeleton(rows = 4)
                }
                is ListsManagerUiState.Error -> {
                    OrbitScreenMessage(
                        icon = "warning-circle",
                        title = stringResource(R.string.lists_error_title),
                        body = stringResource(R.string.components_error_body),
                        actionLabel = stringResource(R.string.components_error_retry),
                        onAction = onRetry,
                    )
                }
                is ListsManagerUiState.Empty -> {
                    EmptyState(onCreate = onCreate)
                }
                is ListsManagerUiState.Ready -> {
                    ReadyContent(
                        state = state,
                        onOpenList = onOpenList,
                        onOpenListSettings = onOpenListSettings,
                        onAddContacts = onAddContacts,
                        onMove = onMove,
                        onArchive = onArchive,
                        onDelete = onDelete,
                        onRename = onRename,
                        onRestore = onRestore,
                        onToggleNudges = onToggleNudges,
                        onToggleArchived = onToggleArchived
                    )
                }
            }

            // FAB anchored bottom-end; UI-SPEC §"Component Inventory", terracotta
            // accent, the screen's one (rules.md §Design 5; each row's count
            // was an accent pill until 2026-10-08, Design 9). Only with lists
            // on screen: the empty state has its own centred button, and two
            // accents there broke Design 5.
            if (state is ListsManagerUiState.Ready) {
                ExtendedFloatingActionButton(
                    onClick = onCreate,
                    containerColor = OrbitTheme.colors.accent,
                    contentColor = OrbitTheme.colors.accentFg,
                    shape = OrbitTheme.shapes.full,
                    elevation = FloatingActionButtonDefaults.elevation(
                        defaultElevation = OrbitTheme.spacing.x1
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(OrbitTheme.spacing.x4)
                ) {
                    PhIcon(
                        name = "plus",
                        size = OrbitTheme.spacing.x5 - OrbitTheme.spacing.x1,
                        tint = OrbitTheme.colors.accentFg
                    )
                    Spacer(Modifier.width(OrbitTheme.spacing.x2))
                    Text(
                        text = stringResource(R.string.lists_new_list),
                        style = OrbitTheme.type.button.copy(color = OrbitTheme.colors.accentFg)
                    )
                }
            }

            OrbitSnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

@Composable
private fun ReadyContent(
    state: ListsManagerUiState.Ready,
    onOpenList: (listId: String) -> Unit,
    onOpenListSettings: (listId: String) -> Unit,
    onAddContacts: (listId: String) -> Unit,
    onMove: (Int, Int) -> Unit,
    onArchive: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onRename: (Long, String) -> Unit,
    onRestore: (Long) -> Unit,
    onToggleNudges: (Long) -> Unit,
    onToggleArchived: () -> Unit
) {
    // D-25 — pending delete target. Tap on the trash icon stages an id; the
    // DeleteListDialog reads it to decide whether to render and clears it
    // on confirm or dismiss. rememberSaveable so a config change mid-dialog
    // does not silently drop the pending action.
    var pendingDeleteId by rememberSaveable { mutableStateOf<Long?>(null) }
    // F-11 — pending rename target. The active-row overflow menu's "Rename"
    // entry stages (id, currentName) here; the RenameListDialog reads them
    // to decide whether to render and clears them on save or dismiss.
    // rememberSaveable so a config change mid-dialog does not silently drop
    // the pending action.
    var pendingRenameId by rememberSaveable { mutableStateOf<Long?>(null) }
    var pendingRenameName by rememberSaveable { mutableStateOf("") }
    val lazyListState = rememberLazyListState()
    // LIST-28: a list that was not here before (New list's Create, or any
    // list made while this screen waited under another) is brought into
    // view. It lands last among the active lists (LIST-02), and the list
    // comes back at the scroll position it was left at, so with more lists
    // than fit, "the new list in place" was below the fold with nothing to
    // say so. The screen gets no id back from New list (the flow only pops),
    // so it compares: the ids it has shown, active and archived, are kept
    // saveable beside the scroll position and come back with it. A list
    // restored from the archive was shown before, so it does not count, and
    // the first lists the screen sees are the baseline, not news. A Lists
    // screen that the older `lists?openCreate=true` covered before its lists
    // loaded has no baseline, and stays where it is.
    var shownListIds by rememberSaveable { mutableStateOf<LongArray?>(null) }
    val listIds = remember(state.active, state.archived) {
        (state.active.map { it.id } + state.archived.map { it.id }).toSet()
    }
    val activeIds = state.active.map { it.id }
    val reducedMotion = LocalReducedMotion.current
    LaunchedEffect(listIds) {
        val before = shownListIds
        shownListIds = listIds.toLongArray()
        if (before == null) return@LaunchedEffect
        val position = activeIds.indexOfLast { it !in before }
        if (position < 0) return@LaunchedEffect
        // The spacer is the column's first item, so the rows start at 1.
        val index = position + 1
        if (reducedMotion) lazyListState.scrollToItem(index) else lazyListState.animateScrollToItem(index)
    }
    val reorderState = rememberReorderableLazyListState(lazyListState) { from, to ->
        // The header / archived rows carry composite key prefixes ("archived-header",
        // "footer", or "archived:<id>") — only active-row drags reach this body
        // because ReorderableItem wraps active items only. The "active-card-spacer-top"
        // item occupies LazyColumn index 0, so absolute indices are offset by 1
        // relative to state.active.
        onMove(from.index - 1, to.index - 1)
    }
    LazyColumn(
        state = lazyListState,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = OrbitTheme.spacing.x4),
        contentPadding = PaddingValues(
            top = OrbitTheme.spacing.x1,
            bottom = OrbitTheme.spacing.x10
        )
    ) {
        if (state.active.isNotEmpty()) {
            item(key = "active-card-spacer-top") {
                Spacer(Modifier.height(OrbitTheme.spacing.x1))
            }
            items(state.active, key = { it.id }) { tile ->
                ReorderableItem(reorderState, key = tile.id) { isDragging ->
                    val active = state.active
                    val idx = active.indexOfFirst { it.id == tile.id }
                    // One card of rows (LIST-34): the first row takes the top
                    // corners, the last the bottom, and a hairline parts the
                    // rest. A row being dragged is lifted out as a card of its
                    // own. Until 2026-12-30 each list was a separate card.
                    // Only a lifted row casts a shadow: each row's own shadow
                    // drew a dark seam over the row above it.
                    val shape = listRowShape(idx, active.size, isDragging, OrbitTheme.shapes.lg)
                    Box(
                        modifier = Modifier
                            .then(if (isDragging) Modifier.orbitCardShadow(shape, OrbitTheme.colors.isDark) else Modifier)
                            .clip(shape)
                            .background(OrbitTheme.colors.surface)
                    ) {
                        if (idx > 0 && !isDragging) {
                            HorizontalDivider(
                                color = OrbitTheme.colors.line,
                                thickness = 1.dp,
                                modifier = Modifier.padding(start = OrbitTheme.spacing.x4)
                            )
                        }
                        ListRow(
                            tile = tile,
                            isDragging = isDragging,
                            modifier = Modifier.animateItem(),
                            // Press and hold anywhere on the row (LIST-34).
                            dragHandleModifier = Modifier.longPressDraggableHandle(),
                            onClick = { onOpenList(tile.id.toString()) },
                            // F-11 — surface a quick-rename AlertDialog instead
                            // of routing to List Configuration. The dialog reads
                            // (pendingRenameId, pendingRenameName) below.
                            onRename = {
                                pendingRenameId = tile.id
                                pendingRenameName = tile.name
                            },
                            onArchive = { onArchive(tile.id) },
                            // LIST-23: the row opens the deck; its menu's "List
                            // settings" opens settings. Two callbacks, two routes.
                            onConfigure = { onOpenListSettings(tile.id.toString()) },
                            onToggleNudges = { onToggleNudges(tile.id) },
                            onMoveUp = {
                                if (idx > 0) onMove(idx, idx - 1)
                            },
                            onMoveDown = {
                                if (idx in 0 until active.lastIndex) onMove(idx, idx + 1)
                            },
                            onAddContacts = { onAddContacts(tile.id.toString()) }
                        )
                    }
                }
            }
        }

        // Archived (N) collapsible header, only when something is archived:
        // "Archived (0)" was a control that could open onto nothing
        // (LIST-33; design-principles.md, "Every row earns its height").
        if (state.archived.isNotEmpty()) {
            item(key = "archived-header") {
                ArchivedSectionHeader(
                    count = state.archived.size,
                    expanded = state.archivedExpanded,
                    onToggle = onToggleArchived,
                    modifier = Modifier.animateItem()
                )
            }
        }

        if (state.archivedExpanded && state.archived.isNotEmpty()) {
            items(state.archived, key = { "archived:${it.id}" }) { tile ->
                Box(
                    modifier = Modifier
                        .padding(top = OrbitTheme.spacing.x1)
                        .orbitCardShadow(OrbitTheme.shapes.lg, OrbitTheme.colors.isDark)
                        .clip(OrbitTheme.shapes.lg)
                        .background(OrbitTheme.colors.surfaceAlt)
                ) {
                    ArchivedListRow(
                        tile = tile,
                        modifier = Modifier.animateItem(),
                        onRestore = { onRestore(tile.id) },
                        onDelete = { pendingDeleteId = tile.id },
                        onConfigure = { onOpenListSettings(tile.id.toString()) }
                    )
                }
            }
        }

        // Footer hint — verbatim copy locked by the copywriting contract.
        // Only once there are two lists to order: with one, the reorder
        // hint described a gesture that could do nothing (LIST-33).
        if (state.active.size >= 2) {
            item(key = "footer") {
                Text(
                    text = stringResource(R.string.lists_footer_hint),
                    style = OrbitTheme.type.meta.copy(color = OrbitTheme.colors.fgSubtle),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            top = OrbitTheme.spacing.x5,
                            start = OrbitTheme.spacing.x5,
                            end = OrbitTheme.spacing.x5
                        )
                )
            }
        }
    }

    // D-25 — destructive confirmation dialog for hard-deleting an archived
    // list. Sits outside the LazyColumn so its layout is independent of list
    // scroll state. Confirm dispatches via `onDelete` (→ vm::deleteList) and
    // clears the pending id; dismiss simply clears.
    pendingDeleteId?.let { id ->
        DeleteListDialog(
            onConfirm = {
                onDelete(id)
                pendingDeleteId = null
            },
            onDismiss = { pendingDeleteId = null }
        )
    }

    // F-11 — quick-rename dialog. Sits outside the LazyColumn so its layout is
    // independent of list scroll state. Save dispatches via `onRename`
    // (→ vm::renameList → ListRepository.updateName); dismiss simply clears.
    // The dialog itself blocks empty/blank commits, and the VM double-guards.
    pendingRenameId?.let { id ->
        RenameListDialog(
            currentName = pendingRenameName,
            onSave = { newName ->
                onRename(id, newName)
                pendingRenameId = null
                pendingRenameName = ""
            },
            onDismiss = {
                pendingRenameId = null
                pendingRenameName = ""
            }
        )
    }
}

/**
 * The corners of an active row in Lists' one card (LIST-34): the first row
 * rounds the top, the last the bottom, a lone row both, the rest none; a row
 * being dragged is rounded all round, a card of its own while it moves.
 */
internal fun listRowShape(index: Int, count: Int, isDragging: Boolean, card: RoundedCornerShape): RoundedCornerShape {
    if (isDragging) return card
    val first = index == 0
    val last = index == count - 1
    return when {
        first && last -> card
        first -> card.copy(bottomStart = CornerSize(0), bottomEnd = CornerSize(0))
        last -> card.copy(topStart = CornerSize(0), topEnd = CornerSize(0))
        else -> RoundedCornerShape(0)
    }
}

@Composable
private fun ArchivedSectionHeader(
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Resolved here: the semantics block below is not composable.
    val stateLabel = stringResource(if (expanded) R.string.lists_archived_expanded else R.string.lists_archived_collapsed)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OrbitTheme.spacing.x2),
        modifier = modifier
            .fillMaxWidth()
            .padding(top = OrbitTheme.spacing.x4)
            .heightIn(min = OrbitTheme.spacing.tapMin)
            .clickable(
                role = Role.Button,
                onClickLabel = stringResource(
                    if (expanded) R.string.lists_archived_hide else R.string.lists_archived_show,
                ),
                onClick = onToggle
            )
            .semantics {
                heading()
                stateDescription = stateLabel
            }
            .padding(vertical = OrbitTheme.spacing.x2)
    ) {
        PhIcon(
            name = if (expanded) "caret-down" else "caret-right",
            size = OrbitTheme.spacing.x4,
            tint = OrbitTheme.colors.fgMuted
        )
        Text(
            text = pluralStringResource(R.plurals.lists_archived_header, count, count),
            // Body, not h2: a disclosure under the lists, not a title over
            // them. At h2 it was the largest words on the screen, larger than
            // the names of the lists it sits under (calm hierarchy).
            style = OrbitTheme.type.body.copy(color = OrbitTheme.colors.fg)
        )
    }
}

@Composable
private fun EmptyState(onCreate: () -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(OrbitTheme.spacing.x3),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .padding(OrbitTheme.spacing.x6)
    ) {
        Spacer(Modifier.height(OrbitTheme.spacing.x8))
        Text(
            text = stringResource(R.string.lists_empty_title),
            style = OrbitTheme.type.h2.copy(color = OrbitTheme.colors.fg)
        )
        Text(
            text = stringResource(R.string.lists_empty_body),
            style = OrbitTheme.type.body.copy(color = OrbitTheme.colors.fgMuted),
            textAlign = TextAlign.Center
        )
        OrbitButton(
            text = stringResource(R.string.lists_new_list),
            onClick = onCreate,
            leadingIcon = "plus"
        )
    }
}

// One preview per state, so each renders in the screenshot gallery and its
// a11y and curtain audits see it (the Ready state, with the rows, the drag
// handles, the FAB and the archived section, had none until 2026-10-06, so
// the gallery had never checked the screen's main layout).
@Composable
private fun ListsManagerPreviewHost(state: ListsManagerUiState) {
    OrbitTheme {
        ListsManagerContent(
            state = state,
            snackbarHostState = SnackbarHostState(),
            onBack = {},
            onOpenList = {},
            onOpenListSettings = {},
            onAddContacts = {},
            onCreate = {},
            onMove = { _, _ -> },
            onArchive = {},
            onDelete = {},
            onRename = { _, _ -> },
            onRestore = {},
            onToggleNudges = {},
            onToggleArchived = {}
        )
    }
}

// Fixture names are in the gallery's FIXTURE_NAMES, so the curtain pass
// catches a list name that still reaches text or a label.
private val previewReady = ListsManagerUiState.Ready(
    active = listOf(
        ListTileState(
            id = 1L,
            name = "Inner orbit",
            memberCount = 12,
            type = ListType.STATIC,
            ruleSummary = ListRowSummary.Readable(UiText.plural(R.plurals.lists_interval_every_days, 7, 7)),
        ),
        ListTileState(
            id = 2L,
            name = "People who ground me",
            memberCount = 4,
            type = ListType.STATIC,
            // A Late night list's row reads its interval (LIST-30).
            ruleSummary = ListRowSummary.Readable(UiText.plural(R.plurals.lists_interval_every_days, 3, 3)),
            notificationsEnabled = false,
        ),
        ListTileState(
            id = 3L,
            name = "Recently added, not called",
            // Zero: the row's line ends "No one yet" (rules.md Design 9).
            memberCount = 0,
            type = ListType.SMART,
            ruleSummary = ListRowSummary.Readable(UiText.plural(R.plurals.lists_rule_summary_recently_added, 30, 30)),
        ),
    ),
    archived = listOf(
        ListTileState(
            id = 9L,
            name = "Drifted",
            memberCount = 3,
            type = ListType.STATIC,
            ruleSummary = ListRowSummary.Readable(UiText.plural(R.plurals.lists_interval_every_days, 30, 30)),
        ),
    ),
    archivedExpanded = true,
)

@PreviewLightDark
@PreviewFontScale
@Composable
private fun ListsManagerContentPreview() {
    ListsManagerPreviewHost(ListsManagerUiState.Empty)
}

@PreviewLightDark
@PreviewFontScale
@Composable
private fun ListsManagerReadyPreview() {
    ListsManagerPreviewHost(previewReady)
}

@PreviewLightDark
@Composable
private fun ListsManagerLoadingPreview() {
    ListsManagerPreviewHost(ListsManagerUiState.Loading)
}

@PreviewLightDark
@Composable
private fun ListsManagerErrorPreview() {
    ListsManagerPreviewHost(ListsManagerUiState.Error)
}
