# Perfil y solicitudes en Alertas — 1.6

El perfil comercial ahora muestra el nombre, correo, empresa, rol y foto de la
cuenta. Si todavía no hay foto guardada, usa la imagen Google disponible. La foto
se puede ampliar. Editar perfil permite nombre y foto de cámara/galería, guardados
en D1 para el UID autenticado. El perfil demo se conserva en su ruta separada.

Las imágenes se preparan con EvidencePhotos: se reducen y recodifican sin metadatos,
y la API valida PNG RGB/RGBA, dimensiones y 256 KB máximo. No se publican URLs de
fotos privadas. Cada snapshot solo devuelve el perfil propio. No se aceptan campos
de UID, rol o empresa para editar otro usuario desde /profile.

Las solicitudes pendientes aparecen en Alertas y suman al contador de la campana.
Solo el Administrador recibe las solicitudes desde el servidor. Se puede aprobar
o rechazar directamente en Alertas; al resolverlas dejan de contar. Usuarios
conserva el historial y los controles de suspensión y rol.

Con la app visible, consulta automáticamente cada 30 segundos; al volver a abrir
también actualiza. La consulta se detiene en segundo plano. No son notificaciones
push ni avisos con la app cerrada. No se solicita permiso de notificaciones Android.

Migración aditiva: cloudflare/migrations/0004_profiles.sql.
Pruebas API: 19 aprobadas, incluyendo privacidad del perfil, persistencia de foto,
validación y bloqueo a suspendidos. Pruebas Android agregadas para contador de
solicitudes, deduplicación, resolución y compatibilidad de respuestas antiguas.
La prueba en teléfono de cámara, galería y llegada de una solicitud real debe
completarse instalando el APK nuevo; no se simula ese resultado.
