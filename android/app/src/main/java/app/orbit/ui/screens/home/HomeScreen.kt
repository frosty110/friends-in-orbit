package app.orbit.ui.screens.home

import android.content.res.Resources
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewFontScale
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import app.orbit.AppViewModel
import app.orbit.R
import app.orbit.data.entity.CallDirection
import app.orbit.data.entity.ListType
import app.orbit.ui.components.Avatar
import app.orbit.ui.components.LocalPrivacyCurtain
import app.orbit.ui.components.NoteWaiting
import app.orbit.ui.components.NotesWaitingStack
import app.orbit.ui.components.OrbitAppBar
import app.orbit.ui.components.OrbitButton
import app.orbit.ui.components.OrbitDropdownMenu
import app.orbit.ui.components.OrbitIconButton
import app.orbit.ui.components.OrbitMenuAction
import app.orbit.ui.components.OrbitMenuTone
import app.orbit.ui.components.OrbitScreen
import app.orbit.ui.components.OrbitScreenMessage
import app.orbit.ui.components.OrbitSnackbarHost
import app.orbit.ui.components.PhIcon
import app.orbit.ui.screens.lists.DeleteListDialog
import app.orbit.ui.theme.LocalReducedMotion
import app.orbit.ui.theme.OrbitTheme
import app.orbit.ui.theme.OrbitTones
import app.orbit.ui.theme.orbitCardShadow
import app.orbit.ui.util.UiText
import app.orbit.ui.util.asString
import app.orbit.ui.util.formatDayHeader
import app.orbit.ui.util.formatDuration
import app.orbit.ui.util.formatAgo
import kotlinx.coroutines.flow.collectLatest
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Home screen: the always-on recommender (vision/00-home).
 *
 * **Two-layer pattern**: Hilt-wired outer + stateless inner. The outer collects
 * ViewModel state, then forwards everything to the stateless [HomeContent].
 *
 * **Redesign (HOME-3/5/6/7/9):**
 *   - HOME-6: no "due / N ready / caught up" framing. The header is a calm date,
 *     never a count or a completion state.
 *   - HOME-5: full-width, single-column tonal cards in three zones: a compact
 *     name row on the band, then Next up and the strip on the lighter wash,
 *     both shades of the list's own [OrbitTones] colour.
 *   - HOME-3: each card shows "Next up" — the head of that list's queue (reused
 *     from `SurfaceNextUseCase` via `HomeFeed.enrichment`) — with a warm recency
 *     line. The row has no target of its own: a tap anywhere on the card opens
 *     Card View, where Call is (HOME-9, amended 2026-10-08: its call button went).
 *   - HOME-7: a 7-day rhythm strip per card, bars scaled relative to the list's
 *     own busiest day (125% headroom), coloured per person.
 *   - PRIV-03: list and contact names mask under the privacy curtain.
 */
@Composable
fun HomeScreen(
    onOpenList: (listId: String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLists: () -> Unit,
    onCreateList: () -> Unit,
    // Long-press quick-actions menu — navigation legs (the NavHost owns routes).
    onAddPeopleToList: (listId: String) -> Unit = {},
    onOpenListSettings: (listId: String) -> Unit = {},
    // HOME-14: "Add a note" on a call waiting for one opens the note page (NOTE-04).
    onOpenPostCallNote: (contactId: String, callEventId: Long) -> Unit = { _, _ -> },
    // HOME-13: the strip's "See your week" (and, since HOME-15, a tap on its
    // rows) opens the list's Week screen.
    onOpenWeek: (listId: String) -> Unit = {},
    vm: HomeViewModel = hiltViewModel(),
    appVm: AppViewModel = hiltViewModel(),
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val notesWaiting by appVm.notesWaiting.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    // Long-press menu snackbar surface (archive/delete Undo, mute confirmation,
    // mutation failures). collectLatest so the newest action's snackbar
    // supersedes any still-showing one (features/home/README.md
    // "swallowed-toast trap"). The `finally` finalizes a deferred delete on
    // dismissal, supersession, or screen-leave; it's a no-op for a delete that
    // was just undone, and for non-delete events. Gated by repeatOnLifecycle so
    // a delete committed on screen-leave still runs through viewModelScope.
    LaunchedEffect(lifecycleOwner, snackbarHostState) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            vm.snackbarEvents.collectLatest { event ->
                try {
                    val result = snackbarHostState.showSnackbar(
                        message = event.message.asString(context),
                        actionLabel = event.actionLabel?.asString(context),
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        when (event.kind) {
                            HomeSnackbarEvent.Kind.ARCHIVE_UNDO -> event.payloadListId?.let(vm::undoArchive)
                            HomeSnackbarEvent.Kind.DELETE_UNDO -> event.payloadListId?.let(vm::undoDelete)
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

    // HOME-14: what a dismissal says, on the same host. The newest message
    // replaces whatever is showing, as above; the Undo's ids ride the event.
    LaunchedEffect(lifecycleOwner, snackbarHostState) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            appVm.notesWaitingEvents.collectLatest { event ->
                snackbarHostState.currentSnackbarData?.dismiss()
                val result = snackbarHostState.showSnackbar(
                    message = event.message.asString(context),
                    actionLabel = if (event.undoCallEventIds.isEmpty()) {
                        null
                    } else {
                        context.getString(R.string.components_action_undo)
                    },
                    duration = SnackbarDuration.Short,
                )
                if (result == SnackbarResult.ActionPerformed) {
                    appVm.undoDismissNotesWaiting(event.undoCallEventIds)
                }
            }
        }
    }

    // HOME-12: the day Home is showing, derived once per resume. Home is the
    // root destination and stays composed across the dialer round-trip and
    // across midnight; a `LocalDate.now()` read once at composition left the
    // header on yesterday's date and the strip's letters a day behind the
    // feed's buckets. One value, one writer (rules.md Code 7), passed down to
    // the header, the strip and the day sheet so they can never disagree.
    var today by remember { mutableStateOf(LocalDate.now()) }

    // `LifecycleResumeEffect` re-fires on every resume, including the return
    // from the dialer (Home stays composed across the call, so a
    // `LaunchedEffect(Unit)` would miss it). It refreshes `today` and tells
    // the feed (HOME-12), so the letters and the buckets move to the new day
    // together, and moves the window of calls waiting for a note to now
    // (HOME-14), so a call more than a day old leaves the stack.
    LifecycleResumeEffect(key1 = Unit, lifecycleOwner = lifecycleOwner) {
        today = LocalDate.now()
        vm.onResumed()
        appVm.onHomeResumed()
        onPauseOrDispose { /* the stack's state lives in the VM; nothing to clean up */ }
    }

    HomeContent(
        state = state,
        today = today,
        onRetry = vm::onRetry,
        snackbarHostState = snackbarHostState,
        onOpenList = onOpenList,
        onOpenSearch = onOpenSearch,
        onOpenSettings = onOpenSettings,
        onOpenLists = onOpenLists,
        onCreateList = onCreateList,
        onAddPeople = { listId -> onAddPeopleToList(listId.toString()) },
        onToggleMute = { listId, enabled -> vm.toggleNotifications(listId, enabled) },
        onListSettings = { listId -> onOpenListSettings(listId.toString()) },
        onArchive = { listId -> vm.archiveList(listId) },
        onDeleteConfirmed = { listId -> vm.requestDelete(listId) },
        onOpenWeek = { listId -> onOpenWeek(listId.toString()) },
        // HOME-14: the calls waiting for a note. "Add a note" opens the
        // note page and leaves the call waiting until a note is saved
        // (NOTE-05); only Dismiss closes it.
        notesWaiting = notesWaiting,
        onAddNoteForCall = { call -> onOpenPostCallNote(call.contactId.toString(), call.callEventId) },
        onDismissWaiting = { callEventIds -> appVm.dismissNotesWaiting(callEventIds) },
    )
}

/**
 * Stateless Home. `internal` so HomeContentTest can compose it with fixtures
 * and a fixed [today]; previews and the screen pass their own.
 */
@Composable
internal fun HomeContent(
    state: HomeUiState,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    // HOME-12: the date the header, the strip's letters and the day sheet
    // mean by "today". The screen refreshes it on resume; a preview or a test
    // fixes it.
    today: LocalDate = remember { LocalDate.now() },
    onOpenList: (listId: String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLists: () -> Unit,
    onCreateList: () -> Unit,
    onRetry: () -> Unit = {},
    // Long-press quick-actions — Long listId so the renderer can bind per tile.
    onAddPeople: (Long) -> Unit = {},
    onToggleMute: (listId: Long, currentlyEnabled: Boolean) -> Unit = { _, _ -> },
    onListSettings: (Long) -> Unit = {},
    onArchive: (Long) -> Unit = {},
    onDeleteConfirmed: (Long) -> Unit = {},
    // HOME-13: a card's Week screen, from its strip or its day sheet.
    onOpenWeek: (listId: Long) -> Unit = {},
    // HOME-14: the calls waiting for a note, newest first, and what their
    // buttons do. Dismiss passes one id; "Dismiss all" passes every one shown.
    notesWaiting: List<NoteWaiting> = emptyList(),
    onAddNoteForCall: (NoteWaiting) -> Unit = {},
    onDismissWaiting: (callEventIds: List<Long>) -> Unit = {},
) {
    // Which tile's quick-actions menu is open (null = none) — single-open
    // invariant. Plus the pending delete-confirm target; rememberSaveable so a
    // config change mid-dialog doesn't drop the staged action.
    var menuAnchorListId by remember { mutableStateOf<Long?>(null) }
    var pendingDeleteId by rememberSaveable { mutableStateOf<Long?>(null) }
    val tiles: List<ListTileState> = when (state) {
        // Loading = pre-first-database-answer window (slow SQLCipher cold open).
        // Renders as quiet chrome — app bar over background, no list, never the
        // first-install CTA (ADR 0006 §Skeleton policy).
        HomeUiState.Loading, HomeUiState.Empty, HomeUiState.Error -> emptyList()
        is HomeUiState.Ready -> state.lists
    }
    val isEmpty = state is HomeUiState.Empty
    val isLoading = state is HomeUiState.Loading
    val isError = state is HomeUiState.Error
    val reducedMotion = LocalReducedMotion.current
    // HOME-14: whether the pile of waiting calls is open. One owner, here,
    // above the stack's own branches (rules.md Code 7), so it survives the
    // pile shrinking to one card and growing again.
    var notesWaitingOpen by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    // The stack is the list's first item. An item inserted above the first
    // visible one leaves the list where it was, so a stack that arrives after
    // the cards would sit above the top of the screen; bring it into view
    // when the user was at the top anyway.
    val hasWaiting = notesWaiting.isNotEmpty()
    LaunchedEffect(hasWaiting) {
        if (hasWaiting && listState.firstVisibleItemIndex <= 1 && listState.firstVisibleItemScrollOffset == 0) {
            if (reducedMotion) listState.scrollToItem(0) else listState.animateScrollToItem(0)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
      OrbitScreen {
        OrbitAppBar(
            title = stringResource(R.string.app_name),
            trailing = {
                Row {
                    OrbitIconButton(
                        icon = "magnifying-glass",
                        onClick = onOpenSearch,
                        contentDescription = stringResource(R.string.home_action_search),
                    )
                    // A bulleted list, as in the design: the plain hamburger
                    // also meant "list options" on Card view (rubric D2).
                    OrbitIconButton(
                        icon = "list-bullets",
                        onClick = onOpenLists,
                        contentDescription = stringResource(R.string.home_action_lists),
                    )
                    OrbitIconButton(
                        icon = "gear",
                        onClick = onOpenSettings,
                        contentDescription = stringResource(R.string.home_action_settings),
                    )
                }
            },
        )

        // HOME-6 — calm date orientation only. No count, no "caught up": Home is
        // an always-on recommender, not an inbox. Header shows only in Ready;
        // Loading is quiet chrome, Empty carries the first-install CTA.
        if (!isLoading && !isEmpty && !isError) {
            val datePattern = stringResource(R.string.home_date_pattern)
            // Keyed on `today` (HOME-12): keyed on the pattern alone, the
            // header still said yesterday after a midnight in the background.
            val dateLabel = remember(datePattern, today) {
                today.format(DateTimeFormatter.ofPattern(datePattern, Locale.getDefault()))
            }
            Column(Modifier.padding(horizontal = OrbitTheme.spacing.x5)) {
                Text(
                    text = stringResource(R.string.home_date_eyebrow),
                    style = OrbitTheme.type.eyebrow.copy(color = OrbitTheme.colors.fgMuted),
                )
                Text(
                    text = dateLabel,
                    style = OrbitTheme.type.h2.copy(color = OrbitTheme.colors.fg),
                    modifier = Modifier.padding(
                        top = OrbitTheme.spacing.x1,
                        bottom = OrbitTheme.spacing.x2,
                    ),
                )
            }
        }

        // HOME-11: the genuine first-install state gets a primary-weight CTA,
        // centered, with one warm line above it. Opens New list (LIST-28),
        // whose Create returns here. Only when no list exists:
        // Loading never renders it (ADR 0006), so it cannot flash at a user
        // who has lists.
        if (isError) {
            // HOME-10: say what happened and offer Try again.
            OrbitScreenMessage(
                icon = "warning-circle",
                title = stringResource(R.string.home_error_title),
                body = stringResource(R.string.components_error_body),
                actionLabel = stringResource(R.string.components_error_retry),
                onAction = onRetry,
            )
        } else if (isEmpty) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = OrbitTheme.spacing.x6),
            ) {
                Text(
                    text = stringResource(R.string.home_empty_body),
                    style = OrbitTheme.type.body.copy(color = OrbitTheme.colors.fgMuted),
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(OrbitTheme.spacing.x5))
                OrbitButton(text = stringResource(R.string.home_empty_cta), onClick = onCreateList)
            }
        } else {
            // HOME-5 — single column of full-width tonal cards.
            // 12dp side margins below 380dp (16dp otherwise), so seven
            // rhythm days get 48dp each on a 360dp phone.
            val sideMargin = if (LocalConfiguration.current.screenWidthDp < 380) OrbitTheme.spacing.x3 else OrbitTheme.spacing.x4
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    start = sideMargin,
                    end = sideMargin,
                    top = OrbitTheme.spacing.x3,
                    bottom = OrbitTheme.spacing.x6,
                ),
                verticalArrangement = Arrangement.spacedBy(OrbitTheme.spacing.x3),
                modifier = Modifier.fillMaxSize(),
            ) {
                // Loading contributes no items — the list stays a quiet surface
                // until the database answers (never the first-install CTA).
                if (!isLoading) {
                    // HOME-14: the calls waiting for a note lead the list, so
                    // they are the first thing seen on return from a call and
                    // scroll with the cards however tall an open pile grows.
                    // They fade in and out like the cards (and not at all with
                    // the system's animations off).
                    if (hasWaiting) {
                        item(key = NOTES_WAITING_KEY) {
                            Box(if (reducedMotion) Modifier else Modifier.animateItem()) {
                                NotesWaitingStack(
                                    calls = notesWaiting,
                                    open = notesWaitingOpen,
                                    onOpenChange = { notesWaitingOpen = it },
                                    onAddNote = onAddNoteForCall,
                                    onDismiss = { call -> onDismissWaiting(listOf(call.callEventId)) },
                                    onDismissAll = { onDismissWaiting(notesWaiting.map { it.callEventId }) },
                                )
                            }
                        }
                    }
                    itemsIndexed(tiles, key = { _, tile -> tile.id }) { index, tile ->
                        // Cards slide and fade when a list is archived, deleted,
                        // restored or reordered, instead of popping (rubric D5);
                        // still when the system's animations are off.
                        Box(if (reducedMotion) Modifier else Modifier.animateItem()) {
                        ListTile(
                            tile = tile,
                            toneIndex = index,
                            today = today,
                            menuOpen = menuAnchorListId == tile.id,
                            onClick = { onOpenList(tile.id.toString()) },
                            onLongPress = { menuAnchorListId = tile.id },
                            onDismissMenu = { menuAnchorListId = null },
                            onAddPeople = { onAddPeople(tile.id) },
                            onToggleMute = { onToggleMute(tile.id, tile.notificationsEnabled) },
                            onListSettings = { onListSettings(tile.id) },
                            onArchive = { onArchive(tile.id) },
                            onDelete = { pendingDeleteId = tile.id },
                            onOpenWeek = { onOpenWeek(tile.id) },
                        )
                        }
                    }
                    item { CreateListTile(label = stringResource(R.string.home_new_list), onClick = onCreateList) }
                    item { ReflectionFooter() }
                }
            }
        }
      }

      OrbitSnackbarHost(
          hostState = snackbarHostState,
          modifier = Modifier.align(Alignment.BottomCenter),
      )
    }

    // Destructive confirm for the long-press Delete. Sits outside the list so
    // its layout is independent of scroll state.
    pendingDeleteId?.let { id ->
        DeleteListDialog(
            onConfirm = {
                onDeleteConfirmed(id)
                pendingDeleteId = null
            },
            onDismiss = { pendingDeleteId = null },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ListTile(
    tile: ListTileState,
    toneIndex: Int,
    today: LocalDate,
    onClick: () -> Unit,
    menuOpen: Boolean = false,
    onLongPress: () -> Unit = {},
    onDismissMenu: () -> Unit = {},
    onAddPeople: () -> Unit = {},
    onToggleMute: () -> Unit = {},
    onListSettings: () -> Unit = {},
    onArchive: () -> Unit = {},
    onDelete: () -> Unit = {},
    onOpenWeek: () -> Unit = {},
) {
    val curtain = LocalPrivacyCurtain.current
    val isDark = OrbitTheme.colors.isDark
    // Alternate A/B by row position (not list id) so adjacent cards separate.
    val tone = OrbitTheme.tones.listTone(toneIndex.toLong())
    // List names stay masked under the curtain (user-authored, relationship-
    // revealing); the neutral noun for a list is "List".
    val displayName = if (curtain) stringResource(R.string.components_curtain_list) else tile.name
    val haptic = LocalHapticFeedback.current

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .orbitCardShadow(shape = OrbitTheme.shapes.lg, isDark = isDark)
            .clip(OrbitTheme.shapes.lg)
            .background(tone.wash)
            // Tap routes to Card View, where Call is; long-press opens the
            // manage-this-list quick-actions menu. The card carries
            // smaller targets of its own: HOME-13's "See your week", and
            // the strip's rows, which open the same week (HOME-15). Next up has none
            // since 2026-10-08 (HOME-9): its call button went.
            .combinedClickable(
                onClick = onClick,
                onClickLabel = stringResource(R.string.home_tile_open_list),
                onLongClickLabel = stringResource(R.string.home_tile_quick_actions),
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                },
            ),
    ) {
        // Menu order + destructive tinting follow the shared contract in
        // [OrbitDropdownMenu]: everyday actions first, archive/delete last in
        // danger. Archive used to render in plain fg here — it is reversible,
        // but it still takes the list off home, so it reads as destructive.
        // Built by [homeTileMenuActions] so HomeTileMenuTest pins the order.
        OrbitDropdownMenu(
            expanded = menuOpen,
            onDismissRequest = onDismissMenu,
            actions = homeTileMenuActions(
                resources = LocalContext.current.resources,
                listName = displayName,
                notificationsEnabled = tile.notificationsEnabled,
                type = tile.type,
                onAddPeople = onAddPeople,
                onListSettings = onListSettings,
                onToggleNudges = onToggleMute,
                onArchive = onArchive,
                onDelete = onDelete,
            ),
        )

        Column(Modifier.fillMaxWidth()) {
            // HOME-5, three zones (2026-10-08). Zone 1: the name row, the
            // list's name and size on one compact line on the band. Until
            // then the band held the name block beside Next up, in a fixed
            // 118dp column that had to stack at large text or on a narrow
            // card; the owner asked for the name as its own compact row.
            ListNameRow(
                name = displayName,
                memberLabel = memberLabel(tile.memberCount),
                tone = tone,
            )
            // Zone 2: Next up, a row of its own on the lighter wash, full
            // width at every text size, so the why line keeps its words.
            NextUpRow(
                nextUp = tile.nextUp,
                curtain = curtain,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = OrbitTheme.spacing.x4,
                        end = OrbitTheme.spacing.x4,
                        top = OrbitTheme.spacing.x3,
                    ),
            )
            // Zone 3: the 7-day rhythm, on the same wash.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(tone.wash)
                    .padding(
                        top = OrbitTheme.spacing.x3,
                        bottom = OrbitTheme.spacing.x4,
                    ),
            ) {
                RhythmStrip(
                    rhythm = tile.rhythm,
                    today = today,
                    onSeeWeek = onOpenWeek,
                    horizontalPadding = OrbitTheme.spacing.x4,
                )
            }
        }
    }
}

/**
 * "Today" / "Yesterday" / "Wednesday 3 June" for rhythm index [index], where
 * the last index is [today]. Derived from the same trailing-7-day window the
 * strip's row labels and spoken labels use, so a row's label, what TalkBack
 * says about it and the Week screen can never disagree about which day they
 * mean.
 */
@Composable
private fun rhythmDayLabel(index: Int, size: Int, today: LocalDate): String = remember(index, size, today) {
    formatDayHeader(today.minusDays((size - 1 - index).toLong()), today)
}.asString()

/**
 * The card's long-press menu, as data so the ordering contract is
 * unit-testable (`HomeTileMenuTest`), the shape `listRowMenuActions` and
 * `browseRowMenuActions` share. Labels come from [resources] because
 * [OrbitMenuAction] carries resolved text. [listName] is the name as shown,
 * so under the privacy curtain it is already "List" (PRIV-03).
 *
 * "Add people" is left out (not disabled) for a smart list: its members are
 * what its rule matches (features/orbit-lists), and anyone added by hand was
 * removed by the next reconcile with no message, the silent fallback
 * rules.md Code 3 forbids. Lists' row menu leaves out Add people for the same
 * reason (`ListRow.kt`), so the two surfaces offer the same actions.
 *
 * Archive carries the same supporting line as the Lists row ("Hides {list}
 * from home. You can restore it."): the same action read as a warned,
 * explained step there and a bare word here.
 */
internal fun homeTileMenuActions(
    resources: Resources,
    listName: String,
    notificationsEnabled: Boolean,
    type: ListType,
    onAddPeople: () -> Unit,
    onListSettings: () -> Unit,
    onToggleNudges: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit,
): List<OrbitMenuAction> = buildList {
    if (type != ListType.SMART) {
        add(OrbitMenuAction(label = resources.getString(R.string.home_menu_add_people), onClick = onAddPeople))
    }
    add(OrbitMenuAction(label = resources.getString(R.string.home_menu_list_settings), onClick = onListSettings))
    add(
        OrbitMenuAction(
            // Glossary (voice.md): these notifications are "nudges", and a
            // list's are paused and resumed; the list itself is not paused.
            label = resources.getString(
                if (notificationsEnabled) R.string.home_menu_pause_nudges else R.string.home_menu_resume_nudges,
            ),
            onClick = onToggleNudges,
        ),
    )
    add(
        OrbitMenuAction(
            label = resources.getString(R.string.components_action_archive),
            onClick = onArchive,
            tone = OrbitMenuTone.Destructive,
            supporting = resources.getString(R.string.components_menu_archive_supporting, listName),
        ),
    )
    add(
        OrbitMenuAction(
            label = resources.getString(R.string.components_action_delete),
            onClick = onDelete,
            tone = OrbitMenuTone.Destructive,
        ),
    )
}

/**
 * HOME-5: the card's first zone, the list's name and its size on one compact
 * line across the top of the card, on the band in the band's name colour, so
 * each card keeps its own colours (the owner, 2026-10-08: "The name can be its
 * own row with its own background ... And compact").
 *
 * The name comes first and gives way: it ellipsizes, and the count never
 * does. A Row measures its unweighted children first, so the count takes
 * what it needs and the name gets the rest. At large text the name may take
 * a second line rather than shrink to a few letters (rules.md Design 2). The
 * count is the band's name colour at full strength, not faded: a 72% alpha
 * count fell under 4.5:1 on the band, and ThemeContrastTest holds nameFg to
 * 4.5:1 on every card's band. Not a target of its own: a tap here is the
 * card's tap.
 *
 * Nothing marks a smart list here (rules.md Design 9, no badges; HOME-5,
 * LIST-07). A 13dp shuffle glyph after its name, read to TalkBack as "Smart
 * list", went on 2026-10-08: the same marker left the Lists screen that day
 * at the owner's word ("We don't need this badge"), a smart list's card
 * works like any other, and what the list is stays said in words on its
 * Lists row (its rule) and in List settings' "Smart rule" section. The
 * count is words, not a badge, and stays.
 */
@Composable
private fun ListNameRow(
    name: String,
    memberLabel: String,
    tone: OrbitTones.ListTone,
) {
    val largeText = LocalDensity.current.fontScale > 1.3f
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(tone.band)
            .padding(horizontal = OrbitTheme.spacing.x4, vertical = OrbitTheme.spacing.x2),
    ) {
        // The name takes the room the count leaves.
        Text(
            text = name,
            style = OrbitTheme.type.listTile.copy(color = tone.nameFg),
            maxLines = if (largeText) 2 else 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        // Quiet while the count is still hydrating (null reads as ""), rather
        // than a wrong "No one yet".
        if (memberLabel.isNotEmpty()) {
            Spacer(Modifier.width(OrbitTheme.spacing.x3))
            Text(
                text = memberLabel,
                style = OrbitTheme.type.meta.copy(color = tone.nameFg),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/**
 * HOME-3: the recommendation, the card's second zone. No control of its own
 * (HOME-9, amended 2026-10-08): the call button that ended the row went at the
 * owner's word ("No need for this icon"), and with it the chevron shown for a
 * person with no number, so every row ends the same way. A tap on the row is
 * the card's tap, which opens the deck, where Call is.
 */
@Composable
private fun NextUpRow(
    nextUp: NextUp?,
    curtain: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        if (nextUp == null) {
            // Rare: list has members but nobody surfaceable right now.
            // HOME-6: calm, never "caught up" or "no one due".
            Text(
                text = stringResource(R.string.home_next_up_quiet),
                style = OrbitTheme.type.meta.copy(color = OrbitTheme.colors.fgMuted),
                modifier = Modifier.weight(1f),
            )
            return@Row
        }
        // Contact names mask under the curtain (PRIV-03). The avatar keeps the
        // full name (initials / photo); the line shows just the first name — the
        // warm "one name" feel (HOME-3).
        val someone = stringResource(R.string.components_curtain_someone)
        val avatarName = if (curtain) someone else nextUp.name
        val firstName = if (curtain) someone else nextUp.name.substringBefore(' ').ifBlank { nextUp.name }
        Avatar(name = avatarName, size = 44.dp, photoUri = if (curtain) null else nextUp.photoUri)
        Spacer(Modifier.width(OrbitTheme.spacing.x3))
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.home_next_up_eyebrow),
                style = OrbitTheme.type.eyebrow.copy(color = OrbitTheme.colors.fgSubtle),
            )
            Text(
                text = firstName,
                style = OrbitTheme.type.listTile.copy(color = OrbitTheme.colors.fg),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = nextUp.why.asString(),
                style = OrbitTheme.type.meta.copy(color = OrbitTheme.colors.fgMuted),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}


/**
 * HOME-7, HOME-8, HOME-15: the 7-day rhythm, as seven rows. The days roll:
 * the first row is six days ago and the last is today, labelled "Today".
 * Each qualifying call is a segment of its day's row, in the order of the
 * day, and as long as the call ran: the list's busiest day fills the row
 * ([rhythmSegments]). A quiet day is its empty track. Reflection, not a
 * dashboard: no numbers, no targets.
 *
 * HOME-15 (2026-12-08, from the owner's sketch, vision/00-home/
 * week-row-alternatives.md option I) turned the strip on its side. Until then
 * each day was a 48dp column of stacked bars, a bar's FILL the person and a
 * 3dp pink or teal RIM, insulated by a near-black ring, the direction. The
 * person tone could not be read on the card (five tones repeat across a
 * list), and the direction rested on a 3dp line. Now the segment's fill IS
 * the direction (pink you called, teal they called), and a row has about
 * four times the room a column had, so length reads as time. The owner's
 * sketch also counted each side ("4 your calls"); those counts are left out:
 * a count on the card face is a badge (rules.md Design 9) and the scoreboard
 * HOME-8's guard keeps off the card.
 *
 * A row is about 24dp, under the 48dp floor (rules.md Design 3), so a day is
 * no longer a tap target of its own: a tap anywhere on the rows opens the
 * Week screen ([onSeeWeek]), whose day heads open the day sheet. Until
 * HOME-15 each day column opened [RhythmDaySheet] from here. TalkBack still
 * hears one node per day, in words ([dayA11yLabel]); the tap over the rows is
 * a pointer shortcut with its semantics cleared, the Week screen's precedent
 * for its blocks, and "See your week" above is the same action as a button.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RhythmStrip(
    rhythm: List<RhythmDay>,
    today: LocalDate,
    onSeeWeek: () -> Unit,
    horizontalPadding: Dp = 0.dp,
) {
    // The drawn label: "Wed 2" for the six days before, "Today" for the last
    // (the day sheet's own word for it, through formatDayHeader). Keyed on
    // `today` (HOME-12), so the labels never sit a day behind the feed.
    val todayWord = rhythmDayLabel(index = 6, size = 7, today = today)
    val labels = remember(today, todayWord) {
        val short = DateTimeFormatter.ofPattern("EEE d", Locale.getDefault())
        (0..6).map { offset ->
            if (offset == 6) todayWord else today.minusDays((6 - offset).toLong()).format(short)
        }
    }
    // What TalkBack says names the whole day ("Wednesday 2 December"), the
    // same formatDayHeader call the day sheet and the Week screen use.
    val spokenLabels = (0..6).map { offset ->
        rhythmDayLabel(index = offset, size = 7, today = today)
    }
    // One label column for every row, as wide as the widest label in the
    // current text size, so the tracks start together and a label is never
    // cut at 200%.
    val measurer = rememberTextMeasurer()
    val labelStyle = OrbitTheme.type.micro.copy(fontWeight = FontWeight.SemiBold)
    val density = LocalDensity.current
    val labelWidth = remember(labels, labelStyle, density) {
        with(density) { labels.maxOf { measurer.measure(it, labelStyle).size.width }.toDp() }
    }
    // The week's busiest day sets the scale for every row.
    val busiest = remember(rhythm) {
        rhythm.maxOfOrNull { day -> day.calls.sumOf { it.durationSeconds.toLong() } } ?: 0L
    }

    Column(Modifier.fillMaxWidth().padding(horizontal = horizontalPadding)) {
        // A flow, not a row: at large text the legend moves under the button
        // rather than squeezing "See your week" onto two lines.
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            // HOME-13: the button to the whole week. Its own 48dp target,
            // inside the card's: the card's tap still opens the deck
            // everywhere else. The end padding is the least gap to the
            // legend on one line, and nothing once it wraps.
            SeeWeekLink(
                text = stringResource(R.string.home_rhythm_see_week),
                onClick = onSeeWeek,
                modifier = Modifier.padding(end = OrbitTheme.spacing.x2),
            )
            // Two colours are meaningless without a key. Two words, so it
            // survives large font scales on a narrow card.
            SegmentLegend()
        }
        Box(Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(RHYTHM_ROW_GAP),
            ) {
                rhythm.forEachIndexed { idx, day ->
                    DayRow(
                        day = day,
                        label = labels.getOrElse(idx) { "" },
                        labelWidth = labelWidth,
                        spokenLabel = spokenLabels.getOrElse(idx) { "" },
                        isToday = idx == rhythm.lastIndex,
                        busiest = busiest,
                    )
                }
            }
            // The pointer shortcut over the rows (see above). Drawn over them
            // so the press shows on the whole chart.
            Box(
                Modifier
                    .matchParentSize()
                    .clip(OrbitTheme.shapes.sm)
                    .clearAndSetSemantics { }
                    .clickable(onClick = onSeeWeek),
            )
        }
    }
}

/** HOME-15: the key to the segments' two colours, each swatch a short
 *  segment, so the key is drawn the way the rows are. The Week screen keeps
 *  [DirectionLegend], the key to its rimmed blocks. */
@Composable
private fun SegmentLegend() {
    val legendDescription = stringResource(R.string.home_rhythm_legend_fill_a11y)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OrbitTheme.spacing.x2),
        modifier = Modifier.clearAndSetSemantics {
            contentDescription = legendDescription
        },
    ) {
        SegmentSwatch(label = stringResource(R.string.home_rhythm_legend_you), fill = OrbitTheme.colors.directionOutgoing)
        SegmentSwatch(label = stringResource(R.string.home_rhythm_legend_them), fill = OrbitTheme.colors.directionIncoming)
    }
}

@Composable
private fun SegmentSwatch(label: String, fill: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OrbitTheme.spacing.x1),
    ) {
        Box(
            Modifier
                .size(width = 14.dp, height = RHYTHM_SEGMENT_HEIGHT)
                .clip(CircleShape)
                .background(fill),
        )
        Text(
            text = label,
            style = OrbitTheme.type.micro.copy(color = OrbitTheme.colors.fgSubtle),
        )
    }
}

/** Two-swatch key for the direction rims. Swatches mirror the bar mark exactly:
 *  coloured rim, black ring, neutral fill. The legend teaches the encoding,
 *  not a second one. Internal so the Week screen (HOME-13) shows this same
 *  key, not a second drawing of it. */
@Composable
internal fun DirectionLegend() {
    val legendDescription = stringResource(R.string.home_rhythm_legend_a11y)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OrbitTheme.spacing.x2),
        modifier = Modifier.clearAndSetSemantics {
            contentDescription = legendDescription
        },
    ) {
        LegendSwatch(label = stringResource(R.string.home_rhythm_legend_you), rim = OrbitTheme.colors.directionOutgoing)
        LegendSwatch(label = stringResource(R.string.home_rhythm_legend_them), rim = OrbitTheme.colors.directionIncoming)
    }
}

@Composable
private fun LegendSwatch(label: String, rim: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OrbitTheme.spacing.x1),
    ) {
        // The neutral fill is the old 22% subtle wash, composited onto the
        // surface first: the mark paints its black ring under the content, so
        // a translucent fill would come out near-black.
        Box(
            Modifier
                .size(width = 16.dp, height = RHYTHM_BAR_MIN)
                .directionMark(rim = rim, separator = OrbitTheme.colors.directionSeparator, corner = RHYTHM_BAR_CORNER)
                .background(OrbitTheme.colors.fgSubtle.copy(alpha = 0.22f).compositeOver(OrbitTheme.colors.surface)),
        )
        Text(
            text = label,
            style = OrbitTheme.type.micro.copy(color = OrbitTheme.colors.fgSubtle),
        )
    }
}

/** HOME-15: one day of the strip: its label, then its track with one
 *  segment per call. One TalkBack node, named by the whole day. */
@Composable
private fun DayRow(
    day: RhythmDay,
    label: String,
    labelWidth: Dp,
    spokenLabel: String,
    isToday: Boolean,
    busiest: Long,
) {
    val a11yLabel = if (day.calls.isEmpty()) {
        stringResource(R.string.home_rhythm_day_quiet_a11y, spokenLabel, stringResource(R.string.home_direction_none))
    } else {
        dayA11yLabel(spokenLabel, day.calls)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = RHYTHM_ROW_MIN)
            // One node per day, so TalkBack hears seven days and a quiet one
            // is a fact ("Friday 2 October, No calls"). mergeDescendants, not
            // clearAndSetSemantics: only a merging node stays a node of its
            // own under the card's combinedClickable.
            .semantics(mergeDescendants = true) { contentDescription = a11yLabel },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OrbitTheme.spacing.x2),
    ) {
        // Today is set apart by weight and ink, never the accent: a Home with
        // N lists would spend the screen's one accent N times (rules.md
        // Design 5).
        Text(
            text = label,
            maxLines = 1,
            modifier = Modifier.width(labelWidth),
            style = OrbitTheme.type.micro.copy(
                color = if (isToday) OrbitTheme.colors.fg else OrbitTheme.colors.fgSubtle,
                fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
            ),
        )
        Box(
            Modifier
                .weight(1f)
                .height(RHYTHM_SEGMENT_HEIGHT)
                .clip(CircleShape)
                .background(OrbitTheme.colors.fgSubtle.copy(alpha = RHYTHM_TRACK_ALPHA)),
        ) {
            if (day.calls.isNotEmpty()) {
                val seconds = day.calls.map { it.durationSeconds }
                Layout(
                    content = {
                        day.calls.forEach { call ->
                            Box(Modifier.clip(CircleShape).background(directionColor(call.direction)))
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(RHYTHM_SEGMENT_HEIGHT),
                ) { measurables, constraints ->
                    val segments = rhythmSegments(
                        seconds = seconds,
                        busiest = busiest,
                        width = constraints.maxWidth.toFloat(),
                        gap = RHYTHM_SEGMENT_GAP.toPx(),
                        least = RHYTHM_SEGMENT_MIN.toPx(),
                    )
                    // Placed at the offsets the helper fitted, never by adding
                    // the full gap here: on a crowded day it narrows the gap,
                    // and a 3dp step pushed the last calls off the track.
                    // Each edge is rounded to a pixel once.
                    val edges = segments.map { seg ->
                        seg.start.roundToInt() to (seg.start + seg.width).roundToInt()
                    }
                    val placeables = measurables.mapIndexed { i, m ->
                        val (start, end) = edges[i]
                        m.measure(Constraints.fixed((end - start).coerceAtLeast(0), constraints.maxHeight))
                    }
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeables.forEachIndexed { i, p -> p.place(edges[i].first, 0) }
                    }
                }
            }
        }
    }
}

/**
 * Screen-reader label for a day with calls. The segment colours carry the
 * direction split visually; this is the same in words, since a colour is
 * invisible to TalkBack. [dayLabel] is the spoken day, never the drawn label.
 */
@Composable
private fun dayA11yLabel(dayLabel: String, calls: List<RhythmCall>): String =
    stringResource(
        R.string.home_rhythm_day_a11y,
        dayLabel,
        pluralStringResource(R.plurals.home_rhythm_day_calls, calls.size, calls.size),
        directionSummary(calls).asString(),
    )

@Composable
private fun memberLabel(count: Int?): String = when (count) {
    null -> ""
    0 -> stringResource(R.string.home_member_count_none)
    else -> pluralStringResource(R.plurals.home_member_count, count, count)
}

// Reflection footer — the app's one piece of wisdom, surfaced once at the foot
// of Home. Body size (16sp), never smaller. Two short sentences.
@Composable
private fun ReflectionFooter() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = OrbitTheme.spacing.x5,
                vertical = OrbitTheme.spacing.x5,
            ),
    ) {
        Text(
            text = stringResource(R.string.home_reflection),
            style = OrbitTheme.type.body.copy(color = OrbitTheme.colors.fgMuted),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun CreateListTile(label: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OrbitTheme.spacing.x2, Alignment.CenterHorizontally),
        modifier = Modifier
            .fillMaxWidth()
            // A floor, not a fixed height, so the row grows when its text
            // wraps at 200% (rules.md Design 2); the token, not a literal.
            .heightIn(min = OrbitTheme.spacing.tapMin)
            .clip(OrbitTheme.shapes.lg)
            .clickable(onClick = onClick)
            .padding(horizontal = OrbitTheme.spacing.x4),
    ) {
        PhIcon(name = "plus", size = 16.dp, tint = OrbitTheme.colors.fgMuted)
        Text(
            text = label,
            style = OrbitTheme.type.meta.copy(color = OrbitTheme.colors.fgMuted),
        )
    }
}

/** One call's segment on a day's track, in the units of the track's width:
 *  where it starts and how wide it is. */
@Immutable
internal data class RhythmSegment(val start: Float, val width: Float)

/**
 * HOME-15: one day's segments, in the units of [width], one per call in the
 * day's order, from each call's length in seconds ([seconds]). Each carries
 * its own start, so a caller places it there: the gap is narrowed on a
 * crowded day, and a caller stepping by the full [gap] overran the track.
 *
 * The scale is the week's busiest day ([busiest], its calls' seconds summed):
 * that day's segments and gaps fill the track exactly. Each segment is at
 * least [least] wide, so a 3-minute call is still a mark, or an even share of
 * the track on a day too full for that. A day whose segments would overrun
 * the track (floors on top of a busy day) is fitted: each keeps a least width
 * and the rest is shared in proportion to how much more each wanted, so the
 * track is never overrun, every call keeps a segment, and a longer call is
 * never drawn shorter than a shorter one on the same day. The gaps take at
 * most half the track.
 */
internal fun rhythmSegments(
    seconds: List<Int>,
    busiest: Long,
    width: Float,
    gap: Float,
    least: Float,
): List<RhythmSegment> {
    val n = seconds.size
    if (n == 0 || width <= 0f) return List(n) { RhythmSegment(0f, 0f) }
    val g = if (n == 1) 0f else minOf(gap, width / 2f / (n - 1))
    val budget = width - g * (n - 1)
    val floor = minOf(least, budget / n)
    val scale = busiest.coerceAtLeast(1L).toFloat()
    val wanted = seconds.map { s -> maxOf(floor, (s / scale).coerceIn(0f, 1f) * budget) }
    val widths = if (wanted.sum() <= budget) {
        wanted
    } else {
        val keep = minOf(floor, budget / (n + 1))
        val room = budget - keep * n
        val excess = wanted.sum() - keep * n
        wanted.map { w -> keep + (w - keep) * room / excess }
    }
    var x = 0f
    return widths.map { w ->
        val seg = RhythmSegment(start = x, width = w)
        x += w + g
        seg
    }
}

// HOME-15: a row's least height and the gap between rows (the label sets the
// height at large text), the track's thickness, the least segment and the gap
// between a day's segments.
private val RHYTHM_ROW_MIN: Dp = 24.dp
private val RHYTHM_ROW_GAP: Dp = 2.dp
private val RHYTHM_SEGMENT_HEIGHT: Dp = 12.dp
private val RHYTHM_SEGMENT_MIN: Dp = 8.dp
private val RHYTHM_SEGMENT_GAP: Dp = 3.dp
private const val RHYTHM_TRACK_ALPHA: Float = 0.12f

// The Week screen's key ([DirectionLegend]) draws its blocks' mark: the outer
// corner and the least block that holds the whole rim and ring.
private val RHYTHM_BAR_CORNER: Dp = 6.dp
private val RHYTHM_BAR_MIN: Dp = 14.dp

// ---- Previews ----

private fun previewCall(
    id: Long,
    contactId: Long,
    minutes: Int,
    direction: CallDirection,
): RhythmCall = RhythmCall(
    callEventId = id,
    contactId = contactId,
    contactName = when (contactId) {
        1L -> "Kai Mensah"
        2L -> "Mara Ellis"
        else -> "Sam Okafor"
    },
    photoUri = null,
    durationSeconds = minutes * 60,
    direction = direction,
    durationLabel = formatDuration(minutes * 60),
    timeLabel = "4:30pm",
    minuteOfDay = 16 * 60 + 30,
)

private fun previewRhythm(seed: Int): List<RhythmDay> = listOf(
    RhythmDay(listOf(previewCall(1L, 1L, 14, CallDirection.OUTGOING))),
    RhythmDay(emptyList()),
    RhythmDay(
        listOf(
            previewCall(2L, 2L, 26, CallDirection.INCOMING),
            previewCall(3L, 1L, 6, CallDirection.OUTGOING),
        ),
    ),
    RhythmDay(emptyList()),
    RhythmDay(listOf(previewCall(4L, 3L, 41 - seed, CallDirection.INCOMING))),
    RhythmDay(listOf(previewCall(5L, 2L, 9, CallDirection.OUTGOING))),
    RhythmDay(listOf(previewCall(6L, 1L, 4, CallDirection.OUTGOING))),
)

private val previewState: HomeUiState = HomeUiState.Ready(
    lists = listOf(
        ListTileState(
            id = 1L, name = "Inner orbit", dueCount = 3, type = ListType.STATIC, memberCount = 12,
            nextUp = NextUp(
                1L, "Kai", null,
                UiText.res(R.string.home_why_ago, formatAgo(21)),
            ),
            rhythm = previewRhythm(0),
        ),
        ListTileState(
            id = 2L, name = "Late night", dueCount = 0, type = ListType.SMART, memberCount = 5,
            nextUp = NextUp(2L, "Mara", null, UiText.res(R.string.home_why_never)),
            rhythm = previewRhythm(8),
        ),
    ),
)

@PreviewLightDark
@PreviewFontScale
@Composable
private fun HomeContentPreview() {
    OrbitTheme {
        HomeContent(
            state = previewState,
            onOpenList = {},
            onOpenSearch = {},
            onOpenSettings = {},
            onOpenLists = {},
            onCreateList = {},
        )
    }
}

// Gate G3: a 40-character person and list name, at 100% and 200% text.
@PreviewLightDark
@Preview(name = "200%", fontScale = 2f)
@Composable
private fun HomeContentLongNamesPreview() {
    OrbitTheme {
        HomeContent(
            state = HomeUiState.Ready(
                lists = listOf(
                    ListTileState(
                        id = 1L, name = "Old friends from the climbing gym crew", dueCount = 12, type = ListType.STATIC, memberCount = 48,
                        nextUp = NextUp(
                            1L, "Bartholomew Montgomery-Featherstonehaugh", null,
                            UiText.res(R.string.home_why_ago, formatAgo(21)),
                        ),
                        rhythm = previewRhythm(0),
                    ),
                ),
            ),
            onOpenList = {},
            onOpenSearch = {},
            onOpenSettings = {},
            onOpenLists = {},
            onCreateList = {},
        )
    }
}

// HOME-7: the days that once squeezed a bar. The busiest day is a 40-minute
// call then a 5-minute one; another day is 30, 3 and 3 minutes; another has
// five calls. Every call keeps a bar with colour in it, and the long ones
// stand taller.
private fun previewBusyRhythm(): List<RhythmDay> = listOf(
    RhythmDay(
        listOf(
            previewCall(21L, 1L, 40, CallDirection.OUTGOING),
            previewCall(22L, 2L, 5, CallDirection.INCOMING),
        ),
    ),
    RhythmDay(emptyList()),
    RhythmDay(
        listOf(
            previewCall(23L, 3L, 30, CallDirection.INCOMING),
            previewCall(24L, 1L, 3, CallDirection.OUTGOING),
            previewCall(25L, 2L, 3, CallDirection.INCOMING),
        ),
    ),
    RhythmDay(listOf(previewCall(26L, 4L, 9, CallDirection.OUTGOING))),
    RhythmDay(
        listOf(
            previewCall(27L, 1L, 4, CallDirection.OUTGOING),
            previewCall(28L, 2L, 12, CallDirection.INCOMING),
            previewCall(29L, 3L, 3, CallDirection.OUTGOING),
            previewCall(30L, 4L, 6, CallDirection.INCOMING),
            previewCall(31L, 5L, 5, CallDirection.OUTGOING),
        ),
    ),
    RhythmDay(emptyList()),
    RhythmDay(listOf(previewCall(32L, 5L, 14, CallDirection.INCOMING))),
)

@PreviewLightDark
@Composable
private fun HomeContentBusyDaysPreview() {
    OrbitTheme {
        HomeContent(
            state = HomeUiState.Ready(
                lists = listOf(
                    ListTileState(
                        id = 1L, name = "Family", dueCount = 1, type = ListType.STATIC, memberCount = 5,
                        nextUp = NextUp(
                            1L, "Kai", null,
                            UiText.res(R.string.home_why_ago, formatAgo(3)),
                        ),
                        rhythm = previewBusyRhythm(),
                    ),
                ),
            ),
            onOpenList = {},
            onOpenSearch = {},
            onOpenSettings = {},
            onOpenLists = {},
            onCreateList = {},
        )
    }
}

private fun previewWaiting(id: Long, name: String, direction: CallDirection, minutes: Int, hoursAgo: Int) = NoteWaiting(
    callEventId = id,
    contactId = id,
    name = name,
    photoUri = null,
    direction = direction,
    meta = UiText.res(
        R.string.components_notes_waiting_meta,
        formatDuration(minutes * 60),
        UiText.plural(R.plurals.time_ago_hours, hoursAgo, hoursAgo),
    ),
)

// HOME-14: three calls waiting for a note, as the closed pile over the cards.
@PreviewLightDark
@Preview(name = "200%", fontScale = 2f)
@Composable
private fun HomeContentNotesWaitingPreview() {
    OrbitTheme {
        HomeContent(
            state = previewState,
            onOpenList = {},
            onOpenSearch = {},
            onOpenSettings = {},
            onOpenLists = {},
            onCreateList = {},
            notesWaiting = listOf(
                previewWaiting(11L, "Kai Mensah", CallDirection.OUTGOING, minutes = 14, hoursAgo = 2),
                previewWaiting(12L, "Mara Ellis", CallDirection.INCOMING, minutes = 26, hoursAgo = 5),
                previewWaiting(13L, "Sam Okafor", CallDirection.OUTGOING, minutes = 41, hoursAgo = 20),
            ),
        )
    }
}

@PreviewLightDark
@Composable
private fun HomeContentEmptyPreview() {
    OrbitTheme {
        HomeContent(
            state = HomeUiState.Empty,
            onOpenList = {},
            onOpenSearch = {},
            onOpenSettings = {},
            onOpenLists = {},
            onCreateList = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun HomeContentLoadingPreview() {
    OrbitTheme {
        HomeContent(
            state = HomeUiState.Loading,
            onOpenList = {},
            onOpenSearch = {},
            onOpenSettings = {},
            onOpenLists = {},
            onCreateList = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun HomeContentErrorPreview() {
    OrbitTheme {
        HomeContent(
            state = HomeUiState.Error,
            onOpenList = {},
            onOpenSearch = {},
            onOpenSettings = {},
            onOpenLists = {},
            onCreateList = {},
        )
    }
}

/** HOME-14: the stack's key in Home's list; tile keys are list ids (Longs), so it cannot collide. */
private const val NOTES_WAITING_KEY = "notes-waiting"
