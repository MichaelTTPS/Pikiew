package com.example.pikiew.ui.screens.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.pikiew.R
import com.example.pikiew.data.model.Evento
import com.example.pikiew.data.model.Noticia
import com.example.pikiew.data.model.Oferta
import com.example.pikiew.data.repository.AuthRepository
import com.example.pikiew.ui.navigation.Routes
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.example.pikiew.utils.shimmerBrush
import com.example.pikiew.utils.ShareUtils
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(
    navController: NavController,
    viewModel: FeedViewModel = viewModel()
) {
    val noticias by viewModel.noticias.collectAsState()
    val eventos by viewModel.eventos.collectAsState()
    val ofertas by viewModel.ofertas.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val rolUsuario by viewModel.rolUsuario.collectAsState()
    val comercioIdActual by viewModel.comercioId.collectAsState()
    val currentUserId by viewModel.currentUserId.collectAsState()
    
    var usuarioActual by remember { mutableStateOf<com.example.pikiew.data.model.Usuario?>(null) }
    val scope = rememberCoroutineScope()
    
    LaunchedEffect(currentUserId) {
        currentUserId?.let { uid ->
            usuarioActual = AuthRepository.obtenerUsuario(uid)
        }
    }

    var tabSeleccionado by remember { mutableStateOf(0) }
    val tabs = listOf(
        stringResource(R.string.tab_noticias),
        stringResource(R.string.tab_eventos),
        stringResource(R.string.tab_ofertas)
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.app_name),
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                },
                actions = {
                    IconButton(onClick = { navController.navigate(Routes.PERFIL) }) {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = stringResource(R.string.nav_perfil),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp
            ) {
                NavigationBarItem(
                    selected = true,
                    onClick = { },
                    icon = { Icon(Icons.Filled.Home, contentDescription = stringResource(R.string.nav_feed)) },
                    label = { Text(stringResource(R.string.nav_feed)) }
                )
                NavigationBarItem(
                    selected = false,
                    onClick = { navController.navigate(Routes.COMERCIOS) },
                    icon = { Icon(Icons.Filled.Store, contentDescription = stringResource(R.string.nav_comercios)) },
                    label = { Text(stringResource(R.string.nav_comercios)) }
                )
                NavigationBarItem(
                    selected = false,
                    onClick = { navController.navigate(Routes.CHAT_LIST) },
                    icon = { Icon(Icons.Filled.Chat, contentDescription = stringResource(R.string.nav_chat)) },
                    label = { Text(stringResource(R.string.nav_chat)) }
                )
                NavigationBarItem(
                    selected = false,
                    onClick = { navController.navigate(Routes.PERFIL) },
                    icon = { Icon(Icons.Filled.Person, contentDescription = stringResource(R.string.nav_perfil)) },
                    label = { Text(stringResource(R.string.nav_perfil)) }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Tabs
            TabRow(
                selectedTabIndex = tabSeleccionado,
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.primary
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = tabSeleccionado == index,
                        onClick = { tabSeleccionado = index },
                        text = {
                            Text(
                                text = title,
                                fontWeight = if (tabSeleccionado == index)
                                    FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    )
                }
            }

            PullToRefreshBox(
                isRefreshing = isLoading,
                onRefresh = { viewModel.cargarDatos() },
                modifier = Modifier.fillMaxSize()
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (isLoading && (noticias.isEmpty() && eventos.isEmpty() && ofertas.isEmpty())) {
                        items(5) { SkeletonCard() }
                    } else {
                        when (tabSeleccionado) {
                            0 -> {
                                if (noticias.isEmpty()) {
                                    item { EmptyState(stringResource(R.string.empty_noticias)) }
                                } else {
                                    items(noticias) { noticia ->
                                        NoticiaCard(
                                            noticia = noticia,
                                            rolUsuario = rolUsuario,
                                            onEliminar = { viewModel.eliminarNoticia(it) }
                                        )
                                    }
                                }
                            }
                            1 -> {
                                if (eventos.isEmpty()) {
                                    item { EmptyState(stringResource(R.string.empty_eventos)) }
                                } else {
                                    items(eventos) { evento ->
                                        val isFav = usuarioActual?.favoritosEventos?.contains(evento.id) == true
                                        EventoCard(
                                            evento = evento,
                                            rolUsuario = rolUsuario,
                                            isFavorito = isFav,
                                            onToggleFavorito = {
                                                scope.launch {
                                                    currentUserId?.let { uid ->
                                                        AuthRepository.toggleFavorito(uid, it, "EVENTO")
                                                        usuarioActual = AuthRepository.obtenerUsuario(uid)
                                                    }
                                                }
                                            },
                                            onEliminar = { viewModel.eliminarEvento(it) }
                                        )
                                    }
                                }
                            }
                            2 -> {
                                if (ofertas.isEmpty()) {
                                    item { EmptyState(stringResource(R.string.empty_ofertas)) }
                                } else {
                                    items(ofertas) { oferta ->
                                        val isFav = usuarioActual?.favoritosOfertas?.contains(oferta.id) == true
                                        OfertaCard(
                                            oferta = oferta,
                                            comercioIdActual = comercioIdActual,
                                            isFavorito = isFav,
                                            onToggleFavorito = {
                                                scope.launch {
                                                    currentUserId?.let { uid ->
                                                        AuthRepository.toggleFavorito(uid, it, "OFERTA")
                                                        usuarioActual = AuthRepository.obtenerUsuario(uid)
                                                    }
                                                }
                                            },
                                            onEliminar = { viewModel.eliminarOferta(it) }
                                        )
                                    }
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
fun SkeletonCard() {
    Card(
        modifier = Modifier.fillMaxWidth().height(120.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Box(modifier = Modifier.fillMaxSize().background(shimmerBrush()))
    }
}

@Composable
fun NoticiaCard(
    noticia: Noticia,
    rolUsuario: String?,
    onEliminar: (String) -> Unit
) {
    var mostrarDialogo by remember { mutableStateOf(false) }
    val context = LocalContext.current

    if (mostrarDialogo) {
        AlertDialog(
            onDismissRequest = { mostrarDialogo = false },
            title = { Text(stringResource(R.string.delete_news_title)) },
            text = { Text(stringResource(R.string.delete_news_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    onEliminar(noticia.id)
                    mostrarDialogo = false
                }) {
                    Text(stringResource(R.string.delete_confirm_button), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarDialogo = false }) {
                    Text(stringResource(R.string.cancel_button))
                }
            }
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column {
            if (!noticia.imagenUrl.isNullOrBlank()) {
                AsyncImage(
                    model = noticia.imagenUrl,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)),
                    contentScale = ContentScale.Crop
                )
            }
            
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!noticia.autorFotoUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = noticia.autorFotoUrl,
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Icon(
                                    imageVector = if (noticia.tipo.name == "AYUNTAMIENTO") Icons.Filled.AccountBalance else Icons.Filled.Person,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (noticia.tipo.name == "AYUNTAMIENTO") 
                                stringResource(R.string.ayuntamiento_label) else stringResource(R.string.neighbor_prefix, noticia.autorNombre),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    
                    Row {
                        // Botón Compartir Noticia
                        IconButton(
                            onClick = {
                                ShareUtils.compartirPublicacion(
                                    context = context,
                                    titulo = noticia.titulo,
                                    mensaje = "Noticia oficial de Orduña: ${noticia.titulo}\n\n${noticia.contenido}",
                                    url = noticia.imagenUrl
                                )
                            },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = "Compartir",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        
                        if (rolUsuario == "AYUNTAMIENTO") {
                            Spacer(modifier = Modifier.width(8.dp))
                            IconButton(
                                onClick = { mostrarDialogo = true },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = noticia.titulo,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = noticia.contenido,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    maxLines = 5
                )
            }
        }
    }
}

@Composable
fun EventoCard(
    evento: Evento,
    rolUsuario: String?,
    isFavorito: Boolean = false,
    onToggleFavorito: (String) -> Unit = {},
    onEliminar: (String) -> Unit
) {
    var mostrarDialogo by remember { mutableStateOf(false) }
    val context = LocalContext.current

    if (mostrarDialogo) {
        AlertDialog(
            onDismissRequest = { mostrarDialogo = false },
            title = { Text(stringResource(R.string.delete_event_title)) },
            text = { Text(stringResource(R.string.delete_event_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    onEliminar(evento.id)
                    mostrarDialogo = false
                }) {
                    Text(stringResource(R.string.delete_confirm_button), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarDialogo = false }) {
                    Text(stringResource(R.string.cancel_button))
                }
            }
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column {
            if (evento.imagenUrl.isNotBlank()) {
                AsyncImage(
                    model = evento.imagenUrl,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)),
                    contentScale = ContentScale.Crop
                )
            }
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                    val fechaStr = sdf.format(evento.fechaEvento.toDate())
                    
                    Text(
                        text = "📅 $fechaStr - ${evento.lugar}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                    
                    Row {
                        // Botón Compartir Evento
                        IconButton(onClick = {
                            ShareUtils.compartirPublicacion(
                                context = context,
                                titulo = evento.titulo,
                                mensaje = "¡No te pierdas este evento en Orduña!: ${evento.titulo}\n📍 Lugar: ${evento.lugar}\n📅 Fecha: $fechaStr\n\n${evento.descripcion}",
                                url = evento.imagenUrl
                            )
                        }, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = "Compartir",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        
                        IconButton(onClick = { onToggleFavorito(evento.id) }, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = if (isFavorito) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = null,
                                tint = if (isFavorito) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                        }
                        if (rolUsuario == "AYUNTAMIENTO") {
                            IconButton(
                                onClick = { mostrarDialogo = true },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = evento.titulo,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = evento.descripcion,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    maxLines = 3
                )
            }
        }
    }
}

@Composable
fun OfertaCard(
    oferta: Oferta,
    comercioIdActual: String?,
    isFavorito: Boolean = false,
    onToggleFavorito: (String) -> Unit = {},
    onEliminar: (String) -> Unit
) {
    var mostrarDialogo by remember { mutableStateOf(false) }
    val context = LocalContext.current

    if (mostrarDialogo) {
        AlertDialog(
            onDismissRequest = { mostrarDialogo = false },
            title = { Text(stringResource(R.string.delete_offer_title)) },
            text = { Text(stringResource(R.string.delete_offer_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    onEliminar(oferta.id)
                    mostrarDialogo = false
                }) {
                    Text(stringResource(R.string.delete_confirm_button), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarDialogo = false }) {
                    Text(stringResource(R.string.cancel_button))
                }
            }
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column {
            if (oferta.imagenUrl.isNotBlank()) {
                AsyncImage(
                    model = oferta.imagenUrl,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)),
                    contentScale = ContentScale.Crop
                )
            }
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "🏪 ${oferta.comercioNombre}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                    
                    Row {
                        // Botón Compartir Oferta
                        IconButton(onClick = {
                            ShareUtils.compartirPublicacion(
                                context = context,
                                titulo = oferta.titulo,
                                mensaje = "¡Mira qué oferta en ${oferta.comercioNombre}!\n🔥 ${oferta.titulo}: ${oferta.precio}€\n\n${oferta.descripcion}",
                                url = oferta.imagenUrl
                            )
                        }, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = "Compartir",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        IconButton(onClick = { onToggleFavorito(oferta.id) }, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = if (isFavorito) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = null,
                                tint = if (isFavorito) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                        }
                        if (comercioIdActual != null && oferta.comercioId == comercioIdActual) {
                            IconButton(
                                onClick = { mostrarDialogo = true },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = oferta.titulo,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = oferta.descripcion,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    maxLines = 3
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${oferta.precio} €",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun EmptyState(mensaje: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = mensaje,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
        )
    }
}
