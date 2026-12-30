import Foundation

/// Turns a phone number into a stable string for matching one person across
/// imports. Android uses libphonenumber's E.164; iOS has no equivalent built
/// in, so this keeps the digits (and a leading `+`) and adds the country code
/// for the one region it knows, North America, so "(555) 010-2030",
/// "555-010-2030" and "+1 555 010 2030" match. Elsewhere a number written with
/// and without its country code will not match yet; that is a known gap.
public struct PhoneNormalizer: Sendable {
    public let region: String

    public init(region: String = Locale.current.region?.identifier ?? "US") {
        self.region = region
    }

    public func normalize(_ raw: String) -> String {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.isEmpty { return "" }
        let digits = trimmed.filter(\.isNumber)
        if trimmed.hasPrefix("+") { return "+" + digits }
        if region == "US" || region == "CA" {
            if digits.count == 10 { return "+1" + digits }
            if digits.count == 11, digits.hasPrefix("1") { return "+" + digits }
        }
        return digits
    }
}
