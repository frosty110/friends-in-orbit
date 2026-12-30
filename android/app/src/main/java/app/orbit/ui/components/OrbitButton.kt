package app.orbit.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.orbit.ui.theme.OrbitPressIndication
import app.orbit.ui.theme.OrbitTheme

enum class OrbitButtonVariant { Primary, Secondary, Ghost, Destructive }

// 48dp minimum per PRD accessibility baseline. 12dp radius per shape tokens.
// Press = fill darkens (no ripple, per design brief): Primary swaps to the
// authored accentPress fill; every variant also takes the theme's quiet
// overlay (OrbitPressIndication), which is what shows keyboard focus and gives
// the other variants their press. Secondary used to "press" to bgSubtle, its
// own resting fill, so it gave no feedback at all.
@Composable
fun OrbitButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: OrbitButtonVariant = OrbitButtonVariant.Primary,
    leadingIcon: String? = null,
    height: Dp = 48.dp,
    enabled: Boolean = true,
) {
    val c = OrbitTheme.colors
    val (bg, fg, border) = when (variant) {
        OrbitButtonVariant.Primary     -> Triple(c.accent,   c.accentFg, null)
        OrbitButtonVariant.Secondary   -> Triple(c.bgSubtle, c.fg,       null)
        OrbitButtonVariant.Ghost       -> Triple(Color.Transparent, c.fgMuted, null)
        OrbitButtonVariant.Destructive -> Triple(Color.Transparent, c.danger, c.line)
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val primary = variant == OrbitButtonVariant.Primary
    val pressTint = if (pressed && primary) c.accentPress else bg
    val alpha = if (enabled) 1f else 0.4f
    // Never re-alpha a transparent container: Color.Transparent is black at
    // alpha 0, so `.copy(alpha = 1f)` turns Ghost/Destructive fills into a
    // solid black slab (2026-06-09 onboarding walkthrough, V1).
    val container = if (pressTint == Color.Transparent) pressTint else pressTint.copy(alpha = alpha)

    Row(
        horizontalArrangement = Arrangement.spacedBy(OrbitTheme.spacing.x2, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            // Min height only — a hard .height() pin clipped two-line labels
            // at 200% font scale (2026-06-09 a11y sweep). Buttons grow with
            // their text; at default scale nothing changes.
            .defaultMinSize(minHeight = height)
            .clip(OrbitTheme.shapes.md)
            .background(container)
            .then(if (border != null) Modifier.border(BorderStroke(1.dp, border), OrbitTheme.shapes.md) else Modifier)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = OrbitPressIndication,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = OrbitTheme.spacing.x5),
    ) {
        if (leadingIcon != null) PhIcon(name = leadingIcon, size = 18.dp, tint = fg)
        Text(text = text, style = OrbitTheme.type.button.copy(color = fg.copy(alpha = alpha)))
    }
}

// 48x48 touch target — ghost icon button for app bar leading/trailing slots.
/**
 * The clear space between [OrbitIconButton]'s 48dp tap target and its 22dp
 * glyph, on each side. A row that ends in one subtracts it from its end
 * padding, so the glyph, not the invisible target, sits on the row's margin:
 * with the full x4 the dots stood 29dp in from the edge against the 16dp the
 * row's start had, a wide right gutter (found 2026-12-30 on Call history).
 */
private val IconButtonTarget = 48.dp
private val IconButtonGlyph = 22.dp
val OrbitIconButtonInset = (IconButtonTarget - IconButtonGlyph) / 2

// [enabled] false dims the icon as OrbitButton dims its label and makes the
// button inert, and TalkBack hears it as disabled (New list's close control
// while Create's write is in flight, LIST-28).
@Composable
fun OrbitIconButton(
    icon: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = OrbitTheme.colors.fg,
    contentDescription: String? = null,
    enabled: Boolean = true,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .defaultMinSize(minWidth = IconButtonTarget, minHeight = IconButtonTarget)
            .clip(OrbitTheme.shapes.md)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .then(
                if (contentDescription != null)
                    Modifier.semantics { this.contentDescription = contentDescription }
                else Modifier
            ),
    ) {
        PhIcon(name = icon, size = IconButtonGlyph, tint = if (enabled) tint else tint.copy(alpha = 0.4f))
    }
}

