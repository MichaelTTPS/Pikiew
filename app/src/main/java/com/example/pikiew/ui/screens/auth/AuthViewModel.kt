package com.example.pikiew.ui.screens.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pikiew.data.model.Rol
import com.example.pikiew.data.model.Usuario
import com.example.pikiew.data.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class AuthUiState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val isSuccess: Boolean = false,
    val usuario: Usuario? = null
)

class AuthViewModel : ViewModel() {

    private val repository = AuthRepository

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState

    // Usuario actual guardado en memoria
    private val _usuarioActual = MutableStateFlow<Usuario?>(null)
    val usuarioActual: StateFlow<Usuario?> = _usuarioActual

    fun login(email: String, password: String) {
        viewModelScope.launch {
            _uiState.value = AuthUiState(isLoading = true)
            val resultado = repository.login(email, password)
            if (resultado.isSuccess) {
                val usuario = resultado.getOrNull()
                _usuarioActual.value = usuario
                usuario?.uid?.let { repository.guardarFcmToken(it) }
                _uiState.value = AuthUiState(isSuccess = true, usuario = usuario)
            } else {
                _uiState.value = AuthUiState(error = resultado.exceptionOrNull()?.message)
            }
        }
    }

    fun register(email: String, password: String, nombre: String, rol: Rol = Rol.VECINO) {
        viewModelScope.launch {
            _uiState.value = AuthUiState(isLoading = true)
            val resultado = repository.registrar(email, password, nombre, rol)
            if (resultado.isSuccess) {
                val usuario = resultado.getOrNull()
                _usuarioActual.value = usuario
                usuario?.uid?.let { repository.guardarFcmToken(it) }
                _uiState.value = AuthUiState(isSuccess = true, usuario = usuario)
            } else {
                _uiState.value = AuthUiState(error = resultado.exceptionOrNull()?.message)
            }
        }
    }

    fun cargarUsuarioActual() {
        viewModelScope.launch {
            val uid = repository.obtenerUidActual() ?: return@launch
            val usuario = repository.obtenerUsuario(uid)
            _usuarioActual.value = usuario
        }
    }

    fun clearError() {
        _uiState.value = AuthUiState()
    }
}