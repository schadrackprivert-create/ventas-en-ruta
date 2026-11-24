# Ventas en Ruta

**Acceso unificado (12/11):** cuenta Firebase → Entrar a Ventas en Ruta → permisos asignados por el servidor. Antes de iniciar la API ejecuta `setup-api.ps1`. `start-api.ps1` ahora usa Firebase; para cuentas ficticias utiliza `start-api.ps1 -Demo`. Ver [configuración, asignación de acceso y despliegue](docs/ACCESO_UNIFICADO.md).

Versión 1.1: cinco accesos inferiores (Inicio, Cámara, Eventos, Alertas y Perfil), eventos exportables a PDF y controles de red/acceso reforzados. Ver [navegación final y límites de seguridad](docs/NAVEGACION_FINAL.md).

MVP académico Android para el caso **Ventas y Distribución, DSY1105**. La carpeta original contenía solamente el enunciado PDF; esta implementación parte desde cero. Todos los usuarios, ubicaciones, pedidos y productos son ficticios.

## Módulo integral Guía 14

La app abre ahora en **Crea tu cuenta**, con el diseño oscuro solicitado e integración de Firebase Authentication. El proyecto Firebase está conectado; falta habilitar y verificar los proveedores de correo y Google/Apple. Consulta [configuración y estado de autenticación](docs/AUTENTICACION.md). **Abrir demostración de ventas** lleva al acceso comercial descrito abajo; **Registro y perfiles offline** abre el módulo local.

Se incorporó **Registro y perfiles offline**, accesible desde el login y desde el icono de persona en ventas. Incluye Room, DataStore, cámara, galería, validaciones, fotos con Coil, modo Premium animado y navegación de registro, resumen y listado. Funciona sin la API. Consulta [uso y cobertura de la Guía 14](docs/MODULO_INTEGRAL.md).

Las secciones siguientes describen el flujo comercial original. Su caché JSON se conserva; el nuevo módulo utiliza su propia base Room `perfiles.db`.

## API REST pública — Guía 14

Abre **Publicaciones API** desde el login o desde **Más** en ventas. Incluye consulta, detalle, creación, edición completa, cambio de título y eliminación mediante Retrofit, Coroutines y StateFlow. Requiere Internet, pero no la API local. JSONPlaceholder simula las escrituras sin persistirlas. Consulta [uso, arquitectura y pendientes académicos](docs/API_REST.md).

## Ejecutar

1. Desde esta carpeta, inicia la API con Python 3.10 o superior:

   ```powershell
   .\start-api.ps1
   ```

   El script usa Python disponible en este equipo. También puedes ejecutar `python backend/server.py` directamente. No requiere instalar paquetes. Crea automáticamente `backend/data/demo.sqlite` y escucha en `127.0.0.1:8000`. Mantén la terminal abierta.

2. Abre esta carpeta en Android Studio. Configura JDK 17, SDK Android 35 y permite la sincronización Gradle. Ejecuta `app` en un emulador Android API 26 o superior.
3. En la pantalla de acceso, conserva `http://10.0.2.2:8000/` para el emulador. Usa uno de los usuarios de la tabla.

| Usuario | Contraseña de demostración | Rol |
| --- | --- | --- |
| admin | Demo2026! | Administrador |
| supervisor | Demo2026! | Supervisor |
| vendedor | Demo2026! | Vendedor |
| repartidor | Demo2026! | Repartidor |

En un teléfono por USB, ejecuta `adb reverse tcp:8000 tcp:8000` y cambia la URL a `http://127.0.0.1:8000/`. Para usar la red local, inicia la API con `--host 0.0.0.0` y usa la IP local del PC; limita ese acceso a tu red de prueba.

## Funciones

- **Evidencia de entrega:** cámara/galería, vista previa y fotografía guardada en la API con permisos por pedido. **Historial completo:** cambios de estado, usuario, fecha y observaciones. [Ver demostración y límites](docs/ENTREGAS_E_HISTORIAL.md).

- Login con sesión temporal de ocho horas, control de roles en servidor y cierre de sesión.
- Administrador: crea usuarios ficticios, cambia roles y habilita/deshabilita cuentas; no modifica su propio acceso.
- Vendedor: consulta clientes y catálogo, crea pedidos con varias líneas, cantidades, fecha y prioridad; cancela sus pedidos pendientes.
- Supervisor: consulta ventas, indicadores y operación; confirma pedidos y asigna una ruta simulada.
- Repartidor: consulta exclusivamente sus rutas y entregas; inicia reparto, registra entrega o intento fallido y reintenta.
- Estados y versiones comprobados por API. Registro de eventos con actor y fecha UTC.
- Persistencia del servidor en SQLite y caché de consulta no sensible en almacenamiento privado Android.
- Manejo de desconexión con indicador visible, conservación de datos y reintento manual con Actualizar.

## Demostración sugerida

1. Ingresar como vendedor. Abrir Pedidos → +, agregar dos productos, elegir cliente, fecha y prioridad. Guardar.
2. Salir e ingresar como supervisor. En Pedidos, elegir Ruta Alameda y confirmar el nuevo pedido.
3. Ingresar como repartidor. Revisar Rutas y Entregas, marcar En ruta, escribir una observación ficticia y marcar Entregado.
4. Revisar el estado Entregado y los indicadores con supervisor.
5. Con una sesión abierta y datos descargados, detener la API y pulsar Actualizar. Verificar el aviso sin conexión y la consulta de datos guardados. Reiniciar la API; como las sesiones son temporales en memoria, al actualizar se solicitará ingresar nuevamente.
6. Para probar recuperación sin perder la sesión, cortar y restaurar la conectividad del emulador manteniendo la API encendida. Pulsar Actualizar para volver a habilitar la edición.
7. Con admin crear un usuario, cambiar su rol o desactivarlo. Una sesión afectada pierde acceso en su próxima solicitud.

## Arquitectura

```text
Jetpack Compose (MainActivity y pantallas)
          ↓ acciones / ↑ StateFlow
AppViewModel (estado, errores, ciclo de sesión)
          ↓
Repository (Retrofit, sesión en memoria, caché JSON privada)
          ↓ HTTP REST
API Python (autorización, validación, transacciones, idempotencia)
          ↓
SQLite (datos ficticios y trazabilidad)
```

Se usa JSON privado para la caché: Room/SQLite en Android es opcional en el enunciado. La API sí persiste en SQLite. Las credenciales y los tokens no se guardan en disco en Android; al cerrar sesión se borra la caché y al reiniciar la aplicación se solicita login. La consulta sin conexión se limita a una sesión ya autenticada. No se implementa una cola de escrituras offline: se exige conexión y se muestran errores sin anunciar guardados inexistentes.

## API de prueba

Todas las rutas salvo `/health` y `/login` requieren `Authorization: Bearer <token de prueba>`.

| Método y ruta | Función |
| --- | --- |
| GET /health | Estado del servicio |
| POST /login | `{username,password}` → token y usuario |
| POST /logout | Revoca sesión |
| GET /snapshot | Clientes, productos, pedidos, ventas, rutas, entregas e indicadores base filtrados por rol |
| POST /orders | `{request_id,client_id,items:[{product_id,quantity}],date,priority}` |
| PATCH /orders/{id} | `{version,status,route_id}`; route_id obligatorio al confirmar |
| PATCH /deliveries/{id} | `{version,status,note}` |
| POST /users | `{username,role}` |
| PATCH /users/{id} | `{role,active}` |

Respuestas de error: `{error: "mensaje"}` con HTTP 400, 401, 403, 404 o 409. Los totales se calculan en el servidor con precios del catálogo. `request_id` evita duplicar una creación reintentada con el mismo contenido; `version` detecta actualizaciones concurrentes. Si una actualización pierde su respuesta, Actualizar permite comprobar el estado real antes de repetir.

Flujo de pedido: Pendiente → Confirmado o Cancelado; Confirmado → En reparto → Entregado, con los dos últimos estados derivados de la entrega. Flujo de entrega: Pendiente → En ruta → Entregado o Fallido; Fallido → En ruta.

Ventas = monto de pedidos confirmados, en reparto y entregados, excluyendo pendientes y cancelados. Meta fija de prueba: CLP 250.000. El alcance de los indicadores coincide con los registros visibles para el rol; no representan contabilidad ni facturación real.

## Verificación

```powershell
python -m unittest discover -s backend -v
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug
```

El APK compilado queda en `app/build/outputs/apk/debug/app-debug.apk`. En Linux/macOS usa `bash gradlew`. La primera compilación necesita Internet para descargar dependencias. `local.properties` pertenece a cada equipo y no debe compartirse.

Las pruebas automatizadas de backend cubren flujo completo, autenticación, permisos, asignaciones, estados, validación, idempotencia, conflictos, persistencia SQLite y contrato HTTP. También incluye pruebas locales Kotest/MockK/JUnit y pruebas instrumentadas de Compose, Room y evidencias. Consulta [Guía 15 y firma release](docs/GUIA15_Y_FIRMA.md).

## Alcance y decisiones

Las rutas, vehículos, sucursales, coordenadas y catálogo están sembrados para la demostración. La asignación se selecciona al confirmar el pedido. Administrar rutas o productos, optimizar recorridos, GPS real y notificaciones quedan fuera del flujo comercial priorizado. Cámara y galería están incorporadas tanto a perfiles locales como a evidencias de entregas guardadas en la API. El dashboard existente se representa por la API local porque no se proporcionó una plataforma web ni sus endpoints.

HTTP sin cifrar se habilita exclusivamente para la demostración local. No usar el servicio como sistema productivo. Para evolucionarlo: HTTPS, sesiones persistentes seguras, límites de intentos de acceso, base de datos normalizada, paginación y mayor cobertura de dispositivos.

Configuración actual verificada mediante compilación: AGP 8.13.2 (ya presente al integrar la Guía 14), Gradle 8.13, JDK 17, Kotlin 2.1.20 y Compose BOM 2025.04.01. Las versiones se fijan en Gradle para mantener una compilación reproducible. Lint avisa de versiones posteriores; no se ocultaron estos avisos.
