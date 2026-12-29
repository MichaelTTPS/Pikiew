# Entornos Firebase — Pikiew 2.0

| Entorno | Proyecto | ID de aplicación |
| --- | --- | --- |
| Histórico (rama master) | pikiew | com.example.pikiew |
| Desarrollo (debug) | pikiew-dev-michaelttps | com.michaelttps.pikiew.dev |
| Producción (release) | Pendiente de crear | com.michaelttps.pikiew |

El namespace Kotlin sigue siendo com.example.pikiew para evitar una refactorización de paquetes simultánea. El ID de instalación de debug es independiente del histórico y del de producción. La versión de debug tiene el sufijo -dev.

## Configuración local de desarrollo

1. Registrar la aplicación Android com.michaelttps.pikiew.dev en Firebase, proyecto pikiew-dev-michaelttps (número 212559781892).
2. Descargar la configuración de esa aplicación y guardarla como app/src/debug/google-services.json. No compartirla ni copiar la configuración histórica al módulo.
3. Ejecutar `gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` (Windows: `gradlew.bat`).
4. Antes de ejecutar la aplicación, configurar los servicios de desarrollo y reglas restrictivas. No importar automáticamente datos del respaldo histórico.

El archivo de configuración local está ignorado por Git. Gradle comprueba el identificador de proyecto, el número de proyecto y el cliente de Android, y rechaza los archivos de configuración compartidos en app/ y app/src/main/. No es posible compilar release hasta preparar el proyecto de producción y sustituir explícitamente el bloqueo.

La subida de imágenes de Cloudinary queda deshabilitada temporalmente: el proyecto original utilizaba un preset compartido. Se debe configurar un almacenamiento separado y seguro antes de volver a activar esa función. No se modifican el proyecto original de Firebase ni los datos originales de Cloudinary.

La autenticación, las reglas de seguridad de Firestore y los datos de prueba todavía deben configurarse en el entorno de desarrollo. No ejecutar la app contra servicios históricos.
