# Cinco accesos y seguridad — 11 de noviembre de 2026

Adaptación solicitada de la referencia del profesor a **Ventas en Ruta**, sin cambiar el proyecto a vigilancia.

| Acceso inferior | Función |
| --- | --- |
| Inicio | Resumen comercial y accesos a pedidos, clientes, productos, rutas, entregas, ventas y usuarios según rol |
| Cámara | Entregas visibles para el usuario, captura o galería para evidencias En ruta, vista de fotos existentes y acceso a gestión de entregas |
| Eventos | Historial del servidor, búsqueda por pedido/evento/actor y exportación de los resultados a PDF multipágina mediante el selector de archivos Android |
| Alertas | Entregas fallidas, pedidos atrasados y pedidos prioritarios pendientes; contador sin leer y lectura persistente por usuario en este dispositivo |
| Perfil | Identidad y rol comercial, edición de perfil local/fotografía, cuenta Firebase, información de privacidad y cierre de sesión comercial |

La barra mantiene cinco accesos para todos los roles. Las pantallas comerciales secundarias se agrupan bajo Inicio. Leer una alerta no resuelve una entrega: el usuario debe gestionar el estado. Un cambio de versión genera una alerta nueva; al resolver la condición desaparece. No hay notificaciones push ni sensores de vigilancia. Los eventos y las alertas usan la última sincronización; sin red se indica que los datos están guardados y se bloquean cambios.

## Controles de seguridad

- HTTPS por defecto. HTTP solo para `10.0.2.2`, `127.0.0.1` y `localhost`, sin subdominios. Direcciones HTTP de la LAN ya no son aceptadas; para un teléfono físico usar un servidor HTTPS o redirección local mediante adb.
- Validación de URL: sin credenciales embebidas, fragmentos ni parámetros. Redirecciones deshabilitadas en el cliente comercial para evitar reenviar solicitudes a otro destino.
- Backend: bloqueo temporal por nombre de cuenta después de cinco fallos en un minuto; tipos y longitudes de credenciales validados; limpieza de sesiones vencidas y respuestas `no-store`/`nosniff`.
- Se mantienen autorizaciones por rol/asignación en servidor, vencimiento de sesiones, contraseñas con sal y PBKDF2, validación de imágenes y metadatos eliminados, FileProvider privado y respaldos Android deshabilitados.
- Tokens comerciales solo en memoria; cerrar sesión elimina su caché. Los PDF solo se escriben en el destino elegido por el usuario y pueden contener información operativa: compartirlos queda a su decisión.

La cuenta Firebase, el perfil Room y la sesión comercial de demostración siguen siendo independientes. El botón de cuenta permite gestionar Firebase; **no** se afirma que Firebase autorice el backend comercial. El backend conserva usuarios de demostración y requiere endurecimiento y despliegue HTTPS antes de uso productivo. El límite por cuenta no sustituye protección perimetral por IP, monitoreo o un proveedor de identidad de producción.

## Pendientes externos

Registrar SHA release en Firebase y probar Google con esa versión, configurar Apple Developer si se requiere, identificar repositorio/tablero y verificar en teléfono físico. La firma release no se instala como actualización de la firma debug.

## Verificación

Pruebas nuevas: cálculo de alertas (incluidos estados finales y versiones), restricciones de URL, intentos de acceso y sesión vencida, cinco accesos y contador, apertura de PDF multipágina con PdfRenderer. Se ejecutan además las pruebas anteriores de perfiles, evidencias y publicaciones. Resultados de esta revisión en `pruebas/final-navegacion`.

Configuración de red basada en la [documentación de Android](https://developer.android.com/privacy-and-security/security-config).
