# Optimization audit, 2026-12-08

**Scope:** the whole app on `main` at `f23c0fa` (PR #19 merged), read alongside the
[flow prototype](../../vision/flows/flows.md) (28 screens, 13 journeys) and its
[findings](../../vision/flows/findings.md) and
[owner review](../../vision/flows/owner-review-2026-10-07.md). Open PRs #20, #21 and
#22 were not changed; where one of them matters, it is named.

**What this is:** a ranked list of places to make Orbit faster, cheaper to run,
easier to change, and smoother to use. It changes no app code. Each item says where
the mechanism is, how sure I am, and roughly what a fix costs.

**Not verified: no Android SDK in this environment.** Nothing here was built, run,
profiled or measured. Every item is read from the source. The label on each one says
which kind of claim it is:

- **Confirmed in code:** the mechanism is fully visible in the source.
- **Reasoned:** follows from how Room, coroutines or Android behave, but nobody has
  watched it happen. Sizes ("about 19 queries") are counted from the code, not measured.

Paths are relative to `android/app/src/main/java/app/orbit/`.

---

## How to read the ranking

**Impact:** H changes what most users feel every day, or removes a cost that grows
with use; M is real but narrower; L is tidy-up.
**Effort:** S is under a day, M a few days, L a week or more or needs a product decision first.

| Bucket | Meaning |
|---|---|
| Do first | High impact, small or medium effort |
| Plan | High impact, large effort, or needs the owner's call |
| Fill in | Medium or low impact, small effort |
| Later | Low impact, not small |

## Summary

| ID | Area | Finding | Impact | Effort | Bucket | Confidence |
|---|---|---|---|---|---|---|
| P1 | Performance | Feeds run the same Room queries several times per list, and none of it is shared | H | M | Do first | Confirmed |
| P2 | Performance | Card and Browse keep a live, eager query set for every list ever opened, deleted lists too | M | S | Do first | Confirmed |
| P3 | Performance | Home reads every call ever made to a list's people to draw 7 days | M | S | Do first | Confirmed |
| P4 | Performance | Every background wake (hourly widget sweep, workers) pays the full foreground startup | M | S | Do first | Confirmed (cost reasoned) |
| P5 | Performance | The baseline profile is an 18-line hand-written starter; the generator exists but has never fed it | M | S | Do first | Confirmed |
| P6 | Correctness | Combining 4 independent Room flows can emit a half-updated snapshot after one write | M | M | Plan (with P1) | Reasoned |
| P7 | Performance | Search runs one membership query per list and re-sorts every contact on each keystroke, on the main thread | M | S | Fill in | Confirmed |
| P8 | Performance | A redundant index on `list_memberships.contactId` | L | S | Fill in | Confirmed |
| P9 | Performance | "Up now" only changes when something writes, or on the 5-minute foreground refresh | L | S | Fill in | Reasoned |
| Q1 | Code quality | Two comments say "Room shares this query"; it does not | M | S | Do first | Confirmed |
| Q2 | Architecture | Home's enrichment is the N-flow `combine` that ADR 0006 Rule 2 forbids; the ADR's grep gate misses it | M | S | Do first | Confirmed |
| Q3 | Code quality | Seven files over 1,200 lines carry most of the UI | M | M | Later (opportunistic) | Confirmed |
| Q4 | Code quality | `GlobalSearchViewModel` lives inside `GlobalSearchScreen.kt` | L | S | Fill in | Confirmed |
| Q5 | Testing | Per-layer coverage targets are reported but only the `domain` floor fails CI | L | S | Fill in | Confirmed |
| Q6 | Toolchain | AGP 8.7.2 and Compose BOM 2025.03.00 are over a year and a half old | M | M | Plan | Confirmed (versions) |
| U1 | UX flow | First run is seven screens before Home, with a blocking sync in the middle (F1) | H | M | Do first | Confirmed |
| U2 | UX flow | A nudge offers only Call; there is no way to say "not today" from the shade (F9) | H | M | Plan (owner's call) | Confirmed |
| U3 | Product | Life right now (Quiet / Leaning in) is still a stub, and nothing else lets the app ease off in a hard week | H | L | Plan | Confirmed |
| U4 | UX flow | Four product questions are still open and each blocks a small win | M | S each | Plan (owner's call) | Confirmed |
| U5 | UX flow | Contact detail names your lists but none of them opens | L | S | Fill in | Confirmed |
| G1 | Prototype | Widget settings (PR #19) is not in the prototype | M | S | Do first | Confirmed |
| G2 | Prototype | The prototype draws only happy paths: no slow load, no failed write, no curtain on newer screens | M | M | Plan | Confirmed |
| G3 | Prototype | The published prototype has no review notes saved; nobody has walked it since the last passes | M | S | Do first | Confirmed |
| G4 | Prototype | Home's strip in the prototype goes stale the moment PR #21 lands | M | S | Fill in (after #21) | Confirmed |

**Suggested order:** P1 with P2, P6 and Q2 as one piece of work (they share the fix);
then P3, P4, Q1 and P5 as quick, separate PRs; then U1. G1 and G3 can run alongside
any of it.

---

## Performance

### P1. Feeds run the same Room queries several times per list, and none of it is shared

**Where:** `data/feed/HomeFeed.kt` (`enrichOne`), `data/feed/CardFeed.kt` (`forList`),
`data/feed/BrowseFeed.kt` (`forList`), `domain/usecase/SurfaceNextUseCase.kt`,
`domain/usecase/SurfaceQueueUseCase.kt`.

**Mechanism.** Every repository `observe…` call returns a fresh Room `Flow`; the
repositories pass the DAO flow straight through and nothing in `data/` uses `shareIn`.
Each collection is its own query and its own invalidation observer. Counting what one
list costs:

- `SurfaceNextUseCase(listId)` combines 4 flows: memberships, member contacts, the list
  row, latest call per member.
- `SurfaceQueueUseCase(listId)` combines the same 4 again.
- **Home** (`enrichOne`, per active list): SurfaceNext (4) + every call for the list's
  people + member contacts again = **6 live queries per list**, for every active list,
  for the life of the process.
- **Card** (`CardFeed.forList`): `source = surfaceNext(id)` is collected three times,
  once directly in the final `combine` and once inside each of the `notes` and `calls`
  `flatMapLatest`s, so its 4 queries run 3 times; plus SurfaceQueue (4), the list row,
  and the person's notes and calls = **about 19 live queries per list opened**.
- **Browse** (`BrowseFeed.forList`): memberships, *every contact in the app*
  (`contactRepo.observeAll()`), every call for the list's people, SurfaceQueue (4) =
  **7 per list opened**, one of them a full table read.

Any write to `contacts`, `call_events`, `list_memberships` or `lists` (a call-log sync,
a Later, an import) re-runs every one of these that touches the table. With 6 lists,
3 of them opened this session, that is 36 + 57 + 21, roughly 110 queries for one
write, each through SQLCipher.

**Fix.** One shared, list-scoped source: a `ListSnapshotSource.forList(listId)` that
runs one `@Transaction` relation query (memberships with their contact and latest call)
and `shareIn`s it, so SurfaceNext, SurfaceQueue, Home, Card and Browse all read the same
emission. SurfaceNext becomes `queue.firstOrNull()` over the same snapshot instead of a
second pipeline. In `CardFeed`, share `source` once (`shareIn` or `stateIn`) before the
three uses. This also fixes P6 and Q2.

**Impact H, effort M.** Cost grows with lists and history, which is exactly the shape
ADR 0006 was written to prevent. The magnitude is reasoned: profile one sync on a
6-list, 300-contact database before and after (the `benchmark` module can host it).

### P2. Card and Browse keep a live query set for every list ever opened

**Where:** `CardFeed.perListCache`, `BrowseFeed.perListCache`.

**Mechanism.** Each entry is `stateIn(scope, SharingStarted.Eagerly, …)` on the app
scope and is removed only in `catch`, on error. Open five lists once and five full query
sets (P1's 19 + 7 each) stay live until the process dies. A deleted list keeps its entry
too, re-querying for a list that no longer exists.

**Fix.** Evict on delete (the use case that hard-deletes a list can call the feeds),
and bound the cache: either an LRU of the last two or three lists, or
`SharingStarted.WhileSubscribed(stopTimeoutMillis = a few minutes)` with the last value
kept as the cache. ADR 0006 Rule 1 allows Eagerly because "singleton lifecycle = process
lifecycle" over "a small dataset"; a per-list map that only grows is neither, so this
needs a one-paragraph amendment to the ADR. **Impact M, effort S.**

### P3. Home reads every call ever made to a list's people to draw 7 days

**Where:** `CallEventDao.observeForListContacts` (no time bound), reached through
`CallEventRepository.observeRecentForListContacts` from `HomeFeed.enrichOne` and
`BrowseFeed.forList`.

**Mechanism.** The repository method is called "recent" but the query has no `WHERE
occurredAt >= …` and no `LIMIT`. Home uses the result for the last 7 days and for the
next-up person's latest connection. A list that has been in use for two years loads two
years of calls, per list, on every write (P1).

**Fix.** Add a `since` parameter and pass `today minus 6 days` for the rhythm. Next up's
"Spoke 3 weeks ago" needs the newest connection of any age, and
`observeLatestPerContactInList` is not a substitute: it returns the newest event,
attempts included. So add a small query for the newest connection (not an attempt) of
the next-up person, or of each member, before bounding the rhythm read; bounding alone
would blank that line for anyone last reached more than a week ago. The Week screen
legitimately needs the full history to page back, so give it its own query, ideally
paged by week. **Impact M (grows with time), effort S.**

### P4. Every background wake pays the full foreground startup

**Where:** `OrbitApp.onCreate`, `widget/WidgetUpdateScheduler.schedulePeriodic`.

**Mechanism.** `onCreate` runs for every process start, including ones WorkManager makes
for the hourly widget sweep, the nudge worker and the call-log trigger. Each such start:

- opens the encrypted database through `HomeFeed.prime()` (the code's own comment puts
  the key derivation at about 250 ms),
- starts the eager Home enrichment (P1: 6 queries per list),
- starts `SmartListMembershipSync`,
- re-anchors every list's nudge chain (`nudgeScheduler.reAnchorAll()`).

The hourly sweep is enqueued on every start whether or not a widget is placed, and the
worker then finds zero widget ids and does nothing (`WidgetUpdateWorker.doWork`). Neither
widget receiver overrides `onEnabled` or `onDisabled`.

**Fix.** Enqueue the periodic sweep from the receivers' `onEnabled` and cancel it in
`onDisabled`. Moving `homeFeed.prime()` alone is not enough: `OrbitApp` injects
`HomeFeed`, and its `tiles` and `enrichment` start their `SharingStarted.Eagerly`
subscriptions when Hilt constructs it, before `prime()` runs. Inject it as
`dagger.Lazy<HomeFeed>` (or `Provider`) in `OrbitApp` and touch it on the first activity
start (or when `ProcessLifecycleOwner` reaches STARTED), so a background wake never
builds it; the same applies to anything else `onCreate` injects only for the UI. Check whether
`reAnchorAll` needs to run on every start or only on boot, time-zone change and app
update. **Impact M (battery, and less work racing the worker), effort S.** Cost per
wake is reasoned, not measured.

### P5. The baseline profile is a hand-written starter

**Where:** `android/app/src/main/baseline-prof.txt` (18 lines, headed "Starter Baseline
Profile (hand-written, 2026-10-05) … Replace with a generated profile"),
`android/benchmark/…/BaselineProfileGenerator.kt`.

**Mechanism.** The generator and a startup benchmark exist, but the committed profile
was never replaced and CI does not run either. Cold start and first scroll on Home and
the card run partly interpreted.

**Fix.** Run the generator on an emulator once, commit the output, and add a startup
profile for dex layout. Optionally a manual CI job on an emulator runner. **Impact M,
effort S** (needs a machine with an emulator, so not a cloud session).

### P6. A combined snapshot can be half updated (reasoned)

**Where:** the 4-way `combine` in `SurfaceNextUseCase` and `SurfaceQueueUseCase`.

**Mechanism.** One logical write touches several tables: a call lands in `call_events`
and moves `nextDueAt` in `list_memberships`. Room re-runs each affected flow separately
and `combine` emits as each one arrives, so for a moment it can pair the new membership
row with the old latest call, or the reverse. The deck could show a different person for
a frame after a call, or Home's Next up could flicker. Not observed; it follows from how
`combine` and Room invalidation work.

**Fix.** P1's single `@Transaction` relation query reads all of it in one transaction,
so every emission is consistent. **Impact M, effort: part of P1.**

### P7. Search does more work than it needs to, on the main thread

**Where:** `GlobalSearchViewModel` in `ui/screens/browse/GlobalSearchScreen.kt`.

**Mechanism.**
- `activeListNamesByContactId` combines one `observeMembersOfList` per active list, the
  N-flow pattern again. One join query (`contactId, listName` for active lists, ordered by
  `sortOrder`) does it.
- `contactRepo.observeAll()` is collected twice (once in `callAggregatesFlow`, once in
  `dataFlow`), so the full contacts table is read twice per change.
- `search()` sorts every contact by last call on each query change, though the order does
  not depend on the query; it can be sorted once per data change inside `dataFlow`.
- Nothing has `flowOn(Dispatchers.Default)`, so the filter and sort run on
  `viewModelScope`'s main dispatcher (`ContactPickerViewModel` and `CallLogViewModel`
  already use `flowOn`).

**Impact M on large address books, effort S.**

### P8. A redundant index

**Where:** `data/entity/ListMembershipEntity.kt`.

The primary key is `(contactId, listId)`, which already serves lookups by `contactId`.
`Index("contactId")` adds write cost on every membership change and buys nothing. Drop
it in the next schema migration that is happening anyway. **Impact L, effort S.**

### P9. "Up now" only moves when something writes (reasoned)

The surfacing pipelines read `clock.now()` inside `combine`, but nothing ticks them. A
person whose `nextDueAt` passes while the card says "No one's up right now" stays hidden
until a write, or until `HomeFeed.refreshDueCountsIfStale` rewrites `lists.dueCount` on
the next foreground start after 5 minutes (which invalidates the list row and re-runs
everything). A single shared "next boundary" timer (sleep until the soonest
`nextDueAt` among visible members) would make it exact without polling. **Impact L,
effort S.**

---

## Code quality and architecture

### Q1. Two comments say Room shares a query; it does not

- `HomeFeed.enrichOne`: "Room shares the underlying query with SurfaceNextUseCase's own
  member read, so this is not an extra round trip per list."
- `ui/screens/week/WeekViewModel.kt` (class comment): "… the strip already makes
  (`observeRecentForListContacts`), so Room shares it".

Room has no cross-collector deduplication: two collections of the same DAO method are
two queries and two invalidation observers. CLAUDE.md asks readers to treat comments as
load-bearing, so a wrong one steers the next change. Correct them now, or let P1 make
them true. **Impact M, effort S.**

### Q2. Home's enrichment is the pattern ADR 0006 forbids

ADR 0006 Rule 2: "no `combine` of N membership flows". Its verification gate greps for
`combine(.*observeMembersOfList`. `HomeFeed.enrichment` does
`combine(lists.map { enrichOne(it.id) })`, and each `enrichOne` reaches
`observeMembersOfList` through SurfaceNext, so the grep never sees it. Search (P7) has
the same shape in the open. Either make the gate structural (any `combine(` over a
`lists.map {` in `data/feed` or a ViewModel) or record the exception in the ADR. P1
removes the need. **Impact M, effort S.**

### Q3. Seven files over 1,200 lines carry most of the UI

`ContactDetailScreen.kt` 1,589, `HomeScreen.kt` 1,466, `BrowseListScreen.kt` 1,378,
`ContactPickerViewModel.kt` 1,330, `CardViewScreen.kt` 1,323, `ContactPickerScreen.kt`
1,233; then `SettingsScreen.kt`, `BrowseViewModel.kt` and `ContactDetailViewModel.kt`
near 950. `ui/` is 42k of the app's roughly 60k main lines. Large files make reviews slow and
make it easy for an edit to land in the wrong state branch. Split by section
(`contact/sections/` already shows the pattern) when a file is next touched for a
feature, not as a standalone refactor. **Impact M, effort M, opportunistic.**

### Q4. A ViewModel inside a Screen file

`GlobalSearchViewModel` is declared in `GlobalSearchScreen.kt`; every other screen has
its own `…ViewModel.kt`. Move it when P7 is done. **Impact L, effort S.**

### Q5. Only the domain coverage floor fails CI

CI's coverage comment reports a target for every layer (`ui` 55%, `data` 30%, `widget`
60% and so on), but only `domain` is enforced (`scripts/coverage-summary.py
--min-domain 90`). On this PR every layer meets its target (`ui` 81.9%, `data` 42.7%,
`widget` 62.0%), so nothing is wrong today. Enforcing the targets that are already
written down, `widget` and `data` first since they sit closest to theirs, would keep
them from eroding quietly. The feeds in `data/feed` hold the caching logic ADR 0006
depends on, so they are the part of `data` most worth a floor. **Impact L, effort S.**

### Q6. The toolchain is aging

`gradle/libs.versions.toml`: AGP 8.7.2 and Compose BOM 2025.03.00, both from early 2025.
Newer Compose releases bring their own performance work (lazy layout prefetch, fewer
recompositions), and staying current keeps the Play target-SDK deadline from becoming an
emergency. Check current versions before upgrading; I did not look them up. **Impact M,
effort M** (one PR per bump, with the full test run).

---

## UX flow, read against the prototype's journeys

### U1. First run is seven screens before Home (F1)

Welcome, Contacts permission, Call log permission, Reading your call history (it blocks
until done), Preview your first list, Make your first list, Done (with the nudge
question). The prototype's own F1 summary is "Two permissions, a blocking sync, a
suggested list, a required first list".

Ideas, smallest first:
- **Start the sync the moment Call log is granted**, behind the permission screen's exit,
  so "Reading your call history" is usually finished by the time it would show, and can
  be skipped when it is.
- **Ask for both permissions on one screen.** Android can request several runtime
  permissions in one call; one screen saying why Orbit needs each, then one system
  prompt sequence, saves a screen.
- **Fold Preview into Make your first list.** Preview shows a suggested list and its only
  choices are "Make this my first list" or "Start blank", both leading to the same next
  screen. Opening the first-list screen pre-filled with the suggestion, each person
  removable, says the same thing in one screen.

That gets F1 to four or five screens. **Impact H** (first-run drop-off is the most
expensive friction an app has), **effort M.** Confidence: the screen count is confirmed
in the routes and the prototype; the drop-off claim is general, not measured for Orbit.

### U2. A nudge offers only Call (F9)

The list nudge has one action. If now is not a good time, the only choices are to call,
to ignore it, or to open the app and press Later on the card. A **Later** action on the
notification, applying the same move as the card (CARD-02) and replaced by the next
slot, would close the daily loop without opening the app. It is already an open question
in the [notifications spec](../../features/notifications/README.md) and marked not in
scope, so this is the owner's call. **Impact H, effort M.**

### U3. Life right now is still a stub

[`life-right-now`](../../features/life-right-now/README.md) (Quiet / Leaning in, pacing
the whole app to the user's season) is the only feature marked `stub`, and most of its
product questions are already answered. Without it, a hard month means every list keeps
nudging at full cadence, and the user's only tools are pausing people one by one or
turning nudges off per list. Of everything here, it is the change most likely to decide
whether someone keeps the app for a year. **Impact H, effort L.**

### U4. Four open questions each block a small win

From the feature specs' "Open product questions":

1. **Rapid repeat swipes** ([card view](../../features/card-view/README.md)): escalate or
   deprioritize someone you keep moving later? No default is set.
2. **Lock-screen default for nudges** ([notifications](../../features/notifications/README.md),
   NOTIF-13): on phones that show full content on the lock screen, a locked phone shows
   the list name and the person. For a privacy-first app, the owner may want
   `VISIBILITY_SECRET` or a pointer to the system switch from Settings.
3. **Call history filtered by list** ([call history](../../features/call-history/README.md)):
   held for 1.1.
4. **List names on Contact detail open the list** (U5).

Each is small once decided. A 10-minute pass with the owner through these four would
unblock them. **Impact M, effort S each.**

### U5. Contact detail names your lists but none of them opens

"On these lists" is read-only words. Making each name a link to that list (a text link
with its own 48dp target, not a chip, per rules.md Design 9) turns a dead end into a
path back to the card. It needs a navigation callback the screen does not have yet.
**Impact L, effort S.**

---

## Prototype gaps

### G1. Widget settings is not in the prototype

PR #19 (merged 2026-11-11) made placing a widget open its settings. The prototype's S51
says "Widget settings itself is not drawn here", and there is a
[page view](../../features/page-views/widget-settings.md) for it. Add it as a screen
(S55) or as states on S51 so F9 covers it, then republish (the repo copy is the source;
see `ARTIFACTS.md` once PR #20 lands). **Impact M, effort S.**

### G2. The prototype draws only the happy path

Its own "does not yet show" list in [flows.md](../../vision/flows/flows.md) includes any
skeleton while a screen loads, the export password errors, Browse's "Couldn't save your
change", New list's message when Create fails, the privacy curtain on the note page, the
waiting calls and the Week screen, and TalkBack's Move up and Move down. Loading,
failure and privacy states are where real friction hides, and PAGE_VIEWS.md promises
each of them. A "slow database" and a "writes fail" toggle in the prototype's top bar
would let every journey be walked in those conditions. **Impact M, effort M.**

### G3. No one has left notes on the published prototype

Its feedback store is empty (checked 2026-12-08). Every pass since 2026-10-07 has gone
in without a review walk-through. A 20-minute walk of F1, F2, F9 and F11 by the owner,
leaving Change and Question notes, would produce the next round of UX work with the
screen and state already named. **Impact M, effort S.**

### G4. Home's strip goes stale when PR #21 lands

PR #21 replaces the week row with seven day rows (HOME-15). The prototype's S10 and the
F12 journey still draw the old strip. Re-derive S10 in the same week #21 merges and
republish. **Impact M, effort S, after #21.**

---

## What looked healthy

So that the list above is not read as the whole picture:

- Every `LazyColumn` checked uses stable keys and `contentType`.
- `minSdk` 31 puts SQLite's bound-parameter limit at 32,766, so the `IN (:ids)` queries
  are safe for any realistic address book; `RelinkContactUseCase` chunks anyway.
- Call-log sync is incremental (`sinceMs = max(lastSync, windowStart)`), not a full
  re-read.
- The hot-path indices exist (`call_events(contactId, occurredAt)`, `occurredAt`,
  `notes(contactId, createdAt)`), and `lists.dueCount` is denormalized as ADR 0006 asks.
- Release builds minify and shrink resources; `profileinstaller` is wired.
- The 14 bugs in the prototype's findings are fixed and pinned by tests.
