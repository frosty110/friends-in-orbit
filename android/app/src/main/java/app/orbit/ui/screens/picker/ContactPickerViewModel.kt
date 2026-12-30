package app.orbit.ui.screens.picker

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import app.orbit.R
import app.orbit.calllog.ContactsIngestWorker
import app.orbit.calllog.ContentObserverController
import app.orbit.data.AppPrefs
import app.orbit.data.PickerThresholds
import app.orbit.data.android.ContactsReader
import app.orbit.data.dao.ListMembershipDao
import app.orbit.data.entity.ContactEntity
import app.orbit.data.entity.ListEntity
import app.orbit.data.entity.ListMembershipEntity
import app.orbit.data.entity.ListType
import app.orbit.data.repository.CallAgg
import app.orbit.data.repository.CallEventRepository
import app.orbit.data.repository.ContactRepository
import app.orbit.data.repository.ListRepository
import app.orbit.di.ApplicationScope
import app.orbit.domain.WidgetRefreshTrigger
import app.orbit.domain.clock.Clock
import app.orbit.domain.model.onActiveLists
import app.orbit.domain.smart.addedAt
import app.orbit.domain.undo.UndoStack
import app.orbit.domain.usecase.CopyContactsUseCase
import app.orbit.domain.usecase.IgnoreContactUseCase
import app.orbit.domain.usecase.MoveContactsUseCase
import app.orbit.domain.usecase.RelinkContactUseCase
import app.orbit.domain.usecase.UnignoreContactUseCase
import app.orbit.ui.util.UiText
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ContactPicker ViewModel (PICK-01..08, BULK-02, BULK-04).
 *
 * Architecture:
 *  - `@HiltViewModel` with constructor-injected dependencies.
 *  - Reads `targetListId` and `mode` nav args via [SavedStateHandle] (Hilt
 *    cannot bind plain `String` types; nav args MUST flow through
 *    SavedStateHandle).
 *  - Uses [ContextCompat.checkSelfPermission] directly on the @ApplicationContext
 *    to read READ_CONTACTS state — same pattern as
 *    [app.orbit.ui.screens.onboarding.OnboardingPermissionsViewModel]
 *    (no PermissionSource interface, no test seam — refresh on init + on result).
 *  - A grant made on this screen (the rationale's button, or the phone's
 *    settings and a return) runs the contacts ingest, as the onboarding and
 *    Settings grants do; see [onPermissionGranted]. Until 2026-10-06 nothing
 *    did, so with Room still empty the picker resolved Ready and said
 *    "Everyone in your contacts is already on {list}" to a user whose
 *    contacts had never been read.
 *  - Exposes [uiState] as a `StateFlow<ContactPickerUiState>` via
 *    `combine(...).stateIn(WhileSubscribed(5_000L))` — ARCH-02 invariant.
 *  - Search debounce lives in the screen (immediate field state, debounced
 *    commit via onSearchChanged). The VM reacts to the already-debounced
 *    query without re-debouncing, so the field never round-trips a stale value.
 *
 * Selection invariants:
 *  - Selection / search / filter state are backed directly by
 *    [SavedStateHandle.getStateFlow]; the bundle IS the writable backing store.
 *    Rotation AND process death both restore the user's selection. Setters
 *    write `savedStateHandle[K] = value`; downstream consumers observe the
 *    [StateFlow] returned by `getStateFlow`.
 *  - [onSelectAllMatching] operates on the filtered DOMAIN set (the IDs flow in
 *    from the screen which already has [filteredContacts]), NEVER walks UI nodes.
 *    The screen passes `state.filteredContacts.map { it.contactId }.toSet()`
 *    so unrendered rows in the LazyColumn are still included in the selection.
 *
 * Move dispatch:
 *  - [PickerMode.Move] requires a `sourceListId` nav arg (the list contacts
 *    leave). A move route without it is structurally invalid and lands on the
 *    terminal [ContactPickerUiState.Phase.NotFound] at init — same shape as
 *    a malformed `targetListId` — so the no-source case can never reach
 *    [onCommit]. With a source, the commit dispatches [MoveContactsUseCase]
 *    on [appScope] with the same [UndoStack] + [PickerCommitBus] lifecycle as
 *    Add/Copy. In Move mode the candidate list is restricted to members of
 *    the source list — moving someone who isn't on the source list is not a
 *    move.
 *
 * No `Log.*` / `println` / `Timber` calls in this VM (rules.md Code 4);
 * contact names + numbers must never reach a log line.
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class ContactPickerViewModel(
    private val appContext: Context,
    private val contactRepo: ContactRepository,
    private val listRepo: ListRepository,
    private val listMembershipDao: ListMembershipDao,
    private val callEventRepo: CallEventRepository,
    private val appPrefs: AppPrefs,
    private val moveUseCase: MoveContactsUseCase,
    private val copyUseCase: CopyContactsUseCase,
    private val relinkUseCase: RelinkContactUseCase,
    private val ignoreUseCase: IgnoreContactUseCase,
    private val unignoreUseCase: UnignoreContactUseCase,
    private val undoStack: UndoStack,
    private val contactsReader: ContactsReader,
    private val clock: Clock,
    private val commitBus: PickerCommitBus,
    private val appScope: CoroutineScope,
    // The grant edge's two collaborators (SettingsViewModel is the
    // precedent): the controller registers the address-book observer and
    // runs the forced ingest; the WorkManager's WorkInfo says whether that
    // ingest is still in flight. A test passes the test WorkManager.
    private val contentObserverController: ContentObserverController,
    private val workManager: WorkManager,
    savedStateHandle: SavedStateHandle,
    // The two dispatchers the pipeline hops to: the address-book read and the
    // candidate reduction. Hilt's constructor below passes the real ones; a
    // test passes its test dispatcher so [uiState] can be collected
    // deterministically (PICK-09: Error with the selection kept, then Retry).
    // Dagger ignores Kotlin default arguments, so this is the same
    // primary-plus-@Inject-secondary split AppPrefs uses, not a defaulted
    // parameter on the injected constructor.
    private val ioDispatcher: CoroutineDispatcher,
    private val defaultDispatcher: CoroutineDispatcher,
    // WIDGET-06: Add writes memberships through the DAO, past the use cases
    // that refresh the widgets (Move, Copy and Ignore refresh on their own).
    private val widgetRefreshTrigger: WidgetRefreshTrigger = WidgetRefreshTrigger { }
) : ViewModel() {

    @Inject
    constructor(
        @ApplicationContext appContext: Context,
        contactRepo: ContactRepository,
        listRepo: ListRepository,
        listMembershipDao: ListMembershipDao,
        callEventRepo: CallEventRepository,
        appPrefs: AppPrefs,
        moveUseCase: MoveContactsUseCase,
        copyUseCase: CopyContactsUseCase,
        relinkUseCase: RelinkContactUseCase,
        ignoreUseCase: IgnoreContactUseCase,
        unignoreUseCase: UnignoreContactUseCase,
        undoStack: UndoStack,
        contactsReader: ContactsReader,
        clock: Clock,
        commitBus: PickerCommitBus,
        @ApplicationScope appScope: CoroutineScope,
        contentObserverController: ContentObserverController,
        savedStateHandle: SavedStateHandle,
        widgetRefreshTrigger: WidgetRefreshTrigger
    ) : this(
        appContext = appContext,
        contactRepo = contactRepo,
        listRepo = listRepo,
        listMembershipDao = listMembershipDao,
        callEventRepo = callEventRepo,
        appPrefs = appPrefs,
        moveUseCase = moveUseCase,
        copyUseCase = copyUseCase,
        relinkUseCase = relinkUseCase,
        ignoreUseCase = ignoreUseCase,
        unignoreUseCase = unignoreUseCase,
        undoStack = undoStack,
        contactsReader = contactsReader,
        clock = clock,
        commitBus = commitBus,
        appScope = appScope,
        contentObserverController = contentObserverController,
        workManager = WorkManager.getInstance(appContext),
        savedStateHandle = savedStateHandle,
        ioDispatcher = Dispatchers.IO,
        defaultDispatcher = Dispatchers.Default,
        widgetRefreshTrigger = widgetRefreshTrigger
    )

    // ─── Nav args ───────────────────────────────────────────────────────────────────────

    // Nav args via SavedStateHandle subscript form — equivalent to .get<T>(key).
    // Nav args MUST flow through SavedStateHandle (Hilt cannot bind plain String
    // types).
    //
    // Parse defensively — `toLongOrNull()` over `toLong()` so a malformed
    // or missing arg routes to the [ContactPickerUiState.Phase.NotFound] empty
    // state instead of crashing the VM at construction (Hilt creation failure
    // → black screen).
    private val targetListId: Long? =
        savedStateHandle.get<String>("targetListId")?.toLongOrNull()

    private val mode: PickerMode =
        when (savedStateHandle["mode"] ?: "") {
            "move" -> PickerMode.Move
            "copy" -> PickerMode.Copy
            "relink" -> PickerMode.Relink
            "collect" -> PickerMode.Collect
            else -> PickerMode.Add
        }

    // Move mode's source list. Defensive parse mirrors
    // targetListId; init routes a Move route without a valid source to the
    // terminal NotFound phase so the Move commit can never silently no-op.
    private val sourceListId: Long? =
        savedStateHandle.get<String>("sourceListId")?.toLongOrNull()

    // CONTACT-07: the orphan a Relink route re-links. A Relink route has no
    // target list; this id takes its place, parsed just as defensively.
    private val relinkContactId: Long? =
        savedStateHandle.get<String>("relinkContactId")?.toLongOrNull()

    // ─── Mutable state flows ───────────────────────────────────────────────────────────
    //
    // Search / filter / selection use `SavedStateHandle.getStateFlow()`
    // as the upstream source-of-truth — the bundle IS the writable backing store.
    // Setters write `savedStateHandle[K] = value` directly; the StateFlow returned
    // by `getStateFlow` re-emits to downstream consumers. This eliminates the
    // mirror-chain pattern (three `init { _x.collect { savedStateHandle[K] = it } }`
    // launches) which wrote a Bundle on Main per emission — selecting 100 contacts
    // would issue ~100 Main-thread Bundle writes.
    //
    // SavedStateHandle only persists Bundle-compatible types — `Set<Long>` is
    // round-tripped through `LongArray`, `Set<PickerFilter>` through
    // `Array<String>` of enum-style names (encoded via `encodePickerFilter`).

    private val savedStateHandleRef: SavedStateHandle = savedStateHandle

    private val searchQueryFlow: StateFlow<String> =
        savedStateHandle.getStateFlow(KEY_SEARCH_QUERY, "")

    // Filter persistence is encoded as Array<String> at the bundle layer; the
    // domain `Set<PickerFilter>` is exposed as a StateFlow built from the
    // encoded form via `.map { ... }.stateIn(...)`.
    private val activeFiltersFlow: StateFlow<Set<PickerFilter>> =
        savedStateHandle.getStateFlow<Array<String>?>(KEY_ACTIVE_FILTERS, null)
            .map { encoded ->
                encoded?.mapNotNull(::decodePickerFilter)?.toSet().orEmpty()
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = savedStateHandle.get<Array<String>>(KEY_ACTIVE_FILTERS)
                    ?.mapNotNull(::decodePickerFilter)?.toSet().orEmpty()
            )

    // LIST-28: Collect opens with the people New list has already chosen
    // ticked (the route's comma-separated `selected`), so going back to the
    // picker shows the selection the user made. Seeded once, before the
    // selection flow below reads the handle; after that the handle is the
    // selection's only store, and a process death restores whatever the user
    // changed rather than the route's original list.
    init {
        if (mode == PickerMode.Collect && !savedStateHandle.contains(KEY_SELECTED_IDS)) {
            savedStateHandle[KEY_SELECTED_IDS] = parseSelected(savedStateHandle.get<String>(ARG_SELECTED))
        }
    }

    private val selectedIdsFlow: StateFlow<Set<Long>> =
        savedStateHandle.getStateFlow<LongArray?>(KEY_SELECTED_IDS, null)
            .map { it?.toSet().orEmpty() }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = savedStateHandle.get<LongArray>(KEY_SELECTED_IDS)
                    ?.toSet().orEmpty()
            )

    private val _showIgnored = MutableStateFlow(false)
    private val _permissionPhase =
        MutableStateFlow<ContactPickerUiState.Phase>(ContactPickerUiState.Phase.LoadingPermission)
    private val _isCommitting = MutableStateFlow(false)

    // PICK-09: bumped by [onRetry]; re-reads the address book and
    // re-subscribes every Room source.
    private val retryCount = MutableStateFlow(0)

    /** PICK-09: the Error state's Retry. */
    fun onRetry() {
        retryCount.update { it + 1 }
    }

    // UI-side sort mode. Alphabetical (ByName, the DAO's order) by default;
    // the user changes it from the Sort control via [setSortBy]. Persists
    // across process death via SavedStateHandle (KEY_SORT_BY) so the chosen
    // order survives Android's "low memory" reclamation. (Until 2026-10-06
    // the comments here described an onboarding caller that set ByRecency;
    // no code ever did.)
    private val _sortBy: MutableStateFlow<PickerSort> = MutableStateFlow(
        when (savedStateHandle.get<String>(KEY_SORT_BY)) {
            SORT_RECENCY -> PickerSort.ByRecency
            SORT_MOST_CALLED -> PickerSort.ByMostCalled
            SORT_RECENTLY_SAVED -> PickerSort.ByRecentlySaved
            else -> PickerSort.ByName
        }
    )

    init {
        // Route malformed/missing targetListId to a terminal NotFound phase.
        // The downstream combine pipeline still emits, but every code path that
        // would touch `targetListId` guards on `?: return@launch` below.
        // A Move route without a sourceListId is equally malformed: there is no
        // list to move FROM, so the commit could only be a silent no-op. Make
        // the invalid state unreachable instead.
        // A Relink route needs the orphan's id and nothing else.
        val routeIsValid = when (mode) {
            PickerMode.Relink -> relinkContactId != null
            PickerMode.Move -> targetListId != null && sourceListId != null
            PickerMode.Add, PickerMode.Copy -> targetListId != null
            // LIST-28: the list does not exist yet; there is nothing to find.
            PickerMode.Collect -> true
        }
        if (!routeIsValid) {
            _permissionPhase.value = ContactPickerUiState.Phase.NotFound
        } else {
            refreshPermission()
        }
    }

    // ─── Permission handling ────────────────────────────────────────────────────────────

    /**
     * Re-reads the READ_CONTACTS grant via [ContextCompat.checkSelfPermission].
     * Called on init AND from screen-side `DisposableEffect`/`ON_RESUME`
     * so the picker recovers if the user flips the permission in Settings → Apps
     * and returns to the flow.
     */
    fun refreshPermission() {
        val granted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        movePermissionPhase(
            if (granted) {
                ContactPickerUiState.Phase.Ready
            } else {
                ContactPickerUiState.Phase.PermissionRationale
            }
        )
    }

    fun onPermissionResult(granted: Boolean) {
        movePermissionPhase(
            if (granted) {
                ContactPickerUiState.Phase.Ready
            } else {
                ContactPickerUiState.Phase.PermissionDenied
            }
        )
    }

    /**
     * Sets the permission phase and, on the denied-to-granted edge only,
     * runs [onPermissionGranted]. The edge is a prior PermissionRationale or
     * PermissionDenied becoming Ready: init's LoadingPermission -> Ready is
     * not a grant made here (the ingest for that grant ran in onboarding or
     * Settings), and Ready -> Ready on a resume changes nothing.
     */
    private fun movePermissionPhase(next: ContactPickerUiState.Phase) {
        val prior = _permissionPhase.value
        _permissionPhase.value = next
        val wasDenied = prior == ContactPickerUiState.Phase.PermissionRationale ||
            prior == ContactPickerUiState.Phase.PermissionDenied
        if (wasDenied && next == ContactPickerUiState.Phase.Ready) onPermissionGranted()
    }

    /**
     * What every other READ_CONTACTS grant does (OnboardingPermissionsViewModel,
     * SettingsViewModel.refreshAllPermissionStates): register the
     * address-book observer, then run the ingest. The forced, expedited path,
     * so ContactsIngestWorker's 24h TTL cannot skip it: this user's contacts
     * have never been read, and the TTL exists to dedupe grant re-runs, not
     * to defer a first read. Until this ran, the only ways out of the false
     * empty state were an address-book change or Settings' grant path.
     */
    private fun onPermissionGranted() {
        contentObserverController.start()
        contentObserverController.enqueueImmediateContactsIngest()
    }

    /**
     * Whether the contacts ingest is ENQUEUED or RUNNING (the
     * SettingsViewModel.contactsSyncInFlight shape). While it is and Room has
     * no candidates yet, [resolvePickerPhase] keeps the skeleton up instead
     * of resolving an empty Ready, which would read as "everyone is already
     * on the list".
     */
    private val ingestInFlight: Flow<Boolean> =
        workManager.getWorkInfosForUniqueWorkFlow(ContactsIngestWorker.UNIQUE_NAME)
            .map { infos ->
                infos.any {
                    it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.RUNNING
                }
            }

    // ─── Public callbacks (9 — one per UI event) ──────────────────────────────────────

    fun onSearchChanged(q: String) {
        savedStateHandleRef[KEY_SEARCH_QUERY] = q
    }

    fun onToggleFilter(filter: PickerFilter) {
        val next = activeFiltersFlow.value.toMutableSet().also { current ->
            if (filter in current) {
                current.remove(filter)
            } else {
                // Commonly/Rarely/NeverCalled all derive from callCount and are
                // mutually exclusive — activating one clears the others so the
                // chips behave as a single-select toggle group (one tap to
                // switch, vs. tap-off then tap-on).
                if (filter in CALL_FREQUENCY_FILTERS) current.removeAll(CALL_FREQUENCY_FILTERS)
                current.add(filter)
            }
        }
        savedStateHandleRef[KEY_ACTIVE_FILTERS] =
            next.map(::encodePickerFilter).toTypedArray()
    }

    fun onToggleSelect(id: Long) {
        val current = selectedIdsFlow.value
        val next = when {
            id in current -> current - id
            // CONTACT-07: an orphan re-links to exactly one phone contact, so a
            // new pick replaces the old one rather than joining it.
            mode == PickerMode.Relink -> setOf(id)
            else -> current + id
        }
        savedStateHandleRef[KEY_SELECTED_IDS] = next.toLongArray()
    }

    /**
     * Selection over the FILTERED DOMAIN set. The screen
     * computes `state.filteredContacts.map { it.contactId }.toSet()` and passes
     * it here; we union into the existing selection. Never walks UI nodes — that
     * would miss rows the LazyColumn hasn't materialized yet.
     */
    fun onSelectAllMatching(filteredIds: Set<Long>) {
        // The screen never offers select-all in Relink (canSelectAllMatching
        // is false there); refuse here too so a stale tap cannot stage a
        // multi-contact merge.
        if (mode == PickerMode.Relink) return
        val next = selectedIdsFlow.value + filteredIds
        savedStateHandleRef[KEY_SELECTED_IDS] = next.toLongArray()
    }

    fun onClearSelection() {
        savedStateHandleRef[KEY_SELECTED_IDS] = LongArray(0)
    }

    fun onShowIgnoredToggle(value: Boolean) {
        _showIgnored.value = value
    }

    /**
     * Change the picker's sort mode from the Sort control. Every route opens
     * alphabetical; only the user changes it, and the choice is remembered
     * for the screen's lifetime and across process death.
     */
    fun setSortBy(sort: PickerSort) {
        _sortBy.value = sort
        savedStateHandleRef[KEY_SORT_BY] = when (sort) {
            PickerSort.ByName -> SORT_NAME
            PickerSort.ByRecency -> SORT_RECENCY
            PickerSort.ByMostCalled -> SORT_MOST_CALLED
            PickerSort.ByRecentlySaved -> SORT_RECENTLY_SAVED
        }
    }

    /**
     * Commit the current selection per [mode]. Adds insert via the DAO
     * directly (there's no AddContactsToListUseCase yet); Copy dispatches
     * [CopyContactsUseCase]; Move dispatches [MoveContactsUseCase] with the
     * route's `sourceListId` (previously a silent no-op). On
     * success, the inverse closure is recorded on [UndoStack] (depth-1) and
     * the outcome published on [PickerCommitBus].
     *
     * Picker-commit lifecycle — the write runs on [appScope], NOT
     * viewModelScope: the caller pops this screen immediately after invoking
     * onCommit, which clears the VM and would cancel a viewModelScope launch
     * mid-write (the insert previously survived only by transition-timing
     * accident). `@ApplicationScope` is the codebase's established home for
     * work that must outlive a screen (feeds, rule-template cache); it also
     * keeps the post-write snackbar publish alive so the destination screen's
     * [PickerCommitSnackbarHost] can show "Added N · Undo" after the pop.
     *
     * Failure path: a failed insert (e.g. SQLCipher I/O error) publishes
     * "Couldn't save that" instead of crashing; [CancellationException] is
     * rethrown per codebase convention (HomeViewModel.runMutation).
     */
    fun onCommit() {
        // LIST-28: Collect writes nothing; the screen hands the selection to
        // New list instead of calling this (ContactPickerScreen's onCollect).
        // Reaching here would commit to no list, so it fails loudly rather
        // than doing nothing (rules.md Code 3).
        check(mode != PickerMode.Collect) { "Collect hands its selection back; it never commits" }
        val ids = selectedIdsFlow.value.toList()
        if (ids.isEmpty()) return
        if (mode == PickerMode.Relink) {
            commitRelink(ids)
            return
        }
        // NotFound surface short-circuits commit. The action bar isn't
        // rendered in NotFound, but a race where the surface re-enters Ready
        // momentarily before settling shouldn't dispatch on a null id.
        val listId = targetListId ?: return
        _isCommitting.value = true
        // Clear the selection eagerly, on the main thread: the screen pops on
        // commit so the selection belongs to the dying back-stack entry, and
        // SavedStateHandle writes are main-thread-only — clearing from
        // appScope would touch the bundle off-main.
        savedStateHandleRef[KEY_SELECTED_IDS] = LongArray(0)
        appScope.launch {
            try {
                val target = listRepo.getById(listId)
                val targetName = target?.name.orEmpty()
                val dispatched: Pair<suspend () -> Unit, UiText>? = when {
                    // A smart list's rows are written by SmartListMembershipSync
                    // from its rule, so a row added here would be removed on
                    // the next reconcile with no message. Every surface hides
                    // "Add people" on a smart list (the ListRow precedent);
                    // this is the loud guard for a route that still reaches
                    // it (rules.md Code 3), surfaced as a failed save below.
                    target?.type == ListType.SMART -> null

                    mode == PickerMode.Add -> {
                        val now = clock.now()
                        listMembershipDao.insertAll(
                            ids.map { id ->
                                ListMembershipEntity(
                                    listId = listId,
                                    contactId = id,
                                    addedAt = now
                                )
                            }
                        )
                        widgetRefreshTrigger.scheduleRefresh()
                        val inverse: suspend () -> Unit = {
                            listMembershipDao.removeAll(
                                listId,
                                ids
                            )
                            widgetRefreshTrigger.scheduleRefresh()
                        }
                        inverse to UiText.plural(R.plurals.picker_snackbar_added, ids.size, ids.size, targetName)
                    }

                    mode == PickerMode.Copy -> {
                        val r = copyUseCase(listId, ids)
                        // A count of 0 is a short-circuit (missing or archived
                        // list): a failed save below, never an empty snackbar.
                        if (r.count == 0) {
                            null
                        } else {
                            r.inverse to UiText.plural(R.plurals.components_snackbar_copied, r.count, r.count, targetName)
                        }
                    }

                    mode == PickerMode.Move -> {
                        // init routes a Move route without a
                        // sourceListId to NotFound, so `from` is non-null on
                        // every reachable commit; the guard keeps the failure
                        // loud if a future nav change breaks that invariant.
                        // The use case returns a count of 0 when it
                        // short-circuited (missing/archived destination,
                        // same-list move): surfaced below, never swallowed.
                        val from = sourceListId
                        if (from == null) {
                            null
                        } else {
                            val r = moveUseCase(from, listId, ids)
                            if (r.count == 0) {
                                null
                            } else {
                                r.inverse to UiText.plural(R.plurals.components_snackbar_moved, r.count, r.count, targetName)
                            }
                        }
                    }

                    // onCommit hands Relink to commitRelink before this point.
                    else -> null
                }

                if (dispatched != null) {
                    val (inverse, message) = dispatched
                    undoStack.put(UndoStack.PendingUndo(inverse = inverse))
                    commitBus.publish(SnackbarEvent.undoable(message))
                } else {
                    // rules.md Code 3 (no silent fallbacks): a commit that
                    // dispatched nothing, whether a smart target or a Move or
                    // Copy the use case refused, is a failed save, not a quiet
                    // exit. (A short-circuited Copy used to publish an empty
                    // snackbar with Undo.)
                    commitBus.publish(SnackbarEvent(UiText.res(R.string.picker_snackbar_save_failed)))
                }
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                commitBus.publish(SnackbarEvent(UiText.res(R.string.picker_snackbar_save_failed)))
            } finally {
                _isCommitting.value = false
            }
        }
    }

    /**
     * CONTACT-07: re-link the route's orphan to the one picked phone contact
     * via [RelinkContactUseCase]. Same lifecycle as the list commits above:
     * [appScope] so the merge survives the pop back to Contact detail, the
     * inverse on [UndoStack], and the outcome on [PickerCommitBus]. A refused
     * merge (the use case returns null: the orphan was restored by a sync, or
     * the pick stopped being a live phone contact) is a failed save, never a
     * quiet exit.
     */
    private fun commitRelink(ids: List<Long>) {
        val orphanId = relinkContactId ?: return
        // Single-select is enforced in onToggleSelect; a multi-id selection
        // here would mean that broke, and merging an arbitrary one of them
        // would be a guess.
        val liveId = ids.singleOrNull() ?: return
        _isCommitting.value = true
        savedStateHandleRef[KEY_SELECTED_IDS] = LongArray(0)
        appScope.launch {
            try {
                val result = relinkUseCase(orphanId = orphanId, liveId = liveId)
                if (result == null) {
                    commitBus.publish(SnackbarEvent(UiText.res(R.string.picker_snackbar_save_failed)))
                } else {
                    undoStack.put(UndoStack.PendingUndo(inverse = result.inverse))
                    commitBus.publish(
                        SnackbarEvent.undoable(UiText.res(R.string.picker_snackbar_relinked, result.linkedName))
                    )
                }
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                commitBus.publish(SnackbarEvent(UiText.res(R.string.picker_snackbar_save_failed)))
            } finally {
                _isCommitting.value = false
            }
        }
    }

    /**
     * Ignore a single contact from the picker (long-press →
     * "Ignore"). Dispatches through the existing [IgnoreContactUseCase]
     * (atomic four-column flip + pre-ignore membership snapshot; never
     * deletes memberships).
     *
     * Runs on [appScope] for the same reason [onCommit] does: the user may
     * pop the picker while the write is in flight, and the confirmation
     * ("Ignored {name} · Undo") is published on [PickerCommitBus] so the
     * app-level [PickerCommitSnackbarHost] can show it wherever the user
     * lands. Undo replays the use case's inverse via [UndoStack] — the exact
     * shape the commit Undo already uses.
     */
    fun onIgnore(contactId: Long, displayName: String) {
        // Drop the row from any in-flight selection first, on Main —
        // SavedStateHandle writes are main-thread-only, and an ignored
        // contact must not ride along into a later commit.
        val current = selectedIdsFlow.value
        if (contactId in current) {
            savedStateHandleRef[KEY_SELECTED_IDS] = (current - contactId).toLongArray()
        }
        appScope.launch {
            try {
                val result = ignoreUseCase(contactId)
                undoStack.put(UndoStack.PendingUndo(inverse = result.inverse))
                commitBus.publish(
                    SnackbarEvent.undoable(UiText.res(R.string.components_snackbar_ignored, displayName))
                )
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                commitBus.publish(SnackbarEvent(UiText.res(R.string.picker_snackbar_save_failed)))
            }
        }
    }

    /**
     * Unignore from the picker's "Show ignored" view. Mirrors
     * [app.orbit.ui.screens.settings.ignored.SettingsIgnoredViewModel.onUnignore]:
     * the forward write is [UnignoreContactUseCase] (drift-aware membership
     * restore), and the Undo intent is to RE-ignore, so the inverse dispatches
     * [IgnoreContactUseCase] rather than reusing a stale `Result.inverse`.
     */
    fun onUnignore(contactId: Long, displayName: String) {
        appScope.launch {
            try {
                unignoreUseCase(contactId)
                undoStack.put(UndoStack.PendingUndo(inverse = { ignoreUseCase(contactId) }))
                // "Unignored {name}": the glossary's one word for the inverse
                // of Ignore (voice.md); it read "Restored" until 2026-10-06.
                commitBus.publish(
                    SnackbarEvent.undoable(UiText.res(R.string.components_snackbar_unignored, displayName))
                )
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                commitBus.publish(SnackbarEvent(UiText.res(R.string.picker_snackbar_save_failed)))
            }
        }
    }

    // ─── State combine pipeline ────────────────────────────────────────────────────────
    //
    // Two staged combines because Kotlin stdlib `combine` arity caps at 5:
    //
    //  Stage A: pickerContacts(generation) folds the 5 reactive data sources + the
    //   cached address-book read (`phoneByContactIdFlow`) into a domain
    //   List<PickerContact>: contacts, all-memberships, call events, lists,
    //   thresholds, phone-by-contactId.
    //
    //  Stage B: uiState folds (pickerContacts(generation), searchQueryFlow,
    //   filterConfigFlow, selectedIds, chromeFlow) into ContactPickerUiState
    //   in ONE construction per emission (no chained .copy() stages; see the
    //   pipeline comment above `filterConfigFlow`).
    //
    // `phoneByContactIdFlow` reads the device address book and caches the
    // result via `shareIn(replay = 1)`. The previous implementation called
    // `contactsReader.readAll()` inside `buildPickerContacts` on every combine
    // emission, which re-walked the ContactsContract provider for every Room
    // write. That read was later moved off the Main thread
    // (suspend + @WorkerThread); this caching closes the I/O efficiency gap.
    //
    // Re-key on `_permissionPhase` so the read re-fires
    // when the user flips READ_CONTACTS via Settings → Apps and returns. The
    // VM is NOT recreated by Hilt on permission grant (only on nav-arg change),
    // so without `flatMapLatest` here, a denied-then-granted flow would keep
    // serving an empty cached map for the VM's lifetime.

    //
    // PICK-09: the read is wrapped in a Result. A failed read (the permission
    // revoked mid-read, a provider crash) used to throw inside this shareIn,
    // which fails its viewModelScope coroutine and takes the app down; now the
    // failure reaches the picker, which shows Retry. Retry re-keys the read,
    // and each read carries the retry generation it belongs to: the share
    // replays its last value, so without the tag a retry's fresh pipeline
    // would first see the old failure and fail again before the new read
    // landed (see [pickerContacts]).
    private val phoneByContactIdFlow: SharedFlow<PhoneRead> =
        combine(
            _permissionPhase
                .map { it == ContactPickerUiState.Phase.Ready }
                .distinctUntilChanged(),
            retryCount
        ) { granted, generation -> granted to generation }
            .flatMapLatest { (granted, generation) ->
                if (granted) {
                    flow {
                        val read = try {
                            Result.success(contactsReader.readAll().associateBy { it.contactId })
                        } catch (e: CancellationException) {
                            throw e // rules.md Code 5
                        } catch (e: Exception) {
                            Result.failure(e)
                        }
                        emit(PhoneRead(generation, read))
                    }
                        .flowOn(ioDispatcher)
                } else {
                    flowOf(PhoneRead(generation, Result.success(emptyMap())))
                }
            }
            .shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), replay = 1)

    /** One address-book read and the retry generation it was made for. */
    private data class PhoneRead(
        val generation: Int,
        val result: Result<Map<Long, app.orbit.data.android.PhoneContact>>
    )

    // Push the per-contact COUNT + lastAt down into SQL via
    // `observeAggregatesForContacts(ids)`. The id set is derived from the
    // upstream contacts flow; we re-key only when the ids actually change
    // (`distinctUntilChanged`) so transient column writes on `contacts` don't
    // fire a fresh aggregate query. Empty-ids short-circuits to an empty map
    // — Room's `IN (:ids)` would otherwise fail validation.
    private val callAggregatesFlow: Flow<Map<Long, CallAgg>> =
        contactRepo.observeAll()
            .map { contacts -> contacts.map(ContactEntity::id) }
            .distinctUntilChanged()
            .flatMapLatest { ids ->
                if (ids.isEmpty()) {
                    flowOf(emptyMap())
                } else {
                    callEventRepo.observeAggregatesForContacts(ids)
                }
            }

    private val rawSourcesFlow = combine(
        contactRepo.observeAll(),
        listMembershipDao.observeAll(),
        callAggregatesFlow,
        listRepo.observeAll(),
        appPrefs.pickerThresholds
    ) { contacts, memberships, callAggregates, lists, thresholds ->
        RawPickerSources(contacts, memberships, callAggregates, lists, thresholds)
    }

    // [generation] is the retry generation this pipeline serves; reads from
    // an earlier generation (the share's replayed value) are skipped.
    private fun pickerContacts(generation: Int): Flow<List<PickerContact>> =
        rawSourcesFlow.combine(
            phoneByContactIdFlow.filter { it.generation >= generation }
        ) { raw, phoneRead ->
            // A failed address-book read throws here, inside the cold
            // pipeline, so [uiState]'s catch turns it into Phase.Error.
            val phoneById = phoneRead.result.getOrThrow()
            buildPickerContacts(
                contacts = raw.contacts,
                memberships = raw.memberships,
                callAggregates = raw.callAggregates,
                lists = raw.lists,
                thresholds = raw.thresholds,
                phoneByContactId = phoneById
            )
        }
            // Run the percentile bucketing + cross-ref reduction off
            // Main. Mirrors `phoneByContactIdFlow` which already chains it via the
            // `.flowOn(Dispatchers.IO)` block on the inner `flow { ... }`. For
            // 1k+ contacts the `buildPickerContacts` reduction is non-trivial
            // (quantile sort + per-contact membership join) and was previously
            // running on the combine-emitting dispatcher (Main).
            .flowOn(defaultDispatcher)

    // The name on the commit button: the target list's, or in Relink mode the
    // orphan's ("Re-link {name}"). Null means the row is gone. Room emits null
    // only for a genuinely missing row, never before the first read, so
    // [chromeFlow] folds it into Phase.NotFound; until 2026-10-06 it mapped to
    // "" and a stale deep link (or a list deleted from another screen) left a
    // working-looking picker whose bar read "Add 3 to " and failed at commit.
    // A malformed route (null id) is NotFound from init already.
    private val targetNameFlow: Flow<String?> =
        when (mode) {
            PickerMode.Relink ->
                relinkContactId?.let { id -> contactRepo.observeById(id).map { it?.displayName } }
                    ?: flowOf<String?>(null)
            // LIST-28: no list yet, so no name, and never NotFound; the bar
            // says "Add" and TalkBack "Add 3 people", without one.
            PickerMode.Collect -> flowOf("")
            else ->
                targetListId?.let { id -> listRepo.observeById(id).map { it?.name } }
                    ?: flowOf<String?>(null)
        }

    /**
     * PICK-01: the lists the "On a list" filter offers, projected to
     * [PickerListSummary] (id + name) so the chip never sees the full
     * [app.orbit.data.entity.ListEntity]. The exclusions are
     * [availablePickerLists]'s.
     */
    private val availableListsFlow: Flow<List<PickerListSummary>> =
        listRepo.observeAll().map { lists -> availablePickerLists(lists, targetListId, sourceListId) }

    // Single state construction per emission. The previous
    // pipeline chained five `.combine { state.copy(...) }` stages around the
    // arity-5 cap; every `copy()` re-runs the UiState body initializers
    // (filteredContacts, filterCounts), so one upstream tick paid for the
    // filter+sort up to six times. Folding the filter inputs and the
    // low-churn chrome into two intermediate records keeps the final combine
    // at arity 5 with exactly one `ContactPickerUiState(...)` call per
    // emission — which is what makes the UiState's construction-time
    // `val filteredContacts` a once-per-emission computation.

    private val filterConfigFlow: Flow<FilterConfig> =
        combine(activeFiltersFlow, _showIgnored, _sortBy) { filters, showIg, sort ->
            FilterConfig(filters, showIg, sort)
        }

    // "Device truly has zero contacts" signal for the
    // EmptyDevice phase. Null until the first address-book read completes
    // (the combine below treats null as "unknown — stay on the base phase"),
    // then true iff the read returned zero phone-bearing contacts. Derived
    // from the same cached read the contact join uses, so the signal and the
    // contact list always describe the same device snapshot.
    private val deviceEmptyFlow: Flow<Boolean?> =
        phoneByContactIdFlow
            // A failed read is "unknown" (null), never "empty".
            .map<PhoneRead, Boolean?> { it.result.getOrNull()?.isEmpty() }
            .onStart { emit(null) }
            .distinctUntilChanged()

    // The permission phase and the ingest flag folded together, since the
    // chrome combine below is already at arity 5.
    private val permissionGateFlow: Flow<PermissionGate> =
        combine(_permissionPhase, ingestInFlight) { phase, ingesting ->
            PermissionGate(phase, ingesting)
        }

    private val chromeFlow: Flow<PickerChrome> =
        combine(
            permissionGateFlow,
            _isCommitting,
            targetNameFlow,
            availableListsFlow,
            deviceEmptyFlow
        ) { gate, committing, name, lists, deviceEmpty ->
            PickerChrome(
                // A missing target is terminal whatever the permission says.
                phase = if (name == null) ContactPickerUiState.Phase.NotFound else gate.phase,
                isCommitting = committing,
                targetListName = name.orEmpty(),
                availableLists = lists,
                deviceEmpty = deviceEmpty,
                ingesting = gate.ingesting
            )
        }

    /**
     * PICK-09: a failure anywhere upstream (Room, the address-book read)
     * becomes [ContactPickerUiState.Phase.Error] with Retry, instead of an
     * uncaught exception in viewModelScope. The selection survives it. No
     * logging here (rules.md Code 4).
     */
    val uiState: StateFlow<ContactPickerUiState> =
        retryCount.flatMapLatest { generation -> pickerState(generation) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = ContactPickerUiState(
                    phase = ContactPickerUiState.Phase.LoadingPermission,
                    mode = mode,
                    targetListName = "",
                    searchQuery = "",
                    activeFilters = emptySet(),
                    showIgnored = false,
                    allContacts = emptyList(),
                    selectedIds = emptySet(),
                    availableLists = emptyList()
                )
            )

    private fun pickerState(generation: Int): Flow<ContactPickerUiState> =
        combine(
            pickerContacts(generation),
            // Debounce moved to the screen (immediate field state + debounced
            // commit). Debouncing here too would double-lag filtering, and
            // round-tripping a debounced value back to the field is what made
            // fast typing revert (each recomposition re-applied the stale value).
            searchQueryFlow,
            filterConfigFlow,
            selectedIdsFlow,
            chromeFlow
        ) { allContacts, query, config, selected, chrome ->
            ContactPickerUiState(
                phase = resolvePickerPhase(
                    basePhase = chrome.phase,
                    isCommitting = chrome.isCommitting,
                    deviceEmpty = chrome.deviceEmpty,
                    hasAnyContacts = allContacts.isNotEmpty(),
                    ingesting = chrome.ingesting
                ),
                mode = mode,
                targetListName = chrome.targetListName,
                searchQuery = query,
                activeFilters = config.activeFilters,
                showIgnored = config.showIgnored,
                allContacts = allContacts,
                selectedIds = selected,
                availableLists = chrome.availableLists,
                sortBy = config.sortBy
            )
        }
            .catch {
                emit(
                    ContactPickerUiState(
                        phase = ContactPickerUiState.Phase.Error,
                        mode = mode,
                        targetListName = "",
                        searchQuery = "",
                        activeFilters = emptySet(),
                        showIgnored = false,
                        allContacts = emptyList(),
                        selectedIds = selectedIdsFlow.value,
                        availableLists = emptyList()
                    )
                )
            }

    // ─── Domain projection ─────────────────────────────────────────────────────────────

    /**
     * Folds the 6 data sources into a List<PickerContact>. Joins Room contacts
     * to the cached device address book (`phoneByContactId`, supplied by
     * [phoneByContactIdFlow]) by `phoneContactId`, computes call-stat aggregates
     * + percentile flags + recency/long-gap flags from [PickerThresholds], and
     * excludes orphaned rows (strict contact creation).
     *
     * Percentile semantics (SMART-07 invariant): `isCommonlyCalled` and
     * `isRarelyCalled` are computed against contacts with at least one call.
     * Zero-call contacts fall into [PickerFilter.NeverCalled] bucket only.
     */
    private fun buildPickerContacts(
        contacts: List<ContactEntity>,
        memberships: List<ListMembershipEntity>,
        callAggregates: Map<Long, CallAgg>,
        lists: List<ListEntity>,
        thresholds: PickerThresholds,
        phoneByContactId: Map<Long, app.orbit.data.android.PhoneContact>
    ): List<PickerContact> {
        // Who may be offered at all: [pickerCandidateEntities] (no orphans; a
        // Re-link only the rows the merge accepts).
        val live = pickerCandidateEntities(contacts, mode, relinkContactId)
        if (live.isEmpty()) return emptyList()

        // Per-contact aggregates come from SQL push-down. Ids
        // missing from the map are zero-call contacts (the GROUP BY only emits
        // a row when at least one event matches); default-coalesce here.

        // Membership cross-ref, archived lists left out (LIST-24).
        val listsByContactId: Map<Long, List<Long>> =
            pickerListIdsByContact(memberships, lists, targetListId, sourceListId)
        val listNameById: Map<Long, String> = lists.associate { it.id to it.name }

        // Percentile bucketing — only contacts WITH at least one call.
        val calledIds = live.mapNotNull { c -> if ((callAggregates[c.id]?.count ?: 0) > 0) c.id else null }
        val countsAsc = calledIds.map { id -> callAggregates[id]?.count ?: 0 }.sorted()
        val nCalled = countsAsc.size
        // top X% — high-count cutoff. Bottom Y% — low-count cutoff (still ≥1 call).
        val commonlyCutoff: Int? =
            if (nCalled == 0) {
                null
            } else {
                countsAsc[
                    (nCalled - (nCalled * thresholds.commonlyTopPct) / 100).coerceIn(
                        0,
                        nCalled - 1
                    )
                ]
            }
        val rarelyCutoff: Int? =
            if (nCalled == 0) {
                null
            } else {
                countsAsc[((nCalled * thresholds.rarelyBottomPct) / 100).coerceIn(0, nCalled - 1)]
            }

        val now = clock.now()
        val recentlyAddedThreshold = now.minus(
            Duration.ofDays(thresholds.recentlyAddedDays.toLong())
        )
        val longGapThreshold = now.minus(Duration.ofDays(thresholds.longGapDays.toLong()))

        val built = live.map { c ->
            val agg = callAggregates[c.id]
            val callCount = agg?.count ?: 0
            val lastCallAt = agg?.lastAt
            val phone = c.phoneContactId?.let { phoneByContactId[it] }
            val contactListIds = (listsByContactId[c.id] ?: emptyList()).toSet()
            val contactListNames = contactListIds.mapNotNull { listNameById[it] }

            val isCommonly = callCount > 0 && commonlyCutoff != null && callCount >= commonlyCutoff
            val isRarely = callCount > 0 && rarelyCutoff != null && callCount <= rarelyCutoff && !isCommonly
            // addedAt, not first sight: the first sync stamps everyone already
            // on the phone with one instant, which made this chip match the
            // whole address book (SMART-08, the smart rule's definition).
            val isRecentlyAdded = !c.addedAt.isBefore(recentlyAddedThreshold)
            val isLongGap = lastCallAt != null && lastCallAt.isBefore(longGapThreshold)

            PickerContact(
                contactId = c.id,
                displayName = c.displayName,
                phone = phone?.phone ?: c.phoneNumber,
                photoUri = c.photoUri,
                phoneContactId = c.phoneContactId,
                isIgnored = c.isIgnored,
                callCount = callCount,
                lastCallAt = lastCallAt,
                firstSeenByAppAt = c.firstSeenByAppAt,
                deviceUpdatedAt = c.deviceUpdatedAt,
                listIds = contactListIds,
                listNames = contactListNames,
                isCommonlyCalled = isCommonly,
                isRarelyCalled = isRarely,
                isRecentlyAdded = isRecentlyAdded,
                isLongGap = isLongGap,
                isStarred = c.isStarred
            )
        }
        // The mode's narrowing (Add hides the target's members, Move keeps
        // the source's): [pickerCandidates].
        return pickerCandidates(built, mode, targetListId, sourceListId)
    }

    private companion object {
        // SavedStateHandle keys for selection/search/filter persistence so
        // a process death mid-flow doesn't drop the user's selection.
        const val KEY_SELECTED_IDS = "selectedIds"
        const val KEY_SEARCH_QUERY = "searchQuery"

        // LIST-28: Collect's route argument, the chosen ids joined by commas
        // (Routes.collectPeople).
        const val ARG_SELECTED = "selected"
        const val KEY_ACTIVE_FILTERS = "activeFilters"

        // Sort-mode persistence key + tokens. Round-trip through
        // SavedStateHandle so the picker remembers the user's chosen order
        // across process death.
        const val KEY_SORT_BY = "sortBy"
        const val SORT_NAME = "ByName"
        const val SORT_RECENCY = "ByRecency"
        const val SORT_MOST_CALLED = "ByMostCalled"
        const val SORT_RECENTLY_SAVED = "ByRecentlySaved"

        // Call-frequency filters derive from callCount and are mutually
        // exclusive — onToggleFilter treats them as a single-select group.
        val CALL_FREQUENCY_FILTERS: Set<PickerFilter> = setOf(
            PickerFilter.CommonlyCalled,
            PickerFilter.RarelyCalled,
            PickerFilter.NeverCalled
        )
    }

    /**
     * Internal tuple for the staged combine — Kotlin stdlib `combine` arity
     * caps at 5 so the 5 reactive sources are first folded into this record,
     * which is then `.combine`'d with [phoneByContactIdFlow] to produce the
     * final [pickerContacts]. Lets us keep the address-book read cached
     * (LOW polish, Group 5) without exceeding combine's arity.
     */
    private data class RawPickerSources(
        val contacts: List<ContactEntity>,
        val memberships: List<ListMembershipEntity>,
        val callAggregates: Map<Long, CallAgg>,
        val lists: List<ListEntity>,
        val thresholds: PickerThresholds
    )

    /**
     * The three filter-shaping inputs folded into one record so
     * the final uiState combine stays at arity 5 (see pipeline comment).
     */
    private data class FilterConfig(
        val activeFilters: Set<PickerFilter>,
        val showIgnored: Boolean,
        val sortBy: PickerSort
    )

    /** The permission phase with whether the contacts ingest is in flight; see [ingestInFlight]. */
    private data class PermissionGate(
        val phase: ContactPickerUiState.Phase,
        val ingesting: Boolean
    )

    /**
     * Low-churn "chrome" inputs (phase, commit flag, target
     * name, list summaries) folded into one record for the same arity reason.
     * [deviceEmpty] (null until the first address-book read completes) lets the
     * final combine resolve the EmptyDevice phase; [ingesting] keeps the
     * skeleton up through the first ingest after a grant made on this screen.
     */
    private data class PickerChrome(
        val phase: ContactPickerUiState.Phase,
        val isCommitting: Boolean,
        val targetListName: String,
        val availableLists: List<PickerListSummary>,
        val deviceEmpty: Boolean?,
        val ingesting: Boolean
    )
}

/**
 * LIST-28: Collect's `selected` route argument ("3,7,12") as ids. Anything
 * that is not a number is dropped rather than failing the picker: the worst
 * a malformed argument does is open with fewer people ticked.
 */
internal fun parseSelected(arg: String?): LongArray =
    arg.orEmpty().split(',').mapNotNull { it.trim().toLongOrNull() }.distinct().toLongArray()

/**
 * Resolves the surface phase from the permission/commit base
 * phase plus the device-emptiness signal. [ContactPickerUiState.Phase.EmptyDevice]
 * was declared but once never assigned; the picker showed an eternal
 * skeleton/empty list when the device truly had zero contacts.
 *
 * EmptyDevice requires ALL of:
 *  - base phase Ready (permission granted, route valid),
 *  - the address-book read completed AND returned zero phone-bearing contacts
 *    (`deviceEmpty == true`; null = read not finished yet — stay on base),
 *  - the local store projects zero pickable contacts (`hasAnyContacts ==
 *    false`) — call-log-only rows can outlive an emptied address book and
 *    remain honestly pickable.
 *
 * LoadingPermission (the skeleton) when the base phase is Ready, Room has no
 * candidates and the contacts ingest is still in flight (`ingesting`): a
 * grant made on this screen has just asked for the first read of the
 * address book, and an empty Ready in that window would be worded as
 * "everyone is already on the list" (rubric G4: an empty state tells the
 * truth). EmptyDevice wins over it, since a device with no contacts has
 * nothing to wait for.
 *
 * Top-level (not VM-private) so the unit test can pin the predicate without
 * collecting the dispatcher-hopping uiState pipeline — same rationale as
 * [countFor].
 */
internal fun resolvePickerPhase(
    basePhase: ContactPickerUiState.Phase,
    isCommitting: Boolean,
    deviceEmpty: Boolean?,
    hasAnyContacts: Boolean,
    ingesting: Boolean
): ContactPickerUiState.Phase = when {
    isCommitting -> ContactPickerUiState.Phase.Committing
    basePhase == ContactPickerUiState.Phase.Ready &&
        deviceEmpty == true &&
        !hasAnyContacts -> ContactPickerUiState.Phase.EmptyDevice
    basePhase == ContactPickerUiState.Phase.Ready &&
        !hasAnyContacts &&
        ingesting -> ContactPickerUiState.Phase.LoadingPermission
    else -> basePhase
}

/**
 * Which stored rows the picker may offer at all, before the per-row
 * derivation (PICK-04 flags). Orphans are never candidates (strict contact
 * creation: a person must exist in the phone's contacts). A Re-link offers
 * only the rows the merge accepts (CONTACT-07): one definition, shared with
 * [RelinkContactUseCase.isRelinkTarget], so the picker never offers a pick the
 * use case refuses. Top-level and pure so `PickerCandidatesTest` pins it
 * without the dispatcher-hopping pipeline.
 */
internal fun pickerCandidateEntities(
    contacts: List<ContactEntity>,
    mode: PickerMode,
    relinkContactId: Long?
): List<ContactEntity> =
    if (mode == PickerMode.Relink && relinkContactId != null) {
        contacts.filter { RelinkContactUseCase.isRelinkTarget(it, relinkContactId) }
    } else {
        contacts.filterNot { it.isOrphaned }
    }

/**
 * The mode's narrowing of the built rows. In Add mode a person already on the
 * target list is not a candidate to add, so the row is hidden rather than
 * greyed (the reverse picker says "Already added" on a list instead, because
 * there the list is the thing being chosen). In Move mode only members of the
 * source list can move: moving someone who is not on it is not a move. Copy
 * and Re-link keep the full set.
 */
internal fun pickerCandidates(
    built: List<PickerContact>,
    mode: PickerMode,
    targetListId: Long?,
    sourceListId: Long?
): List<PickerContact> = when {
    mode == PickerMode.Add && targetListId != null -> built.filterNot { targetListId in it.listIds }
    mode == PickerMode.Move && sourceListId != null -> built.filter { sourceListId in it.listIds }
    else -> built
}

/**
 * LIST-24: the lists each person counts as being on, which feed the row's
 * "On Inner orbit, Late night" line, "Not on a list" and "On a list".
 * Archived lists are left out, as Search across everyone already did: until
 * 2026-10-07 a person on an archived list read "On Old friends" here and was
 * missing from "Not on a list". The target and source lists stay whatever
 * their state, because [pickerCandidates] needs them: Add hides the target's
 * members, Move keeps the source's.
 */
internal fun pickerListIdsByContact(
    memberships: List<ListMembershipEntity>,
    lists: List<ListEntity>,
    targetListId: Long?,
    sourceListId: Long?
): Map<Long, List<Long>> =
    memberships.onActiveLists(lists, alsoKeep = setOfNotNull(targetListId, sourceListId))
        .groupBy { it.contactId }
        .mapValues { (_, rows) -> rows.map { it.listId } }

/**
 * PICK-01: the lists the "On a list" filter offers. The target list and, in
 * Move mode, the source list are left out, because filtering by the very list
 * being edited is meaningless (Add mode already drops its members from the
 * candidates, so it could only ever match zero), and so are archived lists.
 */
internal fun availablePickerLists(
    lists: List<ListEntity>,
    targetListId: Long?,
    sourceListId: Long?
): List<PickerListSummary> =
    lists.filter { it.id != targetListId && it.id != sourceListId && !it.isArchived }
        .map { PickerListSummary(id = it.id, name = it.name) }

/**
 * Encode a [PickerFilter] to a Bundle-compatible String. The 5 stateless
 * data-objects round-trip via their simple name; the parameterised
 * [PickerFilter.InList] encodes its `listId` after a colon. Used by
 * [ContactPickerViewModel] to mirror selection state into [SavedStateHandle].
 */
private fun encodePickerFilter(filter: PickerFilter): String = when (filter) {
    PickerFilter.CommonlyCalled -> "CommonlyCalled"
    PickerFilter.RarelyCalled -> "RarelyCalled"
    PickerFilter.NeverCalled -> "NeverCalled"
    PickerFilter.RecentlyAdded -> "RecentlyAdded"
    PickerFilter.LongGap -> "LongGap"
    PickerFilter.Unsorted -> "Unsorted"
    PickerFilter.Starred -> "Starred"
    is PickerFilter.InList -> "InList:${filter.listId}"
}

/**
 * Inverse of [encodePickerFilter]. Returns null for malformed entries so
 * a corrupted SavedStateHandle bundle (older app version, manual edit) drops
 * the bad chip rather than crashing the VM.
 */
private fun decodePickerFilter(token: String): PickerFilter? = when {
    token == "CommonlyCalled" -> PickerFilter.CommonlyCalled
    token == "RarelyCalled" -> PickerFilter.RarelyCalled
    token == "NeverCalled" -> PickerFilter.NeverCalled
    token == "RecentlyAdded" -> PickerFilter.RecentlyAdded
    token == "LongGap" -> PickerFilter.LongGap
    token == "Unsorted" -> PickerFilter.Unsorted
    token == "Starred" -> PickerFilter.Starred
    token.startsWith("InList:") ->
        token.removePrefix("InList:").toLongOrNull()?.let(PickerFilter::InList)
    else -> null
}
