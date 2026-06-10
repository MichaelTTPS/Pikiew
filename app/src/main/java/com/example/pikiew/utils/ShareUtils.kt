package com.example.pikiew.utils

import android.content.Context
import android.content.Intent

object ShareUtils {

    fun compartirPublicacion(context: Context, titulo: String, mensaje: String, url: String? = null) {
        val sendIntent: Intent = Intent().apply {
            action = Intent.ACTION_SEND
            // Construimos el mensaje final
            val fullMessage = if (!url.isNullOrBlank()) {
                "$mensaje\n\nVer imagen: $url\n\nCompartido desde Pikiew"
            } else {
                "$mensaje\n\nCompartido desde Pikiew"
            }
            
            putExtra(Intent.EXTRA_TEXT, fullMessage)
            putExtra(Intent.EXTRA_TITLE, titulo)
            type = "text/plain"
        }

        val shareIntent = Intent.createChooser(sendIntent, null)
        context.startActivity(shareIntent)
    }
}
