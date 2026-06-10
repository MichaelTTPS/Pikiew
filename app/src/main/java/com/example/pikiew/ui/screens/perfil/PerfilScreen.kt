package com.example.pikiew.ui.screens.perfil

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.example.pikiew.R
import com.example.pikiew.data.model.Rol
import com.example.pikiew.data.model.Usuario
import com.example.pikiew.data.repository.AuthRepository
import com.example.pikiew.data.repository.CloudinaryRepository
import com.example.pikiew.ui.navigation.Routes
import com.example.pikiew.utils.ImageUtils
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PerfilScreen(navController: NavController) {
    val auth = FirebaseAuth.getInstance()
    val currentUser = auth.currentUser
    var mostrarDialogo by remember { mutableStateOf(false) }
    var usuarioData by remember { mutableStateOf<Usuario?>(null) }
    var isSubiendoFoto by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val repository = AuthRepository
    val cloudinaryRepository = CloudinaryRepository

    // Cargar datos del usuario
    LaunchedEffect(currentUser?.uid) {
        currentUser?.uid?.let { uid ->
            usuarioData = repository.obtenerUsuario(uid)
        }
    }

    val imageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            scope.launch {
                isSubiendoFoto = true
                val file = ImageUtils.uriToFile(context, it)
                if (file != null) {
                    val uploadResult = cloudinaryRepository.subirImagen(file)
                    if (uploadResult.isSuccess) {
                        val fotoUrl = uploadResult.getOrNull() ?: ""
                        val updateResult = repository.actualizarFotoPerfil(currentUser?.uid ?: "", fotoUrl)
                        if (updateResult.isSuccess) {
                            usuarioData = usuarioData?.copy(fotoUrl = fotoUrl)
                            Toast.makeText(context, "Foto de perfil actualizada", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                isSubiendoFoto = false
            }
        }
    }

    if (mostrarDialogo) {
        AlertDialog(
            onDismissRequest = { mostrarDialogo = false },
            title = { Text(stringResource(R.string.logout_title)) },
            text = { Text(stringResource(R.string.logout_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    auth.signOut()
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(0) { inclusive = true }
                    }
                }) {
                    Text(stringResource(R.string.logout_yes), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarDialogo = false }) {
                    Text(stringResource(R.string.cancel_button))
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.title_perfil), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 24.dp)
                .background(MaterialTheme.colorScheme.background),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(32.dp))

            // Avatar con opción de cambiar foto
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
                    .clickable { imageLauncher.launch("image/*") },
                contentAlignment = Alignment.Center
            ) {
                if (isSubiendoFoto) {
                    CircularProgressIndicator(modifier = Modifier.size(30.dp))
                } else if (!usuarioData?.fotoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = usuarioData?.fotoUrl,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Person,
                        contentDescription = null,
                        modifier = Modifier.size(50.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp),
                    contentAlignment = Alignment.BottomEnd
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = CircleShape,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            Icons.Filled.PhotoCamera,
                            contentDescription = null,
                            modifier = Modifier.padding(6.dp).size(14.dp),
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = currentUser?.email ?: stringResource(R.string.no_email),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )

            val rolTexto = when (usuarioData?.rol) {
                Rol.COMERCIO -> stringResource(R.string.badge_comercio)
                Rol.AYUNTAMIENTO -> stringResource(R.string.badge_ayto)
                else -> stringResource(R.string.badge_neighbor)
            }
            Text(
                text = rolTexto,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                modifier = Modifier.padding(top = 4.dp)
            )

            Spacer(modifier = Modifier.height(40.dp))

            // Opciones
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column {
                    // OPCIÓN FAVORITOS
                    PerfilOpcion(
                        icono = Icons.Filled.Favorite,
                        titulo = stringResource(R.string.opt_favoritos),
                        onClick = { navController.navigate(Routes.PERFIL_FAVORITOS) }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                    
                    PerfilOpcion(
                        icono = Icons.Filled.Notifications,
                        titulo = stringResource(R.string.opt_notifications),
                        onClick = { navController.navigate(Routes.PERFIL_NOTIFICACIONES) }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                    PerfilOpcion(
                        icono = Icons.Filled.Lock,
                        titulo = stringResource(R.string.opt_privacy),
                        onClick = { navController.navigate(Routes.PERFIL_PRIVACIDAD) }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                    PerfilOpcion(
                        icono = Icons.Filled.Info,
                        titulo = stringResource(R.string.opt_about),
                        onClick = { navController.navigate(Routes.PERFIL_ACERCA_DE) }
                    )

                    if (usuarioData?.rol == Rol.COMERCIO) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        PerfilOpcion(
                            icono = Icons.Filled.Store,
                            titulo = stringResource(R.string.opt_panel_comercio),
                            onClick = { navController.navigate(Routes.PANEL_COMERCIO) }
                        )
                    }

                    if (usuarioData?.rol == Rol.AYUNTAMIENTO) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        PerfilOpcion(
                            icono = Icons.Filled.AccountBalance,
                            titulo = stringResource(R.string.opt_panel_ayto),
                            onClick = { navController.navigate(Routes.PANEL_AYUNTAMIENTO) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            OutlinedButton(
                onClick = { mostrarDialogo = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) {
                Icon(
                    imageVector = Icons.Filled.ExitToApp,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.logout_title),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun PerfilOpcion(
    icono: androidx.compose.ui.graphics.vector.ImageVector,
    titulo: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icono,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = titulo,
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
        )
    }
}
