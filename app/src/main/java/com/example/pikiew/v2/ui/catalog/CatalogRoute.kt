package com.example.pikiew.v2.ui.catalog

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.pikiew.R
import com.example.pikiew.v2.domain.BusinessApplicationRepository
import com.example.pikiew.v2.domain.CatalogEntry
import com.example.pikiew.v2.domain.CatalogKind
import com.example.pikiew.v2.domain.LocalEvent
import com.example.pikiew.v2.domain.Municipality
import com.example.pikiew.v2.domain.Offer
import com.example.pikiew.v2.domain.PublicCatalog
import com.example.pikiew.v2.domain.Shop
import com.example.pikiew.v2.domain.favoriteKey
import com.example.pikiew.v2.domain.key
import com.example.pikiew.v2.domain.kind
import com.example.pikiew.v2.domain.popDetail
import com.example.pikiew.v2.domain.pushDetail
import com.example.pikiew.v2.ui.account.AccountRoute
import com.example.pikiew.v2.ui.account.AccountViewModel
import com.example.pikiew.v2.ui.favorites.FavoriteAccess
import com.example.pikiew.v2.ui.favorites.FavoriteButton
import com.example.pikiew.v2.ui.favorites.FavoriteHeart
import com.example.pikiew.v2.ui.favorites.FavoriteNotice
import com.example.pikiew.v2.ui.favorites.FavoritesState
import com.example.pikiew.v2.ui.favorites.FavoritesViewModel
import com.example.pikiew.v2.ui.favorites.SavedScreen
import com.example.pikiew.v2.ui.favorites.actionLabel
import com.example.pikiew.v2.ui.favorites.explanation
import com.example.pikiew.v2.ui.favorites.favoriteAccess
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Currency

private enum class Destination(val label: Int, val icon: ImageVector) {
    HOME(R.string.v2_home, Icons.Outlined.Home),
    EXPLORE(R.string.v2_explore, Icons.Outlined.Search),
    SAVED(R.string.v2_saved, Icons.Outlined.FavoriteBorder),
    PROFILE(R.string.v2_profile, Icons.Outlined.PersonOutline)
}

private val categoryKinds = listOf(CatalogKind.SHOPS, CatalogKind.OFFERS, CatalogKind.EVENTS)
private fun CatalogKind.label() = when (this) {
    CatalogKind.ALL -> R.string.v2_all
    CatalogKind.SHOPS -> R.string.v2_shops
    CatalogKind.OFFERS -> R.string.v2_offers
    CatalogKind.EVENTS -> R.string.v2_plans
}
private fun CatalogKind.icon() = when (this) {
    CatalogKind.ALL -> Icons.Outlined.Search
    CatalogKind.SHOPS -> Icons.Outlined.Storefront
    CatalogKind.OFFERS -> Icons.Outlined.LocalOffer
    CatalogKind.EVENTS -> Icons.Outlined.Event
}

@Composable
fun CatalogRoute(
    municipality: Municipality,
    viewModel: CatalogViewModel,
    accountViewModel: AccountViewModel,
    favoritesViewModel: FavoritesViewModel,
    businessRepository: BusinessApplicationRepository,
    onChangeTown: () -> Unit
) {
    val raw by viewModel.state.collectAsStateWithLifecycle()
    val account by accountViewModel.state.collectAsStateWithLifecycle()
    val rawFavorites by favoritesViewModel.state.collectAsStateWithLifecycle()
    val access = account.favoriteAccess()
    val favoriteUid = account.identity?.uid?.takeIf { access == FavoriteAccess.READY }
    // Never render another account's private list during a session transition.
    val favorites = rawFavorites.takeIf { favoriteUid != null && it.uid == favoriteUid } ?: FavoritesState()
    val favoriteController = favoritesViewModel.controller

    fun refreshAll() {
        viewModel.reload(municipality.id)
        favoriteController.refresh()
    }

    // Never draw data from the previous municipality, even for one frame.
    val state = raw.takeIf { it.municipalityId == municipality.id } ?: CatalogState()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, municipality.id) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshAll()
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            viewModel.clear()
        }
    }

    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(municipality.id) {
        while (true) {
            now = Instant.now()
            delay(15_000)
        }
    }
    val catalog = remember(state.catalog, now) { state.catalog?.visibleAt(now) }

    var destination by rememberSaveable(municipality.id) { mutableStateOf(Destination.HOME) }
    var kind by rememberSaveable(municipality.id) { mutableStateOf(CatalogKind.ALL) }
    var query by rememberSaveable(municipality.id) { mutableStateOf("") }
    var focusSearch by remember { mutableStateOf(false) }
    var detailStack by rememberSaveable(municipality.id) { mutableStateOf(arrayListOf<String>()) }
    val homeListState = rememberSaveable(municipality.id, saver = LazyListState.Saver) { LazyListState() }
    val exploreListState = rememberSaveable(municipality.id, kind, query, saver = LazyListState.Saver) { LazyListState() }
    val focusManager = LocalFocusManager.current
    var savedKind by rememberSaveable(municipality.id, favoriteUid) { mutableStateOf(CatalogKind.ALL) }
    val savedListState = rememberSaveable(municipality.id, favoriteUid, savedKind, saver = LazyListState.Saver) { LazyListState() }
    var favoritePrompt by remember(municipality.id, account.identity?.uid) { mutableStateOf<FavoriteAccess?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(favoriteController, favoriteUid, context) {
        snackbar.currentSnackbarData?.dismiss()
        favoriteController.notices.collectLatest { notice ->
            val label = when (notice) {
                FavoriteNotice.SAVED -> R.string.v2_fav_saved_notice
                FavoriteNotice.REMOVED -> R.string.v2_fav_removed_notice
                FavoriteNotice.CHANGE_FAILED -> R.string.v2_fav_change_failed
                FavoriteNotice.LOAD_FAILED -> R.string.v2_fav_load_failed
                FavoriteNotice.CONCURRENT_CHANGE -> R.string.v2_fav_concurrent
            }
            val result = snackbar.showSnackbar(
                message = context.getString(label),
                actionLabel = if (notice == FavoriteNotice.SAVED) context.getString(R.string.v2_fav_view_saved) else null,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed && favoriteUid != null) {
                focusManager.clearFocus()
                detailStack = arrayListOf()
                savedKind = CatalogKind.ALL
                destination = Destination.SAVED
                favoriteController.refresh()
            }
        }
    }

    fun openProfile() {
        focusManager.clearFocus()
        focusSearch = false
        detailStack = arrayListOf()
        destination = Destination.PROFILE
    }

    val favoriteButton: FavoriteButton = { entry, overlay ->
        val favoriteKey = entry.favoriteKey(municipality.id)
        FavoriteHeart(
            title = entry.title,
            saved = favorites.isSaved(favoriteKey),
            enabled = !account.busy && when (access) {
                FavoriteAccess.READY -> favorites.canChange(favoriteKey)
                FavoriteAccess.LOADING -> false
                else -> true
            },
            overlay = overlay,
            onToggle = {
                if (access == FavoriteAccess.READY && favoriteUid != null) favoriteController.toggle(favoriteUid, favoriteKey)
                else if (access != FavoriteAccess.LOADING) favoritePrompt = access
            }
        )
    }

    favoritePrompt?.takeIf { it == access }?.let { prompt ->
        AlertDialog(
            onDismissRequest = { favoritePrompt = null },
            title = { Text(stringResource(R.string.v2_fav_your_collection)) },
            text = { Text(stringResource(prompt.explanation())) },
            confirmButton = {
                TextButton(onClick = { favoritePrompt = null; openProfile() }) {
                    Text(stringResource(prompt.actionLabel()))
                }
            },
            dismissButton = {
                TextButton(onClick = { favoritePrompt = null }) { Text(stringResource(R.string.v2_cancel)) }
            }
        )
    }
    LaunchedEffect(access) {
        if (favoritePrompt != access) favoritePrompt = null
    }

    fun openDetail(entry: CatalogEntry) {
        focusSearch = false
        focusManager.clearFocus()
        detailStack = pushDetail(detailStack, entry.key())
    }

    fun goBack() {
        if (detailStack.isNotEmpty()) detailStack = popDetail(detailStack)
        else destination = Destination.HOME
    }

    fun explore(filter: CatalogKind, focus: Boolean = false) {
        query = ""
        kind = filter
        focusSearch = focus
        destination = Destination.EXPLORE
    }

    BackHandler(enabled = detailStack.isNotEmpty() || destination != Destination.HOME) {
        goBack()
    }

    val detailKey = detailStack.lastOrNull()
    if (detailKey != null) {
        key(detailKey) {
            CatalogDetailScreen(
                town = municipality,
                state = state,
                catalog = catalog,
                entry = catalog?.detail(detailKey),
                favoriteButton = favoriteButton,
                snackbar = snackbar,
                onBack = ::goBack,
                onOpenEntry = ::openDetail,
                onRetry = ::refreshAll
            )
        }
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                Destination.entries.forEach { target ->
                    NavigationBarItem(
                        selected = destination == target,
                        onClick = {
                            focusSearch = false
                            destination = target
                            if (target == Destination.SAVED) favoriteController.refresh()
                        },
                        icon = { Icon(target.icon, contentDescription = null) },
                        label = { Text(stringResource(target.label), maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
            Header(
                municipality = municipality,
                onChangeTown = onChangeTown,
                onRefresh = ::refreshAll,
                loading = state.loading
            )
            when (destination) {
                Destination.HOME -> HomeScreen(
                    municipality, state, catalog, homeListState, Modifier.weight(1f),
                    favoriteButton = favoriteButton,
                    onSearch = { explore(CatalogKind.ALL, focus = true) },
                    onCategory = { explore(it) },
                    onDetail = ::openDetail,
                    onRetry = { viewModel.reload(municipality.id) }
                )
                Destination.EXPLORE -> ExploreScreen(
                    municipality, state, catalog, kind, query, focusSearch,
                    exploreListState, Modifier.weight(1f),
                    favoriteButton = favoriteButton,
                    onQuery = { query = it },
                    onKind = { kind = it },
                    onFocusConsumed = { focusSearch = false },
                    onClear = { query = ""; kind = CatalogKind.ALL },
                    onDetail = ::openDetail,
                    onRetry = { viewModel.reload(municipality.id) }
                )
                Destination.SAVED -> SavedScreen(
                    town = municipality,
                    catalogState = state,
                    catalog = catalog,
                    access = access,
                    state = favorites,
                    filter = savedKind,
                    listState = savedListState,
                    modifier = Modifier.weight(1f),
                    onFilter = { savedKind = it },
                    onDetail = ::openDetail,
                    onRemove = { key -> favoriteUid?.let { uid -> favoriteController.set(uid, key, false) } },
                    onProfile = ::openProfile,
                    onExplore = { explore(CatalogKind.ALL) },
                    onChangeTown = onChangeTown,
                    onRetry = ::refreshAll,
                    favoriteButton = favoriteButton
                )
                Destination.PROFILE -> AccountRoute(
                    municipality, account, accountViewModel.controller, businessRepository, Modifier.weight(1f), onChangeTown
                )
            }
        }
    }

}

@Composable
private fun Header(
    municipality: Municipality,
    loading: Boolean,
    onChangeTown: () -> Unit,
    onRefresh: () -> Unit
) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.v2_brand_home),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground
            )
            IconButton(onClick = onRefresh, enabled = !loading) {
                Icon(Icons.Outlined.Refresh, contentDescription = stringResource(R.string.v2_refresh_catalog))
            }
        }
        val changeLabel = stringResource(R.string.v2_change_municipality)
        Surface(
            onClick = onChangeTown,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = changeLabel + ": " + municipality.name },
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    municipality.name, fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f)
                )
                Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null)
            }
        }
    }
}

@Composable
private fun HomeScreen(
    town: Municipality,
    state: CatalogState,
    catalog: PublicCatalog?,
    listState: LazyListState,
    modifier: Modifier,
    favoriteButton: FavoriteButton,
    onSearch: () -> Unit,
    onCategory: (CatalogKind) -> Unit,
    onDetail: (CatalogEntry) -> Unit,
    onRetry: () -> Unit
) {
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Surface(
                onClick = onSearch,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Search, contentDescription = null)
                    Text(
                        stringResource(R.string.v2_search_catalog),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        item { TownHero(town) }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                categoryKinds.forEach { category ->
                    Surface(
                        onClick = { onCategory(category) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Column(
                            Modifier.heightIn(min = 68.dp).padding(horizontal = 4.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically)
                        ) {
                            Icon(category.icon(), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                stringResource(category.label()),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
        when {
            state.failed -> item { CatalogError(onRetry) }
            state.loading || catalog == null -> {
                item { SectionTitle(R.string.v2_active_offers, null); CatalogSkeleton() }
                item { SectionTitle(R.string.v2_upcoming_events, null); CatalogSkeleton() }
            }
            else -> {
                item {
                    SectionTitle(R.string.v2_active_offers) { onCategory(CatalogKind.OFFERS) }
                    val offers = catalog.offers.take(2)
                    if (offers.isEmpty()) {
                        EmptyCard(R.string.v2_empty_offers, Icons.Outlined.LocalOffer)
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            offers.forEach { offer ->
                                OfferTile(offer, catalog, town, Modifier.weight(1f), favoriteButton) { onDetail(offer) }
                            }
                        }
                    }
                }
                item {
                    SectionTitle(R.string.v2_upcoming_events) { onCategory(CatalogKind.EVENTS) }
                    if (catalog.events.isEmpty()) {
                        EmptyCard(R.string.v2_empty_events, Icons.Outlined.Event)
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            catalog.events.take(3).forEach { event ->
                                CatalogRow(event, catalog, town, favoriteButton) { onDetail(event) }
                            }
                        }
                    }
                }
                if (catalog.shops.isNotEmpty()) item {
                    SectionTitle(R.string.v2_local_shops) { onCategory(CatalogKind.SHOPS) }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        catalog.shops.take(3).forEach { shop ->
                            CatalogRow(shop, catalog, town, favoriteButton) { onDetail(shop) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TownHero(town: Municipality) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier.fillMaxWidth().heightIn(min = 144.dp).clip(shape)
            .background(MaterialTheme.colorScheme.primaryContainer)
    ) {
        val url = town.imageUrl
        if (url != null) {
            AsyncImage(
                model = url, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Box(
                Modifier.matchParentSize().background(
                    Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.81f), Color.Black.copy(alpha = 0.36f)))
                )
            )
        } else {
            Icon(
                Icons.Outlined.Storefront,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.20f),
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 16.dp).size(94.dp)
            )
        }
        Column(
            Modifier.align(Alignment.CenterStart).fillMaxWidth(if (url == null) 0.68f else 0.92f)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val color = if (url != null) Color.White else MaterialTheme.colorScheme.onPrimaryContainer
            Text(stringResource(R.string.v2_discover_town), color = color,
                style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(town.name, color = color, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun SectionTitle(title: Int, onAll: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            stringResource(title), style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)
        )
        if (onAll != null) TextButton(onClick = onAll) {
            Text(stringResource(R.string.v2_view_all))
        }
    }
}

@Composable
private fun OfferTile(
    offer: Offer, catalog: PublicCatalog, town: Municipality,
    modifier: Modifier, favoriteButton: FavoriteButton, onClick: () -> Unit
) {
    Card(
        onClick = onClick, modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Box(Modifier.fillMaxWidth().height(112.dp)) {
            EntryImage(offer, Modifier.matchParentSize())
            Box(Modifier.align(Alignment.TopEnd).padding(5.dp)) { favoriteButton(offer, true) }
        }
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(offer.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(offerPrice(offer), color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(catalog.shopName(offer.shopId).orEmpty(), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.v2_offer_until, shortDate(offer.endsAt, town)),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
internal fun EntryImage(entry: CatalogEntry, modifier: Modifier) {
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
        Icon(entry.kind().icon(), contentDescription = null, tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(32.dp))
        entry.imageUrl?.let {
            AsyncImage(model = it, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize())
        }
    }
}

@Composable
internal fun CatalogRow(
    entry: CatalogEntry, catalog: PublicCatalog, town: Municipality,
    favoriteButton: FavoriteButton? = null, onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            Modifier.padding(start = 12.dp, end = if (favoriteButton == null) 12.dp else 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EntryImage(entry, Modifier.size(72.dp).clip(RoundedCornerShape(10.dp)))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(entry.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                when (entry) {
                    is Offer -> {
                        Text(offerPrice(entry), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Text(catalog.shopName(entry.shopId).orEmpty(), style = MaterialTheme.typography.bodySmall)
                        Text(stringResource(R.string.v2_offer_until, shortDate(entry.endsAt, town)),
                            style = MaterialTheme.typography.bodySmall)
                    }
                    is LocalEvent -> {
                        Text(shortDate(entry.startsAt, town), style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary)
                        Text(entry.place, style = MaterialTheme.typography.bodySmall)
                    }
                    is Shop -> {
                        if (entry.address.isNotBlank()) Text(entry.address, style = MaterialTheme.typography.bodyMedium)
                        if (entry.description.isNotBlank()) Text(entry.description, maxLines = 2,
                            overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            favoriteButton?.invoke(entry, false)
        }
    }
}

@Composable
private fun ExploreScreen(
    town: Municipality, state: CatalogState, catalog: PublicCatalog?,
    kind: CatalogKind, query: String, focusSearch: Boolean, listState: LazyListState, modifier: Modifier,
    favoriteButton: FavoriteButton,
    onQuery: (String) -> Unit, onKind: (CatalogKind) -> Unit, onFocusConsumed: () -> Unit,
    onClear: () -> Unit, onDetail: (CatalogEntry) -> Unit, onRetry: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(focusSearch) {
        if (focusSearch) {
            focusRequester.requestFocus()
            onFocusConsumed()
        }
    }
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = query, onValueChange = onQuery, singleLine = true,
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            label = { Text(stringResource(R.string.v2_search_catalog)) },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            shape = RoundedCornerShape(14.dp)
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CatalogKind.entries.forEach { category ->
                FilterChip(selected = kind == category, onClick = { onKind(category) },
                    label = { Text(stringResource(category.label())) })
            }
        }
        if (state.failed) CatalogError(onRetry)
        else if (state.loading || catalog == null) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(3) { CatalogSkeleton() }
        }
        else {
            val matches = remember(catalog, kind, query) { catalog.matching(kind, query) }
            if (matches.isEmpty()) {
                EmptyCard(if (query.isBlank()) R.string.v2_empty_catalog else R.string.v2_catalog_no_results, kind.icon())
                if (query.isNotBlank() || kind != CatalogKind.ALL)
                    TextButton(onClick = onClear) { Text(stringResource(R.string.v2_clear_filters)) }
            } else LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(matches, key = { it.key() }) { entry ->
                    CatalogRow(entry, catalog, town, favoriteButton) { onDetail(entry) }
                }
            }
        }
    }
}

@Composable
internal fun EmptyCard(message: Int, icon: ImageVector) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(stringResource(message), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun CatalogSkeleton() {
    val loading = stringResource(R.string.v2_catalog_loading)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface)
            .semantics { contentDescription = loading }.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant))
        Box(Modifier.fillMaxWidth(0.65f).height(12.dp).clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant))
    }
}

@Composable
internal fun CatalogError(onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface)
            .padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(stringResource(R.string.v2_catalog_error), fontWeight = FontWeight.SemiBold)
        Text(stringResource(R.string.v2_municipalities_error_hint), style = MaterialTheme.typography.bodyMedium)
        Button(onClick = onRetry) { Text(stringResource(R.string.v2_retry)) }
    }
}

@Composable
internal fun offerPrice(offer: Offer): String {
    val locale = LocalConfiguration.current.locales[0]
    val price = offer.priceCents
    return if (price != null) {
        NumberFormat.getCurrencyInstance(locale).apply {
            currency = Currency.getInstance("EUR")
        }.format(BigDecimal.valueOf(price, 2))
    } else {
        stringResource(R.string.v2_percent_off, offer.percentOff ?: 0L)
    }
}

@Composable
internal fun shortDate(date: Instant, town: Municipality): String {
    val locale = LocalConfiguration.current.locales[0]
    return DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withLocale(locale).withZone(ZoneId.of(town.timeZone)).format(date)
}
