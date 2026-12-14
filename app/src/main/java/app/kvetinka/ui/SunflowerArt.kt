package app.kvetinka.ui

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import app.kvetinka.R
import app.kvetinka.ui.theme.LocalIsDark

/** The faint sunflower and wildflower drawing from the Figma screens. Decorative only. */
@Composable
fun SunflowerArt(modifier: Modifier = Modifier, faint: Boolean = false) {
    Image(
        painter = painterResource(R.drawable.sunflower_art),
        contentDescription = null,
        // Figma fades the art to 26% on light screens and 36% on dark ones.
        alpha = (if (LocalIsDark.current) 0.36f else 0.26f) * (if (faint) 0.7f else 1f),
        contentScale = ContentScale.Fit,
        modifier = modifier,
    )
}
