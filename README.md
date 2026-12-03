# Ventas en Ruta

Aplicación Android para ventas, inventario, pedidos y entregas. Usa Firebase Authentication y una API HTTPS en Cloudflare Workers con D1. Versión actual: **1.8**.

## Acceso a la versión comercial

**No existen usuarios ni contraseñas predeterminados para ingresar a la APK comercial.** Las antiguas cuentas `admin`, `vendedor`, `supervisor` y `repartidor` pertenecían exclusivamente al backend local de demostración. No funcionan con Firebase ni con Cloudflare.

1. Instala la APK firmada facilitada por el responsable del proyecto.
2. Crea tu cuenta con correo, contraseña y confirmación de contraseña; acepta las políticas y verifica el enlace recibido por correo. También puedes usar Google, sin completar el formulario de contraseña.
3. La app consulta automáticamente los permisos. Si tu cuenta es nueva, aparecerá como pendiente.
4. Un administrador debe aprobarla y asignarle un rol desde **Alertas → solicitud de acceso** o **Inicio → Usuarios**.
5. Pulsa **Volver a comprobar** en la cuenta pendiente. Una cuenta autorizada entra directamente al panel.

Para evaluar la aplicación, el evaluador debe registrarse e indicar su correo al administrador del proyecto para que apruebe la solicitud. No se publican contraseñas ni se asignan privilegios automáticamente. Las cuentas están en Firebase y los permisos en el servidor, no en los archivos del repositorio.

La base comercial se vació el 20/11/2026 a petición del propietario, conservando cuentas y permisos. El administrador debe agregar los clientes, productos y rutas reales antes de probar pedidos.

## Cuenta de evaluación del profesor

- Correo: **sc.privert@duocuc.cl**.
- Acceso: **Ya tengo cuenta → Iniciar sesión**, con correo y contraseña.
- La contraseña se entrega por un canal privado; no se publica en este repositorio.
- Estado al 03/12/2026: correo verificado y acceso comercial aprobado. Inicio de sesión con correo probado en el emulador con la APK 1.8.
- Rol: **Administrador**, asignado por autorización explícita del propietario para evaluar las funciones.

Para probarla, selecciona **Ya tengo cuenta → Iniciar sesión**, introduce el correo indicado y la contraseña entregada por privado. No uses el botón Crear cuenta: esta cuenta ya existe.

## Abrir y compilar desde GitHub

- Android Studio, JDK 17 y SDK Android 35; mínimo Android API 26.
- Abre la carpeta raíz y permite la sincronización de Gradle.
- **`app/google-services.json` no está incluido en GitHub.** Descarga el archivo Android del proyecto Firebase autorizado y colócalo en esa ruta. Sin él, el proyecto puede compilar pero el acceso Firebase no está disponible.
- Para Google, habilita el proveedor, registra la huella SHA-1 del certificado que firma esa compilación y vuelve a descargar `google-services.json`. El archivo debe contener un cliente OAuth web. La huella de debug de otro equipo es distinta de la firma de la APK oficial.
- No sustituyas el proyecto Firebase de una APK comercial por uno diferente: el servidor valida el proyecto de origen.
- En el emulador usa una imagen con Google Play e inicia sesión con una cuenta Google. Correo/contraseña es una alternativa independiente.

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```

APK debug: `app/build/outputs/apk/debug/app-debug.apk`. Esta compilación necesita tener su firma configurada en Firebase para usar Google. La APK oficial ya incluye su configuración cliente.

La compilación comercial usa `build-release.ps1` y la clave original almacenada fuera del repositorio. No se comparten claves privadas ni contraseñas de firma. Para una evaluación normal no es necesario reconstruir ni modificar la APK oficial.

## Servidor comercial

La APK usa la API HTTPS de Cloudflare configurada en Gradle. **No necesita mantener el computador encendido ni ejecutar `start-api.ps1`.**

Código: `cloudflare/src`. Esquema y migraciones: `cloudflare/schema.sql` y `cloudflare/migrations`. Consulta [Cloudflare](docs/CLOUDFLARE.md). No importes datos ni ejecutes limpiezas en producción para probar el proyecto.

```powershell
npm ci --prefix cloudflare
npm test --prefix cloudflare
```

El backend Python en `backend/` y los módulos académicos locales se conservan para desarrollo y pruebas históricas. No son el sistema de acceso de la APK comercial. Sus cuentas de ejemplo no sirven para evaluar el inicio de sesión Firebase.

## Funciones disponibles

- Sesión Firebase, verificación por correo, recuperación de contraseña y acceso Google.
- Aprobación, rechazo, suspensión y roles controlados por el servidor.
- Inicio, Cámara, Eventos, Alertas y Perfil; nombre y foto de perfil editables.
- Solicitudes de acceso en Alertas del administrador, actualizadas con la app abierta.
- Clientes, productos, existencias, rutas y meta comercial administrables.
- Pedidos, confirmación con control de stock, reparto, fotografías e historial de entregas.
- Exportación de eventos a PDF y consulta de caché sin conexión; las escrituras requieren Internet.

## Límites actuales

- Apple requiere configuración externa y no está disponible para la evaluación actual.
- El seguimiento GPS en tiempo real todavía no está implementado.
- Las alertas se actualizan con la app abierta; no son notificaciones push en segundo plano.
- El servicio corresponde a una empresa por despliegue y utiliza un estado agregado en D1.
- Las capturas y documentos históricos pueden describir versiones anteriores. Este README describe el acceso actual.

Las pruebas de autenticación, permisos, catálogos, existencias y evidencias están en `cloudflare/test`; las pruebas Android, en `app/src/test` y `app/src/androidTest`.
