package app.orbit.ui.components

/**
 * The monogram an avatar shows when there is no photo: the first letter of up
 * to two words of the name, upper-cased ("Kai Nakamura" reads "KN").
 *
 * One function because one avatar is drawn in three places that cannot share a
 * composable (UX rubric decision 5): the in-app [Avatar], the home-screen
 * widgets (Glance) and a nudge's large icon (a bitmap). Each used to derive its
 * own letters; the widget showed one square initial while the app showed two.
 * The colour comes from the same place for all three as well:
 * [app.orbit.ui.theme.OrbitTones.avatarPalette], keyed on the same name.
 */
fun avatarInitials(name: String): String =
    lettersOf(name).ifEmpty {
        // A name that is all punctuation ("?", "-", "...") still draws its
        // first character rather than a blank disc.
        name.trim().let { if (it.isEmpty()) "" else it.substring(0, Character.charCount(it.codePointAt(0))) }
    }

private fun lettersOf(name: String): String =
    name.split(' ')
        // Punctuation is not a letter of anyone's name: a phone book full of
        // "Mia (Work)" and "(Big) Theo" drew "M(" and "(B". A word that
        // is only punctuation ("-", "&") is not a word of the name either.
        .map { it.dropWhile(::isPunctuation) }
        .filter { it.isNotBlank() }
        .take(2)
        // First code point, not first char: a name starting with an emoji or
        // another character outside the basic plane drew half a glyph.
        .joinToString("") { word -> word.substring(0, Character.charCount(word.codePointAt(0))).uppercase() }

private fun isPunctuation(c: Char): Boolean = when (Character.getType(c).toByte()) {
    Character.START_PUNCTUATION,
    Character.END_PUNCTUATION,
    Character.INITIAL_QUOTE_PUNCTUATION,
    Character.FINAL_QUOTE_PUNCTUATION,
    Character.OTHER_PUNCTUATION,
    Character.DASH_PUNCTUATION,
    Character.CONNECTOR_PUNCTUATION -> true
    else -> false
}
