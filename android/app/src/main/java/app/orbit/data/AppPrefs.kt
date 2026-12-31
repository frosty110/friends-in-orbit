package app.orbit.data

import android.Manifest
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

// Tiny Preferences wrapper for the persisted flags: onboarding state, the
// call-log import window and last-sync time, picker thresholds, appearance,
// and each home-screen widget's settings (WIDGET-12, WIDGET-15).
// The original minimal-mode + biometric-lock keys were removed 2026-04-28
// (whole-app review: biometric cut, minimal-mode user-toggle cut). The
// widget-only minimal-mode flag that survived them (WIDGET-04) was removed on
// 2026-11-09: nothing ever set it, and each widget's own "Show names and
// faces" replaced it (WIDGET-15).
//
// The call-log "sync enabled" key was removed 2026-10-06: nothing read it.
// The OS permission is the only switch (ARCH-04), and the two writes that
// mirrored it into DataStore were the only reason three Settings tests
// touched the store at all.
//
// The card's move count ("card_moves_made", CARD-09) was removed 2026-10-08
// with the idle swipe hints it stopped, a day after it was added. An install
// that counted keeps one orphan int that nothing reads, and Reset (resetAll)
// clears it. Do not reuse the key's name for anything else.
private val Context.dataStore by preferencesDataStore(name = "orbit_prefs")

/**
 * The primary constructor takes the store itself; Hilt uses the secondary
 * one, which hands over the process-wide `orbit_prefs` singleton.
 *
 * The seam exists for tests. `preferencesDataStore` creates ONE DataStore
 * per process and never closes it, and the unit tests fork one JVM per test
 * class, so every method of a Robolectric test class used to share one
 * store, one in-memory cache, one actor and one coordinator lock. Whatever
 * one method left behind, the next inherited, and the suite's 30 second
 * timeouts surfaced in whichever method ran next (97760b8, c8f1d0a and
 * 236993e each patched a symptom). A test now builds
 * `AppPrefs(PreferenceDataStoreFactory.create(scope) { ownFile })` through
 * `testutil/TestDataStore.kt` and cancels the scope in `@After`, so nothing
 * can outlive the method that started it. The remaining way to time out, a
 * collector started while a write is in flight, is DataStore 1.1.1's own
 * race and is described in that file.
 */
open class AppPrefs(private val dataStore: DataStore<Preferences>) {

    @Inject
    constructor(@ApplicationContext context: Context) : this(context.dataStore)

    val isOnboardingComplete: Flow<Boolean> =
        dataStore.data.map { it[KEY_ONBOARDED] ?: false }

    /**
     * F-2 fix (2026-04-30 hot-fix-260430-hs4) — per-permission "we have asked
     * the OS for this permission at least once" flag. Disambiguates the two
     * indistinguishable cases under Android's
     * `shouldShowRequestPermissionRationale = false`: never-asked vs.
     * permanently-denied. Without this flag, fresh-install onboarding shows
     * the "Open settings" deep-link CTA before the system permission dialog
     * has ever been presented (UAT 2026-04-30).
     *
     * Each flag flips to `true` exactly once — the first time the
     * `rememberLauncherForActivityResult` callback fires for that permission.
     * Reset path: [resetAll] clears all DataStore keys (existing behavior).
     */
    val hasAskedContacts: Flow<Boolean> =
        dataStore.data.map { it[KEY_HAS_ASKED_CONTACTS] ?: false }

    val hasAskedCallLog: Flow<Boolean> =
        dataStore.data.map { it[KEY_HAS_ASKED_CALL_LOG] ?: false }

    val hasAskedNotifications: Flow<Boolean> =
        dataStore.data.map { it[KEY_HAS_ASKED_NOTIFICATIONS] ?: false }

    /**
     * Convenience accessor — maps an Android permission constant to the
     * corresponding `hasAsked*` Flow. Unknown permissions return a constant
     * `false` Flow so callers don't need to handle the absent case.
     */
    fun hasAskedFor(permission: String): Flow<Boolean> = when (permission) {
        Manifest.permission.READ_CONTACTS -> hasAskedContacts
        Manifest.permission.READ_CALL_LOG -> hasAskedCallLog
        Manifest.permission.POST_NOTIFICATIONS -> hasAskedNotifications
        else -> flowOf(false)
    }

    /**
     * F-3 fix (2026-04-30 hot-fix-260430-hs4) — last completed onboarding
     * step name for crash-resume hydration. Written by [app.orbit.nav.OrbitNavHost]
     * on each step's entry via a `LaunchedEffect`; read by
     * [app.orbit.AppViewModel] on cold start when `isOnboardingComplete=false`.
     * Stored as the enum's `name` (String) for forward/backward compatibility
     * — adding a new step does not invalidate old data; an unknown name maps
     * back to OnboardWelcome. Cleared by [OnboardingDoneViewModel] on
     * completion alongside [setOnboardingComplete].
     */
    val lastOnboardingStep: Flow<String?> =
        dataStore.data.map { it[KEY_LAST_ONBOARDING_STEP] }

    /**
     * Id of the list the in-progress onboarding is building, so the flow can
     * come back to it instead of creating a second one when the user returns
     * through Sync (system back from the first-list step, or a cold-start
     * resume, which lands on Sync because a start destination cannot carry
     * the id). Written by
     * [app.orbit.ui.screens.onboarding.OnboardingListStarter]; cleared by
     * [app.orbit.ui.screens.onboarding.OnboardingDoneViewModel] on completion.
     * A stale id (list deleted, or a Settings reset) reads as "no list".
     */
    val onboardingListId: Flow<Long?> =
        dataStore.data.map { it[KEY_ONBOARDING_LIST_ID] }

    // Call-log-ingestion prefs (CALL-02 / CALL-06).
    //
    // `callLogImportDays`: how far back the worker reaches on each reconcile pass
    // (90 default matches PRD §Call Detection). Coerced into [1, 3650] to rule out
    // nonsensical values from a future Settings UI.
    //
    // `lastCallLogSyncAt`: epoch millis of the last successful reconcile write,
    // read by `CallLogReconciler` as its `sinceMs` filter for incremental passes.
    // Clamped to ≥0 so a zero means "never synced — import the full window".
    //
    // Whether the call log is read at all is the OS permission's call, not a
    // stored flag (ARCH-04): the observer and the worker each check
    // READ_CALL_LOG themselves.
    val callLogImportDays: Flow<Int> =
        dataStore.data.map { it[KEY_CALL_LOG_IMPORT_DAYS] ?: 90 }

    val lastCallLogSyncAt: Flow<Long> =
        dataStore.data.map { it[KEY_LAST_CALL_LOG_SYNC_AT] ?: 0L }

    /**
     * 5-minute TTL gate for [app.orbit.data.feed.HomeFeed.refreshDueCountsIfStale].
     *
     * Stores the epoch-millis of the last successful `dueCount` recompute pass
     * across all active lists. Default `0L` (never recomputed → first foreground
     * after install triggers a refresh). The gate exists because `lists.dueCount`
     * is column-backed; a contact whose `nextDueAt` crosses `clock.now()` without
     * any write is invisible to the column until something else writes to that
     * list. The 5-minute foreground gate eliminates user-perceptible staleness
     * without adding a tick worker.
     *
     * `open` so test fixtures can subclass [AppPrefs] and stub this Flow + setter
     * without standing up a real DataStore.
     */
    open val lastDueCountRecomputeAt: Flow<Long> =
        dataStore.data.map { it[KEY_LAST_DUE_COUNT_RECOMPUTE_AT] ?: 0L }

    /**
     * 24h TTL gate for [app.orbit.calllog.ContactsIngestWorker].
     *
     * Stored as epoch millis; surfaced as a nullable [Instant] so the worker
     * can treat "never ingested" as a distinct case from "ingested recently".
     * The worker writes via [setLastContactsIngestedAt] on success and reads
     * via this flow inside [doWork] to decide whether to skip a re-run.
     */
    val lastContactsIngestedAt: Flow<Instant?> =
        dataStore.data.map { prefs ->
            prefs[KEY_LAST_CONTACTS_INGESTED_AT]?.let { Instant.ofEpochMilli(it) }
        }

    // Picker thresholds (PICK-07).
    //
    // Four user-tunable knobs that drive the shared ContactPicker's filter chips:
    //   * `commonlyCalledTopPct`  — top N% of call counts qualify as "commonly called"
    //   * `rarelyCalledBottomPct` — bottom N% (excluding zero) qualify as "rarely called"
    //   * `recentlyAddedDays`     — N-day window for "recently added"
    //   * `longGapDays`           — N-day silence threshold for "long gap"
    //
    // Defaults (20, 50, 30, 90) and coercion bounds (5..50, 10..90, 1..3650,
    // 1..3650) match the ThresholdWheelRow ranges; out-of-range writes clamp
    // rather than throw, so a future bug in the dialog cannot poison the
    // DataStore.
    val commonlyCalledTopPct: Flow<Int> =
        dataStore.data.map { it[KEY_COMMONLY_CALLED_TOP_PCT] ?: 20 }

    val rarelyCalledBottomPct: Flow<Int> =
        dataStore.data.map { it[KEY_RARELY_CALLED_BOTTOM_PCT] ?: 50 }

    val recentlyAddedDays: Flow<Int> =
        dataStore.data.map { it[KEY_RECENTLY_ADDED_DAYS] ?: 30 }

    val longGapDays: Flow<Int> =
        dataStore.data.map { it[KEY_LONG_GAP_DAYS] ?: 90 }

    // Convenience aggregate — `ContactPickerViewModel` consumes this inside its
    // `combine()` block so a single threshold change re-fans every filter without
    // having to plumb four separate flows.
    //
    // Read from one preferences snapshot, not four flows combined: a combine
    // could emit a mixed set (a new top with an old bottom) for a moment after
    // one edit wrote all four (setPickerThresholds), and Settings' Groups page
    // takes each set it sees as the stored one.
    val pickerThresholds: Flow<PickerThresholds> = dataStore.data.map {
        PickerThresholds(
            it[KEY_COMMONLY_CALLED_TOP_PCT] ?: PickerThresholds.DEFAULT.commonlyTopPct,
            it[KEY_RARELY_CALLED_BOTTOM_PCT] ?: PickerThresholds.DEFAULT.rarelyBottomPct,
            it[KEY_RECENTLY_ADDED_DAYS] ?: PickerThresholds.DEFAULT.recentlyAddedDays,
            it[KEY_LONG_GAP_DAYS] ?: PickerThresholds.DEFAULT.longGapDays
        )
    }.distinctUntilChanged()

    // Appearance (THEMING 2026-06-22). Stored as raw primitives so the data
    // layer carries no dependency on the UI theme package; the UI layer maps
    // these into ThemeSettings via OrbitThemeId/OrbitDarkMode.fromKey(). Defaults
    // mirror those enums' DEFAULT (warm + system). accentHue is -1 for "use the
    // theme's own accent"; 0..359 is a dial override.
    val colorTheme: Flow<String> =
        dataStore.data.map { it[KEY_COLOR_THEME] ?: "warm" }

    val darkMode: Flow<String> =
        dataStore.data.map { it[KEY_DARK_MODE] ?: "system" }

    val accentHue: Flow<Int> =
        dataStore.data.map { it[KEY_ACCENT_HUE] ?: -1 }

    suspend fun setOnboardingComplete(value: Boolean) {
        dataStore.edit { it[KEY_ONBOARDED] = value }
    }

    /**
     * F-2 fix (2026-04-30 hot-fix-260430-hs4) — flip the per-permission
     * "we have asked once" flag. Called from the
     * `rememberLauncherForActivityResult` callback in
     * [app.orbit.ui.screens.onboarding.OnboardingPermScreen] so
     * `isPermanentlyDenied` can disambiguate first-launch (never asked) from
     * "don't ask again" (asked, declined permanently). Future permissions:
     * no-op until explicitly mapped.
     */
    suspend fun setHasAsked(permission: String) {
        dataStore.edit { prefs ->
            when (permission) {
                Manifest.permission.READ_CONTACTS -> prefs[KEY_HAS_ASKED_CONTACTS] = true
                Manifest.permission.READ_CALL_LOG -> prefs[KEY_HAS_ASKED_CALL_LOG] = true
                Manifest.permission.POST_NOTIFICATIONS -> prefs[KEY_HAS_ASKED_NOTIFICATIONS] = true
                else -> Unit
            }
        }
    }

    /**
     * F-3 fix (2026-04-30 hot-fix-260430-hs4) — write the persisted
     * onboarding-step name. Pass `null` to clear (called from
     * [OnboardingDoneViewModel] on completion).
     */
    suspend fun setLastOnboardingStep(stepName: String?) {
        dataStore.edit { prefs ->
            if (stepName == null) {
                prefs.remove(KEY_LAST_ONBOARDING_STEP)
            } else {
                prefs[KEY_LAST_ONBOARDING_STEP] = stepName
            }
        }
    }

    /** Pass `null` to clear. See [onboardingListId]. */
    suspend fun setOnboardingListId(listId: Long?) {
        dataStore.edit { prefs ->
            if (listId == null) {
                prefs.remove(KEY_ONBOARDING_LIST_ID)
            } else {
                prefs[KEY_ONBOARDING_LIST_ID] = listId
            }
        }
    }

    suspend fun setCallLogImportDays(value: Int) {
        dataStore.edit { it[KEY_CALL_LOG_IMPORT_DAYS] = value.coerceIn(1, 3650) }
    }

    suspend fun setLastCallLogSyncAt(value: Long) {
        dataStore.edit { it[KEY_LAST_CALL_LOG_SYNC_AT] = value.coerceAtLeast(0L) }
    }

    /** Setter companion to [lastDueCountRecomputeAt]; written by the staleness gate on success. */
    open suspend fun setLastDueCountRecomputeAt(epochMs: Long) {
        dataStore.edit { it[KEY_LAST_DUE_COUNT_RECOMPUTE_AT] = epochMs.coerceAtLeast(0L) }
    }

    /** Setter companion to [lastContactsIngestedAt]; written by the worker on success. */
    suspend fun setLastContactsIngestedAt(at: Instant) {
        dataStore.edit { it[KEY_LAST_CONTACTS_INGESTED_AT] = at.toEpochMilli() }
    }

    suspend fun setCommonlyCalledTopPct(value: Int) {
        dataStore.edit { it[KEY_COMMONLY_CALLED_TOP_PCT] = value.coerceIn(5, 50) }
    }

    suspend fun setRarelyCalledBottomPct(value: Int) {
        dataStore.edit { it[KEY_RARELY_CALLED_BOTTOM_PCT] = value.coerceIn(10, 90) }
    }

    suspend fun setRecentlyAddedDays(value: Int) {
        dataStore.edit { it[KEY_RECENTLY_ADDED_DAYS] = value.coerceIn(1, 3650) }
    }

    suspend fun setLongGapDays(value: Int) {
        dataStore.edit { it[KEY_LONG_GAP_DAYS] = value.coerceIn(1, 3650) }
    }

    /**
     * PICK-07: all four group boundaries in one edit, so a failed write leaves
     * the stored set as it was. Four separate edits could fail halfway and
     * store a mix, such as two percentages that overlap, which Settings never
     * lets the user save. Each value keeps its own setter's clamp.
     */
    suspend fun setPickerThresholds(t: PickerThresholds) {
        val c = t.clamped()
        dataStore.edit {
            it[KEY_COMMONLY_CALLED_TOP_PCT] = c.commonlyTopPct
            it[KEY_RARELY_CALLED_BOTTOM_PCT] = c.rarelyBottomPct
            it[KEY_RECENTLY_ADDED_DAYS] = c.recentlyAddedDays
            it[KEY_LONG_GAP_DAYS] = c.longGapDays
        }
    }

    /** THEMING — persist the chosen theme id key (OrbitThemeId.key). */
    suspend fun setColorTheme(key: String) {
        dataStore.edit { it[KEY_COLOR_THEME] = key }
    }

    /** THEMING — persist the dark-mode choice (OrbitDarkMode.key). */
    suspend fun setDarkMode(key: String) {
        dataStore.edit { it[KEY_DARK_MODE] = key }
    }

    /** THEMING — persist the accent-dial hue; null clears the override (-1). */
    suspend fun setAccentHue(hue: Int?) {
        dataStore.edit {
            it[KEY_ACCENT_HUE] = hue?.let { h -> ((h % 360) + 360) % 360 } ?: -1
        }
    }

    /**
     * NOTIF-15: the contact the most recent nudge for [listId] named, or null
     * when no nudge for that list has named anyone yet. An id, never a name:
     * this DataStore is not encrypted (only the Room database is), so it holds
     * nothing that identifies a person (features/privacy-and-lock/README.md).
     *
     * One key per list rather than a map in one key: a list's record is read
     * and written only by that list's nudge, so per-list keys never contend.
     * [resetAll] clears them with everything else; a deleted list leaves one
     * stale long behind, which nothing reads.
     */
    suspend fun nudgeLastNamedContactId(listId: Long): Long? =
        dataStore.data.first()[nudgeLastNamedKey(listId)]

    /** NOTIF-15: setter companion to [nudgeLastNamedContactId]. */
    suspend fun setNudgeLastNamedContactId(listId: Long, contactId: Long) {
        dataStore.edit { it[nudgeLastNamedKey(listId)] = contactId }
    }

    /**
     * NOTE-05: the call events the user dismissed from Home's stack of calls
     * waiting for a note. A dismissal is a decision about that call, so it is
     * kept across process death (until 2026-10-07 it lived in an in-memory
     * set and a fresh process asked again). Ids and the moment of the
     * dismissal only, never a name: this store is not encrypted.
     *
     * Stored as `"{callEventId}:{dismissedAtEpochMs}"` strings in one set, so
     * an entry can be forgotten by age ([addPostCallDismissals]). An entry
     * that does not parse is ignored here and dropped on the next write.
     */
    val dismissedPostCallIds: Flow<Set<Long>> =
        dataStore.data.map { prefs ->
            prefs[KEY_POST_CALL_DISMISSED].orEmpty().mapNotNullTo(mutableSetOf()) { parseDismissal(it)?.first }
        }

    /**
     * NOTE-05: records [callEventIds] as dismissed at [at], and in the same
     * write forgets every dismissal made before [forgetBefore]. A call waits
     * for at most a day, so a dismissal older than that can never matter
     * again; the caller passes 48 hours to keep a margin
     * ([app.orbit.data.repository.WaitingCalls]). Re-dismissing an id keeps
     * its first time.
     */
    suspend fun addPostCallDismissals(callEventIds: Collection<Long>, at: Instant, forgetBefore: Instant) {
        dataStore.edit { prefs ->
            val kept = prefs[KEY_POST_CALL_DISMISSED].orEmpty()
                .mapNotNull(::parseDismissal)
                .filter { (_, atMs) -> atMs >= forgetBefore.toEpochMilli() }
            val keptIds = kept.mapTo(mutableSetOf()) { it.first }
            val added = callEventIds.filterNot { it in keptIds }.map { it to at.toEpochMilli() }
            prefs[KEY_POST_CALL_DISMISSED] = (kept + added).mapTo(mutableSetOf()) { (id, atMs) -> "$id:$atMs" }
        }
    }

    /** NOTE-05: Undo for [addPostCallDismissals]: the calls wait again. */
    suspend fun removePostCallDismissals(callEventIds: Collection<Long>) {
        dataStore.edit { prefs ->
            val ids = callEventIds.toSet()
            prefs[KEY_POST_CALL_DISMISSED] = prefs[KEY_POST_CALL_DISMISSED].orEmpty()
                .filterTo(mutableSetOf()) { entry -> parseDismissal(entry)?.first?.let { it !in ids } ?: false }
        }
    }

    private fun parseDismissal(entry: String): Pair<Long, Long>? {
        val id = entry.substringBefore(':').toLongOrNull() ?: return null
        val atMs = entry.substringAfter(':', missingDelimiterValue = "").toLongOrNull() ?: return null
        return id to atMs
    }

    /**
     * WIDGET-12, WIDGET-15: one placed widget's settings, keyed by its
     * `appWidgetId`. Absent keys read as [WidgetSettings.DEFAULT] (every list,
     * names and faces shown), which is what every widget placed before
     * per-widget settings existed shows, so they need no migration.
     *
     * A list id and a boolean, never a name: this store is not encrypted
     * (features/privacy-and-lock/README.md). Per-widget keys, as NOTIF-15's
     * per-list ones: each widget's settings are written by its own settings
     * screen and read by its own render, so they never contend.
     */
    fun widgetSettings(appWidgetId: Int): Flow<WidgetSettings> =
        dataStore.data.map { prefs ->
            WidgetSettings(
                source = prefs[widgetListKey(appWidgetId)]
                    ?.let { WidgetSource.OneList(it) }
                    ?: WidgetSource.EveryList,
                namesHidden = prefs[widgetNamesHiddenKey(appWidgetId)] ?: false,
            )
        }

    /** WIDGET-12: setter companion to [widgetSettings]'s source. Open for test failures. */
    open suspend fun setWidgetSource(appWidgetId: Int, source: WidgetSource) {
        dataStore.edit { prefs ->
            when (source) {
                WidgetSource.EveryList -> prefs.remove(widgetListKey(appWidgetId))
                is WidgetSource.OneList -> prefs[widgetListKey(appWidgetId)] = source.listId
            }
        }
    }

    /** WIDGET-15: setter companion to [widgetSettings]'s names switch. */
    open suspend fun setWidgetNamesHidden(appWidgetId: Int, hidden: Boolean) {
        dataStore.edit { it[widgetNamesHiddenKey(appWidgetId)] = hidden }
    }

    /** WIDGET-16: a removed widget's settings go with it. */
    suspend fun clearWidgetSettings(appWidgetIds: Collection<Int>) {
        dataStore.edit { prefs ->
            appWidgetIds.forEach { id ->
                prefs.remove(widgetListKey(id))
                prefs.remove(widgetNamesHiddenKey(id))
            }
        }
    }

    /**
     * WIDGET-16: the list every widget pointed at one list follows, keyed by
     * `appWidgetId`. Import reads it before [clearAllWidgetSources] so it can
     * [restoreWidgetSources] if the database transaction rolls back.
     */
    suspend fun widgetSources(): Map<Int, Long> =
        dataStore.data.first().asMap().entries.mapNotNull { (key, value) ->
            val id = key.name.removePrefix(WIDGET_LIST_PREFIX).takeIf { it != key.name }?.toIntOrNull()
            if (id != null && value is Long) id to value else null
        }.toMap()

    /**
     * WIDGET-16: every widget back to every list. Import calls this because it
     * re-inserts the backup's own list ids, so a stored id could name a
     * different list afterwards. Only the list: whether a widget shows names
     * and faces names no list, so import never touches it (a widget that hides
     * names keeps hiding them). [resetAll] already covers reset.
     */
    suspend fun clearAllWidgetSources() {
        dataStore.edit { prefs ->
            prefs.asMap().keys
                .filter { it.name.startsWith(WIDGET_LIST_PREFIX) }
                .forEach { prefs.remove(it) }
        }
    }

    /** WIDGET-16: puts back what [widgetSources] read, after a failed import. */
    suspend fun restoreWidgetSources(sources: Map<Int, Long>) {
        dataStore.edit { prefs ->
            sources.forEach { (id, listId) -> prefs[widgetListKey(id)] = listId }
        }
    }

    /**
     * SET-06 — destructive wipe of every key in the DataStore. Used by
     * [app.orbit.data.repository.ResetService] in the user-confirmed Reset path.
     *
     * After this returns, every flow that reads `prefs[KEY_*] ?: default` falls
     * back to its default — including `KEY_ONBOARDED`, so the next cold start
     * re-enters the welcome screen (F1: reinstall = re-onboard semantics).
     */
    suspend fun resetAll() {
        dataStore.edit { it.clear() }
    }

    companion object {
        private val KEY_ONBOARDED = booleanPreferencesKey("onboarding_complete")
        private val KEY_CALL_LOG_IMPORT_DAYS = intPreferencesKey("call_log_import_days")
        private val KEY_LAST_CALL_LOG_SYNC_AT = longPreferencesKey("last_call_log_sync_at_ms")

        private val KEY_LAST_DUE_COUNT_RECOMPUTE_AT =
            longPreferencesKey("last_due_count_recompute_at")
        private val KEY_LAST_CONTACTS_INGESTED_AT = longPreferencesKey("last_contacts_ingested_at")
        private val KEY_COMMONLY_CALLED_TOP_PCT = intPreferencesKey("commonly_called_top_pct")
        private val KEY_RARELY_CALLED_BOTTOM_PCT = intPreferencesKey("rarely_called_bottom_pct")
        private val KEY_RECENTLY_ADDED_DAYS = intPreferencesKey("recently_added_days")
        private val KEY_LONG_GAP_DAYS = intPreferencesKey("long_gap_days")

        // THEMING 2026-06-22 — user-selectable appearance.
        private val KEY_COLOR_THEME = stringPreferencesKey("color_theme")
        private val KEY_DARK_MODE = stringPreferencesKey("dark_mode")
        private val KEY_ACCENT_HUE = intPreferencesKey("accent_hue")

        // F-2 fix (2026-04-30 hot-fix-260430-hs4) — per-permission "asked
        // at least once" flags. See [hasAskedContacts] / [setHasAsked].
        private val KEY_HAS_ASKED_CONTACTS = booleanPreferencesKey("has_asked_contacts")
        private val KEY_HAS_ASKED_CALL_LOG = booleanPreferencesKey("has_asked_call_log")
        private val KEY_HAS_ASKED_NOTIFICATIONS = booleanPreferencesKey("has_asked_notifications")

        // F-3 fix (2026-04-30 hot-fix-260430-hs4) — last completed onboarding
        // step name for crash-resume hydration. See [lastOnboardingStep] /
        // [setLastOnboardingStep].
        private val KEY_LAST_ONBOARDING_STEP = stringPreferencesKey("last_onboarding_step")
        private val KEY_ONBOARDING_LIST_ID = longPreferencesKey("onboarding_list_id")

        // NOTIF-15: per-list record of who the last nudge named.
        private fun nudgeLastNamedKey(listId: Long) = longPreferencesKey("nudge_last_named_$listId")

        // WIDGET-16: the list keys share a prefix, so import can find every
        // widget's list (widgetSources, clearAllWidgetSources) without the ids.
        private const val WIDGET_LIST_PREFIX = "widget_list_"
        private fun widgetListKey(appWidgetId: Int) = longPreferencesKey("$WIDGET_LIST_PREFIX$appWidgetId")
        private fun widgetNamesHiddenKey(appWidgetId: Int) = booleanPreferencesKey("widget_names_hidden_$appWidgetId")

        // NOTE-05: calls dismissed from Home's stack, "{id}:{dismissedAtMs}".
        private val KEY_POST_CALL_DISMISSED = stringSetPreferencesKey("post_call_dismissed")
    }
}

/**
 * Aggregate snapshot of the four picker thresholds (PICK-07).
 *
 * Surfaced as `AppPrefs.pickerThresholds: Flow<PickerThresholds>` so a
 * `ContactPickerViewModel.combine()` can fan every filter chip from a
 * single source. `DEFAULT` mirrors the per-flow defaults (20 / 50 / 30 / 90)
 * for use as `initialValue` in `stateIn`.
 */
data class PickerThresholds(
    val commonlyTopPct: Int,
    val rarelyBottomPct: Int,
    val recentlyAddedDays: Int,
    val longGapDays: Int
) {
    /** Each value inside its setter's window, as [AppPrefs.setPickerThresholds] stores it. */
    fun clamped() = PickerThresholds(
        commonlyTopPct.coerceIn(5, 50),
        rarelyBottomPct.coerceIn(10, 90),
        recentlyAddedDays.coerceIn(1, 3650),
        longGapDays.coerceIn(1, 3650)
    )

    companion object {
        val DEFAULT = PickerThresholds(20, 50, 30, 90)
    }
}

/**
 * WIDGET-12: where a widget suggests people from. [EveryList] is the
 * cross-list head of every active list, as the widgets have always worked;
 * [OneList] is that one list's queue (WIDGET-13).
 */
sealed interface WidgetSource {
    data object EveryList : WidgetSource
    data class OneList(val listId: Long) : WidgetSource
}

/** One placed widget's settings (WIDGET-12, WIDGET-15), read by [AppPrefs.widgetSettings]. */
data class WidgetSettings(val source: WidgetSource, val namesHidden: Boolean) {
    companion object {
        val DEFAULT = WidgetSettings(WidgetSource.EveryList, namesHidden = false)
    }
}
