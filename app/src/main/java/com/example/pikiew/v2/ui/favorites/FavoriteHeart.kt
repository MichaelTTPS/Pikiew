package com.example.pikiew.v2.ui.favorites

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.pikiew.R
import com.example.pikiew.v2.domain.CatalogEntry

internal typealias FavoriteButton = @Composable (CatalogEntry, Boolean) -> Unit

@Composable
internal fun FavoriteHeart(
    title: String,
    saved: Boolean,
    enabled: Boolean,
    overlay: Boolean,
    onToggle: () -> Unit
) {
    val button: @Composable () -> Unit = {
        IconToggleButton(
            checked = saved, onCheckedChange = { onToggle() },
            enabled = enabled, modifier = Modifier.size(48.dp)
        ) {
            Icon(
                imageVector = if (saved) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                contentDescription = stringResource(
                    if (saved) R.string.v2_fav_remove_named else R.string.v2_fav_save_named,
                    title
                ),
                tint = (if (saved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    .copy(alpha = if (enabled || saved) 1f else 0.46f),
                modifier = Modifier.size(24.dp)
            )
        }
    }
    if (overlay) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)) {
            button()
        }
    } else button()
}
