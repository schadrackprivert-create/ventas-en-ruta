# Guía 15: pruebas y APK firmado

Revisión del 4 de noviembre de 2026. Fuente: PDF «3.2.2 Guía 15_ Detectando errores antes de que ocurran Testea tu App Móvil», 7 páginas. Para firma se revisaron los temas legibles de la captura 3.3.3.png; no se recibió la presentación completa.

## Implementación

| Requisito | Implementación |
| --- | --- |
| MVVM y separación de pruebas | `posts/data`, `repository`, `viewmodel`, `ui/screens`; pruebas en `src/test` y `src/androidTest` |
| Kotest y MockK | PostRepositoryKotest y PostViewModelKotest; servicio simulado, repositorio y ViewModel reales |
| Corrutinas | StandardTestDispatcher, runTest y restauración del dispatcher Main |
| JUnit 5 | Plataforma JUnit; AuthValidationTest usa Jupiter. Vintage conserva los tests JUnit 4 anteriores |
| Compose UI | PostScreenTest: listado, formulario inválido, cancelar/confirmar borrado, error y reintento |
| Evidencias | Informes Gradle, salida del backend y capturas en este directorio |
| APK release firmado | `build-release.ps1`, clave privada fuera del proyecto y configuración release sin depuración |
| GitHub y Trello | Pendientes de identificar. No existe `.git` local y el conector no devolvió repositorios accesibles; no demuestra que no exista un repositorio remoto |

La guía menciona JUnit 5, pero su ejemplo de Compose utiliza `org.junit.Test`, `org.junit.Rule` y `ui-test-junit4`. Se sigue esa combinación: JUnit 5 en JVM y JUnit 4 en instrumentación Android, sin atribuir a Compose una ejecución Jupiter que no tiene.

Los dobles de red aíslan las pruebas de UI; no certifican disponibilidad de JSONPlaceholder ni acceso real a Firebase. Las pruebas HTTP de backend usan bases temporales y no alteran pedidos del usuario.

## Repetir las pruebas

Resultado del 04-11-2026: **57 pruebas aprobadas** (28 locales, 11 instrumentadas y 18 backend), sin omitidas. Lint: 0 errores, 39 advertencias. Se conservan salidas en [pruebas/guia15](pruebas/guia15) y capturas de la UI con datos simulados en [capturas/guia15](capturas/guia15). No se probó un teléfono físico ni toda la matriz de versiones Android.

Desde PowerShell en la raíz del proyecto:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17.0.18'
.\gradlew.bat testDebugUnitTest lintDebug
# Con un emulador encendido:
.\gradlew.bat connectedDebugAndroidTest
python -m unittest discover -s backend -p 'test_*.py' -v
```

Informes HTML: `app/build/reports/tests/testDebugUnitTest/index.html`, `app/build/reports/androidTests/connected/debug/index.html` y `app/build/reports/lint-results-debug.html`. En Android Studio también se ejecuta cada clase con el triángulo junto a la prueba.

## Error encontrado y aprendizaje

El primer intento de Compose falló antes de interactuar: Espresso invocaba por reflexión `InputManager.getInstance`, no disponible en el emulador Android 17. Se actualizó AndroidX Test y se fijó Espresso 3.7.0, cuya [nota oficial](https://developer.android.com/jetpack/androidx/releases/test) documenta el uso de getSystemService. Este fallo era de infraestructura: no se eliminaron las aserciones de UI para ocultarlo.

Las pruebas comprueban que un formulario vacío no envía solicitudes y que cancelar una eliminación no borra datos. Las pruebas de ViewModel comprueban carga, recuperación de errores y cancelación de corrutinas; simulan la dependencia de red en lugar de reemplazar la lógica que se pretende verificar.

## Firma y distribución

```powershell
.\build-release.ps1
```

El script genera una clave RSA en la primera ejecución y la reutiliza en las siguientes. La clave y su contraseña quedan en `%LOCALAPPDATA%\VentasEnRuta\signing`, protegidas por permisos del usuario y SYSTEM. La contraseña no se imprime ni se incluye en argumentos. Guardar un respaldo privado de **ambos** archivos (`ventas-en-ruta.p12` y `credentials.json`); no subirlos a GitHub. La contraseña del JSON no está cifrada: la protección local son los permisos de Windows.

APK: `app/build/outputs/apk/release/app-release.apk`. Un APK contiene código compilado, recursos, manifiesto y firma. La firma permite verificar integridad y continuidad del firmante; no cifra los datos de negocio. La clave debug es para desarrollo; la release debe conservarse para firmar futuras actualizaciones, aumentando versionCode al distribuirlas.

Esta versión release tiene firma distinta a la debug. Android no permite actualizar una instalación debug directamente con ella. No se desinstaló la app ni se borraron datos del usuario. Para probar release, usar otro dispositivo/emulador o planificar un respaldo antes de cambiar la instalación.

Para Google en release falta registrar la SHA-1 del certificado release en Firebase y descargar la configuración actualizada. Apple requiere la cuenta y configuración de Apple Developer; sigue pendiente. Firmar no publica en Google Play ni convierte la API HTTP local en un servicio productivo.

Firma verificada con apksigner: APK Signature Scheme v2, un firmante RSA de 3072 bits. Paquete `cl.duoc.ventas`, versión 1.0 (versionCode 1), minSdk 26 y targetSdk 35; sin indicador debuggable.

SHA-1 release para Firebase: `71:29:32:5C:C8:A1:3B:8D:28:7B:82:29:06:E1:C5:78:46:02:62:32`.

SHA-256 del certificado: `61:90:8E:89:24:20:9D:99:75:5D:8F:09:9F:9D:8E:52:C2:84:D9:9A:1A:71:FB:5D:4B:98:AF:44:E9:00:88:DB`. La huella del certificado es pública; no es la contraseña ni el hash del archivo APK. Evidencia: `pruebas/guia15/firma-release.txt` y `apk-sha256.txt`.

## Trabajo colaborativo pendiente

| Estado | Tarea real |
| --- | --- |
| Finalizado | Incorporar pruebas Kotest, MockK, Jupiter y Compose |
| Finalizado | Preparar firma release reproducible sin claves en el proyecto |
| Por hacer | Identificar repositorio y compartir evidencias con commit «Creación de unit test» |
| Por hacer | Identificar/crear tablero Trello con Por hacer, En curso y Finalizado; asignar tareas reales del equipo |
| Por hacer | Configurar Firebase para la firma release y verificar Google en esa versión |
| Por hacer | Configurar Apple Developer si se exige acceso real con Apple |

No se inventaron commits, integrantes ni capturas de un tablero inexistente. Antes de subir el proyecto se deben excluir claves, archivos locales y datos de demostración; `.gitignore` ya contiene esas exclusiones.
