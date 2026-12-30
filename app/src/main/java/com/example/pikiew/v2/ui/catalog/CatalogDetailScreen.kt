package com.example.pikiew.v2.ui.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.pikiew.R
import com.example.pikiew.v2.domain.CatalogEntry
import com.example.pikiew.v2.domain.LocalEvent
import com.example.pikiew.v2.domain.Municipality
import com.example.pikiew.v2.domain.Offer
import com.example.pikiew.v2.domain.PublicCatalog
import com.example.pikiew.v2.domain.Shop
import com.example.pikiew.v2.domain.key
import com.example.pikiew.v2.ui.favorites.FavoriteButton

@Composable
internal fun CatalogDetailScreen(
    town: Municipality,
    state: CatalogState,
    catalog: PublicCatalog?,
    entry: CatalogEntry?,
    favoriteButton: FavoriteButton,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onOpenEntry: (CatalogEntry) -> Unit,
    onRetry: () -> Unit
) {
    // Keep a dedicated, navigable screen even when a server refresh is in
    // progress or an entry has expired, been removed, or been unpublished.
    Scaffold(containerColor = MaterialTheme.colorScheme.background, snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.v2_detail_back)
                    )
                }
                Column(Modifier.weight(1f).padding(end = 16.dp)) {
                    Text(
                        stringResource(
                            when (entry) {
                                is Shop -> R.string.v2_detail_shop
                                is Offer -> R.string.v2_detail_offer
                                is LocalEvent -> R.string.v2_detail_event
                                null -> R.string.v2_detail_title
                            }
                        ),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        town.name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (entry != null) favoriteButton(entry, false)
                IconButton(onClick = onRetry, enabled = !state.loading) {
                    Icon(
                        Icons.Outlined.Refresh,
                        contentDescription = stringResource(R.string.v2_refresh_catalog)
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                when {
                    state.failed -> item { CatalogError(onRetry) }
                    state.loading || catalog == null -> {
                        item { CatalogSkeleton() }
                        item { CatalogSkeleton() }
                    }
                    entry == null -> item {
                        EmptyCard(R.string.v2_detail_unavailable, Icons.Outlined.Search)
                    }
                    else -> {
                        item {
                            EntryImage(
                                entry,
                                Modifier.fillMaxWidth().aspectRatio(1.65f).clip(RoundedCornerShape(18.dp))
                            )
                        }
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    entry.title,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                if (entry is Offer) {
                                    Text(
                                        offerPrice(entry),
                                        color = MaterialTheme.colorScheme.primary,
                                        style = MaterialTheme.typography.headlineLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (entry.priceCents != null && entry.percentOff != null) {
                                        Text(
                                            stringResource(R.string.v2_percent_off, entry.percentOff),
                                            color = MaterialTheme.colorScheme.primary,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                    }
                                }
                            }
                        }
                        when (entry) {
                            is Shop -> {
                                if (entry.address.isNotBlank()) item {
                                    DetailPanel {
                                        DetailField(stringResource(R.string.v2_detail_address), entry.address)
                                    }
                                }
                                if (entry.description.isNotBlank()) item {
                                    DetailSection(R.string.v2_detail_description, entry.description)
                                }
                                item { DetailHeading(R.string.v2_detail_shop_offers) }
                                val related = catalog.offersForShop(entry.id)
                                if (related.isEmpty()) item {
                                    EmptyCard(R.string.v2_detail_empty_shop_offers, Icons.Outlined.LocalOffer)
                                }
                                else items(related, key = { it.key() }) { offer ->
                                    CatalogRow(offer, catalog, town, favoriteButton) { onOpenEntry(offer) }
                                }
                            }
                            is Offer -> {
                                item {
                                    DetailPanel {
                                        DetailField(
                                            stringResource(R.string.v2_detail_valid_from),
                                            shortDate(entry.startsAt, town)
                                        )
                                        DetailField(
                                            stringResource(R.string.v2_detail_valid_until),
                                            shortDate(entry.endsAt, town)
                                        )
                                    }
                                }
                                if (entry.description.isNotBlank()) item {
                                    DetailSection(R.string.v2_detail_description, entry.description)
                                }
                                if (entry.conditions.isNotBlank()) item {
                                    DetailSection(R.string.v2_detail_conditions, entry.conditions)
                                }
                                catalog.shop(entry.shopId)?.let { shop ->
                                    item {
                                        DetailPanel {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    Icons.Outlined.Storefront,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    stringResource(R.string.v2_detail_offered_by),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(shop.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                                            if (shop.address.isNotBlank()) Text(shop.address, style = MaterialTheme.typography.bodyMedium)
                                            Button(
                                                onClick = { onOpenEntry(shop) },
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(14.dp)
                                            ) {
                                                Text(stringResource(R.string.v2_detail_view_shop))
                                            }
                                        }
                                    }
                                }
                            }
                            is LocalEvent -> {
                                item {
                                    DetailPanel {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Outlined.Event, contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                DetailField(stringResource(R.string.v2_detail_event_start), shortDate(entry.startsAt, town))
                                                DetailField(stringResource(R.string.v2_detail_event_end), shortDate(entry.endsAt, town))
                                            }
                                        }
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Outlined.LocationOn, contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            DetailField(stringResource(R.string.v2_detail_place), entry.place)
                                        }
                                        if (entry.organizer.isNotBlank()) {
                                            DetailField(stringResource(R.string.v2_detail_organizer), entry.organizer)
                                        }
                                    }
                                }
                                if (entry.description.isNotBlank()) item {
                                    DetailSection(R.string.v2_detail_description, entry.description)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailHeading(label: Int) {
    Text(
        stringResource(label),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun DetailSection(label: Int, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DetailHeading(label)
        Text(value, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DetailPanel(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun DetailField(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
    }
}
