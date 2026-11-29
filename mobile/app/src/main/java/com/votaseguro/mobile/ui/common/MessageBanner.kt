package com.votaseguro.mobile.ui.common

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

enum class BannerKind { ERROR, SUCCESS, WARNING }

/**
 * Colored message box. Screen readers announce it when it appears.
 */
@Composable
fun MessageBanner(text: String, kind: BannerKind, modifier: Modifier = Modifier) {
    val (background, foreground) = when (kind) {
        BannerKind.ERROR -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        BannerKind.SUCCESS -> Color(0xFFE6F4EA) to Color(0xFF1E6B34)
        BannerKind.WARNING -> Color(0xFFFDF3E1) to Color(0xFF8A5300)
    }
    Surface(
        color = background,
        shape = MaterialTheme.shapes.small,
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Text(text = text, color = foreground, style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(12.dp))
    }
}
