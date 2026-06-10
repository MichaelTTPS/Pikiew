package com.example.pikiew.ui.screens.comercios

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pikiew.data.model.Comercio
import com.example.pikiew.data.model.Oferta
import com.example.pikiew.data.repository.ComercioRepository
import com.example.pikiew.data.repository.OfertaRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class ComercioViewModel : ViewModel() {

    private val repository = ComercioRepository
    private val ofertaRepository = OfertaRepository

    private val _comercios = MutableStateFlow<List<Comercio>>(emptyList())
    val comercios: StateFlow<List<Comercio>> = _comercios

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _comercioDetalle = MutableStateFlow<Comercio?>(null)
    val comercioDetalle: StateFlow<Comercio?> = _comercioDetalle

    private val _ofertasComercio = MutableStateFlow<List<Oferta>>(emptyList())
    val ofertasComercio: StateFlow<List<Oferta>> = _ofertasComercio

    private val _conteoOfertas = MutableStateFlow<Map<String, Int>>(emptyMap())
    val conteoOfertas: StateFlow<Map<String, Int>> = _conteoOfertas

    init {
        cargarComercios()
    }

    fun cargarComercios() {
        viewModelScope.launch {
            _isLoading.value = true
            val resultado = repository.obtenerComercios()
            if (resultado.isSuccess) {
                val listaComercios = resultado.getOrNull() ?: emptyList()
                _comercios.value = listaComercios
                cargarConteoOfertas()
            }
            _isLoading.value = false
        }
    }

    private fun cargarConteoOfertas() {
        viewModelScope.launch {
            val resultadoOfertas = ofertaRepository.obtenerOfertas()
            if (resultadoOfertas.isSuccess) {
                val todasLasOfertas = resultadoOfertas.getOrNull() ?: emptyList()
                Log.d("ComercioVM", "cargarConteoOfertas: Total ofertas encontradas = ${todasLasOfertas.size}")
                
                val conteo = todasLasOfertas
                    .filter { it.activa }
                    .groupBy { it.comercioId }
                    .mapValues { it.value.size }
                
                Log.d("ComercioVM", "cargarConteoOfertas: Mapeo de conteo = $conteo")
                _conteoOfertas.value = conteo
            }
        }
    }

    fun cargarComercioPorId(id: String) {
        viewModelScope.launch {
            _isLoading.value = true
            Log.d("ComercioVM", "cargarComercioPorId: Iniciando para ID=$id")
            val resultado = repository.obtenerComercio(id)
            if (resultado.isSuccess) {
                val comercio = resultado.getOrNull()
                _comercioDetalle.value = comercio
                Log.d("ComercioVM", "cargarComercioPorId: Comercio cargado = ${comercio?.nombre}")
                cargarOfertasDelComercio(id)
            }
            _isLoading.value = false
        }
    }

    private fun cargarOfertasDelComercio(comercioId: String) {
        viewModelScope.launch {
            Log.d("ComercioVM", "cargarOfertasDelComercio: Buscando ofertas para comercioId=$comercioId")
            val resultado = ofertaRepository.obtenerOfertas() // Obtenemos todas y filtramos localmente para asegurar match
            if (resultado.isSuccess) {
                val todas = resultado.getOrNull() ?: emptyList()
                val filtradas = todas.filter { it.comercioId == comercioId && it.activa }
                Log.d("ComercioVM", "cargarOfertasDelComercio: Encontradas ${filtradas.size} ofertas para este comercio")
                _ofertasComercio.value = filtradas
            }
        }
    }
}
