import CallKit
import OrbitCore

/// Watches CallKit for the call Orbit just handed to the Phone app (CALL-09).
/// It sees that a call started, connected and ended, never who it was with,
/// and iOS suspends Orbit soon after the Phone app takes over, so what it saw
/// is a hint for "Did you reach them?", never a log on its own.
final class CallObserver: NSObject, CXCallObserverDelegate {
    private let observer = CXCallObserver()
    private var trackedCall: UUID?
    private var connectedAt: Date?
    private(set) var observation: CallObservation?
    /// Called on the main queue when the tracked call ends.
    var onEnded: (() -> Void)?

    override init() {
        super.init()
        observer.setDelegate(self, queue: .main)
    }

    /// Forget the last call; called right before Orbit starts a new one.
    func reset() {
        trackedCall = nil
        connectedAt = nil
        observation = nil
    }

    func callObserver(_ callObserver: CXCallObserver, callChanged call: CXCall) {
        // Only an outgoing call that began after reset() is ours.
        guard call.isOutgoing else { return }
        if trackedCall == nil { trackedCall = call.uuid }
        guard call.uuid == trackedCall else { return }

        if call.hasEnded {
            let seconds = connectedAt.map { Int(Date().timeIntervalSince($0).rounded()) } ?? 0
            observation = .ended(connected: connectedAt != nil, connectedSeconds: seconds)
            onEnded?()
        } else {
            if call.hasConnected, connectedAt == nil { connectedAt = Date() }
            observation = .inProgress
        }
    }
}
