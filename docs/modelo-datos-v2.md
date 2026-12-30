# Pikiew 2.0 — Modelo de datos y seguridad inicial

Estado: 11/11 pruebas de reglas aprobadas en emulador y reglas desplegadas exclusivamente en desarrollo (29/12/2026).
Proyecto de desarrollo: `pikiew-dev-michaelttps`. Pruebas exclusivamente en `demo-pikiew-rules` (emulador).

## Colecciones

| Ruta | Campos esenciales / significado | Acceso de cliente en este bloque |
| --- | --- | --- |
| `municipios/{m}` | `nombre`, `slug`, `provincia`, `zonaHoraria` (IANA), `activo` (booleano) | Solo lectura de activos |
| `municipios/{m}/comercios/{c}` | `nombre`, `categoriaId`, descripción, dirección, contacto **público**, horario, imágenes, `estado` | Solo lectura de publicados en municipio activo |
| `municipios/{m}/ofertas/{o}` | `comercioId`, título, descripción, precios en céntimos o descuento, condiciones, `inicio`, `fin`, `estado` | Solo lectura de publicados en municipio activo |
| `municipios/{m}/eventos/{e}` | título, organizador, lugar, acceso, descripción, `inicio`, `fin`, fuente, `estado` | Solo lectura de publicados en municipio activo |
| `usuarios/{uid}` | exactamente `nombre`, `municipioPreferido` (ID activo o null), `creadoEn`, `actualizadoEn` | Solo creación, lectura individual y edición de campos permitidos por el propietario |
| `usuarios/{uid}/guardados/{id}` | exactamente `tipo` (comercio/oferta/evento), `municipioId`, `entityId`, `fecha` | Solo propietario; altas para referencias públicas válidas, reintento idéntico y retirada |
| `comercioMiembros/{id}` | UID, municipio, comercio, permiso y estado | Cerrado hasta integrar autorización comercial |
| `solicitudesComerciales/{s}` | UID, municipio, datos propuestos, contacto privado, estado y marcas de tiempo | Cerrado hasta integrar verificación |
| `reportes/{id}`, `auditoria/{id}` | Registros privados de revisión y trazabilidad | Cerrado |
| Rutas históricas (`chats`, perfiles dentro de municipios y otras) | Reservadas al proyecto histórico | Cerrado |

Los campos del catálogo se concretarán con los DTO y validaciones de publicación. `estado = "publicado"` es la señal de visibilidad pública de este primer contrato; publicar solo se podrá mediante un mecanismo confiable. No guardar datos privados, teléfonos no autorizados, solicitudes ni borradores de contenido en documentos publicados: Firestore entrega el documento completo. Al retirar un comercio, retirar también sus ofertas; antes de habilitar una publicación comercial, implementaremos las validaciones de relaciones y consistencia en un contexto confiable. Las fechas se almacenarán como Timestamp, los precios como enteros en céntimos. Un contenido publicado pero caducado aún es legible: la aplicación filtrará su vigencia para Inicio y Agenda, y el flujo editorial retirará la publicación cuando proceda.

El UID de Firebase Auth identifica un usuario global, independiente del municipio. Usar ID estables (por ejemplo `orduna`) y no un nombre libre. Los IDs usados en municipios y guardados deben estar formados por 1–128 letras ASCII, números, guiones o guiones bajos. Identidad de guardado: `tipo:municipioId:entityId`. Usar serverTimestamp() para campos de creación/actualización y fecha. No escribir rol, verificación, premium, membresía, etc. desde el cliente. La eliminación de cuentas coordinada con Auth y sus subcolecciones se diseñará más adelante.

## Contrato de consultas

- Municipios: filtro `activo == true` y límite máximo 50.
- Catálogo en `municipios/{m}/...`: filtro `estado == "publicado"` y límite máximo 50; no usar collectionGroup para el catálogo.
- Perfil: acceso directo a `usuarios/{uid}`, no listar usuarios globalmente.
- Guardados: rutas del UID autenticado; listados con límite máximo 50. Una referencia retirada debe poder eliminarse incluso si ya no existe el documento del catálogo.
- Mantener la selección de municipio y la sesión separadas; cambiar el municipio solo cambia el contexto de consulta.
- Los índices compuestos se añadirán al implementar las consultas reales por fecha/categoría. No desplegar índices vacíos sobre una base que tenga índices existentes.

## Pruebas locales

El archivo `firestore.rules` parte de denegación por defecto y autoriza únicamente el catálogo público y los datos privados mínimos. El selector v2 usa el nuevo contrato. Las demás pantallas históricas quedan fuera de la navegación mientras se adaptan sus repositorios. No conectar el código histórico a reglas permisivas para resolver errores.

Desde la raíz del proyecto (rama feature/pikiew-2.0), en Windows:

```powershell
npm.cmd install --prefix firebase-tests --no-audit --no-fund
firebase.cmd emulators:exec --only firestore --project demo-pikiew-rules "npm.cmd --prefix firebase-tests test"
```

Las pruebas cargan reglas en el emulador local en 127.0.0.1:8285 usando un proyecto demo fijo, y crean/limpian solo fixtures sintéticos. No requieren el Auth emulator ni lecturas del respaldo. Terminan comprobando acceso público, aislamiento de perfiles y guardados, consultas, escalada de privilegios y cierre de rutas históricas. La instalación crea un package-lock.json local que debe revisarse y versionarse para reproducibilidad tras validar las pruebas.

## Despliegue de reglas

Tras obtener un resultado correcto de las pruebas locales y revisar cada cambio, solo al proyecto dev explícito, usar `firebase deploy --only firestore:rules --project pikiew-dev-michaelttps`. Nunca utilizar el ID histórico `pikiew`. No usar el modo de prueba abierto en la nube. El despliegue de reglas no crea documentos de catálogo. Los documentos sintéticos de las pruebas nunca saldrán del emulador.


## Primer flujo Android v2: selección de municipio

El inicio de la app debug muestra el selector público si no hay selección válida, sin autenticación, GPS ni solicitud de notificaciones. El repositorio consulta el servidor con `activo == true` y páginas de hasta 50 documentos ordenadas por ID; descarta documentos mal formados. DataStore Preferences conserva el ID estable elegido, y al iniciar se comprueba que siga disponible. El selector admite búsquedas por nombre, slug y provincia, sin distinguir acentos ni mayúsculas. Cambiar municipio vuelve a cargar el directorio; el cambio solo se confirma cuando se guarda correctamente. Si falla la red, no se borra la elección previa. La lectura sin conexión se diseñará posteriormente.

Para probar exclusivamente en `pikiew-dev-michaelttps`, crear mediante la consola Firebase (administrador) el documento `municipios/orduna`, con:

| Campo | Tipo | Valor |
| --- | --- | --- |
| nombre | string | Orduña |
| slug | string | orduna |
| provincia | string | Bizkaia |
| zonaHoraria | string | Europe/Madrid |
| activo | boolean | true |

No copiar datos históricos, cuentas ni comercios. Tras validar el selector y su persistencia en emulador Android, la selección abre el Inicio del catálogo v2. Se preserva el código histórico sin acceso desde la actividad de inicio. Analytics y la inicialización de FCM quedan desactivados hasta implementar los flujos correspondientes.

Validación Android en Windows: `.\gradlew.bat :app:validateDebugFirebaseConfig :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`. Probar en debug: directorio vacío, carga del municipio activo, búsqueda sin tilde, continuar, reiniciar app, cambiar y cancelar. Verificar el tema del sistema claro y oscuro.


## Inicio y catálogo público (primer bloque)

Inicio sustituye la confirmación provisional. Navegación inferior: Inicio, Explorar (búsqueda y filtros iniciales por tipo de contenido), Guardados y Perfil (vistas informativas de visitante, sin cuenta ni guardado todavía). Las tarjetas abren una ficha breve de lectura; no son las fichas definitivas ni ofrecen contacto o publicación. El selector sigue disponible en la cabecera. La campana de notificaciones y el guardado se incorporarán cuando existan sus flujos.

Contrato exacto del lector en este bloque (campos opcionales pueden omitirse, no guardar PII):

| Documento | Obligatorios | Opcionales |
| --- | --- | --- |
| municipio | contrato anterior | imagenUrl (HTTPS autorizado) |
| comercio | estado=publicado, nombre, categoriaId | descripcion, direccion, imagenUrl |
| oferta | estado=publicado, titulo, comercioId, inicio y fin (Timestamp), precioCentimos (entero >= 0) o descuentoPorcentaje (entero 1–100) | descripcion, imagenUrl, condiciones |
| evento | estado=publicado, titulo, lugar, inicio y fin (Timestamp) | descripcion, imagenUrl, organizador |

El catálogo usa rutas del municipio explícito, `estado == "publicado"`, orden por ID y páginas de hasta 50. Para el piloto, recorre las páginas de ese municipio y filtra en memoria. No hace consultas globales. La vigencia (inicio <= ahora < fin) y la existencia del comercio publicado se comprueban antes de mostrar ofertas; los próximos eventos se ordenan por inicio y no incluyen pasados. El tiempo de presentación usa la zona del municipio; el reloj local se revisa cada 15 s mientras se muestra. Al volver al primer plano se recarga desde el servidor; si falla, muestra reintento sin presentar datos potencialmente retirados. La caché sin conexión y los filtros por categoría comercial/índices especializados se implementarán según el crecimiento del piloto. Las reglas no cambian: el catálogo todavía es de solo lectura para clientes.

Las fotos solo se muestran a partir de URLs HTTPS autorizadas en el catálogo, con alternativa gráfica sin imagen; no se usan las fotos ni los comercios ilustrativos del mockup. No se crean datos en producción ni desarrollo desde la app. Las nuevas pruebas unitarias usan datos ficticios locales; se amplía la suite de reglas con las consultas de Android. Verificar en dev vacío, conexión perdida y reintento; después validar contenido con datos de prueba explícitamente identificados y autorizados, nunca con copias de cuentas reales.


## Lote de catálogo sintético para Pikiew Dev

El script administrativo `scripts/seed-dev-catalog.cjs` crea exclusivamente 15 documentos con IDs `demo-*` bajo `municipios/orduna` del proyecto fijo `pikiew-dev-michaelttps`. No modifica el municipio, reglas, cuentas, Auth, datos antiguos ni datos comerciales reales. La escritura es atómica y exige que ninguno de los IDs exista; se comprueba previamente el municipio activo. Una repetición verifica el mismo lote sin renovar fechas ni escribir. Si hay una colisión, un lote incompleto o documentos modificados, se detiene sin sobrescribir. No hay comando de borrado. Cada documento tiene `datosPrueba: true`, `lotePrueba` y `anclaPrueba`, además del prefijo DEMO visible para distinguirlos.

| Tipo | Documentos | Visibles inicialmente |
| --- | ---: | ---: |
| Comercios | 4 | 3 |
| Ofertas | 7 | 3 |
| Eventos | 4 | 2 |

Casos no visibles: comercio en borrador, oferta futura, caducada, en borrador o asociada a un comercio no publicado, evento pasado y en borrador. Las fechas son relativas a la ejecución; los recuentos visibles cambian cuando pasa el tiempo. No importar en otro entorno.

Desde la raíz, en PowerShell (Node 24 o superior y Google Cloud CLI autenticado):

```powershell
node --test scripts/seed-dev-catalog.test.cjs
node scripts/seed-dev-catalog.cjs --plan

try {
    $env:PIKIEW_ACCESS_TOKEN = gcloud.cmd auth print-access-token
    if ($LASTEXITCODE -ne 0 -or -not $env:PIKIEW_ACCESS_TOKEN) { throw "No se pudo obtener el token" }
    node scripts/seed-dev-catalog.cjs --apply --project pikiew-dev-michaelttps
    if ($LASTEXITCODE -ne 0) { throw "La carga no pudo verificarse" }
} finally {
    Remove-Item Env:\PIKIEW_ACCESS_TOKEN -ErrorAction SilentlyContinue
}
```

El token temporal no se guarda en Git ni en ningún fichero. Para comprobar un lote ya creado se puede sustituir `--apply` por `--verify`. Las escrituras se hacen con permisos administrativos IAM; las reglas de cliente permanecen de solo lectura. Las pruebas Node simulan el REST API y no usan credenciales ni red.

### Fotografías ilustrativas de prueba

No representan establecimientos reales de Orduña. Usadas exclusivamente para verificar los componentes visuales, con licencia CC0 según sus fichas en Wikimedia Commons consultadas el 30/12/2026:

- Café y cruasán: [Coffee-morning-breakfast-croissant](https://commons.wikimedia.org/wiki/File:Coffee-morning-breakfast-croissant_(24300690486).jpg), www.Pixel.la Free Stock Photos, CC0 1.0.
- Libros: [Books at the bookstore](https://commons.wikimedia.org/wiki/File:Books_at_the_bookstore.jpg), MarkBuckawicki, CC0 1.0.
- Frutas y verduras: [Village vegetables market](https://commons.wikimedia.org/wiki/File:Village_vegetables_market.jpg), RonRubs, CC0 1.0.

Las miniaturas CC0 se conservan en `dev-assets/catalog/` (commit aae1be31b84dc3f9564a44ae6bf2ebf0cea45469) y se sirven mediante URLs HTTPS de GitHub Raw fijadas a ese commit, exclusivamente para probar el catálogo Dev. Las fechas y nombres comerciales son ficticios. El alojamiento multimedia definitivo queda pendiente. No se toca Cloudinary ni Storage.

En la prueba del catálogo inicial, las imágenes alojadas externamente en Wikimedia no se visualizaron, aunque los datos sí. Para un lote creado antes de la actualización, usar el mismo bloque PowerShell de carga sustituyendo `--apply` por `--repair-images`. Este modo verifica el lote original completo y cambia atómicamente **solo** `imagenUrl` de los ocho documentos con imagen, con precondición de versión. Nunca crea ni elimina documentos ni modifica fechas, precios, nombres o estados; se detiene si el lote está alterado. `--verify` admite ambos formatos de imágenes y comunica si el lote necesita reparación. La ejecución posterior es idempotente. Las pruebas simuladas cubren la reparación y su protección ante cambios concurrentes.


## Cuentas personales — registro y sesión (bloque Android)

En la pestaña Perfil, el visitante puede registrarse con nombre, correo y contraseña
(8 caracteres como mínimo para cuentas nuevas, sin recortar ni almacenar contraseñas),
iniciar sesión, pedir el restablecimiento de contraseña y comprobar o reenviar la
verificación del correo. El SDK de Firebase conserva la sesión; el selector local de
municipio permanece independiente de ella. No se crea una cuenta anónima para explorar.
Las solicitudes de correo se localizan con el idioma de la app. El registro no importa
usuarios históricos y nunca asigna roles; se utiliza únicamente el Firebase Dev configurado.

Tras crear la identidad Auth, se solicita el correo de verificación y se crea el perfil
privado mediante una transacción de lectura y creación en `usuarios/{uid}`, con
`nombre`, `municipioPreferido` (municipio activo elegido al crear el perfil),
`creadoEn` y `actualizadoEn` (ambos con serverTimestamp). Si ya existe, se conserva
intacto. Si falla la escritura o se interrumpe el registro, el usuario puede acceder a su
cuenta y completar el perfil ausente; no se elimina la cuenta automáticamente.
No se duplica correo ni contraseña en Firestore. Las lecturas de perfil se hacen desde
servidor, por UID, nunca como listado. Al cambiar de sesión se descarta el perfil anterior.
La verificación del correo se consulta a Auth al volver a Perfil o pulsar comprobar; no
es un rol, no se escribe un campo de verificación en Firestore y todavía no habilita
acciones privilegiadas. La siguiente fase de guardados definirá sus requisitos de
verificación y las reglas de servidor correspondientes.

Las reglas de Firestore no cambian. Las copias automáticas de datos de Android y las
transferencias de datos de la app se excluyen para no copiar credenciales de sesión.
La persistencia normal de sesión en el dispositivo sigue activa.

Validar en Firebase Dev: Authentication > Sign-in method > Email/Password habilitado.
Verificar con dos cuentas de prueba controladas por el desarrollador, sin usar datos de
usuarios reales y sin compartir contraseñas, tokens ni enlaces de acción:

1. Como visitante, navegar por catálogo y abrir Perfil.
2. Probar correo inválido, contraseña corta y confirmación distinta: no se registra.
3. Crear una cuenta nueva; confirmar en Dev Auth el UID y en Firestore el documento
   privado con los cuatro campos permitidos. Comprobar duplicados.
4. Recibir el correo real de verificación, abrir su enlace y comprobar el estado
   desde la app. Reenviar solo si es necesario (Firebase limita solicitudes).
5. Cerrar y abrir la app: sesión conservada. Cerrar sesión y comprobar catálogo
   público disponible; el perfil privado no debe aparecer.
6. Iniciar sesión con contraseña correcta, probar una incorrecta y solicitar
   recuperación de contraseña (confirmación genérica para evitar enumerar cuentas).
   Abrir el enlace y establecer una contraseña nueva.
7. Acceder con una segunda cuenta de prueba y comprobar que el nombre y datos de
   la primera no aparecen. Cambiar municipio no cambia de cuenta.
8. Probar una interrupción de red y reintentar sin crear otra cuenta.
9. Probar modos claro y oscuro, teclado, español e inglés.

Las pruebas nuevas de JVM utilizan un repositorio simulado, sin conexiones ni cuentas
reales. La entrega de correos y la sesión real requieren la prueba anterior en Dev.
No se habilitan aún Google Sign-In, favoritos, edición/eliminación de cuenta, roles o
gestión comercial. Antes de publicar habrá que completar el flujo de eliminación
coordinada de cuenta, revisar las plantillas y la política de privacidad. Revisar la
protección contra enumeración de correos en la consola del proyecto dev si estuviera
disponible; la app usa mensajes genéricos, pero esto no sustituye la protección de backend.


## Guardados personales (bloque Android)

Los favoritos pertenecen al UID global de una cuenta con correo verificado y perfil
completo. Se almacenan exclusivamente en `usuarios/{uid}/guardados/{id}`, con
ID estable `tipo:municipioId:entityId` y los cuatro campos previstos en el contrato.
No se duplican fotografías, nombres, descripciones, precios, correos ni datos de
perfil dentro de Guardados. Una transacción lee el ID, crea solo si no existe y
conserva la fecha original; eliminar es idempotente y no exige que el contenido
original siga publicado. Se lee el resultado del servidor, no se confirma una
escritura local en cola. El corazón muestra la intención durante la operación y
se revierte/reconcilia en caso de fallo. Doble pulsación del mismo ID se bloquea
mientras esté pendiente. Sesión distinta cancela tareas y elimina el estado anterior.

La colección se consulta por UID y páginas de hasta 50, incluso si hay guardados
en distintos municipios. Se sincroniza con el servidor al entrar en Guardados,
volver a primer plano o pulsar actualizar; no hay una suscripción en tiempo
real permanente ni modo offline en este bloque. Se presentan los del municipio
activo, más el contador de otros municipios y acceso al selector para consultarlos.
Filtros por tipo, orden de guardado más reciente, pantallas vacías y estados de
error. Si un elemento ya no es visible en el catálogo, solo se muestra un aviso
neutro y el control para retirar la referencia, nunca una copia de información
retirada. No se eliminan automáticamente los favoritos caducados.

Seguridad: ahora todas las operaciones de guardados exigen el UID propietario
y `request.auth.token.email_verified == true` de Firebase Auth. Crear exige
además perfil existente, marca de tiempo de servidor, referencia válida y
municipio activo. Para una oferta se verifica en reglas su vigencia con
`request.time` y el comercio publicado en ese municipio; para un evento se
verifica que sea próximo y tenga un intervalo válido. El catálogo público y
los permisos del perfil no cambian. Las reglas se prueban antes de desplegar;
no desplegar en `pikiew` histórico.

Validación:
1. `firebase.cmd emulators:exec --only firestore --project demo-pikiew-rules "npm.cmd --prefix firebase-tests test"`
2. Si las 15 pruebas de reglas pasan, desplegar únicamente en
   `firebase.cmd deploy --only firestore:rules --project pikiew-dev-michaelttps`.
3. `.\gradlew.bat :app:validateDebugFirebaseConfig :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`.
4. Probar como visitante y cuenta no verificada; el corazón ofrece acceso a
   Perfil, sin escribir datos. Con cuenta verificada, guardar un comercio,
   oferta y plan desde las fichas y los listados. Abrir Guardados, filtrar,
   navegar al detalle, quitar, comprobar el retorno de los corazones y reiniciar
   la app. Probar cambio de municipio, fallo de red y segunda cuenta aislada.
5. Con dos dispositivos de prueba de la misma cuenta, guardar en uno y actualizar
   Guardados en el otro. Retirar/caducar una ficha solo en Dev y comprobar
   eliminación de la referencia sin reabrir el contenido.


## Alta comercial y revisión administrativa (piloto)

Una solicitud privada por UID verificado y municipio activo. ID exacto
`uid:municipioId` en `solicitudesComerciales`. El cliente puede leer directamente
su propia solicitud (incluso si aún no existe) y crear solo con perfil existente,
estado pendiente, nombre, categoría, dirección comercial, correo verificado
igual al claim Auth, declaración de autorización y dos timestamps de servidor.
No puede listar, cambiar, eliminar o aprobar ninguna solicitud. No se piden
documentos de identidad, datos fiscales ni fotografías en este piloto.
La declaración y el correo verificado **no prueban la titularidad del negocio**:
el operador debe comprobar la autorización de forma independiente antes de aprobar.

Desde Perfil > Mi comercio, la cuenta verificada puede enviar la solicitud y
consultar su estado. Reintento por ID determinista; no se confirma un envío
hasta leer desde servidor. La aprobación no publica nada. El revisor IAM
inspecciona la solicitud, verifica el comercio y su representante fuera de la
app, y decide mediante el script administrativo exclusivo de Dev. La aprobación
comprueba el estado actual de Auth, el perfil, municipio activo y la versión de
la solicitud, y escribe atómicamente el estado aprobado, una ficha con estado
borrador y la membresía de propietario privada; crea ambos documentos solo si
no existen. El rechazo solo cambia el estado. Ningún correo/UID se copia a la
ficha pública. En esta fase las membresías, fichas y publicaciones siguen
cerradas a escrituras de clientes. No hay panel comercial aún, ni reenvío tras
rechazo; se diseñarán corrección, revocación, múltiples negocios, auditoría de
operadores, conservación/eliminación y panel de moderación antes de producción.
No usar esta herramienta Dev con información real.

Validar primero las 18 pruebas de reglas (emulador), las pruebas Node
`node --test scripts/review-dev-business.test.cjs` y la compilación Android.
Desplegar reglas solo a Dev después de que pasen. Crear una solicitud sintética
desde una cuenta de prueba verificada, con nombre DEMO y dirección ficticia.
Comprobar que no es pública, que otro usuario no puede leerla y que reabrir
la app devuelve el estado correcto.

Para la revisión manual de ese dato sintético, en PowerShell (UID de la cuenta
de prueba en Firebase Auth, no su correo):

```powershell
$uid = "<UID de prueba>"
try {
    $env:PIKIEW_ACCESS_TOKEN = gcloud.cmd auth print-access-token
    if ($LASTEXITCODE -ne 0 -or -not $env:PIKIEW_ACCESS_TOKEN) { throw "Token no disponible" }
    node scripts/review-dev-business.cjs --inspect --project pikiew-dev-michaelttps --uid $uid --town orduna
    # Verifica localmente que es la solicitud DEMO. No compartas la salida privada.
    # Cuando se haya revisado, copia updateTime exacto de la inspección:
    # node scripts/review-dev-business.cjs --approve --project pikiew-dev-michaelttps --uid $uid --town orduna --reviewed-version "<updateTime>"
    # Para rechazar en otra prueba independiente, sustituir --approve por --reject.
} finally {
    Remove-Item Env:\PIKIEW_ACCESS_TOKEN -ErrorAction SilentlyContinue
}
```

El operador necesita permisos IAM para consultar Firebase Auth y Firestore y
ejecutar commit; no usar claves privadas ni ampliar reglas del cliente. El
script no verifica automáticamente legitimidad comercial, ni permite
revertir/editar una decisión. Si falla tras commit, inspeccionar antes de
reintentar. No ampliar permisos IAM sin revisión.

### Futuro perfil institucional

Una cuenta personal puede tener atribuciones comerciales o institucionales
independientes. El Ayuntamiento no es un comercio ni un rol autoasignable:
se verificará institución, representante autorizado y ámbito municipal mediante
un flujo separado. Permisos mínimos para publicar agenda, avisos y servicios
oficiales únicamente del municipio correspondiente, sin acceso general a datos
de residentes, solicitudes privadas comerciales o moderación global. 
Las rutas institucionales siguen denegadas hasta su implementación.


### Diagnóstico de revisión comercial

El modo `--check --project pikiew-dev-michaelttps --uid <UID> --town orduna`
es de solo lectura: si la solicitud está pendiente, comprueba los requisitos de
municipio, perfil y Auth sin efectuar el commit; si está aprobada, verifica la
ficha en borrador y la membresía asociada. No aprueba ni publica. La consulta
administrativa de Auth usa explícitamente el proyecto Dev como proyecto de cuota.
Si una API devuelve 403, se comunica la etapa y un código de error estructurado
cuando esté disponible, sin imprimir el token, UID, correo ni cuerpo de error.
No aumentar permisos ni cambiar reglas en respuesta a un error genérico; identificar
el permiso o la configuración que falta y utilizar únicamente el proyecto Dev.


## Panel de gestión comercial — borrador privado (fase 1)

Tras la aprobación, Perfil > Mi comercio abre el panel del propietario. La
solicitud aprobada no es suficiente por sí sola: el cliente lee la membresía
determinista `comercioMiembros/{uid}:{municipioId}` con Source.SERVER y comprueba
el UID, municipio, comercio, permiso propietario, estado aprobado y solicitudId.
Reglas vuelven a verificar ambos documentos, perfil existente, municipio activo,
correo verificado y estado borrador de la ficha. Las membresías se leen solo por
su ID privado y su propietario; no permiten listados ni escrituras de clientes.
La revocación de la membresía, desactivación del municipio o inconsistencia de
la solicitud bloquea lectura del borrador y edición. El catálogo público
conserva su consulta con estado publicado, no se abren listados de borradores.

La ficha existente creada por el revisor es compatible sin migración. El panel
muestra el nombre, categoría y dirección verificados y permite editar únicamente
`descripcion` (máx. 600 caracteres), `horario` (texto, máx. 300),
`telefonoPublico` (opcional, 6–15 dígitos con formato básico y hasta 24 caracteres)
y `actualizadoEn` (timestamp del servidor). El teléfono y los textos se preparan
para una ficha pública, pero no se publican en esta fase; se advierte que no se
introduzcan datos personales. No copiar el correo privado de Auth. La ficha
sigue en borrador; ni nombre, categoría, dirección, imagen, estado, permisos ni
fecha de creación pueden editarse desde el cliente. No se crean fichas mediante
el SDK. No se permite borrar comercios, publicar ofertas o gestionar otros roles.

Guardado transaccional con lectura de solicitud, membresía y ficha: comparación
del snapshot esperado incluido el timestamp de actualización para no sobrescribir
ediciones realizadas después de cargar. Tras guardar se vuelve a leer del servidor;
no se muestra éxito por una escritura local pendiente. El editor identifica
una respuesta de guardado no confirmada y exige actualizar antes de reintentar.
La revisión/publicación editorial, modificaciones de identidad comercial, imágenes,
contactos ampliados, ofertas, estadísticas y gestión de fichas ya publicadas
se implementarán en fases separadas. No se inventan métricas ni estados funcionales.

Pruebas: las 22 pruebas de reglas locales incluyen propietario, invitado,
otro usuario, correo sin verificar, edición limitada, aislamiento de municipio,
revocación, aprobación incoherente y denegación de publicación. Ejecutar:
`firebase.cmd emulators:exec --only firestore --project demo-pikiew-rules "npm.cmd --prefix firebase-tests test"`.
Si pasan, ejecutar `.\gradlew.bat :app:validateDebugFirebaseConfig :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`.
Solo si todo pasa, desplegar a `pikiew-dev-michaelttps` las reglas. En Dev,
abrir la cuenta de prueba ya aprobada, editar descripción y horario con datos
ficticios, verificar el mensaje de guardado, refrescar y volver a entrar.
Dejar el teléfono vacío en la prueba. Confirmar que no aparece en Inicio o Explorar
y que otra cuenta no tiene acceso. Si existen dos dispositivos de la misma cuenta,
editar desde uno después de abrir la edición en otro y confirmar que no se
sobrescriben los cambios concurrentes. No modificar la membresía real desde consola
para estas pruebas: los escenarios de revocación usan únicamente datos sintéticos
del emulador.
