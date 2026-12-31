import Foundation

// LIST-30: one "How often" control for every list, mirroring Android's
// `domain/rule/RuleInterval.kt`. Every list's rhythm reads, and sets, as one
// number: its base interval.

extension RuleParams {
    /// How long after an ordinary call a person on this list comes up again,
    /// in hours: the base every engine starts from.
    public var baseIntervalHours: Int {
        switch self {
        case .keepInTouch(let p): return p.cooldownMinHours
        case .lateNight(let p): return p.cooldownMinHours
        case .energize(let p): return p.cooldownMinHours
        }
    }

    /// The params a list runs once "How often" moves to `hours`. Always Keep
    /// in touch, built through `withIntervalHours` so both cooldown bounds move
    /// together. Keep in touch keeps its other numbers; Late night, Energize and
    /// nil (nothing configured, or a blob that no longer decodes) start from
    /// Keep in touch's defaults.
    public static func keepInTouchEvery(_ hours: Int, from current: RuleParams?) -> RuleParams.KeepInTouch {
        if case .keepInTouch(let p) = current {
            return p.withIntervalHours(hours)
        }
        return RuleParams.KeepInTouch.defaults.withIntervalHours(hours)
    }
}
