# Verificación realizada

## Acceso Firebase al servidor — 12 de noviembre de 2026

- 36 pruebas backend y 33 JVM aprobadas. Se verifican firmas RSA reales con claves de prueba y certificados simulados; no sustituyen el login Google remoto del usuario.
- Lint: 0 errores, 40 advertencias. Release 1.2 (versionCode 3) compilado y firma verificada.
- API local reiniciada en modo Firebase: health 200 y login de demostración 403. Respaldo previo de SQLite conservado.
- Configuración Docker Compose validada; despliegue externo aún no ejecutado. No se ejecutó el contenedor sin motor Docker disponible.
- Falta UID del usuario para asignar Administrador y verificar el recorrido completo. Evidencias en `pruebas/acceso-unificado`; instrucciones en [ACCESO_UNIFICADO.md](ACCESO_UNIFICADO.md).

## Navegación final — 11 de noviembre de 2026

- 67 pruebas aprobadas: 33 JVM, 13 Android y 21 backend. Incluyen navegación inferior, contador, PDF multipágina, alertas, validación de URL y bloqueo temporal de intentos.
- Lint sin errores, 40 advertencias conservadas.
- Recorrido visual en Pixel 6 con API real y usuario vendedor: Inicio, Cámara, Eventos, Alertas y Perfil visibles y accesibles; eventos y alertas obtenidos de datos reales de la demo. El rol vendedor no tiene acciones de adjuntar evidencia.
- APK release 1.1 (versionCode 2) compilado con la clave existente. Debug actualizado sin borrar datos. No se afirma una prueba completa de todos los roles ni de Google/Apple release.
- Evidencias: `pruebas/final-navegacion` y `capturas/final-navegacion`. Alcance y pendientes: [NAVEGACION_FINAL.md](NAVEGACION_FINAL.md).

## Guía 15 — 4 de noviembre de 2026

- 28 pruebas locales aprobadas: Jupiter, JUnit 4 mediante Vintage y Kotest/MockK.
- 11 pruebas instrumentadas aprobadas en Pixel 6, Android 17: cuatro Compose, cinco perfiles y dos evidencias.
- 18 pruebas backend aprobadas con bases temporales. Total: **57**, sin fallos ni omitidas.
- Lint: 0 errores y 39 advertencias; no se ocultaron con una baseline.
- APK release compilado y verificado con apksigner: firma v2 válida, RSA 3072; sin indicador debuggable. No instalado sobre debug, no publicado en una tienda.
- Se corrigió la incompatibilidad de Espresso con InputManager del emulador actual, actualizando AndroidX Test.
- Salidas preservadas en `pruebas/guia15`; instrucciones, firma y pendientes en [GUIA15_Y_FIRMA.md](GUIA15_Y_FIRMA.md).
- Las secciones siguientes son registros históricos; las afirmaciones antiguas sobre ausencia de pruebas Compose ya no describen el estado actual.


## Fotos de entrega e historial — 28 de octubre de 2026

- Backend: 18 pruebas aprobadas (10 existentes y 8 nuevas). Incluyen permisos, persistencia, reemplazo, idempotencia, conflicto, estado terminal, validación PNG, transacción y HTTP.
- Android: 21 pruebas unitarias aprobadas; 2 pruebas instrumentadas nuevas de `EvidencePhotosTest` aprobadas en Pixel 6. Total de esta ampliación: 41 pruebas ejecutadas y aprobadas.
- APK final compilado; Lint sin errores, con 35 advertencias conservadas.
- Cámara real del emulador: captura, vista previa, POST de evidencia, GET de la imagen y confirmación Entregado comprobados. El historial mostró los cinco eventos completos y la nota final.
- Galería: selección mediante el selector de documentos de Android, preparación y guardado comprobados. La observación en edición se conservó al adjuntar la imagen.
- El selector de fotos de Google del emulador falló con una excepción propia por claves duplicadas. La nueva opción Galería usa `OpenDocument`, que completó el recorrido. No se observó una excepción de la aplicación Ventas en Ruta.
- Pruebas realizadas con una API en puerto 8001 y base aislada `tmp/evidence-ui.sqlite`. La base comercial del usuario no se alteró para fabricar datos de prueba.
- Capturas revisadas en `docs/capturas/entregas/`. No se probaron teléfono físico, carga masiva ni sincronización automática; las fotos requieren conexión y el historial usa la caché comercial existente.

Uso y alcance en `ENTREGAS_E_HISTORIAL.md`.

## Nuevo inicio y autenticación — 27 de octubre de 2026

- Inicio cambiado a `Crea tu cuenta`, con estilo oscuro, formulario, visibilidad de contraseña, políticas y proveedores sociales. Capturas en `docs/capturas/registro/`.
- `assembleDebug testDebugUnitTest lintDebug` completado: 21 pruebas unitarias aprobadas, cero fallos. Incluyen 5 pruebas nuevas de validación de registro. Lint: cero errores, 29 advertencias.
- APK instalado en Pixel 6 y arranque comprobado. Se revisó visualmente la pantalla inicial y se probaron mostrar/ocultar contraseña, acceso a la demostración comercial, regreso y acceso al registro offline.
- Sin configuración Firebase, el inicio no se bloquea ni simula cuentas: informa la configuración pendiente y deshabilita el envío. No apareció un error AndroidRuntime durante el recorrido.
- **Registro remoto, verificación por correo y Google/Apple no probados de extremo a extremo**: el usuario confirmó que todavía no tiene Firebase ni Apple Developer. El código de integración está preparado; configuración y activación pendientes según `AUTENTICACION.md`.

## API REST pública — 27 de octubre de 2026

- `assembleDebug testDebugUnitTest lintDebug`: ejecución exitosa con JDK 17.
- 16 pruebas unitarias aprobadas: 6 de contrato Retrofit con MockWebServer, 5 de estado del módulo REST y 5 de validación de perfiles; cero fallos y cero omitidas.
- Android Lint: cero errores y 23 advertencias, conservadas sin ocultarlas.
- La compilación genera `app/build/outputs/apk/debug/app-debug.apk`.
- APK instalado y ejecutado en Pixel 6. Desde la interfaz se verificaron GET de 100 publicaciones, detalle GET, POST con respuesta 101, PUT, PATCH y DELETE contra JSONPlaceholder por Internet. Actualizar restauró el registro eliminado y su título original.
- Capturas reales en `docs/capturas/api-rest/`: listado, creación y eliminación. Se revisó visualmente el listado y la respuesta de creación.
- Logcat AndroidRuntime no mostró errores durante este recorrido. No se ejecutó una prueba manual de desconexión en esta ampliación; los fallos de red y HTTP se cubren en pruebas automatizadas.
- Las pruebas instrumentadas de perfiles y las pruebas de backend citadas abajo corresponden a verificaciones anteriores; no se contabilizan como ejecuciones nuevas.

Cobertura de la guía y pendientes de GitHub/Trello en `API_REST.md`.

## Ampliación Guía 14 del 20 de octubre de 2026

- Cinco pruebas unitarias de validación aprobadas y cinco pruebas instrumentadas aprobadas en Pixel 6 API 37.
- Las diez pruebas de la API comercial se ejecutaron nuevamente y pasaron: veinte pruebas automatizadas aprobadas en total.
- Room probado tras cerrar/reabrir la base, consulta por correo, fecha convertida y eliminación en cascada del evento relacionado.
- DataStore probado tras recrear la instancia, manteniendo el modo Premium.
- Importación privada de imágenes, rechazo de archivo inválido y eliminación de captura cancelada probados.
- Recorrido de interfaz: validaciones vacías, ingreso de datos ficticios, selección real desde el selector de galería, captura real con la cámara virtual del emulador, activación Premium y guardado en Room.
- Rotación antes de guardar: se conservaron los campos y se completó el registro.
- Cierre forzado y reapertura con Wi-Fi y datos deshabilitados: el listado mantuvo el perfil y el modo Premium se restauró. La foto guardada volvió a mostrarse.
- APK compilado y Android Lint sin errores; quedan avisos de actualizaciones y recomendaciones de estilo/herramientas.
- Capturas en `docs/capturas/guia14/`. Corresponden al emulador; no son evidencia de teléfono físico ni del panel Database Inspector.

No se publicó en GitHub ni Trello. Las pruebas físicas y la captura de Database Inspector de la entrega académica siguen pendientes. El procedimiento está en `MODULO_INTEGRAL.md`.

## Verificación histórica del MVP comercial

Fecha: 9 de septiembre de 2026.

## Resultados

- **API: 10 pruebas automatizadas aprobadas**, ejecutadas con `python -m unittest discover -s backend -v`.
- **APK debug compilado**, con `gradlew.bat assembleDebug`.
- **Android Lint aprobado**, sin errores bloqueantes. Se conservan avisos sobre versiones de herramientas, dependencias y nivel objetivo Android; no se ocultaron mediante una línea base.
- **Instalación y arranque en emulador Pixel 6, Android 17 (API 37)**: correctos.
- **Login real por Retrofit** con vendedor y API local: correcto; indicadores y pedido inicial visibles.
- **Creación desde la interfaz** de un pedido con una unidad de agua: total CLP 4.200, HTTP 200, pedido Pendiente y evento de creación visibles.
- **Persistencia privada Android**: comprobada existencia de `files/snapshot.json` mediante `run-as`.
- **Desconexión real del emulador**: aviso sin conexión y pedidos descargados visibles. Edición bloqueada.
- **Recuperación de red**: al pulsar Actualizar, desaparece el aviso y aparece Información actualizada.
- **Logcat AndroidRuntime**: sin errores durante el recorrido verificado.

Las capturas `capturas/resumen.png` y `capturas/sin-conexion.png` muestran pantallas reales del emulador.

## Qué no se ha probado

No se ejecutaron pruebas en un teléfono físico ni una matriz de versiones Android. No hay pruebas instrumentadas automatizadas de Compose; `testDebugUnitTest` no encontró fuentes de pruebas Android y no debe contarse como una suite aprobada. El flujo completo entre roles y sus restricciones sí se probó automáticamente en la API; la revisión interactiva Android cubrió vendedor, creación, consulta y conectividad.

La aplicación está pensada para una demostración académica controlada y requiere la API de prueba activa.
