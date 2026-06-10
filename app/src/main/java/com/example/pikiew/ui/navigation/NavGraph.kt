package com.example.pikiew.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.pikiew.ui.screens.auth.LoginScreen
import com.example.pikiew.ui.screens.auth.RegisterScreen
import com.example.pikiew.ui.screens.chat.ChatListScreen
import com.example.pikiew.ui.screens.chat.ChatScreen
import com.example.pikiew.ui.screens.comercios.ComercioDetailScreen
import com.example.pikiew.ui.screens.comercios.ComercioListScreen
import com.example.pikiew.ui.screens.feed.FeedScreen
import com.example.pikiew.ui.screens.panel.PanelAyuntamientoScreen
import com.example.pikiew.ui.screens.panel.PanelComercioScreen
import com.example.pikiew.ui.screens.perfil.PerfilScreen
import com.example.pikiew.ui.screens.auth.RegistroComercioScreen
import com.example.pikiew.ui.screens.perfil.NotificacionesScreen
import com.example.pikiew.ui.screens.perfil.PrivacidadScreen
import com.example.pikiew.ui.screens.perfil.AcercaDeScreen
import com.example.pikiew.ui.screens.perfil.FavoritosScreen
import com.google.firebase.auth.FirebaseAuth

@Composable
fun NavGraph(
    navController: NavHostController = rememberNavController()
) {
    // Comprobar si hay un usuario ya logueado
    val currentUser = FirebaseAuth.getInstance().currentUser
    val startDestination = if (currentUser != null) Routes.FEED else Routes.LOGIN

    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        composable(Routes.LOGIN) {
            LoginScreen(navController)
        }
        composable(Routes.REGISTER) {
            RegisterScreen(navController)
        }
        composable(Routes.REGISTRO_COMERCIO) {
            RegistroComercioScreen(navController)
        }
        composable(Routes.FEED) {
            FeedScreen(navController)
        }
        composable(Routes.NOTICIAS) {
            // NoticiaListScreen(navController)
        }
        composable(Routes.COMERCIOS) {
            ComercioListScreen(navController)
        }
        composable(Routes.COMERCIO_DETAIL) { backStackEntry ->
            val comercioId = backStackEntry.arguments?.getString("comercioId") ?: ""
            ComercioDetailScreen(navController, comercioId)
        }
        composable(Routes.OFERTAS) {
            // OfertaListScreen(navController)
        }
        composable(Routes.CHAT_LIST) {
            ChatListScreen(navController)
        }
        composable(Routes.CHAT) { backStackEntry ->
            val chatId = backStackEntry.arguments?.getString("chatId") ?: ""
            ChatScreen(navController, chatId)
        }
        composable(Routes.PERFIL) {
            PerfilScreen(navController)
        }
        composable(Routes.PANEL_COMERCIO) {
            PanelComercioScreen(navController)
        }
        composable(Routes.PANEL_AYUNTAMIENTO) {
            PanelAyuntamientoScreen(navController)
        }
        
        // Rutas de Perfil
        composable(Routes.PERFIL_NOTIFICACIONES) {
            NotificacionesScreen(navController)
        }
        composable(Routes.PERFIL_PRIVACIDAD) {
            PrivacidadScreen(navController)
        }
        composable(Routes.PERFIL_ACERCA_DE) {
            AcercaDeScreen(navController)
        }
        composable(Routes.PERFIL_FAVORITOS) {
            FavoritosScreen(navController)
        }

        // Soporte para navegación directa sin placeholders si fuera necesario
        composable("chat/{chatId}") { backStackEntry ->
            val chatId = backStackEntry.arguments?.getString("chatId") ?: ""
            ChatScreen(navController, chatId)
        }
        composable("comercio/{comercioId}") { backStackEntry ->
            val comercioId = backStackEntry.arguments?.getString("comercioId") ?: ""
            ComercioDetailScreen(navController, comercioId)
        }
    }
}
