package com.example.pikiew.v2.ui.favorites

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.pikiew.R
import com.example.pikiew.v2.domain.CatalogEntry
import com.example.pikiew.v2.domain.CatalogKind
import com.example.pikiew.v2.domain.FavoriteKey
import com.example.pikiew.v2.domain.FavoriteKind
import com.example.pikiew.v2.domain.Municipality
import com.example.pikiew.v2.domain.PublicCatalog
import com.example.pikiew.v2.domain.SavedFavorite
import com.example.pikiew.v2.domain.forTown
import com.example.pikiew.v2.ui.catalog.CatalogRow
import com.example.pikiew.v2.ui.catalog.CatalogSkeleton
import com.example.pikiew.v2.ui.catalog.CatalogState

internal fun FavoriteAccess.actionLabel() = when (this) {
    FavoriteAccess.GUEST -> R.string.v2_account_login
    FavoriteAccess.VERIFY -> R.string.v2_account_check_verification
    else -> R.string.v2_account_complete_profile
}

internal fun FavoriteAccess.explanation() = when (this) {
    FavoriteAccess.GUEST -> R.string.v2_fav_guest_hint
    FavoriteAccess.VERIFY -> R.string.v2_fav_verify_hint
    else -> R.string.v2_fav_profile_hint
}

private fun CatalogKind.label() = when (this) {
    CatalogKind.ALL -> R.string.v2_all
    CatalogKind.SHOPS -> R.string.v2_shops
    CatalogKind.OFFERS -> R.string.v2_offers
    CatalogKind.EVENTS -> R.string.v2_plans
}

@Composable
internal fun SavedScreen(
    town: Municipality,
    catalogState: CatalogState,
    catalog: PublicCatalog?,
    access: FavoriteAccess,
    state: FavoritesState,
    filter: CatalogKind,
    listState: LazyListState,
    modifier: Modifier,
    onFilter: (CatalogKind) -> Unit,
    onDetail: (CatalogEntry) -> Unit,
    onRemove: (FavoriteKey) -> Unit,
    onProfile: () -> Unit,
    onExplore: () -> Unit,
    onChangeTown: () -> Unit,
    onRetry: () -> Unit,
    favoriteButton: FavoriteButton
) {
    val all = state.records.values
    val inTown = all.forTown(town.id)
    val filtered = inTown.forTown(town.id, filter)
    val otherCount = all.size - inTown.size

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(R.string.v2_saved),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                if (access == FavoriteAccess.READY && state.loaded) Text(
                    stringResource(R.string.v2_fav_town_count, town.name, inTown.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        when {
            access == FavoriteAccess.LOADING -> item { CatalogSkeleton() }
            access != FavoriteAccess.READY -> item {
                SavedEmpty(
                    title = stringResource(R.string.v2_fav_your_collection),
                    body = stringResource(access.explanation()),
                    action = stringResource(access.actionLabel()),
                    onAction = onProfile,
                    onExplore = onExplore
                )
            }
            state.failed -> item {
                SavedEmpty(
                    title = stringResource(R.string.v2_fav_load_failed),
                    body = stringResource(R.string.v2_municipalities_error_hint),
                    action = stringResource(R.string.v2_retry),
                    onAction = onRetry
                )
            }
            !state.loaded -> {
                item { CatalogSkeleton() }
                item { CatalogSkeleton() }
            }
            else -> {
                if (state.loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                if (otherCount > 0) item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                stringResource(R.string.v2_fav_other_towns, otherCount),
                                Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium
                            )
                            TextButton(onClick = onChangeTown) { Text(stringResource(R.string.v2_fav_change_town)) }
                        }
                    }
                }
                if (inTown.isEmpty()) item {
                    SavedEmpty(
                        title = stringResource(R.string.v2_fav_empty_title),
                        body = stringResource(R.string.v2_fav_empty_hint),
                        action = stringResource(R.string.v2_explore),
                        onAction = onExplore
                    )
                } else {
                    item {
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CatalogKind.entries.forEach { kind ->
                                val count = if (kind == CatalogKind.ALL) inTown.size
                                    else inTown.count { it.key.kind.catalogKind == kind }
                                FilterChip(
                                    selected = filter == kind,
                                    onClick = { onFilter(kind) },
                                    label = { Text(stringResource(R.string.v2_fav_filter_count, stringResource(kind.label()), count)) }
                                )
                            }
                        }
                    }
                    when {
                        filtered.isEmpty() -> item {
                            SavedEmpty(
                                title = stringResource(R.string.v2_fav_filter_empty),
                                action = stringResource(R.string.v2_fav_show_all),
                                onAction = { onFilter(CatalogKind.ALL) }
                            )
                        }
                        catalogState.failed -> item {
                            SavedEmpty(
                                title = stringResource(R.string.v2_catalog_error),
                                body = stringResource(R.string.v2_municipalities_error_hint),
                                action = stringResource(R.string.v2_retry),
                                onAction = onRetry
                            )
                        }
                        catalogState.loading || catalog == null -> {
                            item { CatalogSkeleton() }
                            item { CatalogSkeleton() }
                        }
                        else -> items(filtered, key = { it.key.documentId }) { saved ->
                            val entry = catalog.detail(saved.key.catalogKey)
                            if (entry != null) {
                                CatalogRow(entry, catalog, town, favoriteButton) { onDetail(entry) }
                            } else {
                                // Do not cache/show the title or photo of an unpublished
                                // or expired item. Keep its private reference removable.
                                UnavailableFavorite(saved, state, onRemove)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UnavailableFavorite(saved: SavedFavorite, state: FavoritesState, onRemove: (FavoriteKey) -> Unit) {
    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                Modifier.size(60.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    when (saved.key.kind) {
                        FavoriteKind.SHOP -> Icons.Outlined.Storefront
                        FavoriteKind.OFFER -> Icons.Outlined.LocalOffer
                        FavoriteKind.EVENT -> Icons.Outlined.Event
                    },
                    contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(26.dp)
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.v2_fav_unavailable), fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(saved.key.kind.catalogKind.label()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FavoriteHeart(
                title = stringResource(R.string.v2_fav_unavailable),
                saved = state.isSaved(saved.key),
                enabled = state.canChange(saved.key),
                overlay = false,
                onToggle = { onRemove(saved.key) }
            )
        }
    }
}

@Composable
private fun SavedEmpty(
    title: String,
    body: String? = null,
    action: String,
    onAction: () -> Unit,
    onExplore: (() -> Unit)? = null
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                Box(Modifier.size(76.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Outlined.FavoriteBorder, contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp)
                    )
                }
            }
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            body?.let {
                Text(
                    it, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center
                )
            }
            Button(onClick = onAction, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(14.dp)) {
                Text(action)
            }
            if (onExplore != null) OutlinedButton(
                onClick = onExplore,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) { Text(stringResource(R.string.v2_explore)) }
        }
    }
}
