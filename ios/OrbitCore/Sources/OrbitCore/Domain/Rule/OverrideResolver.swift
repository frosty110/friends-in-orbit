import Foundation

/// The params for one contact on one list (DOM-04, LIST-04), mirroring
/// Android's `domain/rule/OverrideResolver.kt`. Per-contact override beats the
/// per-list override, which beats the list template's defaults. Works on the
/// stored JSON strings so it needs no storage layer.
public func resolveParams(
    contactOverrideJSON: String?,
    listOverrideJSON: String?,
    templateJSON: String
) throws -> RuleParams {
    if let contactOverride = contactOverrideJSON {
        return try RuleParams.decode(json: contactOverride)
    }
    if let listOverride = listOverrideJSON {
        return try RuleParams.decode(json: listOverride)
    }
    return try RuleParams.decode(json: templateJSON)
}
