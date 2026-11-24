# Ventas en Ruta 1.7

- Perfil comercial con nombre, foto propia o foto de Google y vista ampliada.
- Solicitudes pendientes visibles y resolubles en Alertas para administradores; actualización cada 30 segundos con la app abierta.
- Entrada de demostración oculta en la APK release; módulos académicos conservados en código de desarrollo.
- Clientes, productos y rutas editables por administradores. Desactivación preserva historial.
- Precio, stock y meta comercial configurables. Stock se descuenta al confirmar el pedido; se agregan cantidades repetidas y se bloquean faltantes. Productos antiguos sin inventario deben configurarse; no se inventan existencias.
- Backend valida rol, entradas y versiones, y mantiene auditoría.

## Validación

41 pruebas JVM Android y 22 pruebas Node aprobadas. Compilación release con firma original. Cloudflare versión 974fc774-a072-42f3-91c3-c0a1d5cbb217; health responde ok.

## Pendiente

No había dispositivo conectado para la prueba visual final. Las notificaciones son internas con la app abierta, no push en segundo plano. No se han borrado los registros precargados vinculados a pedidos/entregas: falta decidir si conservar ese historial o empezar vacío manteniendo cuentas y permisos. La privacidad pública requiere definir responsable, contacto y plazos de conservación. Apple sigue necesitando configuración externa. Infraestructura actual de una empresa por despliegue y estado agregado, no una plataforma multitenant de gran escala.
