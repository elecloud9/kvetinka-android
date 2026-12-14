package app.kvetinka.ui

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import app.kvetinka.R
import app.kvetinka.ui.theme.LocalIsDark

/**
 * The fine honeysuckle vine that runs around the edge of every Figma screen
 * ("Fine honeysuckle perimeter"). Decorative only and drawn behind the content.
 * [subtle] fades it further on the recipe and cooking screens so the recipe stays first.
 */
@Composable
fun VineBorder(modifier: Modifier = Modifier, subtle: Boolean = false) {
    val dark = LocalIsDark.current
    Image(
        painter = painterResource(R.drawable.vine_border),
        contentDescription = null,
        // Figma: 66% on light screens, 63% on dark ones (the drawable already holds the inner fades).
        alpha = when {
            subtle -> 0.4f
            dark -> 0.95f
            else -> 1f
        },
        contentScale = ContentScale.FillBounds,
        modifier = modifier,
    )
}
