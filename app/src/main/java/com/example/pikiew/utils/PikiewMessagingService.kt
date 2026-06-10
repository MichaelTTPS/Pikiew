package com.example.pikiew.utils

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.pikiew.MainActivity
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class PikiewMessagingService : FirebaseMessagingService() {

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)

        val titulo = message.notification?.title ?: message.data["titulo"] ?: "Pikiew"
        val cuerpo = message.notification?.body ?: message.data["cuerpo"] ?: ""

        mostrarNotificacion(titulo, cuerpo)
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        // Aquí se actualizaría el token en Firestore
        guardarToken(token)
    }

    private fun guardarToken(token: String) {
        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: return
        com.google.firebase.firestore.FirebaseFirestore.getInstance()
            .collection("municipios")
            .document(Constants.MUNICIPIO_ID)
            .collection("usuarios")
            .document(uid)
            .update("fcmToken", token)
    }

    private fun mostrarNotificacion(titulo: String, cuerpo: String) {
        val channelId = "pikiew_channel"
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Crear canal de notificaciones (requerido en Android 8+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Notificaciones Pikiew",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Avisos y eventos de tu municipio"
            }
            notificationManager.createNotificationChannel(channel)
        }

        // Intent para abrir la app al pulsar la notificación
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notificacion = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(titulo)
            .setContentText(cuerpo)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        notificationManager.notify(System.currentTimeMillis().toInt(), notificacion)
    }
}