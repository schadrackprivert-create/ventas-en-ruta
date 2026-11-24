# Gestión de accesos desde Android 1.4

Implementada para la API comercial Cloudflare. El servidor Python de desarrollo
conserva su asignación por script; no usa este registro de solicitudes.

1. El colaborador inicia sesión con Google o correo verificado y pulsa Entrar a
   Ventas en Ruta. La API registra su UID, correo y nombre únicamente desde el
   token Firebase verificado, nunca desde un formulario del cliente. Responde 403.
2. El Administrador abre Inicio → Usuarios y actualiza. Ve hasta 100 solicitudes
   pendientes, ordenadas por antigüedad. Cada una permite elegir rol y confirmar.
3. La aprobación crea un usuario comercial sin contraseña local y lo vincula al
   UID en la misma transacción que el estado comercial y la auditoría. Nunca se
   vincula a un usuario comercial existente ni se heredan pedidos de otro usuario.
4. El colaborador pulsa Volver a comprobar acceso; consulta de nuevo /identity
   y entra sin reinstalar. El rol procede del servidor.
5. Guardar acceso permite cambiar rol o suspender a otros usuarios. No se permite
   modificar el propio acceso, evitando perder el último administrador por acción
   propia. Una cuenta suspendida recibe 401 y la app borra su caché comercial.

Esta versión opera una sola organización comercial. La aprobación otorga acceso a
sus datos según el rol. No usar como servicio de varias empresas hasta implementar
aislamiento por empresa. No incluye invitaciones por email ni rechazo de solicitudes.
El administrador revisa manualmente que cada solicitante pertenece a su equipo.

Migración no destructiva: cloudflare/migrations/0002_access_requests.sql.
El esquema inicial requiere aplicar también esta migración antes del Worker 1.4.

Verificación automatizada: 15 tests Node aprobados, incluidos solicitudes sin
acceso, prohibición de autoaprobación, lista privada, aprobación por administrador,
reconsulta del acceso sin nuevo login, suspensión, UID inexistente e integridad.
Las pruebas usan SQLite en memoria y claves RSA de prueba; no crean cuentas
ficticias en Firebase ni conceden permisos a usuarios reales.

Worker desplegado: 02554c98-553b-4d05-a2bd-17c29425ea37.
Falta confirmar el recorrido completo con una segunda cuenta real del equipo.

Build release 1.4 y testDebugUnitTest completados correctamente. Firma APK
verificada; instalado como actualización en Ventas_Ruta_Release. Se comprobó
contra Cloudflare el acceso del Administrador y la pantalla Usuarios con
«Solicitudes de acceso» y estado «No hay solicitudes pendientes». Evidencia:
entregables/usuarios-1.4.png. APK: entregables/Ventas-en-Ruta-1.4.apk.
