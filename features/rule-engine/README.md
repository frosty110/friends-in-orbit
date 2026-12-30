# rule-engine

**Status:** shipped
**Last reviewed:** 2026-11-10 (Later and Sooner no longer move by the skip penalty; CARD-02 owns how far they go)
**Ground truth:**
- Code: `android/app/src/main/java/app/orbit/domain/rule/` (`RuleEngine.kt`, `KeepInTouchEngine.kt`, `LateNightEngine.kt`, `EnergizeEngine.kt`, `EngineFactory.kt`, `RuleParams.kt`, `RuleContext.kt`, `ContactSnapshot.kt`, `OverrideResolver.kt`, `RuleInterval.kt`)
- Tests: `android/app/src/test/java/app/orbit/domain/rule/` (`KeepInTouchEngineTest`, `LateNightEngineTest`, `EnergizeEngineTest`, `OverrideResolverTest`, `RuleParamsSerializationTest`, `RuleIntervalTest`)
- iOS code: `ios/OrbitCore/Sources/OrbitCore/Domain/Rule/` (a port of the above; the three engines share one body, `cooldownNextDue`, instead of three copies kept in lockstep)
- iOS tests: `ios/OrbitCore/Tests/OrbitCoreTests/` (`KeepInTouchEngineTests`, `LateNightEngineTests`, `EnergizeEngineTests`, `RuleParamsTests`; the JSON tests use Android's stored format, so params read the same on both platforms)

---

## Product

### Why it exists

The rule engine decides who is "due" on each list at any moment. It orders each list's deck on Card view and its queue on Browse, so the person who comes up first (Home's Next up) is the one most worth a call. Home's due counts, which it once fed, were retired by HOME-6, and no screen counts people as due. Without it, the app is a contact list; with it, the app is a quiet friend who knows who you meant to call.

### User story

As a user, I say how often I mean to talk to the people on a list ("every 2 weeks"), and the app handles the rest. I never see the math, or the names of the engines.

### Behavior

**Templates (v1).** Three presets, one engine each: "Keep in touch" (48h–336h cooldown defaults), "Late night" (72h–504h), "Energize" (24h–168h). Defaults are locked.

**Templates only set starting numbers; the UI shows the interval (LIST-30, 2026-10-07).** The three engines are one algorithm with different numbers (`LateNightEngine` and `EnergizeEngine` keep their bodies in lockstep with `KeepInTouchEngine`). So no screen names an engine any more: List settings and Make your first list show one "How often" day wheel (`IntervalDaysPicker`, ADR 0011) for every list, and the Lists row says "Every 3 days" or "Every day" where it said "Late night rhythm" or "Energize rhythm". Two helpers in `RuleInterval.kt` hold the idea so the screens cannot each decide it: `baseIntervalHours` reads any parameters as their base interval (`cooldownMinHours`: 72h Late night, 24h Energize), and `toKeepInTouchEvery(hours)` is what a turn of the wheel makes of them, always Keep in touch through `withIntervalHours`. A Keep in touch list keeps its other numbers; a Late night or Energize list takes Keep in touch's skip penalty and reset percentages (its KDoc lists each one that changes), and List settings gives it the Keep in touch template with the override. Nothing is migrated: a Late night or Energize list nobody changes keeps its engine, and the engines stay. Contact detail's custom schedule is the same single interval on the same wheel (`RuleOverrideSection`, CONTACT-03).

**Tunable parameters per rule** (`RuleParams` subtypes, JSON in `RuleTemplateEntity.paramsJson`).
- Cooldown min / max (how soon can a contact re-surface).
- Escalation factor (how much urgency grows past cooldown).
- Skip penalty: added to the cooldown once per Later (the membership's `skipCount`) when an engine computes a time. It is not how far a Later or Sooner moves someone: that is the list's size, a day or three days (CARD-02 in `features/card-view/README.md`, `domain/usecase/MoveAmount.kt`, since 2026-11-10). Until then Later added this penalty to the person's time and Sooner took off half of it.
- Short-call threshold (default 60s) + short-call reset percent — calls under the threshold don't fully reset cooldown.
- Incoming-call reset percent.

**Interval honesty (`KeepInTouch.withIntervalHours`, 2026-06-09).** The List Configuration "aim for every N" day wheel (a slider until ADR 0011) commits through a single entry point that moves **both** cooldown bounds together (since LIST-30 by way of `toKeepInTouchEvery`, which calls it for every rule type): `cooldownMinHours = interval`, `cooldownMaxHours = interval + 288h` of skip headroom. Committing only the min let the default 336h cap silently turn "aim for every 30 days" into every 14 days; the cap must never force someone to surface more often than the rhythm the user chose.

**Call metadata considered.** Duration, time of day, direction (outgoing vs incoming).

**Incoming calls count as 50% cooldown reset by default** — user-configurable per rule.

**Short calls treated differently** — below threshold, cooldown reset is partial, not full.

**Rule layering.**
- Per-list by default.
- Per-contact override available but UI hidden until contact is on 2+ lists (avoid config clutter for single-list contacts).

**Defer behavior configurable per list:**
- **Escalate** — skipped contacts surface more urgently.
- **Deprioritize** — skipped contacts surface less often.

### Acceptance criteria

- [x] Pure function — given contact state + rule context + clock, returns the next-due `Instant?` deterministically.
- [x] Injectable clock (`app.orbit.domain.clock.Clock`). No `System.currentTimeMillis()` inside the engine.
- [x] JVM-unit-testable without Android runtime.
- [x] Rule config round-trips through JSON losslessly (`RuleParamsSerializationTest`).
- [x] Short-call threshold, skip penalty, and incoming-call weight all respected.
- [x] Ignored contacts short-circuit before cooldown math (engines return `null` — never due).
- [x] The interval (day wheel since ADR 0011) commits via `withIntervalHours` so the cooldown cap never overrides the chosen cadence.

### Not in scope

- Custom rule builder UI beyond preset tuning. PRD §v1 Scope "Out."
- Learning / ML-adjusted cooldowns. Rules are declarative in v1.
- Cross-list rule interactions. Each list evaluates independently against shared call history.

### Open product questions

- ~~"Escalation factor" — multiplier on urgency score, or cooldown reducer?~~ Resolved in implementation: `escalationFactor` lives in `RuleParams`; skip-driven escalation is bounded by `cooldownMaxHours`.
- Incoming call from an unknown number (not tracked) — does rule-engine surface an "add to orbit?" signal, or is that the notifications feature's job? Leaning notifications — rule-engine stays pure.

---

## Technical

### Architecture

Lives in `android/app/src/main/java/app/orbit/domain/rule/`. Pure Kotlin, no Android dependencies. Consumed by use cases (`SurfaceNextUseCase`, `MarkCalledUseCase`, due-count recompute), never directly by UI. `SkipContactUseCase` (Later) and `SurfaceSoonerUseCase` (Sooner) read no rule since 2026-11-10 (CARD-02); Later still bumps `skipCount`, which the engines read.

Contract (`RuleEngine.kt`):
```kotlin
sealed interface RuleEngine {
    fun nextDue(contact: ContactSnapshot, ctx: RuleContext, clock: Clock): Instant?
}
```

Strategy-per-template — three sealed implementations (`KeepInTouchEngine`, `LateNightEngine`, `EnergizeEngine`), each reading its own `RuleParams` subtype. `EngineFactory.engineFor` decodes `RuleTemplateEntity.paramsJson` into the matching engine. `OverrideResolver` layers per-contact `ruleParamsOverrideJson` over the list-level params.

### Data model

**Consumes.** `ContactSnapshot` (id, `isIgnored`, `pausedUntil`), `RuleContext` (last call's timestamp/duration/direction/source, `skipCount`, decoded `RuleParams`, optional active hours, null for every list since LIST-25 folded them into nudge times), `Clock`. Null `lastCallAt` = cold start, surface immediately.

**Produces.** `Instant?` — the moment the contact should next surface; `null` = never due in this context (e.g. ignored contacts short-circuit before cooldown math). Persisted to `ListMembership.nextDueAt`; "due" everywhere in the app means `nextDueAt IS NULL OR nextDueAt <= now`.

### Permissions / integrations

None — pure domain code.

### Known gotchas

- Use the injected `app.orbit.domain.clock.Clock` exclusively (tests inject `TestClock`; prod injects `SystemClock`). No `Instant.now()` / `System.currentTimeMillis()` inside engines — enforced by project convention and a grep acceptance criterion.
- Rule JSON parser must be tolerant — unknown fields ignored (`ignoreUnknownKeys = true`), missing fields defaulted. A rule schema change must not brick existing lists. Removing a `RuleParams` field is a breaking change requiring a migration pass over stored rows.
- `engineFor` dispatches on the decoded `RuleParams` subtype, not `template.kind` — a kind/paramsJson mismatch fails loudly at decode instead of silently running the wrong engine.
- When tuning the KeepInTouch interval, never write `cooldownMinHours` alone — go through `withIntervalHours` so `cooldownMaxHours` moves with it (see Behavior §Interval honesty).

### Not in scope (technical)

- Persisting evaluation results inside the engine. The engine itself is stateless; its output is persisted by *callers* to `ListMembership.nextDueAt` (and the denormalized `ListEntity.dueCount`) at choke points like mark-called, skip, and recompute.
- Caching per-contact state across evaluations. Stateless by design.
- Concurrency primitives. `RuleEngine.nextDue` is a plain pure function; callers handle threading.

### Open technical questions

- ~~Strategy subclasses named after templates, or one generic evaluator parameterized by config?~~ Resolved: one sealed engine per template (`engineFor` dispatcher).
- ~~Where does `CallHistory` precompute live?~~ Resolved: use cases build `RuleContext` from the latest call event per contact (`CallEventRepository.observeLatestPerContactInList`) — the engine stays dependency-free.
