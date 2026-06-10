package com.example.pikiew.ui.screens.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pikiew.data.model.Evento
import com.example.pikiew.data.model.Noticia
import com.example.pikiew.data.model.Oferta
import com.example.pikiew.data.repository.AuthRepository
import com.example.pikiew.data.repository.EventoRepository
import com.example.pikiew.data.repository.NoticiaRepository
import com.example.pikiew.data.repository.OfertaRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class FeedViewModel : ViewModel() {

    private val noticiaRepository = NoticiaRepository
    private val eventoRepository = EventoRepository
    private val ofertaRepository = OfertaRepository
    private val authRepository = AuthRepository

    private val _noticias = MutableStateFlow<List<Noticia>>(emptyList())
    val noticias: StateFlow<List<Noticia>> = _noticias

    private val _eventos = MutableStateFlow<List<Evento>>(emptyList())
    val eventos: StateFlow<List<Evento>> = _eventos

    private val _ofertas = MutableStateFlow<List<Oferta>>(emptyList())
    val ofertas: StateFlow<List<Oferta>> = _ofertas

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _rolUsuario = MutableStateFlow<String?>(null)
    val rolUsuario: StateFlow<String?> = _rolUsuario

    private val _currentUserId = MutableStateFlow<String?>(null)
    val currentUserId: StateFlow<String?> = _currentUserId

    private val _comercioId = MutableStateFlow<String?>(null)
    val comercioId: StateFlow<String?> = _comercioId

    // Cache local para fotos de perfil de autores para evitar peticiones repetidas
    private val autorFotosCache = mutableMapOf<String, String>()

    init {
        val auth = FirebaseAuth.getInstance()
        _currentUserId.value = auth.currentUser?.uid
        cargarDatos()
        cargarDatosUsuario()
    }

    fun cargarDatos() {
        viewModelScope.launch {
            _isLoading.value = true
            cargarNoticias()
            cargarEventos()
            cargarOfertas()
            _isLoading.value = false
        }
    }

    private fun cargarDatosUsuario() {
        viewModelScope.launch {
            val uid = _currentUserId.value
            if (uid != null) {
                val usuario = authRepository.obtenerUsuario(uid)
                _rolUsuario.value = usuario?.rol?.name
                
                if (usuario?.rol?.name == "COMERCIO") {
                    val comercio = authRepository.obtenerComercioDelUsuario(uid)
                    _comercioId.value = comercio?.id
                }
            }
        }
    }

    fun eliminarNoticia(noticiaId: String) {
        viewModelScope.launch {
            noticiaRepository.eliminarNoticia(noticiaId)
            cargarNoticias()
        }
    }

    fun eliminarEvento(eventoId: String) {
        viewModelScope.launch {
            eventoRepository.eliminarEvento(eventoId)
            cargarEventos()
        }
    }

    fun eliminarOferta(ofertaId: String) {
        viewModelScope.launch {
            ofertaRepository.eliminarOferta(ofertaId)
            cargarOfertas()
        }
    }

    private suspend fun cargarNoticias() {
        val resultado = noticiaRepository.obtenerNoticias()
        if (resultado.isSuccess) {
            val listaBase = resultado.getOrNull() ?: emptyList()
            
            // Enriquecer las noticias con la foto de perfil real del autor
            val noticiasEnriquecidas = listaBase.map { noticia ->
                if (noticia.autorId.isNotBlank()) {
                    val fotoUrl = autorFotosCache[noticia.autorId] ?: run {
                        val user = authRepository.obtenerUsuario(noticia.autorId)
                        val url = user?.fotoUrl ?: ""
                        if (url.isNotBlank()) autorFotosCache[noticia.autorId] = url
                        url
                    }
                    noticia.copy(autorFotoUrl = fotoUrl)
                } else {
                    noticia
                }
            }
            _noticias.value = noticiasEnriquecidas
        }
    }

    private suspend fun cargarEventos() {
        val resultado = eventoRepository.obtenerEventos()
        if (resultado.isSuccess) {
            _eventos.value = resultado.getOrNull() ?: emptyList()
        }
    }

    private suspend fun cargarOfertas() {
        val resultado = ofertaRepository.obtenerOfertas()
        if (resultado.isSuccess) {
            _ofertas.value = resultado.getOrNull() ?: emptyList()
        }
    }
}
