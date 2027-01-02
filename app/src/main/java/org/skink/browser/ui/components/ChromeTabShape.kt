package org.skink.browser.ui.components

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * Chrome Refresh active-tab silhouette: inward-rounded top corners (`cornerRadius`)
 * connected by vertical sides to outward-flared bottom corners so the tab merges
 * seamlessly into the toolbar directly below it.
 */
class ChromeTabShape(
    private val cornerRadius: Dp = 10.dp
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val w = size.width
        val h = size.height
        val r = with(density) { cornerRadius.toPx() }
            .coerceAtMost(h / 2f)
            .coerceAtMost(w / 4f)
            .coerceAtLeast(0f)

        val path = Path().apply {
            // Start at the outer tip of the bottom-left flare.
            moveTo(0f, h)
            // Bottom-left outward flare curving up into the left vertical edge at x = r.
            quadraticTo(r, h, r, h - r)
            // Left vertical edge up to top-left corner start.
            lineTo(r, r)
            // Top-left inward rounded corner.
            quadraticTo(r, 0f, r * 2f, 0f)
            // Top horizontal edge.
            lineTo(w - r * 2f, 0f)
            // Top-right inward rounded corner.
            quadraticTo(w - r, 0f, w - r, r)
            // Right vertical edge down to bottom-right flare start.
            lineTo(w - r, h - r)
            // Bottom-right outward flare curving out to (w, h).
            quadraticTo(w - r, h, w, h)
            close()
        }
        return Outline.Generic(path)
    }
}
