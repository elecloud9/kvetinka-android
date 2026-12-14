@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package app.kvetinka.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Small uppercase breadcrumb, e.g. "YOUR RECIPE LIBRARY" or "INBOX / RECIPE". */
@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier,
    )
}

@Composable
fun ScreenHeader(eyebrow: String, title: String, subtitle: String? = null, logo: Boolean = false) {
    Box(Modifier.fillMaxWidth()) {
        // Sunflower drawing tucked into the top-right corner, as on the Figma screens.
        // Kept small and nudged into the corner so it never sits over the centred title.
        SunflowerArt(
            Modifier.align(Alignment.TopEnd).offset(x = 18.dp, y = (-6).dp).size(width = 104.dp, height = 83.dp),
            faint = true,
        )
        // Big blue headings are centred for easy reading; normal content below stays left-aligned.
        Column(
            Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Eyebrow(eyebrow)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (logo) {
                    // The Kvetinka orb next to the name.
                    androidx.compose.foundation.Image(
                        androidx.compose.ui.res.painterResource(app.kvetinka.R.mipmap.ic_launcher_foreground),
                        contentDescription = null,
                        modifier = Modifier.size(56.dp).offset(x = 6.dp),
                    )
                }
                Text(
                    title,
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                )
            }
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** Rounded outlined card used for every list row in the wireframes. */
@Composable
fun KCard(
    title: String,
    subtitle: String? = null,
    tag: String? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    /** Keep long cards to about one and a half times the normal height: the name gets up to two lines, the details one, and ▾ shows the rest. */
    collapsible: Boolean = false,
) {
    val shape = RoundedCornerShape(12.dp)
    var expanded by androidx.compose.runtime.remember(title, subtitle) { androidx.compose.runtime.mutableStateOf(false) }
    var overflows by androidx.compose.runtime.remember(title, subtitle) { androidx.compose.runtime.mutableStateOf(false) }
    val cap = collapsible && !expanded
    val content: @Composable () -> Unit = {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    title, style = MaterialTheme.typography.titleMedium,
                    maxLines = if (cap) 2 else Int.MAX_VALUE, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    onTextLayout = { if (it.hasVisualOverflow) overflows = true },
                )
                if (subtitle != null) {
                    Text(
                        subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (cap) 1 else Int.MAX_VALUE, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        onTextLayout = { if (it.hasVisualOverflow) overflows = true },
                    )
                }
                if (collapsible && (overflows || expanded)) {
                    Text(
                        if (expanded) "▴ Less" else "▾ More",
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { expanded = !expanded }.padding(vertical = 4.dp, horizontal = 2.dp),
                    )
                }
            }
            if (tag != null) {
                Spacer(Modifier.width(8.dp))
                Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(
                        tag.uppercase(),
                        maxLines = 1,
                        softWrap = false,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
            trailing?.invoke()
        }
    }
    val m = modifier.fillMaxWidth().heightIn(min = 56.dp)
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    if (onLongClick != null) {
        Surface(
            modifier = m.clip(shape).combinedClickable(onClick = { onClick?.invoke() }, onLongClick = onLongClick),
            shape = shape, color = MaterialTheme.colorScheme.surfaceVariant, border = border,
        ) { content() }
    } else if (onClick != null) {
        Surface(onClick = onClick, modifier = m, shape = shape, color = MaterialTheme.colorScheme.surfaceVariant, border = border) { content() }
    } else {
        Surface(modifier = m, shape = shape, color = MaterialTheme.colorScheme.surfaceVariant, border = border) { content() }
    }
}

/** Favourite star: tap to add or remove. Big enough to hit with a floury thumb. */
@Composable
fun FavoriteStar(favorite: Boolean, onToggle: () -> Unit) {
    androidx.compose.material3.IconButton(onClick = onToggle) {
        Text(
            if (favorite) "★" else "☆",
            style = MaterialTheme.typography.headlineSmall,
            color = if (favorite) androidx.compose.ui.graphics.Color(0xFFE0A800) else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Filter chip with depth: when off it sits pressed into the page (inner shade at the top);
 * when on it lifts up with a shadow in the brand colour.
 */
@Composable
fun KChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val dark = app.kvetinka.ui.theme.LocalIsDark.current
    val shape = RoundedCornerShape(18.dp)
    val lift by androidx.compose.animation.core.animateDpAsState(if (selected) (-2).dp else 0.dp, label = "lift")
    val shadow by androidx.compose.animation.core.animateDpAsState(if (selected) 6.dp else 0.dp, label = "shadow")
    Surface(
        onClick = onClick,
        shape = shape,
        color = if (selected) cs.primary else cs.surfaceVariant,
        shadowElevation = shadow,
        border = if (selected) null else BorderStroke(1.dp, cs.outline.copy(alpha = 0.7f)),
        modifier = modifier.offset(y = lift).heightIn(min = 40.dp),
    ) {
        Box(
            Modifier.then(
                if (selected) Modifier.background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.18f), androidx.compose.ui.graphics.Color.Transparent)
                    )
                ) else Modifier.background(
                    // Inset look: a soft shade along the top edge, as if pressed in.
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        0f to androidx.compose.ui.graphics.Color.Black.copy(alpha = if (dark) 0.35f else 0.10f),
                        0.35f to androidx.compose.ui.graphics.Color.Transparent,
                    )
                ),
            ).padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label,
                maxLines = 1,
                softWrap = false,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) cs.onPrimary else cs.onSurfaceVariant,
            )
        }
    }
}

/** Kvetinka's share icon: a cake with a slice lifted out ("send a slice to a friend"). */
@Composable
fun ShareSliceIcon(size: androidx.compose.ui.unit.Dp = 24.dp, modifier: Modifier = Modifier) {
    androidx.compose.foundation.Image(
        androidx.compose.ui.res.painterResource(app.kvetinka.R.drawable.ic_share_slice),
        contentDescription = "Share",
        modifier = modifier.size(size),
    )
}
