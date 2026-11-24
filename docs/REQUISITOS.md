# Cobertura del caso DSY1105

Esta matriz corresponde al caso comercial original. La ampliación posterior de Room, cámara, galería, DataStore y animaciones de la Guía 14 está descrita en `MODULO_INTEGRAL.md`.

## Problema y propuesta

La consulta desde navegador dificulta actualizar la operación durante visitas y entregas. Ventas en Ruta complementa el dashboard mediante una app Android que consulta una API de prueba y ofrece funciones diferenciadas para los cuatro perfiles. El proyecto original no incluía código, diseño ni servicios disponibles; la API local representa el sistema base del caso.

## Matriz de trazabilidad

| Requisito del PDF | Implementación | Comprobación |
| --- | --- | --- |
| Android, Kotlin, Compose, MVVM | Módulo app; MainActivity, AppViewModel, Repository | Compilación Gradle y arranque |
| Navegación y gestión de estado | Barra inferior, pantallas por rol, StateFlow y ViewModel | Cambiar secciones y volver; giro conserva sesión mediante ViewModel |
| Autenticación y autorización | Login, sesiones temporales y validación de rol en cada escritura | test_authentication_and_logout, test_rbac_and_assignment |
| Administrar usuarios y roles | Alta, cambio de rol y activación de cuentas ficticias | test_users_and_session_revocation |
| Clientes y productos | Consulta de catálogo, sucursal y dirección simulada | Pantallas Clientes y Productos |
| Pedidos con cantidades, fecha, prioridad y estado | Carrito de varias líneas, validación y total calculado por servidor | test_validation_and_transaction_rollback |
| Consulta de ventas | Ventas derivadas de pedidos confirmados, en reparto y entregados | test_complete_commercial_delivery_flow |
| Rutas y entregas asignadas | Ruta, vehículo, horario, cliente y dirección; filtrado por repartidor | test_rbac_and_assignment |
| Actualización controlada | Transiciones explícitas y control optimista por versión | test_conflict_and_terminal_state |
| Seguimiento y trazabilidad | Eventos con actor y fecha por pedido | test_complete_commercial_delivery_flow |
| Entregas fallidas | Observación requerida y reintento | test_failed_delivery_can_retry |
| Indicadores básicos | Ventas, meta, pedidos por estado, entregas realizadas y pendientes | Pantalla Resumen |
| Consumo de API REST | Retrofit y API Python con JSON y códigos HTTP | test_http_contract |
| Persistencia local | Caché JSON privada en Android; SQLite para la API | Inspección del archivo privado y test_persistence |
| Conectividad intermitente | Error visible, consulta de caché, bloqueo de edición y Actualizar | Guion de desconexión del README |
| Uso exclusivo de datos ficticios | Semillas y cuentas de demostración; sin servicios productivos | Revisión del código y datos iniciales |

## Historias de usuario y aceptación

1. Como vendedor, quiero crear un pedido durante una visita para registrar la venta potencial. Se acepta si requiere un cliente existente, al menos una línea, cantidades válidas y fecha; aparece como Pendiente y el total coincide con el catálogo.
2. Como supervisor, quiero confirmar y asignar pedidos para organizar despachos. Se acepta si únicamente un pedido Pendiente puede confirmarse y se crea una entrega con ruta y repartidor activo.
3. Como repartidor, quiero ver mis entregas y registrar resultados para mantener trazabilidad. Se acepta si no puedo consultar entregas ajenas, la secuencia es válida y el cierre requiere una observación ficticia.
4. Como administrador, quiero gestionar cuentas de prueba para demostrar permisos. Se acepta si un rol no administrador recibe 403 y si cambiar un acceso invalida las sesiones de esa cuenta.
5. Como usuario autenticado, quiero consultar lo descargado durante una interrupción. Se acepta si la app conserva los datos, muestra que está sin conexión, bloquea escrituras y permite actualizar al recuperarse.

## Modelo de información

- Usuario: identificador, nombre ficticio, rol, activo y hash de contraseña en el servidor.
- Cliente: identificador, nombre, sucursal, dirección y coordenadas simuladas.
- Producto: identificador, nombre y precio CLP entero.
- Pedido: cliente, vendedor, líneas, total, fecha, prioridad, estado y versión.
- Ruta: repartidor, vehículo ficticio, sucursal y horario.
- Entrega: pedido, ruta, repartidor, estado, observación y versión.
- Evento: pedido, actor, acción y fecha UTC.
- Venta: vista derivada del pedido; no implica emisión de documento tributario.

La base SQLite guarda una instantánea JSON transaccional, adecuada al tamaño acotado de la demo. Una evolución requeriría tablas normalizadas y restricciones relacionales.

## Límites de entrega

No se proporcionaron rúbrica adicional, formato de informe obligatorio ni requerimientos de publicación. Cámara, notificaciones y GPS real son opcionales y quedan fuera. La solución prioriza el flujo comercial y logístico. La caché no habilita inicio de sesión sin conexión ni sincronización automática de escrituras. La API debe estar encendida para autenticarse o modificar registros.
