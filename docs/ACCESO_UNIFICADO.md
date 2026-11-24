# Acceso Firebase al módulo comercial — 12 de noviembre de 2026

## Flujo implementado

1. Iniciar sesión con correo o Google; verificar el correo cuando corresponda.
2. En «Tu cuenta», pulsar **Entrar a Ventas en Ruta**.
3. Android envía un ID token Firebase en Authorization. El cliente renueva el token con Firebase cuando lo necesita; nunca lo guarda en Room ni en archivos del proyecto.
4. La API verifica la firma con certificados públicos de Google y comprueba audiencia, emisor, vencimiento, tiempos, UID y correo verificado.
5. El servidor resuelve el UID en `firebase_access`, obtiene el usuario comercial y aplica su rol/asignaciones. Un rol enviado por el cliente o contenido en claims no concede permisos.

Sin asignación devuelve 403 y un mensaje de acceso pendiente; no crea administradores ni entrega datos comerciales. Un usuario comercial desactivado queda bloqueado inmediatamente. Cambiar o cerrar la cuenta Firebase invalida el estado comercial de la app. Cerrar la sesión Firebase comercial también cierra Firebase.

## Ejecutar localmente

```powershell
.\setup-api.ps1
.\start-api.ps1
```

El modo predeterminado ahora es **Firebase** para `ventas-en-ruta-a996f`. Se creó un respaldo local previo a la migración, dentro de `backend/data` (ignorado por Git). No se borraron pedidos ni perfiles.

La demostración antigua requiere `start-api.ps1 -Demo` y solo escucha en localhost. No usar esa opción al desplegar. Se mantiene para ejercicios y pruebas existentes. El botón de demostración no puede entrar con contraseña en una API que está en modo Firebase.

## Asignar el primer acceso

Obtener el UID desde Firebase Authentication → Usuarios o desde la pantalla «Tu cuenta». Un operador con acceso al servidor asigna el UID explícitamente:

```powershell
.\.venv\Scripts\python.exe backend/grant_access.py --uid UID_VERIFICADO --user-id ID_COMERCIAL
```

En la base de demostración inicial: 1 Administrador, 2 Supervisor, 3 Vendedor y 4 Repartidor. **No ejecutar el ejemplo sin sustituir UID e ID por los autorizados.** La asignación vincula a los datos ya existentes de ese usuario. No se reemplazan asignaciones existentes silenciosamente. El rol no se selecciona desde el formulario de registro.

## Preparación de despliegue HTTPS

Incluidos Dockerfile, compose.yaml, Caddyfile y entrada WSGI para Gunicorn. El contenedor de API no publica su puerto al exterior; Caddy termina HTTPS. SQLite se conserva en un volumen. Gunicorn debe mantener **un worker** porque Store conserva estado en memoria; esta versión no está diseñada para múltiples réplicas.

En un servidor Linux con Docker, un dominio apuntando al servidor y puertos 80/443 disponibles:

```sh
export API_DOMAIN=api.tu-dominio.cl
docker compose up -d --build
```

No se ha comprado alojamiento ni publicado el servicio. `docker compose config` se validó con un dominio de ejemplo; el contenedor no se ejecutó aquí porque no se encontró un motor Docker disponible. La ejecución de WSGI y sus respuestas se comprobaron mediante pruebas Python.

Para compilar la app con la URL definitiva:

```powershell
.\build-release.ps1 -ApiUrl 'https://api.tu-dominio.cl/'
```

La imagen nueva siembra datos académicos en su primer inicio; no copia automáticamente la base del equipo. Antes de usar datos reales hay que planificar la migración, respaldos externos y pruebas de restauración, límites por IP, monitoreo y endurecimiento del servidor.

## Validación y límites

- 36 pruebas backend: incluyen tokens firmados con una clave de prueba, rechazo de manipulación/proyecto/emisor/vencimiento/correo, permisos no asignados, rol del servidor, desactivación y persistencia. El transporte de certificados se sustituye en esas pruebas: no son un login real con Google.
- 33 pruebas JVM aprobadas; compilación debug y Lint sin errores (40 advertencias conservadas).
- Falta asignar el UID autorizado y completar una prueba de extremo a extremo con la cuenta del usuario.
- La validación pública no consulta revocaciones en Firebase en cada petición. Un ID token ya emitido puede durar hasta su vencimiento; la desactivación comercial del usuario sí se aplica en cada petición. Antes de producción, incorporar Firebase Admin con una identidad de servicio restringida para comprobar revocaciones, o una estrategia equivalente.
- Los perfiles Room siguen siendo locales: la unificación de sus datos con la cuenta es un trabajo separado.

Referencias: [verificación de ID tokens](https://firebase.google.com/docs/auth/admin/verify-id-tokens), [google-auth para Firebase](https://googleapis.dev/python/google-auth/latest/reference/google.oauth2.id_token.html), [sesiones y revocación](https://firebase.google.com/docs/auth/admin/manage-sessions).
