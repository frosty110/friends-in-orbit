import OrbitCore
import SwiftUI

/// A person's avatar in the app: their address-book photo when there is
/// one, else the monogram (WIDGET-11, DESIGN.md's Avatar). Under the
/// privacy curtain the photo is withheld and the letters come from
/// "Contact" (PRIV-03).
struct PersonAvatar: View {
    @Environment(AppModel.self) private var model
    let contact: Contact
    var size: CGFloat = 44

    var body: some View {
        Avatar(name: model.name(contact), size: size, photo: model.curtain ? nil : model.photos.photo(for: contact))
            .task(id: contact.phoneContactIdentifier) { await model.photos.load(for: contact) }
    }
}
