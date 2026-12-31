package app.orbit.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.orbit.ui.theme.OrbitTheme

/**
 * A person's headline numbers side by side, a label over each value, with a
 * short rule between them: the card's stat row (CARD-12) and, since
 * 2026-12-30, the top of Contact detail's stats (CONTACT-02), so the two say
 * the same three things the same way. Each entry takes an equal share of the
 * width; the caller decides which entries there are (a stat Orbit cannot
 * know is left out, not dashed).
 */
@Composable
fun StatStrip(entries: List<StatEntry>, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        entries.forEachIndexed { index, entry ->
            if (index > 0) {
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(28.dp)
                        .background(OrbitTheme.colors.lineSoft)
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = entry.label,
                    style = OrbitTheme.type.timelineAxis.copy(color = OrbitTheme.colors.fgMuted),
                    textAlign = TextAlign.Center
                )
                Text(
                    text = entry.value,
                    color = OrbitTheme.colors.fg,
                    style = OrbitTheme.type.statValue,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = OrbitTheme.spacing.hair)
                )
            }
        }
    }
}
