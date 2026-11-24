# Ventas en Ruta 1.3

Archivo: Ventas-en-Ruta-1.3.apk (versionCode 4).
SHA-256: 2E2E3C0F103A47FC920B09FB0D9EDF7B1F2ECD491522FFE5DDA5A36BC0C16D58

1. Copiar el APK al teléfono Android 8.0 o superior.
2. Abrirlo y permitir la instalación desde esa aplicación si Android lo solicita.
3. Abrir Ventas en Ruta y entrar con la cuenta Google de ventas rutas.
4. Pulsar «Entrar a Ventas en Ruta». La cuenta ya tiene rol Administrador.

Requiere internet. No requiere computador encendido ni start-api.ps1.
API: https://ventas-en-ruta-api.ventas-en-ruta-api.workers.dev/

Las cuentas nuevas no reciben permisos comerciales automáticamente. Apple todavía
no está configurado. Las operaciones comerciales no se sincronizan completamente
sin conexión; los perfiles locales son independientes.

Si Android detecta una versión previa con firma distinta, no borrar sus datos:
respaldar primero y revisar la instalación. Este APK usa la clave release del
proyecto y actualiza la versión release 1.2 conservando la sesión.

Verificado: firma APK, actualización en emulador, acceso Firebase y resumen
comercial en Cloudflare con la API local detenida. Falta la prueba en teléfono
físico y el flujo completo de pedido/foto/entrega en la nube.
