package io.github.andoryu07.meridiem.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.andoryu07.meridiem.core.TimeBand
import kotlinx.coroutines.delay
import java.time.LocalDateTime

/** The current time, refreshed on every minute boundary and whenever the app comes back to the front. */
@Composable
fun rememberNow(): State<LocalDateTime> {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return produceState(LocalDateTime.now(), lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = LocalDateTime.now()
                delay(60_000L - System.currentTimeMillis() % 60_000L + 20)
            }
        }
    }
}

@Composable
fun Glyph(@DrawableRes id: Int, label: String?, size: Dp = 22.dp, tint: Color = LocalTones.current.ink, modifier: Modifier = Modifier) {
    Icon(painterResource(id), label, modifier.size(size), tint = tint)
}

@Composable
fun GlyphButton(@DrawableRes id: Int, label: String, tint: Color = LocalTones.current.ink, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Glyph(id, label, tint = tint) }
}

@Composable
fun Pill(text: String, selected: Boolean = false, @DrawableRes icon: Int? = null, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val t = LocalTones.current
    val content = if (selected) t.bg else t.ink
    Row(
        modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) t.ink else t.raised)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) Glyph(icon, null, 18.dp, content)
        Text(text, style = MaterialTheme.typography.labelLarge, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Lets a scrolling row run to the screen edge from inside a padded column. */
fun Modifier.bleed(side: Dp) = layout { measurable, constraints ->
    val extra = side.roundToPx()
    val placeable = measurable.measure(constraints.copy(maxWidth = constraints.maxWidth + extra * 2))
    layout(placeable.width - extra * 2, placeable.height) { placeable.place(-extra, 0) }
}

/** Heading of a group of tasks, with the glyph and color of its part of the day. */
@Composable
fun SectionHeader(
    title: String,
    band: TimeBand? = null,
    color: Color = band?.textColor() ?: LocalTones.current.muted,
    trailing: String? = null,
    onTrailing: (() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(start = 20.dp, end = 12.dp, top = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (band != null) Glyph(band.glyph, null, 18.dp, color, Modifier.padding(end = 0.dp))
        Text(
            title,
            Modifier.padding(start = if (band != null) 8.dp else 0.dp).weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleLarge, color = color,
        )
        if (trailing != null) {
            Text(
                trailing,
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .then(if (onTrailing != null) Modifier.clickable(role = Role.Button, onClick = onTrailing) else Modifier)
                    .padding(8.dp),
                style = MaterialTheme.typography.labelLarge,
                color = if (onTrailing != null) LocalTones.current.ink else LocalTones.current.muted,
            )
        }
    }
}

@Composable
fun EmptyNote(title: String, body: String, modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Column(
        modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall, color = LocalTones.current.ink)
        Text(
            body, style = MaterialTheme.typography.bodyMedium, color = LocalTones.current.muted,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}
