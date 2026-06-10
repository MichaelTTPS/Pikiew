package com.example.pikiew.ui.screens.perfil

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.pikiew.R
import com.example.pikiew.data.repository.AuthRepository
import com.example.pikiew.ui.screens.feed.FeedViewModel
import com.example.pikiew.ui.screens.feed.EventoCard
import com.example.pikiew.ui.screens.feed.OfertaCard
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritosScreen(
    navController: NavController,
    viewModel: FeedViewModel = viewModel()
) {
    val eventos by viewModel.eventos.collectAsState()
    val ofertas by viewModel.ofertas.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val currentUserId by viewModel.currentUserId.collectAsState()
    val rolUsuario by viewModel.rolUsuario.collectAsState()
    val comercioIdActual by viewModel.comercioId.collectAsState()

    var usuarioActual by remember { mutableStateOf<com.example.pikiew.data.model.Usuario?>(null) }
    val scope = rememberCoroutineScope()

    // Cargar el usuario para tener sus listas de IDs favoritos
    LaunchedEffect(currentUserId) {
        currentUserId?.let { uid ->
            usuarioActual = AuthRepository.obtenerUsuario(uid)
        }
    }

    // Filtrar las ofertas y eventos que están en la lista de favoritos
    val misOfertasFavoritas = ofertas.filter { usuarioActual?.favoritosOfertas?.contains(it.id) == true }
    val misEventosFavoritos = eventos.filter { usuarioActual?.favoritosEventos?.contains(it.id) == true }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.title_favoritos), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                }
            )
        }
    ) { padding ->
        if (misOfertasFavoritas.isEmpty() && misEventosFavoritos.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding).background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.Favorite, contentDescription = null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                    Spacer(Modifier.height(16.dp))
                    Text(stringResource(R.string.empty_favoritos), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).background(MaterialTheme.colorScheme.background),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (misEventosFavoritos.isNotEmpty()) {
                    item { Text(stringResource(R.string.tab_eventos), fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.primary) }
                    items(misEventosFavoritos) { evento ->
                        EventoCard(
                            evento = evento,
                            rolUsuario = rolUsuario,
                            isFavorito = true,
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

                if (misOfertasFavoritas.isNotEmpty()) {
                    item { Text(stringResource(R.string.tab_ofertas), fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp)) }
                    items(misOfertasFavoritas) { oferta ->
                        OfertaCard(
                            oferta = oferta,
                            comercioIdActual = comercioIdActual,
                            isFavorito = true,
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