package app.orbit.ui.screens.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.orbit.ui.components.PhIcon
import app.orbit.ui.theme.OrbitTheme

/**
 * SET-15: the one look of a Settings row that is a title, a line under it, and
 * (when it opens something) a chevron: Call history, Groups when adding
 * people, Ignored, Export, Import and every About row.
 *
 * Five private copies of this row had drifted (design-principles.md, "One
 * look per pattern"): three carried a leading icon (at 18, 18 and 20dp)
 * and the rest none, so one group showed some rows indented and some not. No row leads with an icon now: the title names it, and an icon that
 * only repeats the title is decoration (rules.md Design 9's reasoning).
 *
 * [onClick] null is a row that only states something (the version, the
 * privacy promise): no chevron and no press. [enabled] false is a row that
 * opens something but is busy (an export being written): its title drops to
 * fgMuted and the chevron goes, so it does not look tappable (SET-05).
 */
@Composable
internal fun SettingsNavRow(
    title: String,
    subtitle: String?,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val opens = onClick != null && enabled
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OrbitTheme.spacing.x3),
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        enabled = enabled,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                }
            )
            // Design 3: a floor of 48dp, so the row stays a full tap target
            // whatever padding or type it is given later.
            .defaultMinSize(minHeight = OrbitTheme.spacing.tapMin)
            .padding(horizontal = OrbitTheme.spacing.x4, vertical = OrbitTheme.spacing.rowY),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = OrbitTheme.type.body.copy(
                    color = if (enabled) OrbitTheme.colors.fg else OrbitTheme.colors.fgMuted,
                ),
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = OrbitTheme.type.meta.copy(color = OrbitTheme.colors.fgMuted),
                    modifier = Modifier.padding(top = OrbitTheme.spacing.hair),
                )
            }
        }
        if (opens) {
            PhIcon(name = "caret-right", size = 16.dp, tint = OrbitTheme.colors.fgSubtle)
        }
    }
}
