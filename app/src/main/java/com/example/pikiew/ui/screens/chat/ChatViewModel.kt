package com.example.pikiew.ui.screens.chat

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pikiew.data.model.Chat
import com.example.pikiew.data.model.Mensaje
import com.example.pikiew.data.repository.AuthRepository
import com.example.pikiew.data.repository.ChatRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class ChatViewModel : ViewModel() {

    private val repository = ChatRepository
    private val authRepository = AuthRepository
    private val auth = FirebaseAuth.getInstance()

    private val _chats = MutableStateFlow<List<Chat>>(emptyList())
    val chats: StateFlow<List<Chat>> = _chats

    private val _mensajes = MutableStateFlow<List<Mensaje>>(emptyList())
    val mensajes: StateFlow<List<Mensaje>> = _mensajes

    private val _chatActual = MutableStateFlow<Chat?>(null)
    val chatActual: StateFlow<Chat?> = _chatActual

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    init {
        cargarChats()
    }

    fun cargarChats() {
        viewModelScope.launch {
            _isLoading.value = true
            val uid = auth.currentUser?.uid ?: return@launch
            val resultado = repository.obtenerChats(uid)
            if (resultado.isSuccess) {
                _chats.value = resultado.getOrNull() ?: emptyList()
            }
            _isLoading.value = false
        }
    }

    fun eliminarChat(chatId: String) {
        viewModelScope.launch {
            val uid = auth.currentUser?.uid ?: return@launch
            val result = repository.eliminarChatParaUsuario(chatId, uid)
            if (result.isSuccess) {
                cargarChats()
            }
        }
    }

    fun cargarMensajes(chatId: String) {
        viewModelScope.launch {
            val chat = repository.obtenerChat(chatId)
            _chatActual.value = chat
        }
        repository.escucharMensajes(chatId) { mensajes ->
            _mensajes.value = mensajes
        }
    }

    fun enviarMensaje(chatId: String, texto: String, imagenUrl: String = "") {
        viewModelScope.launch {
            val uid = auth.currentUser?.uid ?: return@launch
            val mensaje = Mensaje(
                texto = texto,
                imagenUrl = imagenUrl,
                emisorId = uid,
                emisorNombre = auth.currentUser?.email ?: ""
            )
            repository.enviarMensaje(chatId, mensaje)
        }
    }

    fun crearChat(
        comercioId: String, 
        comercioNombre: String, 
        comercioFotoUrl: String = "", 
        onChatCreado: (String) -> Unit
    ) {
        viewModelScope.launch {
            val uid = auth.currentUser?.uid ?: return@launch
            
            val usuarioActual = authRepository.obtenerUsuario(uid)
            val vecinoNombre = usuarioActual?.nombre ?: "Vecino"
            val vecinoFotoUrl = usuarioActual?.fotoUrl ?: ""

            val duenoUser = authRepository.obtenerUsuario(comercioId)
            val fotoComercioReal = if (!duenoUser?.fotoUrl.isNullOrBlank()) duenoUser.fotoUrl else comercioFotoUrl
            
            val resultado = repository.crearChat(
                vecinoId = uid,
                vecinoNombre = vecinoNombre,
                vecinoFotoUrl = vecinoFotoUrl,
                comercioId = comercioId,
                comercioNombre = comercioNombre,
                comercioFotoUrl = fotoComercioReal
            )

            if (resultado.isSuccess) {
                val chatId = resultado.getOrNull()
                if (chatId != null) {
                    onChatCreado(chatId)
                }
            }
        }
    }
}
