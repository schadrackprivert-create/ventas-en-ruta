package cl.duoc.ventas

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.launch
import cl.duoc.ventas.profile.data.*
import cl.duoc.ventas.profile.ui.AppNavigation
import cl.duoc.ventas.profile.ui.UsuarioViewModelFactory
import cl.duoc.ventas.delivery.OrderHistory
import cl.duoc.ventas.delivery.AttachEvidence
import coil.compose.AsyncImage

private val Navy = Color(0xFF153549)
private val Teal = Color(0xFF007F75)
fun money(amount: Int): String = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-CL")).format(amount)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val database = AppDatabase.getDatabase(applicationContext)
        val preferences = PreferencesManager(applicationContext)
        val profileFactory = UsuarioViewModelFactory(UsuarioRepository(database.usuarioDao()), preferences, PhotoStore(applicationContext))
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Teal, secondary = Navy, background = Color(0xFFF3F6F8), surface = Color.White)) {
                Surface(Modifier.fillMaxSize()) { AppNavigation(profileFactory) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalesApp(vm: AppViewModel = viewModel(), onPerfil: () -> Unit = {}, onPosts: () -> Unit = {}, onCuenta: () -> Unit = {}, firebaseMode: Boolean = false) {
    var showPrivacy by remember { mutableStateOf(false) }
    val s by vm.state.collectAsStateWithLifecycle()
    var page by rememberSaveable(s.user?.id) { mutableStateOf("Inicio") }
    var newOrder by rememberSaveable { mutableStateOf(false) }
    var historyId by rememberSaveable(s.user?.id) { mutableStateOf<Int?>(null) }
    var evidenceId by rememberSaveable(s.user?.id) { mutableStateOf<Int?>(null) }
    val evidence by vm.evidence.collectAsStateWithLifecycle()
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_START) {
        if (firebaseMode) { if(s.user==null) vm.loginFirebase(BuildConfig.API_BASE_URL) else vm.refresh() }
    }
    val lifecycleOwner=androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(firebaseMode,lifecycleOwner) {
        if(firebaseMode) lifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            while(true) { kotlinx.coroutines.delay(30_000); vm.refresh(silent=true) }
        }
    }
    if (s.user == null) {
        if (firebaseMode) FirebaseAccessScreen(s, { vm.loginFirebase(BuildConfig.API_BASE_URL) }, { vm.logout(onCuenta) })
        else LoginScreen(s, vm, onPerfil, onPosts)
        return
    }
    val user = s.user!!
    val tabs = listOf("Inicio", "Cámara", "Eventos", "Alertas", "Perfil")
    val alerts = operationAlerts(s.data)
    val context = androidx.compose.ui.platform.LocalContext.current
    val readPrefs = remember(user.id) { context.getSharedPreferences("alerts_${user.id}", android.content.Context.MODE_PRIVATE) }
    var readIds by remember(user.id) { mutableStateOf(readPrefs.getStringSet("read", emptySet())!!.toSet()) }
    val unread = alerts.count { it.id !in readIds }
    var eventFilter by rememberSaveable { mutableStateOf("") }
    val events = s.data.audit.asReversed().filter { eventFilter.isBlank() || "${it.order_id} ${it.event} ${it.actor} ${it.note.orEmpty()}".contains(eventFilter, true) }
    val exportScope = rememberCoroutineScope()
    var exporting by remember { mutableStateOf(false) }
    var exportMessage by remember { mutableStateOf("") }
    var pendingReport by remember { mutableStateOf<List<Audit>>(emptyList()) }
    val export = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) exportScope.launch {
            exporting = true
            try {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { writeEventReport(it, pendingReport, user, s.offline) }
                        ?: error("No se pudo abrir el archivo")
                }
                exportMessage = "Reporte PDF guardado"
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                exportMessage = "No se pudo guardar el PDF. Inténtalo nuevamente."
            } finally { exporting = false; pendingReport = emptyList() }
        } else pendingReport = emptyList()
    }
    BackHandler(page != "Inicio") { page = "Inicio" }
    Scaffold(
        topBar = { TopAppBar(title = { Column { Text("Ventas en Ruta", fontWeight = FontWeight.Bold); Text("${user.username} · ${user.role}", style = MaterialTheme.typography.labelMedium) } }, actions = {
            IconButton(onClick = { if(firebaseMode) page="Perfil" else onPerfil() }) { Icon(Icons.Default.Person, "Mi perfil") }
            IconButton(onClick = { vm.refresh() }, enabled = !s.busy) { Icon(Icons.Default.Refresh, "Actualizar") }
            IconButton(onClick = { vm.logout { if (firebaseMode) onCuenta() } }, enabled = !s.busy) { Icon(Icons.AutoMirrored.Filled.ExitToApp, "Cerrar sesión") }
        }) },
        bottomBar = { SalesBottomBar(page, unread) { page = it } },
        floatingActionButton = { if (page == "Pedidos" && user.role in listOf("Administrador","Vendedor")) FloatingActionButton(onClick = { newOrder = true }) { Icon(Icons.Default.Add,"Nuevo pedido") } }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (s.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (s.offline) Text("Sin conexión · datos guardados · edición bloqueada", Modifier.fillMaxWidth().background(Color(0xFFFFE3AA)).padding(12.dp))
            if (s.message.isNotBlank()) Text(s.message, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), color = if (s.offline) Color(0xFF754600) else Teal)
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
                item { Text(page, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Navy) }
                when (page) {
                    "Inicio" -> {
                        item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { page = "Pedidos" }, modifier = Modifier.weight(1f)) { Text("Pedidos") }
                            OutlinedButton(onClick = { page = "Entregas" }, modifier = Modifier.weight(1f)) { Text("Entregas") }
                        } }
                        item { Column {
                            (listOf("Clientes", "Productos", "Ventas", "Rutas") + if(user.role == "Administrador") listOf("Usuarios") else emptyList()).forEach { target ->
                                TextButton(onClick = { page = target }) { Text(target) }
                            }
                            if (!firebaseMode) TextButton(onClick = onPosts) { Text("Publicaciones API") }
                        } }
                        item { Text("RESUMEN DE TU OPERACIÓN", style = MaterialTheme.typography.labelSmall, color = Teal) }
                        item { Panel("Ventas confirmadas", money(s.data.sales.sumOf { it.total })) { Text("Incluye pedidos confirmados, en reparto y entregados; excluye cancelados.") } }
                        if(user.role=="Administrador") item { GoalEditor(s,vm) }
                        if(s.data.goal>0) item { Panel("Meta comercial", "${(s.data.sales.sumOf { it.total }.toLong()*100 / s.data.goal.coerceAtLeast(1))}%") {
                            LinearProgressIndicator(progress = { (s.data.sales.sumOf { it.total }.toFloat()/s.data.goal.coerceAtLeast(1)).coerceIn(0f,1f) }, modifier = Modifier.fillMaxWidth())
                            Text("Meta configurada: ${money(s.data.goal)}")
                        } }
                        item { Panel("Entregas realizadas", "${s.data.deliveries.count { it.status == "Entregado" }} / ${s.data.deliveries.size}") { Text("Pendientes: ${s.data.deliveries.count { it.status != "Entregado" }}") } }
                        item { Panel("Pedidos por estado") { s.data.orders.groupingBy { it.status }.eachCount().forEach { (status,n) -> Text("$status: $n") }; if(s.data.orders.isEmpty()) Text("Sin pedidos todavía") } }
                        item { Text("Última actualización: ${s.data.updated_at.ifBlank { "Aún no disponible" }}", style = MaterialTheme.typography.bodySmall) }
                    }
                    "Cámara" -> {
                        item { Text("Evidencias de entregas", style = MaterialTheme.typography.titleLarge)
                            Text("Selecciona una entrega En ruta para tomar una foto o elegirla de la galería. Solo el repartidor asignado o un administrador pueden adjuntarla.") }
                        if (s.data.deliveries.isEmpty()) item { Text("No hay entregas disponibles. Las asignaciones aparecerán aquí al actualizar.") }
                        items(s.data.deliveries, key = { it.id }) { d ->
                            Panel("Entrega #${d.id} · Pedido #${d.order_id}", d.status) {
                                if (d.has_evidence) OutlinedButton(onClick = { vm.loadEvidence(d.id) }, enabled = !s.busy && !s.offline) { Text("Ver evidencia") }
                                if (user.role in listOf("Administrador", "Repartidor")) {
                                    Button(onClick = { evidenceId = d.id }, enabled = d.status == "En ruta" && !s.busy && !s.offline) { Text("Cámara / Galería") }
                                    if (d.status != "En ruta") Text("La captura se habilita al iniciar la entrega.")
                                }
                                TextButton(onClick = { page = "Entregas" }) { Text("Gestionar entrega") }
                            }
                        }
                    }
                    "Eventos" -> {
                        item { OutlinedTextField(eventFilter, { eventFilter = it.take(100) }, label = { Text("Buscar pedido, evento o usuario") }, modifier = Modifier.fillMaxWidth()) }
                        item {
                            Button(onClick = { pendingReport = events.toList(); export.launch("ventas-eventos-${LocalDate.now()}.pdf") }, enabled = !exporting, modifier = Modifier.fillMaxWidth()) { Text(if (exporting) "Exportando…" else "Exportar reporte PDF") }
                            if (exportMessage.isNotBlank()) Text(exportMessage)
                        }
                        if (events.isEmpty()) item { Text("Sin eventos para mostrar. Los cambios de pedidos y entregas quedan registrados en el servidor.") }
                        items(events) { event -> Panel("Pedido #${event.order_id}", event.event) {
                            Text("${event.actor} · ${event.date}")
                            if (!event.note.isNullOrBlank()) Text(event.note)
                            TextButton(onClick = { historyId = event.order_id }) { Text("Historial completo") }
                        } }
                    }
                    "Alertas" -> {
                        item { Text("$unread sin leer · Se actualizan automáticamente con la app abierta. Leer una alerta no resuelve el pedido ni aprueba una solicitud.") }
                        if (alerts.isEmpty()) item { Text("No hay alertas operativas pendientes.") }
                        items(alerts, key = { it.id }) { alert ->
                          val request=s.data.access_requests.orEmpty().find { "access-${it.uid}"==alert.id && it.status=="pending" }
                          if(request!=null && user.role=="Administrador") AccessRequestCard(request,s,vm)
                          else Panel(alert.title, if (alert.id in readIds) "Leída" else "Nueva") {
                            Text(alert.detail)
                            TextButton(onClick = { page = alert.destination }) { Text("Revisar ${alert.destination.lowercase()}") }
                            if (alert.id !in readIds) TextButton(onClick = {
                                readIds = (readIds.intersect(alerts.map { it.id }.toSet()) + alert.id)
                                readPrefs.edit().putStringSet("read", readIds).apply()
                            }) { Text("Marcar como leída") }
                        } }
                    }
                    "Perfil" -> {
                        if(firebaseMode) item { AccountProfilePanel(s,vm) }
                        item { Panel(user.username, user.role) {
                            Text(if (firebaseMode) "Tu acceso está protegido según el rol asignado." else "Sesión comercial de demostración. Los permisos se validan en el servidor.")
                            if(!firebaseMode) OutlinedButton(onClick = onPerfil) { Text("Editar perfil de demostración") }
                            Text("${user.username} · ${user.role}")
                            TextButton(onClick = { showPrivacy = true }) { Text("Privacidad y uso de datos") }
                            Button(onClick = { vm.logout { if (firebaseMode) onCuenta() } }, enabled = !s.busy) { Text(if (firebaseMode) "Cerrar sesión" else "Cerrar sesión comercial") }
                        } }
                    }
                    "Clientes" -> item { CatalogPanel("clients",s,vm) }
                    "Productos" -> item { CatalogPanel("products",s,vm) }
                    "Pedidos" -> {
                        if (s.data.orders.isEmpty()) item { Text("No hay pedidos. Crea el primero con el botón +.") }
                        items(s.data.orders.reversed(),key={it.id}) { o -> OrderCard(o,s,vm) { historyId = o.id } }
                    }
                    "Rutas" -> {
                        if(user.role=="Administrador") item { CatalogPanel("routes",s,vm) }
                        if(s.data.routes.isEmpty()) item { Text("No tienes rutas asignadas") }
                        items(s.data.routes) { r -> Panel(r.name,r.vehicle) {
                            Text("${r.branch} · ${r.schedule}")
                            Text("Repartidor #${r.driver_id} · ${s.data.deliveries.count { it.route_id == r.id }} entregas")
                            s.data.deliveries.filter { it.route_id==r.id }.forEach { d ->
                                val order=s.data.orders.find { it.id==d.order_id }; val c=s.data.clients.find { it.id==order?.client_id }
                                Text("• ${c?.name ?: "Pedido #${d.order_id}"} · ${c?.address.orEmpty()} · ${d.status}")
                            }
                        } }
                    }
                    "Entregas" -> {
                        if(s.data.deliveries.isEmpty()) item { Text("Sin entregas asignadas") }
                        items(s.data.deliveries,key={it.id}) { d -> DeliveryCard(d,s,vm, { historyId = d.order_id }, { evidenceId = d.id }) }
                    }
                    "Ventas" -> {
                        if(s.data.sales.isEmpty()) item { Text("Aún no hay ventas confirmadas") }
                        items(s.data.sales) { sale -> Panel("Pedido #${sale.order_id}",money(sale.total)) { Text(sale.date) } }
                    }
                    "Usuarios" -> {
                        if (firebaseMode) {
                            item { Text("Solicitudes de acceso", style=MaterialTheme.typography.titleLarge) }
                            item { Text("Cuentas de tu empresa. Actualiza para consultar nuevas solicitudes y decisiones.") }
                            if (s.data.access_requests.isNullOrEmpty()) item { Text("No hay solicitudes registradas") }
                            items(s.data.access_requests.orEmpty(),key={it.uid}) { request -> AccessRequestCard(request,s,vm) }
                        } else item { UserForm(s,vm) }
                        items(s.data.users,key={it.id}) { u -> UserCard(u,s,vm) }
                    }
                    "Más" -> item { Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        if (!firebaseMode) OutlinedButton(onClick = onPosts, modifier = Modifier.fillMaxWidth()) { Text("Publicaciones API") }
                        (listOf("Productos","Ventas","Rutas","Entregas") + if(user.role=="Administrador") listOf("Usuarios") else emptyList()).forEach { target -> OutlinedButton(onClick={page=target},modifier=Modifier.fillMaxWidth()) { Text(target) } }
                        Text("Ventas en Ruta",style=MaterialTheme.typography.bodySmall)
                    } }
                }
                item { Spacer(Modifier.height(70.dp)) }
            }
        }
    }
    if (showPrivacy) AlertDialog(onDismissRequest = { showPrivacy = false }, title = { Text("Privacidad y seguridad") }, text = { Text("Firebase gestiona tu cuenta y el servidor verifica tu identidad y permisos. Las fotos de entrega son visibles solo para usuarios autorizados por el servidor y se eliminan sus metadatos de ubicación. El reporte PDF contiene los eventos seleccionados: tú decides dónde guardarlo. Cerrar la sesión comercial elimina su caché local. No se recopila ubicación en segundo plano.") }, confirmButton = { TextButton(onClick = { showPrivacy = false }) { Text("Entendido") } })
    if(newOrder) OrderDialog(s,vm) { newOrder=false }
    historyId?.let { OrderHistory(it, s) { historyId = null } }
    evidenceId?.let { id -> s.data.deliveries.find { it.id == id }?.let { AttachEvidence(it, s, vm) { evidenceId = null } } }
    evidence?.let { bytes -> AlertDialog(onDismissRequest = vm::closeEvidence,
        title = { Text("Evidencia de entrega") }, text = { AsyncImage(bytes, "Foto guardada en la API", Modifier.fillMaxWidth().height(320.dp)) },
        confirmButton = { TextButton(onClick = vm::closeEvidence) { Text("Cerrar") } }) }
}

@Composable
fun Panel(title: String, value: String = "", content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth(), shape=RoundedCornerShape(18.dp), colors=CardDefaults.cardColors(containerColor=Color.White)) {
        Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text(title,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold,color=Navy)
            if(value.isNotBlank()) Text(value,style=MaterialTheme.typography.titleLarge,color=Teal)
            content()
        }
    }
}

@Composable
fun LoginScreen(s: UiState, vm: AppViewModel, onPerfil: () -> Unit = {}, onPosts: () -> Unit = {}) {
    var url by rememberSaveable { mutableStateOf("http://10.0.2.2:8000/") }
    var name by rememberSaveable { mutableStateOf("vendedor") }
    var password by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().background(Navy).statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp),verticalArrangement=Arrangement.spacedBy(18.dp)) {
        Spacer(Modifier.height(32.dp))
        Icon(Icons.Default.LocalShipping,null,tint=Color(0xFF68D9CA),modifier=Modifier.size(48.dp))
        Text("Ventas\nen Ruta",style=MaterialTheme.typography.displayMedium,color=Color.White,fontWeight=FontWeight.Bold)
        Text("Tu operación, en terreno.",color=Color(0xFFBBD4DF))
        Panel("Acceso al entorno de prueba") {
            OutlinedTextField(name,{name=it},label={Text("Usuario")},singleLine=true,modifier=Modifier.fillMaxWidth())
            OutlinedTextField(password,{password=it},label={Text("Contraseña")},singleLine=true,visualTransformation=PasswordVisualTransformation(),modifier=Modifier.fillMaxWidth())
            OutlinedTextField(url,{url=it},label={Text("URL de la API de prueba")},singleLine=true,modifier=Modifier.fillMaxWidth())
            Button(onClick={vm.login(url,name,password)},enabled=!s.busy && name.isNotBlank() && password.isNotBlank(),modifier=Modifier.fillMaxWidth()) { Text(if(s.busy) "Conectando…" else "Ingresar") }
            if(s.message.isNotBlank()) Text(s.message,color=MaterialTheme.colorScheme.error)
            Text("Usuarios: admin, supervisor, vendedor, repartidor\nContraseña de prueba: Demo2026!",style=MaterialTheme.typography.bodySmall)
            TextButton(onClick = onPerfil, modifier = Modifier.fillMaxWidth()) { Text("Registro y perfiles offline") }
            TextButton(onClick = onPosts, modifier = Modifier.fillMaxWidth()) { Text("Publicaciones API") }
        }
        Text("DSY1105 · Solo información ficticia",color=Color(0xFFBBD4DF))
    }
}

@Composable
fun OrderCard(o: Order,s: UiState,vm: AppViewModel, onHistory: () -> Unit) {
    var route by rememberSaveable(o.id) { mutableIntStateOf(s.data.routes.firstOrNull { it.active != false }?.id ?: 0) }
    Panel("Pedido #${o.id} · ${s.data.clients.find { it.id==o.client_id }?.name.orEmpty()}",money(o.total)) {
        Text("${o.status} · Prioridad ${o.priority} · ${o.date}")
        o.items.forEach { line -> Text("${line.quantity} × ${s.data.products.find { it.id==line.product_id }?.name.orEmpty()}") }
        if(o.status=="Pendiente") {
            if(s.user?.role in listOf("Administrador","Supervisor")) {
                Choice("Ruta",s.data.routes.filter { it.active != false }.map { it.id.toString() to it.name },route.toString()) { route=it.toInt() }
                Button(onClick={vm.write("orders",o.id,mapOf("version" to o.version,"status" to "Confirmado","route_id" to route))},enabled=!s.busy && !s.offline && route!=0) { Text("Confirmar y asignar") }
            }
            if(s.user?.role in listOf("Administrador","Supervisor","Vendedor")) TextButton(onClick={vm.write("orders",o.id,mapOf("version" to o.version,"status" to "Cancelado"))},enabled=!s.busy && !s.offline) { Text("Cancelar pedido") }
        }
        OutlinedButton(onClick = onHistory) { Text("Ver historial completo") }
    }
}

@Composable
fun DeliveryCard(d: Delivery,s: UiState,vm: AppViewModel, onHistory: () -> Unit, onEvidence: () -> Unit) {
    var note by rememberSaveable(d.id) { mutableStateOf(d.note) }
    val o=s.data.orders.find { it.id==d.order_id }
    val client=s.data.clients.find { it.id==o?.client_id }
    Panel("Entrega #${d.id} · Pedido #${d.order_id}",d.status) {
        Text("${client?.name.orEmpty()}\n${client?.address.orEmpty()}")
        Text("Ruta #${d.route_id} · ${s.data.routes.find { it.id==d.route_id }?.schedule.orEmpty()}")
        Text(if (d.has_evidence) "Foto de evidencia guardada" else "Sin evidencia fotográfica", style = MaterialTheme.typography.bodySmall)
        if (d.has_evidence) OutlinedButton(onClick = { vm.loadEvidence(d.id) }, enabled = !s.busy && !s.offline) { Text("Ver foto") }
        if (d.status == "En ruta" && s.user?.role in listOf("Administrador", "Repartidor")) {
            OutlinedButton(onClick = onEvidence, enabled = !s.busy && !s.offline) { Text(if (d.has_evidence) "Reemplazar foto" else "Adjuntar foto") }
        }
        TextButton(onClick = onHistory) { Text("Ver historial del pedido") }
        if(s.user?.role in listOf("Administrador","Repartidor") && d.status!="Entregado") {
            OutlinedTextField(note,{note=it.take(300)},label={Text("Observación de la entrega")},modifier=Modifier.fillMaxWidth())
            val targets=when(d.status) { "Pendiente","Fallido" -> listOf("En ruta"); "En ruta" -> listOf("Entregado","Fallido"); else -> emptyList() }
            targets.forEach { target -> Button(onClick={vm.write("deliveries",d.id,mapOf("version" to d.version,"status" to target,"note" to note))},enabled=!s.busy && !s.offline && (target=="En ruta" || note.isNotBlank())) { Text("Marcar: $target") } }
        } else if(d.note.isNotBlank()) Text(d.note)
    }
}

@Composable
fun Choice(label: String, options: List<Pair<String,String>>, selected: String, onSelect: (String)->Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick={expanded=true}) { Text("$label: ${options.find { it.first==selected }?.second ?: "Selecciona"}") }
        DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}) { options.forEach { (id,text) -> DropdownMenuItem(text={Text(text)},onClick={onSelect(id);expanded=false}) } }
    }
}

@Composable
fun OrderDialog(s: UiState,vm: AppViewModel,close: ()->Unit) {
    var client by rememberSaveable { mutableIntStateOf(s.data.clients.firstOrNull { it.active != false }?.id ?: 0) }
    var product by rememberSaveable { mutableIntStateOf(s.data.products.firstOrNull { it.active != false }?.id ?: 0) }
    var quantity by rememberSaveable { mutableStateOf("1") }
    var date by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var priority by rememberSaveable { mutableStateOf("Normal") }
    var cart by remember { mutableStateOf(listOf<Line>()) }
    var requestId by rememberSaveable { mutableStateOf(UUID.randomUUID().toString()) }
    fun changed() { requestId=UUID.randomUUID().toString() }
    val validDate=runCatching { LocalDate.parse(date) }.isSuccess
    AlertDialog(onDismissRequest={if(!s.busy) close()},title={Text("Nuevo pedido")},text={
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Choice("Cliente",s.data.clients.filter { it.active != false }.map { it.id.toString() to it.name },client.toString()) { client=it.toInt();changed() }
            Choice("Producto",s.data.products.filter { it.active != false }.map { it.id.toString() to it.name },product.toString()) { product=it.toInt() }
            OutlinedTextField(quantity,{quantity=it},label={Text("Cantidad (1-1000)")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
            TextButton(onClick={cart=cart+Line(product,quantity.toInt());changed()},enabled=product!=0 && (quantity.toIntOrNull() ?: 0) in 1..1000 && cart.size<50) { Text("Agregar producto") }
            cart.forEachIndexed { index,line -> Row { Text("${line.quantity} × ${s.data.products.find { it.id==line.product_id }?.name}",Modifier.weight(1f)); IconButton(onClick={cart=cart.filterIndexed { i,_ -> i!=index };changed()}) { Icon(Icons.Default.Close,"Quitar producto") } } }
            Text("Total: ${money(cart.sumOf { line -> line.quantity*(s.data.products.find { it.id==line.product_id }?.price ?: 0) })}",fontWeight=FontWeight.Bold)
            OutlinedTextField(date,{date=it;changed()},label={Text("Fecha AAAA-MM-DD")},isError=!validDate)
            Choice("Prioridad",listOf("Normal" to "Normal","Alta" to "Alta"),priority) { priority=it;changed() }
            if(s.message.isNotBlank()) Text(s.message)
        }
    },confirmButton={Button(onClick={vm.write("orders",body=mapOf("request_id" to requestId,"client_id" to client,"items" to cart,"date" to date,"priority" to priority),done=close)},enabled=!s.busy && !s.offline && cart.isNotEmpty() && client!=0 && validDate) { Text("Guardar") }},dismissButton={TextButton(onClick=close,enabled=!s.busy) { Text("Volver") }})
}

private val roles=listOf("Administrador","Supervisor","Vendedor","Repartidor")
@Composable
fun AccessRequestCard(request: AccessRequest,s: UiState,vm: AppViewModel) {
    var role by rememberSaveable(request.uid) { mutableStateOf("Vendedor") }
    var decision by remember { mutableStateOf<String?>(null) }
    val pending=request.status in listOf("pending","rejected")
    Panel(request.name.ifBlank { request.email }, request.email) {
        Text("Empresa: ${request.company_name.ifBlank { "Ventas en Ruta" }}")
        Text("UID: ${request.uid}",style=MaterialTheme.typography.bodySmall)
        Text("Solicitud: ${runCatching { java.time.Instant.parse(request.requested_at).atZone(java.time.ZoneId.systemDefault()).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")) }.getOrDefault(request.requested_at)}")
        Text("Estado: ${when(request.status){"approved"->"Aprobada";"suspended"->"Suspendida";"rejected"->"Rechazada";else->"Pendiente"}}")
        if(pending && request.user_id!=s.user?.id) {
            Choice("Rol que tendrá",roles.map { it to it },role) { role=it }
            Button(onClick={decision="approve"},enabled=!s.busy && !s.offline) { Text("Aprobar acceso") }
            if(request.status=="pending") OutlinedButton(onClick={decision="reject"},enabled=!s.busy && !s.offline) { Text("Rechazar solicitud") }
        } else Text("Puedes gestionar su rol y suspensión en la lista de usuarios.")
    }
    if(decision!=null) AlertDialog(onDismissRequest={decision=null},title={Text("Confirmar decisión")},
        text={Text(if(decision=="approve") "${request.email} tendrá el rol $role y acceso a los datos de tu empresa." else "Se rechazará la solicitud de ${request.email}. No podrá acceder a los datos comerciales.")},
        confirmButton={Button(onClick={val approve=decision=="approve";decision=null;if(approve) vm.write("access-grants",body=mapOf("uid" to request.uid,"role" to role)) else vm.write("access-decisions",body=mapOf("uid" to request.uid,"status" to "rejected"))}) {Text("Confirmar")}},
        dismissButton={TextButton(onClick={decision=null}) {Text("Cancelar")}})
}
@Composable
fun UserForm(s: UiState,vm: AppViewModel) {
    var name by rememberSaveable { mutableStateOf("") }
    var role by rememberSaveable { mutableStateOf("Vendedor") }
    Panel("Crear usuario ficticio") {
        OutlinedTextField(name,{name=it},label={Text("Nombre de usuario")})
        Choice("Rol",roles.map { it to it },role) { role=it }
        Button(onClick={vm.write("users",body=mapOf("username" to name,"role" to role),done={name=""})},enabled=!s.busy && !s.offline && name.length in 3..24) { Text("Crear") }
        Text("Contraseña inicial: Demo2026!",style=MaterialTheme.typography.bodySmall)
    }
}
@Composable
fun UserCard(u: User,s: UiState,vm: AppViewModel) {
    var role by rememberSaveable(u.id,u.role) { mutableStateOf(u.role) }
    var active by rememberSaveable(u.id,u.active) { mutableStateOf(u.active) }
    Panel(u.username,if(u.active) "Activo" else "Inactivo") {
        if(u.id!=s.user?.id) {
            Choice("Rol",roles.map { it to it },role) { role=it }
            Row { Text("Acceso habilitado",Modifier.weight(1f)); Switch(active,{active=it}) }
            Button(onClick={vm.write("users",u.id,mapOf("role" to role,"active" to active))},enabled=!s.busy && !s.offline && (role!=u.role || active!=u.active)) { Text("Guardar acceso") }
        } else Text("${u.role} · Tu sesión")
    }
}
