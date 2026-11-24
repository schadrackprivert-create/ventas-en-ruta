# Evidencia fotográfica e historial del pedido

## Demostración

1. Inicia o reinicia la API con `./start-api.ps1`; necesita el código actualizado para ofrecer las rutas de fotografías. Los datos existentes se conservan.
2. Ejecuta `app` desde Android Studio. En el inicio abre **Abrir demostración de ventas** e ingresa como `repartidor`, contraseña de prueba `Demo2026!`, API `http://10.0.2.2:8000/`.
3. En **Entregas**, selecciona **Marcar: En ruta** en una entrega pendiente.
4. Pulsa **Adjuntar foto**, usa **Cámara** o **Galería**, revisa la vista previa y pulsa **Guardar foto**. Usa contenido ficticio.
5. **Ver foto** consulta la imagen guardada en el servidor. Puedes reemplazarla mientras la entrega siga En ruta; cada cambio queda registrado.
6. Escribe una observación y pulsa **Marcar: Entregado**. La foto es opcional; la observación sigue siendo obligatoria.
7. Pulsa **Ver historial del pedido**. En **Pedidos** también existe **Ver historial completo**. Se muestran todos los eventos disponibles, actor, fecha en la zona horaria del dispositivo y observaciones de los nuevos eventos.

El pedido inicial puede no tener eventos previos: se indica expresamente, sin inventar fechas de creación. Las notas antiguas no registradas por el servidor tampoco se reconstruyen.

## Permisos y almacenamiento

- Adjuntar/reemplazar: repartidor asignado o administrador, con conexión y entrega En ruta.
- Consultar: los mismos usuarios que pueden ver esa entrega en su snapshot. El vendedor solo ve las entregas de sus pedidos; el repartidor solo las asignadas.
- La foto se guarda en una tabla SQLite `evidence`, separada del snapshot. No se incluye base64 en el listado ni en la caché comercial.
- Una foto vigente por entrega. Reemplazar conserva el evento de cambio, pero no versiones antiguas de la imagen. No es un archivo inmutable de pruebas legales.
- Android corrige orientación, reduce tamaño a 1024 píxeles como máximo y 256 KB, y recodifica a PNG sin EXIF/GPS. Se admiten archivos fuente de hasta 20 MB.
- El servidor valida PNG, dimensiones, CRC, tamaño y descompresión acotada. Nunca usa una ruta aportada por el cliente.
- Guardar foto, aumentar versión y registrar evento se realiza en una transacción. Un reintento con la misma imagen no duplica eventos. Una versión antigua con una foto distinta devuelve conflicto.
- El historial descargado se consulta sin conexión durante la sesión comercial. Ver/guardar fotos requiere conexión. Un borrador visible permite actualizar la conexión y reintentar; no existe una cola de sincronización automática.
- Las fotos usan la API comercial local, no Firebase Storage. No cambian el acceso con Firebase ni los roles comerciales.

## API

Ambas rutas requieren `Authorization: Bearer <sesión comercial>`.

| Ruta | Solicitud / respuesta |
| --- | --- |
| POST `/deliveries/{id}/evidence` | `{version, image_base64}`; PNG de hasta 256 KB; responde `{ok:true}` |
| GET `/deliveries/{id}/evidence` | `{image_base64, mime_type:"image/png"}` |

`deliveries` incorpora `has_evidence`; los eventos nuevos incluyen `note`. Las bases anteriores se actualizan al abrirse sin borrar pedidos.

## Pruebas

`python -m unittest discover -s backend -v` incluye permisos de lectura/escritura, persistencia, reintentos, reemplazo, conflicto, estados, imágenes inválidas, rollback y contrato HTTP.

`EvidencePhotosTest` en Android comprueba orientación, eliminación de ubicación, reducción, rechazo de un archivo no válido y limpieza temporal. El recorrido manual se hizo en Pixel 6 contra una base de prueba separada en el puerto 8001, sin modificar la base comercial del usuario.

Capturas de cámara, foto guardada e historial en `docs/capturas/entregas/`. Son pruebas de emulador; no sustituyen pruebas en un teléfono físico.
