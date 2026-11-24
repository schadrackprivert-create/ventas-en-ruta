# Guía 14: Consumiendo una API REST

Integración del 27 de octubre de 2026 en Ventas en Ruta. El módulo **Publicaciones API** consume https://jsonplaceholder.typicode.com/ mediante HTTPS y funciona independientemente de la API comercial local y de los perfiles offline.

## Cómo abrirlo

1. Ejecuta `app` desde Android Studio.
2. Desde el nuevo inicio pulsa **Abrir demostración de ventas**, y en el acceso comercial pulsa **Publicaciones API**. También está disponible en **Más** dentro de ventas para los roles que tienen esa pestaña. Una cuenta Firebase verificada tiene además un acceso directo.
3. Se consultan las 100 publicaciones. **Detalle** consulta una publicación individual.
4. **Crear publicación** envía usuario (1–10), título y contenido ficticio.
5. **Editar** envía todos los campos; **Solo título** envía únicamente el título; **Eliminar** pide confirmación.
6. **Actualizar publicaciones** recupera los originales y reinicia las simulaciones.

Necesita Internet; no necesita ejecutar `start-api.ps1` ni iniciar sesión comercial.

## Alcance de la API pública

JSONPlaceholder simula POST, PUT, PATCH y DELETE: responde a las solicitudes, pero no persiste sus cambios. La interfaz lo explica antes y después de operar. POST devuelve habitualmente el ID 101: su respuesta se presenta en una tarjeta separada, sin duplicar elementos ni permitir editar un registro inexistente en el servidor. Consulta la [documentación oficial](https://jsonplaceholder.typicode.com/guide/).

## Correspondencia con la guía

El código está en `app/src/main/java/cl/duoc/ventas/posts/`:

| Componente | Archivo | Responsabilidad |
| --- | --- | --- |
| Modelo | `data/model/Post.kt` | Post y datos de escritura validados |
| Servicio | `data/remote/ApiService.kt` | GET lista/detalle, POST, PUT, PATCH y DELETE |
| Cliente | `data/remote/RetrofitInstance.kt` | Singleton Retrofit, Gson y tiempos límite |
| Repositorio | `repository/PostRepository.kt` | Acceso a datos, validación y comprobación de errores HTTP |
| ViewModel | `viewmodel/PostViewModel.kt` | Coroutines, StateFlow, carga, errores y simulaciones |
| Pantalla | `ui/screens/PostScreen.kt` | Compose, LazyColumn, formularios y diálogos |

El permiso INTERNET ya existe en el manifiesto. El cliente público es independiente del cliente comercial y no envía su token de sesión. Las operaciones bloquean envíos duplicados mientras están pendientes. Los errores se muestran con opción de reintentar; un fallo de escritura conserva el formulario y no anuncia éxito. Un fallo al actualizar conserva la lista anterior.

## Verificación reproducible

```powershell
$env:JAVA_HOME='C:\Program Files\Java\jdk-17.0.18'
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug
```

Las pruebas `PostApiTest` comprueban rutas, verbos, JSON, validación, errores y ausencia de autorización comercial usando MockWebServer. `PostViewModelTest` comprueba el estado, los errores, la prevención de envíos duplicados y el reinicio de simulaciones. Estos servidores simulados permiten reproducir fallos; no constituyen evidencia de disponibilidad permanente del servicio público.

## Entrega académica pendiente

La guía también solicita nombre de proyecto con grupo, repositorio privado, colaboradores/docente, commits y tablero Trello con tareas y capturas. Se conserva el nombre del proyecto existente porque no se proporcionó nombre del grupo. No se creó ni publicó un repositorio o tablero ni se invitó a otras personas. Esas evidencias requieren los datos del grupo y las cuentas correspondientes.
