import Observation
import OrbitCore
import SwiftUI
import UIKit

/// The app's one state holder, read by every screen. Screens send intents
/// here and read back published values; none of them writes the repository
/// directly (rules.md Code 7: one owner per value).
@MainActor
@Observable
final class AppModel {
    /// Bumped after every change so views that read through the repository
    /// re-render.
    private(set) var revision = 0
    /// A short message for the bottom of the screen: a result or a failure.
    var notice: String?
    /// The privacy curtain (PRIV-03): Orbit isn't in front (the app
    /// switcher, a call, the home screen), so names read "Contact" and list
    /// names "List" everywhere, and photos are withheld. iOS takes the app
    /// switcher's picture as the app goes inactive, so it shows the curtain.
    private(set) var curtain = false
    /// Notices that carry a name, by their words, with the same words for
    /// the curtain. A notice without a name needs none.
    private var noticeMasks: [String: String] = [:]
    /// The question "Did you reach Kai?" while it is open.
    var confirmingCall: PendingCall?
    var suggestedAnswer: CallAnswer?
    var contactsAccess: ContactsReader.Access
    /// Set when the saved data could not be read at all. The app says so
    /// instead of starting empty and overwriting it (rules.md Code 3).
    private(set) var loadFailure: String?

    private var repository: OrbitRepository?
    private let contacts = ContactsReader()
    private let callObserver = CallObserver()
    private let policy: CallLoggingPolicy = ConfirmOnReturnPolicy()
    private var refreshingContacts = false
    private let nudges = NudgeScheduler()
    private var replanning: Task<Void, Never>?
    private let widget = WidgetPublisher()
    /// Address-book photos for avatars (WIDGET-11).
    let photos = ContactPhotos()
    /// The navigation stack's screens past Home. One owner (Code 7): views
    /// push through NavigationLink values, a tapped nudge replaces it.
    var path: [Route] = []
    /// Whether iOS lets Orbit nudge, for List settings to say so.
    private(set) var nudgePermission: NudgeScheduler.Permission = .notAsked
    /// Someone the person tapped Call for while an earlier call still waited.
    private var queuedCall: Contact?

    init(persistence: OrbitPersistence? = nil) {
        contactsAccess = contacts.access
        do {
            repository = try OrbitRepository(persistence: persistence ?? FilePersistence.standard())
        } catch {
            loadFailure = "Orbit couldn't open your saved lists. Nothing was changed."
        }
        // A call can end while Orbit is already in front (the person came
        // back mid-call and the policy said wait). Ask then, not only on the
        // next return.
        callObserver.onEnded = { [weak self] in
            MainActor.assumeIsolated { self?.checkPendingCall() }
        }
    }

    // MARK: The curtain (PRIV-03)

    func setCurtain(_ on: Bool) { curtain = on }

    /// A person's name as it may show now.
    func name(_ contact: Contact?, or fallback: String = "Someone") -> String {
        guard let contact else { return fallback }
        return curtain ? Names.contact : contact.displayName
    }

    /// A list's name as it may show now: list names are the user's own
    /// words and say who someone is to them, so they are masked too.
    func name(_ list: OrbitList?, or fallback: String = "") -> String {
        guard let list else { return fallback }
        return curtain ? Names.list : list.name
    }

    /// A search box's words as they may show now: what was typed is masked
    /// like any other name (PRIV-03), and kept; nothing is typed while
    /// Orbit isn't in front.
    func masked(_ typed: Binding<String>) -> Binding<String> {
        Binding(
            get: { self.curtain && !typed.wrappedValue.isEmpty ? Names.contact : typed.wrappedValue },
            set: { if !self.curtain { typed.wrappedValue = $0 } }
        )
    }

    /// The notice's words as they may show now.
    var shownNotice: String? {
        guard let notice else { return nil }
        return curtain ? (noticeMasks[notice] ?? notice) : notice
    }

    /// Names for building a notice: once as they are, once masked.
    struct Names {
        static let contact = "Contact"
        static let list = "List"
        let masked: Bool
        func callAsFunction(_ contact: Contact?, or fallback: String) -> String {
            contact.map { masked ? Self.contact : $0.displayName } ?? fallback
        }
        func callAsFunction(_ list: OrbitList?, or fallback: String) -> String {
            list.map { masked ? Self.list : $0.name } ?? fallback
        }
    }

    /// Words with a name in them, remembered with their curtained twin so a
    /// notice showing as Orbit leaves the front is masked too.
    private func named(_ build: (Names) -> String) -> String {
        let text = build(Names(masked: false))
        if noticeMasks.count > 16 { noticeMasks = [:] }
        noticeMasks[text] = build(Names(masked: true))
        return text
    }

    // MARK: Reading

    var lists: [OrbitList] { _ = revision; return repository?.lists ?? [] }
    var hasContacts: Bool { _ = revision; return !(repository?.data.contacts.isEmpty ?? true) }
    var addableContacts: [Contact] { _ = revision; return repository?.addableContacts ?? [] }

    func sequence(listId: Int64, at now: Date) -> [SequencedContact] {
        _ = revision
        return repository?.sequence(listId: listId, at: now) ?? []
    }

    /// The list's week row (HOME-15): the seven days ending today, with the
    /// calls of the people on the list.
    func week(listId: Int64, today: Date) -> [RhythmDay] {
        Rhythm.week(calls: listCalls(listId: listId), today: today)
    }

    /// Every call with someone on the list, for its strip and its Week screen.
    func listCalls(listId: Int64) -> [CallEvent] {
        _ = revision
        guard let repository else { return [] }
        let members = Set(repository.memberships(listId: listId).map(\.contactId))
        return repository.data.callEvents.filter { members.contains($0.contactId) }
    }

    func lastSpokeAt(contactId: Int64) -> Date? { _ = revision; return repository?.lastSpokeAt(contactId: contactId) }
    var allCalls: [CallEvent] { _ = revision; return repository?.allCalls ?? [] }
    var archivedLists: [OrbitList] { _ = revision; return repository?.archivedLists ?? [] }
    func calls(contactId: Int64) -> [CallEvent] { _ = revision; return repository?.calls(contactId: contactId) ?? [] }
    func lists(containing contactId: Int64) -> [OrbitList] { _ = revision; return repository?.lists(containing: contactId) ?? [] }
    /// The params a list runs on, for its "How often" (LIST-30).
    func everyHours(listId: Int64) -> Int? {
        _ = revision
        return repository?.everyHours(listId: listId)
    }
    func memberCount(listId: Int64) -> Int { _ = revision; return repository?.memberCount(listId: listId) ?? 0 }
    func contact(_ id: Int64) -> Contact? { _ = revision; return repository?.contact(id) }
    func list(_ id: Int64) -> OrbitList? { _ = revision; return repository?.list(id) }
    func isMember(contactId: Int64, listId: Int64) -> Bool {
        _ = revision
        return repository?.memberships(listId: listId).contains { $0.contactId == contactId } ?? false
    }

    // MARK: Contacts

    func readContacts() async {
        do {
            if contactsAccess == .notDetermined {
                _ = try await contacts.requestAccess()
                contactsAccess = contacts.access
            }
            guard contactsAccess == .granted else { return }
            let people = try contacts.readAll()
            try perform { try $0.importContacts(people) }
        } catch {
            notice = "Couldn't read your contacts. Try again."
        }
    }

    // MARK: Lists

    @discardableResult
    func createList(name: String, template: RuleKind, contactIds: [Int64]) -> OrbitList? {
        do {
            var created: OrbitList?
            try perform { repo in
                created = try repo.createList(name: name, template: template, contactIds: contactIds)
            }
            askForNudgesIfNeeded()
            return created
        } catch OrbitError.emptyListName {
            notice = "Give the list a name."
        } catch {
            notice = "Couldn't save that list. Try again."
        }
        return nil
    }

    @discardableResult
    func add(contactIds: [Int64], to listId: Int64) -> Bool {
        attempt("Couldn't add them. Try again.") { try $0.add(contactIds: contactIds, toList: listId) }
    }

    /// LIST-26. Returns whether it saved, so the field can stay open on failure.
    @discardableResult
    func rename(listId: Int64, to name: String) -> Bool {
        if name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty { return true }
        return attempt("Couldn't save your change. Try again.") { try $0.renameList(listId, to: name) }
    }

    func setHowOften(listId: Int64, hours: Int) {
        attempt("Couldn't save your change. Try again.") { try $0.setHowOften(listId: listId, hours: hours) }
    }

    @discardableResult
    func archive(listId: Int64) -> Bool {
        let list = repository?.list(listId)
        guard attempt("Couldn't archive that list. Try again.", { try $0.setArchived(listId, true) }) else { return false }
        notice = named { "\($0(list, or: "The list")) archived." }
        return true
    }

    func restore(listId: Int64) {
        let list = repository?.list(listId)
        if attempt("Couldn't restore that list. Try again.", { try $0.setArchived(listId, false) }) {
            notice = named { "\($0(list, or: "The list")) restored." }
        }
    }

    func remove(contactId: Int64, from listId: Int64) {
        let who = repository?.contact(contactId)
        let list = repository?.list(listId)
        if attempt("Couldn't remove them. Try again.", { try $0.remove(contactId: contactId, fromList: listId) }) {
            notice = named { "\($0(who, or: "They")) is off \($0(list, or: "the list"))." }
        }
    }

    // MARK: The card (CARD-02)

    func later(_ person: SequencedContact) {
        let who = person.contact
        var done: OrbitRepository.Move?
        if attempt(named { "Couldn't move \($0(who, or: "them")) to later. Try again." }, { done = try $0.later(contactId: person.contact.id, listId: person.membership.listId) }), let done {
            offerUndo(named { "\($0(who, or: "They")) moved to later." }, done)
        }
    }

    func sooner(_ person: SequencedContact) {
        let who = person.contact
        var done: OrbitRepository.Move?
        if attempt(named { "Couldn't move \($0(who, or: "them")) sooner. Try again." }, { done = try $0.sooner(contactId: person.contact.id, listId: person.membership.listId) }), let done {
            offerUndo(named { "\($0(who, or: "They")) moved sooner." }, done)
        }
    }

    // MARK: Undo (CARD-02)

    /// The newest move's Undo. It belongs to the notice that offered it, so
    /// a newer notice (or a newer move) takes it away, and only the newest
    /// move can be undone.
    private(set) var undoOffer: UndoOffer?

    struct UndoOffer: Equatable {
        let id = UUID()
        let notice: String
        let move: OrbitRepository.Move
    }

    /// The Undo for the notice showing now, if it has one.
    var currentUndo: UndoOffer? {
        guard let undoOffer, undoOffer.notice == notice else { return nil }
        return undoOffer
    }

    private func offerUndo(_ text: String, _ move: OrbitRepository.Move) {
        notice = text
        undoOffer = UndoOffer(notice: text, move: move)
    }

    func undo(_ offer: UndoOffer) {
        guard offer == undoOffer, let repository else { return }
        undoOffer = nil
        notice = nil
        do {
            var undone = false
            try perform { _ in undone = try repository.undo(offer.move) }
            if !undone { notice = "Can't undo that now. Something changed since." }
        } catch {
            notice = "Couldn't undo that. Try again."
            undoOffer = UndoOffer(notice: notice!, move: offer.move)
        }
    }

    // MARK: Calls (CALL-08 to CALL-12)

    /// Remembers who is being called, then hands the number to the Phone app.
    func call(_ contact: Contact) {
        // Only one call waits at a time (CALL-10). If one is still waiting,
        // ask about it first, then dial this one.
        if let waiting = repository?.data.pendingCall {
            queuedCall = contact
            confirmingCall = waiting
            suggestedAnswer = nil
            return
        }
        dial(contact)
    }

    private func dial(_ contact: Contact) {
        // iOS won't dial * or # from a link, and dropping them would dial a
        // different number (a *67 prefix joined onto it), so say so instead.
        if contact.phoneNumber.contains(where: { $0 == "*" || $0 == "#" }) {
            notice = "iPhone can't dial * or # from Orbit. Call from the Phone app, then use Log a connection."
            return
        }
        // Keep the pause (",") and wait (";") before an extension, so the
        // extension is dialed after the number rather than joined onto it.
        let dialable = contact.phoneNumber.filter { $0.isNumber || "+,;".contains($0) }
        guard !dialable.isEmpty, let url = URL(string: "tel:\(dialable)") else {
            notice = "That number can't be called from here."
            return
        }
        callObserver.reset()
        guard attempt("Couldn't start the call. Try again.", { try $0.startCall(contactId: contact.id) }) else { return }
        UIApplication.shared.open(url) { [weak self] opened in
            guard !opened else { return }
            Task { @MainActor in
                self?.notice = "This phone can't make calls."
                self?.attempt("") { try $0.discardPendingCall() }
            }
        }
    }

    /// Orbit came back to the front: ask about a pending call, if the policy says to.
    func didBecomeActive() {
        contactsAccess = contacts.access
        // Keep the address book current: people added since, and changed
        // numbers, so Call dials what Contacts says now. Only once the first
        // read has happened; the first one is the person's choice.
        if contactsAccess == .granted, hasContacts, !refreshingContacts {
            refreshingContacts = true
            Task {
                await readContacts()
                refreshingContacts = false
            }
        }
        checkPendingCall()
        // Permission can change in Settings while Orbit is away.
        replanNudges()
        // Time moved on (a pause ended, someone new came due): the widget's
        // lead can change with no write to announce it.
        publishWidget()
    }

    /// Asks about a pending call, logs it or drops it, as the policy says.
    private func checkPendingCall() {
        guard confirmingCall == nil else { return }
        guard let repository, let action = repository.returnAction(observation: callObserver.observation, policy: policy) else { return }
        switch action {
        case .ask(let pending, let suggested):
            confirmingCall = pending
            suggestedAnswer = suggested
        case .log(let draft):
            attempt("Couldn't log that call. Try again.") { try $0.log(draft, clearingPending: true) }
        case .discard:
            attempt("") { try $0.discardPendingCall() }
        case .wait:
            break
        }
    }

    /// The answer to "Did you reach them?".
    func answer(_ answer: CallAnswer) {
        guard let pending = confirmingCall else { return }
        confirmingCall = nil
        let who = repository?.contact(pending.contactId)
        do {
            var event: CallEvent?
            try perform { event = try $0.resolvePendingCall(answer: answer, observation: callObserver.observation, policy: policy) }
            notice = event?.source == .attempt ? "Attempt logged." : named { "Called \($0(who, or: "them"))." }
        } catch {
            notice = "Couldn't log that call. Try again."
            queuedCall = nil
            return
        }
        if let next = queuedCall {
            queuedCall = nil
            dial(next)
        }
    }

    /// "Not now": keep the call pending; the next return asks again, until
    /// the policy drops it.
    func postponeAnswer() {
        confirmingCall = nil
        // Calling someone new: only one call can wait, so the old one is
        // dropped unlogged and the new call goes ahead (CALL-10).
        if let next = queuedCall {
            queuedCall = nil
            guard attempt("Couldn't start the call. Try again.", { try $0.discardPendingCall() }) else { return }
            dial(next)
        }
    }

    /// A call made outside Orbit (CALL-12).
    func logManualCall(_ contact: Contact) {
        if attempt("Couldn't log that. Try again.", { try $0.logManualCall(contactId: contact.id) }) {
            notice = "Logged."
        }
    }

    // MARK: Plumbing

    private func perform(_ change: (OrbitRepository) throws -> Void) throws {
        guard let repository else { throw OrbitError.listMissing }
        try change(repository)
        revision += 1
        replanNudges()
        publishWidget()
    }

    // MARK: The widget (WIDGET-05, WIDGET-06)

    /// Writes what the widget shows now. A failed write says so (Code 3).
    func publishWidget() {
        guard let repository else { return }
        do {
            // Laters tapped on the widget first, so the deck and the next
            // timeline both reflect them.
            try widget.takeLaters { requests in
                if try repository.applyWidgetLaters(requests) > 0 { revision += 1 }
            }
            let timeline = repository.widgetTimeline()
            if try widget.publish(timeline) {
                try widget.publishPhotos(widgetPhotos(timeline.contactIds))
            }
        } catch {
            notice = "Couldn't update the widget. Try again."
        }
    }

    /// The address-book photos of the widget's people, by contact id
    /// (WIDGET-11). Without contacts access there are none, and the widget
    /// draws monograms.
    private func widgetPhotos(_ contactIds: Set<Int64>) throws -> [Int64: Data] {
        guard let repository else { return [:] }
        var ids: [String: Int64] = [:]
        for id in contactIds {
            if let identifier = repository.contact(id)?.phoneContactIdentifier { ids[identifier] = id }
        }
        return Dictionary(uniqueKeysWithValues: try contacts.thumbnails(for: Array(ids.keys)).compactMap { identifier, data in
            ids[identifier].map { ($0, data) }
        })
    }

    /// A tap on the widget (WIDGET-08). orbit://list/{id} opens that list's
    /// cards; orbit://call/{contactId}?list={id} opens them and starts the
    /// call through Orbit, so it is remembered and asked about on return like
    /// any other (CALL-08), which a bare tel: link from the widget would skip.
    func open(_ url: URL) {
        guard url.scheme == "orbit", let host = url.host else { return }
        let id = Int64(url.lastPathComponent)
        switch host {
        case "list":
            if let id { openList(id) }
        case "call":
            let listId = URLComponents(url: url, resolvingAgainstBaseURL: false)?
                .queryItems?.first { $0.name == "list" }?.value.flatMap { Int64($0) }
            if let listId { openList(listId) }
            if let id, let contact = repository?.contact(id) { call(contact) }
        default:
            break
        }
    }

    // MARK: Nudges (NOTIF-10 to NOTIF-13)

    /// Hands iOS the nudges the lists ask for now. A failure says so (Code 3).
    ///
    /// Replacements run one at a time, each after the one before, and each
    /// reads the plan when it starts, not when it was asked for. A replace
    /// suspends between removing and adding, so two running at once could
    /// interleave and leave a paused list's nudges, or old and new times,
    /// waiting with iOS. In a chain the last one applies the latest plan.
    func replanNudges() {
        guard repository != nil else { return }
        let previous = replanning
        replanning = Task {
            await previous?.value
            guard let requests = repository?.nudgeRequests else { return }
            nudgePermission = await nudges.permission()
            do {
                try await nudges.replace(with: requests)
            } catch {
                notice = "Couldn't set up your nudges. Try again."
            }
        }
    }

    /// Asks iOS for permission the first time a list could nudge, as Android
    /// asks before its first schedule (NOTIF-01).
    func askForNudgesIfNeeded() {
        Task {
            if await nudges.permission() == .notAsked { await nudges.requestPermission() }
            replanNudges()
        }
    }

    func setSendsNudges(listId: Int64, _ on: Bool) {
        if attempt("Couldn't save your change. Try again.", { try $0.setSendsNudges(listId, on) }), on {
            askForNudgesIfNeeded()
        }
    }

    func setNudgeSchedule(listId: Int64, _ schedule: NudgeSchedule) {
        attempt("Couldn't save your change. Try again.") { try $0.setNudgeSchedule(listId, schedule) }
    }

    /// A tapped nudge opens its list's cards.
    func openList(_ listId: Int64) {
        guard repository?.list(listId) != nil else { return }
        path = [.list(listId)]
    }

    /// Runs a change; on failure shows `failure` (when it isn't empty) and returns false.
    @discardableResult
    private func attempt(_ failure: String, _ change: (OrbitRepository) throws -> Void) -> Bool {
        do {
            try perform(change)
            return true
        } catch {
            if !failure.isEmpty { notice = failure }
            return false
        }
    }
}
