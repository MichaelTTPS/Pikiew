# Pikiew 

> Rama de desarrollo de Pikiew 2.0: la funcionalidad descrita más abajo corresponde al punto de partida histórico. Consulta [la configuración de entornos](docs/firebase-environments.md) antes de compilar o ejecutar la app.

**Pikiew** es una aplicación móvil nativa diseñada para centralizar la vida municipal de Orduña. Conecta a vecinos, comercios locales y al ayuntamiento en una sola plataforma digital, facilitando la comunicación, el comercio de proximidad y la participación ciudadana.

![Pikiew Banner](https://res.cloudinary.com/dgsqptt6k/image/upload/v1779641107/uizbvf66o.png)

## Características Principales

### Gestión de Usuarios y Roles
*   **Vecinos**: Pueden consultar noticias, eventos, ofertas y chatear con comercios.
*   **Comercios**: Pueden publicar ofertas, gestionar su perfil comercial y atender a vecinos por chat.
*   **Ayuntamiento**: Canal oficial para publicar avisos y eventos municipales con imágenes.

### Funcionalidades Core
*   **Feed Dinámico**: Tres pestañas (Noticias, Eventos, Ofertas) con soporte multimedia y carga optimizada (Shimmer Effect).
*   **Chat en Tiempo Real**: Sistema de mensajería estilo WhatsApp con intercambio de fotos y cabeceras dinámicas.
*   **Sistema de Favoritos**: Guarda eventos y ofertas de interés en tu perfil personal.
*   **Notificaciones Push**: Avisos instantáneos mediante Firebase Cloud Messaging (FCM).
*   **Bilingüe**: Soporte completo para **Español** e **Inglés**, detectando automáticamente el idioma del sistema.

### Seguridad y UX
*   **Sesiones Persistentes**: Login automático al abrir la app.
*   **Validaciones Robustas**: Control de formato de emails, teléfonos de 9 dígitos y contraseñas seguras.
*   **Pull-to-Refresh**: Actualización manual de datos deslizando hacia abajo.
*   **Borrado Lógico**: Los usuarios pueden eliminar sus publicaciones o chats de forma individual y segura.

## Tecnologías Empleadas

*   **Lenguaje**: [Kotlin](https://kotlinlang.org/) (Desarrollo nativo).
*   **UI**: [Jetpack Compose](https://developer.android.com/jetpack/compose) con Material Design 3.
*   **Backend**: 
    *   **Firebase Auth**: Autenticación segura.
    *   **Firestore**: Base de datos NoSQL en tiempo real.
    *   **FCM**: Notificaciones push.
*   **Multimedia**:
    *   **Cloudinary API**: Almacenamiento de imágenes en la nube.
    *   **Coil**: Carga y cacheo eficiente de imágenes asíncronas.
*   **Arquitectura**: MVVM (Model-View-ViewModel) + Clean Architecture (Repositories).

## Estructura del Proyecto (NoSQL Firestore)

La base de datos está organizada bajo una jerarquía escalable por municipios:
- `municipios/orduna/usuarios`: Perfiles y preferencias.
- `municipios/orduna/noticias`: Avisos oficiales y vecinales.
- `municipios/orduna/comercios`: Información comercial detallada.
- `chats`: Conversaciones privadas entre ciudadanos.

## Instalación

1. Clona este repositorio:
   ```bash
   git clone https://github.com/MichaelTTPS/Pikiew.git
   cd Pikiew
   git switch --track origin/feature/pikiew-2.0
   ```
2. Abre el proyecto en **Android Studio (Ladybug o superior)**.
3. Configura únicamente `app/src/debug/google-services.json` con el proyecto de desarrollo. No uses la configuración histórica.
4. Sincroniza con Gradle; comprueba la compilación, las pruebas y Lint antes de ejecutar la app. Véase [configuración de entornos](docs/firebase-environments.md).

## Conclusiones y Futuro
Pikiew nació como un proyecto para la asignatura de **IPE2** y ha evolucionado hasta convertirse en una herramienta funcional completa. 
**Próximos pasos**:
- Integración de pasarela de pago (Stripe) para suscripciones de comercios.
- Implementación de mapa interactivo con geolocalización de eventos.
- Soporte para idioma Euskera.

---
Desarrollado por Michael - Estudiante de DAM.
