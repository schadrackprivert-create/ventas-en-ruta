# Autenticación y acceso comercial 1.5

## Entrega actualizada

19/11/2026: el usuario restauró manualmente los archivos originales. El script
verificó que el certificado coincide con la firma histórica y assembleRelease
terminó correctamente. apksigner verify también pasó. APK disponible en
entregables/Ventas-en-Ruta-1.5.apk. Puede actualizar la versión release previa
sin desinstalar. Cloudflare /health respondió correctamente. No había emulador
ni teléfono conectado: la prueba visual de entrada automática sigue pendiente.
Las notas de firma faltante más abajo describen el incidente anterior, resuelto.

## Cambios aplicados

- AuthScreen comprueba automáticamente la identidad Firebase y navega al módulo
  comercial al completar la verificación. Ya no muestra UID ni botones de entrada
  manual, publicaciones o perfiles técnicos a la cuenta verificada.
- Firebase conserva la sesión; al abrir/reanudar el módulo se consultan permisos
  actuales. La respuesta snapshot incluye current_user para refrescar el rol.
- Pantallas diferenciadas: pendiente, rechazada, suspendida, acceso revocado,
  empresa no autorizada, sesión inválida y error de conexión. La comprobación se
  puede repetir; también se puede cerrar sesión y cambiar de cuenta.
- El servidor mantiene solicitudes y decisiones; registrarse de nuevo no borra
  un rechazo. Administrador puede reconsiderarlo mediante aprobación explícita.
- Solicitudes muestra nombre, correo, UID, fecha local, estado y empresa. Solo
  Administrador puede aprobar/rechazar. Suspensión y cambio de rol siguen en la
  lista de usuarios. No se permite modificar el acceso propio ni autoaprobarse.
- Publicaciones API se conserva exclusivamente en el recorrido demo.
- Empresa fijada por despliegue y persistida en D1. Se comprueban pertenencia y
  empresa de la solicitud y del usuario a modificar; no se confía en el cliente.
  Este diseño sigue siendo UNA empresa por despliegue/base, no un SaaS multiempresa.
- Se conservan datos, pedidos, fotos, rutas e historiales; la migración agrega
  columnas y no reinicia ni importa datos demo.

## Archivos principales

Android: auth/AuthScreen.kt, AccessState.kt, FirebaseAccessScreen.kt,
AppViewModel.kt, Data.kt, MainActivity.kt. Versión 1.5 / versionCode 6.
Cloudflare: src/index.js, src/domain.js, migrations/0003_access_status.sql.

## Verificación al 19 de noviembre de 2026

- `cd cloudflare; npm test`: 18 pruebas, cero fallos. Incluyen cuenta pendiente,
  aprobación, rechazo persistente, suspensión, rol revocado con sesión existente,
  acceso revocado, empresa ajena, flujo de entrega y evidencia fotográfica.
- `gradlew.bat --no-daemon --max-workers=2 testDebugUnitTest --console=plain`:
  BUILD SUCCESSFUL; informes de 38 pruebas, cero fallos/errores. En esta ejecución
  Gradle reutilizó resultados vigentes (UP-TO-DATE), no se afirma ejecución nueva.
- `build-release.ps1`: compiló correctamente, pero generó una firma sustituta al
  no encontrar el almacén en la ruta actual. Ese APK NO debe distribuirse como
  actualización. El script ahora rechaza firmas distintas de la original y no
  crea otra si faltan archivos.
- No hay emulador conectado en la revisión del 19/11. Falta prueba visual de
  entrada automática y reapertura con la versión 1.5.

## Pendientes externos

1. Restaurar/verificar el almacén ORIGINAL desde la carpeta anterior de Codex.
   No enviar claves ni contraseñas por chat. La comprobación automática de su
   certificado protege contra una actualización incompatible.
2. Renovar OAuth Cloudflare. No ejecutar de nuevo la migración 0003 sin consultar
   antes PRAGMA table_info: contiene ALTER TABLE no repetibles.
3. Respaldar D1 (el intento previo falló por conexión), aplicar migración una vez,
   desplegar Worker y probar /health y rechazo de accesos sin token.
4. Generar APK firmado con clave original e instalar como actualización sin
   eliminar datos. Probar cuenta aprobada automáticamente, cierre/reapertura y
   una segunda cuenta real pendiente/rechazada/suspendida.

Actualización del 19/11: respaldo D1 descargado en tmp/cloudflare-before-auth-1.5.sql,
migración 0003 aplicada una vez y Worker publicado como
1d84b762-0758-4605-b43a-360169952098. /health respondió {"status":"ok"}.
La API ya contiene estos cambios; sigue pendiente restaurar/verificar la firma
original para distribuir el APK 1.5 y probarlo visualmente.
La validación pública JWT conserva el límite conocido: no consulta revocación de
Firebase en cada petición; los cambios comerciales sí se consultan cada vez.
