package com.example.pikiew.ui.screens.panel

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.example.pikiew.R
import com.example.pikiew.data.model.Comercio
import com.example.pikiew.data.repository.CloudinaryRepository
import com.example.pikiew.utils.ImageUtils
import com.example.pikiew.utils.ValidationUtils
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PanelComercioScreen(
    navController: NavController,
    viewModel: PanelViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var tabSeleccionada by remember { mutableStateOf(0) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cloudinaryRepository = CloudinaryRepository

    // Estados para Nueva Oferta
    var tituloOferta by remember { mutableStateOf("") }
    var descOferta by remember { mutableStateOf("") }
    var precioOferta by remember { mutableStateOf("") }
    var imagenOfertaUri by remember { mutableStateOf<Uri?>(null) }
    var isSubiendoImagen by remember { mutableStateOf(false) }

    // Estados para Editar Perfil
    var editNombre by remember { mutableStateOf("") }
    var editDesc by remember { mutableStateOf("") }
    var editCat by remember { mutableStateOf("") }
    var editDir by remember { mutableStateOf("") }
    var editTlf by remember { mutableStateOf("") }
    var editHorario by remember { mutableStateOf("") }
    var editImagenUri by remember { mutableStateOf<Uri?>(null) }

    // Validaciones
    val isPriceValid = precioOferta.isBlank() || ValidationUtils.isValidPrice(precioOferta)
    val isPhoneValid = editTlf.isBlank() || ValidationUtils.isValidPhone(editTlf)

    // Cargar datos actuales cuando el comercio esté disponible
    LaunchedEffect(uiState.comercioActual) {
        uiState.comercioActual?.let { comercio ->
            editNombre = comercio.nombre
            editDesc = comercio.descripcion
            editCat = comercio.categoria
            editDir = comercio.direccion
            editTlf = comercio.telefono
            editHorario = comercio.horario
        }
    }

    val offerImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? -> imagenOfertaUri = uri }

    val profileImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? -> editImagenUri = uri }

    LaunchedEffect(uiState.isSuccess) {
        if (uiState.isSuccess) {
            tituloOferta = ""
            descOferta = ""
            precioOferta = ""
            imagenOfertaUri = null
            editImagenUri = null
            viewModel.resetState()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.title_panel_comercio), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Tabs: Ofertas / Perfil
            TabRow(
                selectedTabIndex = tabSeleccionada,
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.primary
            ) {
                Tab(
                    selected = tabSeleccionada == 0,
                    onClick = { tabSeleccionada = 0 },
                    text = { Text(stringResource(R.string.tab_ofertas)) }
                )
                Tab(
                    selected = tabSeleccionada == 1,
                    onClick = { tabSeleccionada = 1 },
                    text = { Text(stringResource(R.string.nav_perfil)) }
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Spacer(modifier = Modifier.height(24.dp))

                if (tabSeleccionada == 0) {
                    // SECCIÓN: PUBLICAR OFERTA
                    Text(stringResource(R.string.publish_offer_title), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.publish_offer_desc), fontSize = 13.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f))
                    
                    Spacer(modifier = Modifier.height(24.dp))

                    // Selector Imagen Oferta
                    Box(
                        modifier = Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)).clickable { offerImageLauncher.launch("image/*") },
                        contentAlignment = Alignment.Center
                    ) {
                        if (imagenOfertaUri != null) {
                            AsyncImage(model = imagenOfertaUri, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
                                Text(stringResource(R.string.add_image_offer), color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(value = tituloOferta, onValueChange = { tituloOferta = it }, label = { Text(stringResource(R.string.offer_title_hint)) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(value = descOferta, onValueChange = { descOferta = it }, label = { Text(stringResource(R.string.event_desc_hint)) }, modifier = Modifier.fillMaxWidth().height(100.dp), shape = RoundedCornerShape(12.dp))
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = precioOferta, 
                        onValueChange = { if (it.all { char -> char.isDigit() || char == '.' }) precioOferta = it }, 
                        label = { Text(stringResource(R.string.offer_price_hint)) }, 
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), 
                        modifier = Modifier.fillMaxWidth(), 
                        shape = RoundedCornerShape(12.dp),
                        isError = !isPriceValid,
                        supportingText = {
                            if (!isPriceValid) {
                                Text(stringResource(R.string.err_invalid_price))
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    Button(
                        onClick = {
                            scope.launch {
                                isSubiendoImagen = true
                                var url = ""
                                if (imagenOfertaUri != null) {
                                    val file = ImageUtils.uriToFile(context, imagenOfertaUri!!)
                                    file?.let { url = cloudinaryRepository.subirImagen(it).getOrNull() ?: "" }
                                }
                                isSubiendoImagen = false
                                viewModel.publicarOferta(tituloOferta, descOferta, precioOferta.toDoubleOrNull() ?: 0.0, url)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(12.dp),
                        enabled = !uiState.isLoading && !isSubiendoImagen && 
                                  tituloOferta.isNotBlank() && 
                                  uiState.comercioId.isNotBlank() && 
                                  ValidationUtils.isValidPrice(precioOferta)
                    ) {
                        if (uiState.isLoading || isSubiendoImagen) CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
                        else Text(stringResource(R.string.publish_button), fontWeight = FontWeight.Bold)
                    }

                } else {
                    // SECCIÓN: EDITAR PERFIL
                    Text("Editar información del comercio", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("Actualiza tus datos para que los vecinos te encuentren", fontSize = 13.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f))

                    Spacer(modifier = Modifier.height(24.dp))

                    // Imagen Perfil
                    Box(
                        modifier = Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)).clickable { profileImageLauncher.launch("image/*") },
                        contentAlignment = Alignment.Center
                    ) {
                        if (editImagenUri != null) {
                            AsyncImage(model = editImagenUri, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        } else if (!uiState.comercioActual?.imagenUrl.isNullOrBlank()) {
                            AsyncImage(model = uiState.comercioActual?.imagenUrl, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        } else {
                            Icon(Icons.Filled.Store, contentDescription = null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(value = editNombre, onValueChange = { editNombre = it }, label = { Text("Nombre del comercio") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(value = editCat, onValueChange = { editCat = it }, label = { Text("Categoría") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(value = editDesc, onValueChange = { editDesc = it }, label = { Text("Descripción") }, modifier = Modifier.fillMaxWidth().height(100.dp), shape = RoundedCornerShape(12.dp))
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(value = editDir, onValueChange = { editDir = it }, label = { Text("Dirección") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = editTlf, 
                        onValueChange = { if (it.length <= 9 && it.all { c -> c.isDigit() }) editTlf = it }, 
                        label = { Text("Teléfono") }, 
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), 
                        modifier = Modifier.fillMaxWidth(), 
                        shape = RoundedCornerShape(12.dp),
                        isError = !isPhoneValid,
                        supportingText = {
                            if (!isPhoneValid) {
                                Text(stringResource(R.string.err_invalid_phone))
                            }
                        }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(value = editHorario, onValueChange = { editHorario = it }, label = { Text("Horario") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))

                    Spacer(modifier = Modifier.height(24.dp))

                    Button(
                        onClick = {
                            scope.launch {
                                isSubiendoImagen = true
                                var url = uiState.comercioActual?.imagenUrl ?: ""
                                if (editImagenUri != null) {
                                    val file = ImageUtils.uriToFile(context, editImagenUri!!)
                                    file?.let { url = cloudinaryRepository.subirImagen(it).getOrNull() ?: url }
                                }
                                isSubiendoImagen = false
                                uiState.comercioActual?.let {
                                    val editado = it.copy(nombre = editNombre, descripcion = editDesc, categoria = editCat, direccion = editDir, telefono = editTlf, horario = editHorario, imagenUrl = url)
                                    viewModel.actualizarPerfilComercio(editado)
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(12.dp),
                        enabled = !uiState.isLoading && !isSubiendoImagen && 
                                  editNombre.isNotBlank() && 
                                  ValidationUtils.isValidPhone(editTlf)
                    ) {
                        if (uiState.isLoading || isSubiendoImagen) CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
                        else Text(stringResource(R.string.save_button), fontWeight = FontWeight.Bold)
                    }
                }

                if (uiState.error != null) {
                    Text(uiState.error!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
                }

                if (uiState.isSuccess) {
                    Text("¡Cambios guardados con éxito!", color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp))
                }

                Spacer(modifier = Modifier.height(40.dp))
            }
        }
    }
}
