# Cloudflare Workers + D1 — publicado 12 noviembre 2026

API: https://ventas-en-ruta-api.ventas-en-ruta-api.workers.dev/

Versión Worker: c1beaa02-0de6-444c-a081-5d40153bde2f.
APK Android 1.3 (versionCode 4), firmado con la clave release existente.
HTTPS `/health` responde 200. Se instaló como actualización en
Ventas_Ruta_Release, conservando Firebase. Con la API local del puerto 8000
DETENIDA, se abrió el módulo comercial como Administrador y se cargó el resumen.
Queda pendiente probar la instalación en un teléfono físico y el flujo completo
de captura y entrega sobre la nube (las pruebas automáticas de dominio son locales).

La API alternativa de `cloudflare/` conserva el contrato Android, usa Firebase
con firma RS256 y guarda el estado comercial, permisos y fotos en D1. No requiere
un proceso local ni Cloudflare Tunnel. El servidor Python se conserva para
desarrollo; no iniciarlo para usar el APK de nube.

## Cuenta y despliegue

Usar siempre `cloudflare/cf.ps1`, que aísla las credenciales con XDG_CONFIG_HOME
en LocalAppData/VentasEnRuta/cloudflare. La sesión predeterminada de Wrangler
pertenece a otro proyecto y no debe utilizarse para este despliegue.

1. `cloudflare/cf.ps1 login --device --browser=false --scopes account:read user:read workers:write workers_scripts:write d1:write`
2. `cloudflare/cf.ps1 whoami`: comprobar el correo autorizado de ventas rutas.
3. Crear exclusivamente una nueva D1: `cloudflare/cf.ps1 d1 create ventas-en-ruta`.
4. Reemplazar el ID de ejemplo en `cloudflare/wrangler.jsonc` con el devuelto.
5. Exportar una instantánea local: `.venv/Scripts/python.exe cloudflare/export_local.py`.
6. Aplicar `schema.sql` y luego `import-private.sql` con `d1 execute ventas-en-ruta --remote --file ...`.
   El archivo privado no incluye hashes de contraseñas; conserva asignaciones UID,
   pedidos y evidencias. Solo importar en una base NUEVA VACÍA. No usar REPLACE.
7. `cloudflare/cf.ps1 deploy`; conservar la URL HTTPS workers.dev obtenida.
8. Comprobar health, rechazo de acceso anónimo y flujo completo desde Android.
9. Compilar con `build-release.ps1 -ApiUrl https://URL/` y probar el APK en teléfono.

No activar un plan de pago ni asociar servicios facturables. Las cuotas Free se
deben comprobar en la consola antes del despliegue. El subdominio workers.dev
evita necesitar un dominio comprado.

## Integridad y límites

- No hay entrada de demostración ni claves de servicio en el APK/Worker.
- Firma, emisor, audiencia, expiración y correo verificado se comprueban antes de
  acceder a datos. El rol procede de D1; el cliente no puede autoconcedérselo.
- Cada escritura usa revisión optimista y batch transaccional, incluida la foto.
  Un conflicto responde 409: actualizar y reintentar; nunca sobrescribir a ciegas.
- El estado académico conserva el formato agregado del servidor original, limitado
  aquí a 1,5 MB. Para volumen comercial real hay que normalizar tablas y paginar.
- Fotos PNG RGB/RGBA hasta 256 KB, 1024x1024; no se publican URLs de fotos.
- Firebase revocado no se consulta en cada petición; sigue vigente la limitación
  del servidor Python. Desactivar el usuario comercial sí bloquea el acceso.
- No se guardan tokens en logs. La validación local no demuestra disponibilidad ni
  consumo de CPU del plan Free; comprobar fotos grandes en el entorno desplegado.
- Exportar D1 periódicamente a almacenamiento controlado por el titular. No
  reemplazar una base existente para restaurar sin un respaldo y revisión previa.

## Verificación realizada

Cuenta verificada: ventasrutas891@gmail.com. D1 `ventas-en-ruta` creada el
12 de noviembre y datos locales importados (estado y asignación Administrador).
ID: `6b2281c7-108f-4422-95c0-4b1b4f82dfd2`. NO volver a importar el archivo
inicial en esta base. La autorización corregida incluye `workers_scripts:write`
y el Worker ya está publicado. No se activó ningún plan de pago.

`cd cloudflare; npm test`: pruebas de flujo comercial, roles, idempotencia,
concurrencia, validaciones y JWT firmados con claves de prueba.
`wrangler deploy --dry-run`: empaquetado válido; no publica recursos.

Referencias oficiales:
- https://developers.cloudflare.com/workers/platform/pricing/
- https://developers.cloudflare.com/d1/platform/limits/
- https://developers.cloudflare.com/d1/worker-api/d1-database/
