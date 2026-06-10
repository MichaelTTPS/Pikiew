package com.example.pikiew.ui.screens.panel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pikiew.data.model.Comercio
import com.example.pikiew.data.model.Evento
import com.example.pikiew.data.model.Noticia
import com.example.pikiew.data.model.Oferta
import com.example.pikiew.data.model.TipoNoticia
import com.example.pikiew.data.repository.EventoRepository
import com.example.pikiew.data.repository.NoticiaRepository
import com.example.pikiew.data.repository.OfertaRepository
import com.example.pikiew.data.repository.AuthRepository
import com.example.pikiew.data.repository.ComercioRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.example.pikiew.utils.Constants

data class PanelUiState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val isSuccess: Boolean = false,
    val comercioId: String = "",
    val comercioNombre: String = "",
    val comercioActual: Comercio? = null
)

class PanelViewModel : ViewModel() {

    private val noticiaRepository = NoticiaRepository
    private val eventoRepository = EventoRepository
    private val ofertaRepository = OfertaRepository
    private val authRepository = AuthRepository
    private val comercioRepository = ComercioRepository
    private val auth = FirebaseAuth.getInstance()

    private val _uiState = MutableStateFlow(PanelUiState())
    val uiState: StateFlow<PanelUiState> = _uiState.asStateFlow()

    init {
        cargarDatosComercio()
    }

    private fun cargarDatosComercio() {
        viewModelScope.launch {
            val uid = auth.currentUser?.uid ?: return@launch
            val comercio = authRepository.obtenerComercioDelUsuario(uid)
            if (comercio != null) {
                _uiState.value = _uiState.value.copy(
                    comercioId = comercio.id,
                    comercioNombre = comercio.nombre,
                    comercioActual = comercio
                )
            }
        }
    }

    fun actualizarPerfilComercio(comercioEditado: Comercio) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            val resultado = comercioRepository.actualizarComercio(comercioEditado)
            if (resultado.isSuccess) {
                _uiState.value = _uiState.value.copy(
                    isSuccess = true, 
                    isLoading = false,
                    comercioActual = comercioEditado,
                    comercioNombre = comercioEditado.nombre
                )
            } else {
                _uiState.value = _uiState.value.copy(
                    error = resultado.exceptionOrNull()?.message, 
                    isLoading = false
                )
            }
        }
    }

    fun publicarOferta(
        titulo: String,
        descripcion: String,
        precio: Double,
        imagenUrl: String = ""
    ) {
        viewModelScope.launch {
            val currentId = _uiState.value.comercioId
            val currentNombre = _uiState.value.comercioNombre
            
            if (currentId.isBlank()) {
                _uiState.value = _uiState.value.copy(error = "No se encontró el ID de tu comercio")
                return@launch
            }

            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            val oferta = Oferta(
                titulo = titulo,
                descripcion = descripcion,
                precio = precio,
                comercioId = currentId,
                comercioNombre = currentNombre,
                imagenUrl = imagenUrl,
                fechaCreacion = Timestamp.now(),
                activa = true
            )
            val resultado = ofertaRepository.publicarOferta(oferta)
            if (resultado.isSuccess) {
                _uiState.value = _uiState.value.copy(isSuccess = true, isLoading = false)
            } else {
                _uiState.value = _uiState.value.copy(error = resultado.exceptionOrNull()?.message, isLoading = false)
            }
        }
    }

    fun publicarAviso(titulo: String, contenido: String, imagenUrl: String = "") {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            val uid = auth.currentUser?.uid ?: ""
            val noticia = Noticia(
                titulo = titulo,
                contenido = contenido,
                imagenUrl = imagenUrl,
                autorId = uid,
                autorNombre = "Ayuntamiento",
                tipo = TipoNoticia.AYUNTAMIENTO,
                municipioId = Constants.MUNICIPIO_ID,
                fechaCreacion = Timestamp.now()
            )
            val resultado = noticiaRepository.publicarNoticia(noticia)
            if (resultado.isSuccess) {
                _uiState.value = _uiState.value.copy(isSuccess = true, isLoading = false)
            } else {
                _uiState.value = _uiState.value.copy(error = resultado.exceptionOrNull()?.message, isLoading = false)
            }
        }
    }

    fun publicarEvento(
        titulo: String,
        descripcion: String,
        lugar: String,
        fechaEvento: Timestamp,
        imagenUrl: String = ""
    ) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            val uid = auth.currentUser?.uid ?: ""
            val evento = Evento(
                titulo = titulo,
                descripcion = descripcion,
                lugar = lugar,
                imagenUrl = imagenUrl,
                organizadorId = uid,
                organizadorNombre = "Ayuntamiento",
                municipioId = Constants.MUNICIPIO_ID,
                fechaEvento = fechaEvento,
                fechaCreacion = Timestamp.now()
            )
            val resultado = eventoRepository.publicarEvento(evento)
            if (resultado.isSuccess) {
                _uiState.value = _uiState.value.copy(isSuccess = true, isLoading = false)
            } else {
                _uiState.value = _uiState.value.copy(error = resultado.exceptionOrNull()?.message, isLoading = false)
            }
        }
    }

    fun resetState() {
        val current = _uiState.value
        _uiState.value = PanelUiState(
            comercioId = current.comercioId,
            comercioNombre = current.comercioNombre,
            comercioActual = current.comercioActual
        )
    }
}
