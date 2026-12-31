import Foundation

/// Every screen past Home, as one value the NavigationStack pushes.
enum Route: Hashable {
    case list(Int64)
    case browse(Int64)
    case contact(Int64)
    case callHistory
    case lists
    case listSettings(Int64)
    case settings
    case week(Int64)
}
