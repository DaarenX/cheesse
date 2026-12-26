package xyz.daaren.cheesse.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import xyz.daaren.cheesse.ui.theme.PillShape

/** A short message on top of the content. The dot pulses while something is going on. */
@Composable
fun StatusBanner(
    text: String,
    colors: StatusBannerColors,
    isOngoing: Boolean,
) {
    Row(
        Modifier.background(colors.container, PillShape).padding(16.dp, 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (isOngoing) PulsingDot(colors.dot)
        Text(text, style = MaterialTheme.typography.labelLarge, color = colors.content)
    }
}

data class StatusBannerColors(
    val container: Color,
    val content: Color,
    val dot: Color,
)
