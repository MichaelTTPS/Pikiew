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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.example.pikiew.R
import com.example.pikiew.data.repository.CloudinaryRepository
import com.example.pikiew.utils.ImageUtils
import com.google.firebase.Timestamp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PanelAyuntamientoScreen(
    navController: NavController,
    viewModel: PanelViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var tabSeleccionado by remember { mutableStateOf(0) }
    val tabs = listOf(stringResource(R.string.tab_avisos), stringResource(R.string.tab_eventos))

    // Estado aviso
    var tituloAviso by remember { mutableStateOf("") }
    var contenidoAviso by remember { mutableStateOf("") }
    var imagenAvisoUri by remember { mutableStateOf<Uri?>(null) }

    // Estado evento
    var tituloEvento by remember { mutableStateOf("") }
    var descripcionEvento by remember { mutableStateOf("") }
    var lugarEvento by remember { mutableStateOf("") }
    var fechaSeleccionada by remember { mutableStateOf(Calendar.getInstance()) }
    var imagenEventoUri by remember { mutableStateOf<Uri?>(null) }
    var isSubiendoImagen by remember { mutableStateOf(false) }

    // Diálogos de selección
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cloudinaryRepository = CloudinaryRepository

    val datePickerState = rememberDatePickerState()
    val timePickerState = rememberTimePickerState()

    val imagenAvisoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? -> imagenAvisoUri = uri }

    val imagenEventoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? -> imagenEventoUri = uri }

    LaunchedEffect(uiState.isSuccess) {
        if (uiState.isSuccess) {
            tituloAviso = ""; contenidoAviso = ""; imagenAvisoUri = null
            tituloEvento = ""; descripcionEvento = ""; lugarEvento = ""; imagenEventoUri = null
            fechaSeleccionada = Calendar.getInstance()
            viewModel.resetState()
        }
    }

    // Lógica para el DatePicker
    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let {
                        val cal = Calendar.getInstance()
                        cal.timeInMillis = it
                        fechaSeleccionada.set(Calendar.YEAR, cal.get(Calendar.YEAR))
                        fechaSeleccionada.set(Calendar.MONTH, cal.get(Calendar.MONTH))
                        fechaSeleccionada.set(Calendar.DAY_OF_MONTH, cal.get(Calendar.DAY_OF_MONTH))
                    }
                    showDatePicker = false
                    showTimePicker = true
                }) { Text("Siguiente") }
            }
        ) { DatePicker(state = datePickerState) }
    }

    // Lógica para el TimePicker
    if (showTimePicker) {
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    fechaSeleccionada.set(Calendar.HOUR_OF_DAY, timePickerState.hour)
                    fechaSeleccionada.set(Calendar.MINUTE, timePickerState.minute)
                    showTimePicker = false
                }) { Text("Aceptar") }
            },
            text = { TimePicker(state = timePickerState) }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.title_panel_ayto), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding).background(MaterialTheme.colorScheme.background)
        ) {
            TabRow(selectedTabIndex = tabSeleccionado) {
                tabs.forEachIndexed { index, title ->
                    Tab(selected = tabSeleccionado == index, onClick = { tabSeleccionado = index }, text = { Text(title) })
                }
            }

            Column(modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp).verticalScroll(rememberScrollState())) {
                Spacer(modifier = Modifier.height(24.dp))

                when (tabSeleccionado) {
                    0 -> { // Avisos
                        Text(stringResource(R.string.publish_aviso_title), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        Box(
                            modifier = Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)).clickable { imagenAvisoLauncher.launch("image/*") },
                            contentAlignment = Alignment.Center
                        ) {
                            if (imagenAvisoUri != null) AsyncImage(model = imagenAvisoUri, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            else Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        OutlinedTextField(value = tituloAviso, onValueChange = { tituloAviso = it }, label = { Text(stringResource(R.string.aviso_title_hint)) }, modifier = Modifier.fillMaxWidth())
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(value = contenidoAviso, onValueChange = { contenidoAviso = it }, label = { Text(stringResource(R.string.aviso_content_hint)) }, modifier = Modifier.fillMaxWidth().height(120.dp))
                        
                        Spacer(modifier = Modifier.height(24.dp))
                        Button(
                            onClick = {
                                scope.launch {
                                    isSubiendoImagen = true
                                    var url = ""
                                    if (imagenAvisoUri != null) {
                                        val file = ImageUtils.uriToFile(context, imagenAvisoUri!!)
                                        file?.let { url = cloudinaryRepository.subirImagen(it).getOrNull() ?: "" }
                                    }
                                    viewModel.publicarAviso(tituloAviso, contenidoAviso, url)
                                    isSubiendoImagen = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            enabled = !uiState.isLoading && tituloAviso.isNotBlank()
                        ) {
                            if (uiState.isLoading || isSubiendoImagen) CircularProgressIndicator(modifier = Modifier.size(20.dp))
                            else Text(stringResource(R.string.publish_button))
                        }
                    }

                    1 -> { // Eventos
                        Text(stringResource(R.string.publish_evento_title), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(16.dp))

                        Box(
                            modifier = Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)).clickable { imagenEventoLauncher.launch("image/*") },
                            contentAlignment = Alignment.Center
                        ) {
                            if (imagenEventoUri != null) AsyncImage(model = imagenEventoUri, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            else Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        OutlinedTextField(value = tituloEvento, onValueChange = { tituloEvento = it }, label = { Text(stringResource(R.string.event_title_hint)) }, modifier = Modifier.fillMaxWidth())
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(value = descripcionEvento, onValueChange = { descripcionEvento = it }, label = { Text(stringResource(R.string.event_desc_hint)) }, modifier = Modifier.fillMaxWidth())
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(value = lugarEvento, onValueChange = { lugarEvento = it }, label = { Text(stringResource(R.string.event_place_hint)) }, modifier = Modifier.fillMaxWidth())
                        
                        Spacer(modifier = Modifier.height(12.dp))
                        
                        // Selector de Fecha y Hora REAL
                        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                        OutlinedTextField(
                            value = sdf.format(fechaSeleccionada.time),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Fecha y Hora del evento") },
                            leadingIcon = { Icon(Icons.Filled.CalendarMonth, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth().clickable { showDatePicker = true },
                            enabled = false,
                            colors = OutlinedTextFieldDefaults.colors(
                                disabledTextColor = MaterialTheme.colorScheme.onSurface,
                                disabledBorderColor = MaterialTheme.colorScheme.outline,
                                disabledLeadingIconColor = MaterialTheme.colorScheme.primary,
                                disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )

                        Spacer(modifier = Modifier.height(24.dp))
                        Button(
                            onClick = {
                                scope.launch {
                                    isSubiendoImagen = true
                                    var url = ""
                                    if (imagenEventoUri != null) {
                                        val file = ImageUtils.uriToFile(context, imagenEventoUri!!)
                                        file?.let { url = cloudinaryRepository.subirImagen(it).getOrNull() ?: "" }
                                    }
                                    viewModel.publicarEvento(tituloEvento, descripcionEvento, lugarEvento, Timestamp(fechaSeleccionada.time), url)
                                    isSubiendoImagen = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            enabled = !uiState.isLoading && tituloEvento.isNotBlank()
                        ) {
                            if (uiState.isLoading || isSubiendoImagen) CircularProgressIndicator(modifier = Modifier.size(20.dp))
                            else Text(stringResource(R.string.publish_button))
                        }
                    }
                }
                
                if (uiState.isSuccess) {
                    Text("¡Publicado con éxito!", color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 16.dp))
                }
                Spacer(modifier = Modifier.height(40.dp))
            }
        }
    }
}
