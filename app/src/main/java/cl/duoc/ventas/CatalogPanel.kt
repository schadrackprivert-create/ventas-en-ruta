package cl.duoc.ventas

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun CatalogPanel(kind: String, s: UiState, vm: AppViewModel) {
    var edit by remember { mutableStateOf<Map<String,Any>?>(null) }
    val rows: List<Map<String,Any>> = when(kind) {
        "products" -> s.data.products.map { mapOf("id" to it.id,"name" to it.name,"price" to it.price,"stock" to (it.stock ?: ""),"category" to it.category.orEmpty(),"unit" to (it.unit ?: "unidad"),"active" to (it.active != false),"version" to (it.version ?: 1)) }
        "clients" -> s.data.clients.map { mapOf("id" to it.id,"name" to it.name,"address" to it.address,"branch" to it.branch,"phone" to it.phone.orEmpty(),"latitude" to it.latitude,"longitude" to it.longitude,"active" to (it.active != false),"version" to (it.version ?: 1)) }
        else -> s.data.routes.map { mapOf("id" to it.id,"name" to it.name,"driver_id" to it.driver_id,"vehicle" to it.vehicle,"branch" to it.branch,"schedule" to it.schedule,"active" to (it.active != false),"version" to (it.version ?: 1)) }
    }
    Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
        if(s.user?.role=="Administrador") Button(onClick={edit=emptyMap()},enabled=!s.busy&&!s.offline) { Text("Agregar ${when(kind){"clients"->"cliente";"products"->"producto";else->"ruta"}}") }
        if(rows.isEmpty()) Text("Todavía no hay registros. Un administrador puede agregarlos aquí.")
        rows.forEach { row -> Panel(row["name"].toString(),if(row["active"]==false) "Desactivado" else "Activo") {
            when(kind) {
                "products" -> { Text(money(row["price"] as Int)); Text(if(row["stock"]=="") "Stock sin configurar" else "Stock: ${row["stock"]} · ${row["unit"]}") }
                "clients" -> { Text(row["address"].toString()); Text(row["phone"].toString()) }
                else -> Text("${row["vehicle"]} · ${row["schedule"]}")
            }
            if(s.user?.role=="Administrador") TextButton(onClick={edit=row},enabled=!s.busy&&!s.offline) { Text("Editar") }
        } }
    }
    edit?.let { original -> CatalogDialog(kind,original,s,vm) { edit=null } }
}

@Composable
private fun CatalogDialog(kind: String, original: Map<String,Any>, s: UiState, vm: AppViewModel, close:()->Unit) {
    val labels=when(kind) {
        "products" -> listOf("name" to "Nombre","price" to "Precio en pesos","stock" to "Stock disponible","unit" to "Unidad","category" to "Categoría (opcional)")
        "clients" -> listOf("name" to "Nombre","address" to "Dirección","branch" to "Sucursal","phone" to "Teléfono (opcional)","latitude" to "Latitud","longitude" to "Longitud")
        else -> listOf("name" to "Nombre","vehicle" to "Vehículo / patente","branch" to "Sucursal","schedule" to "Horario")
    }
    val values=remember { mutableStateMapOf<String,String>().apply { labels.forEach { (key,_) -> put(key,original[key]?.toString() ?: if(key=="unit") "unidad" else "") } } }
    var active by remember { mutableStateOf(original["active"] != false) }
    var driver by remember { mutableStateOf(original["driver_id"]?.toString() ?: "") }
    var error by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest={if(!s.busy)close()},title={Text(if(original.isEmpty()) "Nuevo registro" else "Editar registro")},text={
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            labels.forEach { (key,label) -> OutlinedTextField(values[key].orEmpty(),{values[key]=it.take(200)},label={Text(label)},singleLine=true,enabled=!s.busy) }
            if(kind=="routes") Choice("Repartidor",s.data.users.filter { it.active&&it.role=="Repartidor" }.map { it.id.toString() to it.username },driver) {driver=it}
            Row { Checkbox(active,{active=it},enabled=!s.busy); Text("Activo para nuevas operaciones") }
            Text("Desactivar conserva el historial existente.")
            if(error.isNotBlank()) Text(error,color=MaterialTheme.colorScheme.error)
            if(s.message.isNotBlank()) Text(s.message)
        }
    },confirmButton={Button(enabled=!s.busy&&!s.offline,onClick={
        val body=mutableMapOf<String,Any>("active" to active,"version" to (original["version"] ?: 1))
        var valid=true
        labels.forEach { (key,_) ->
            val raw=values[key].orEmpty().trim()
            val value: Any?=when(key){"price","stock"->raw.toIntOrNull();"latitude","longitude"->raw.replace(',','.').toDoubleOrNull();else->raw}
            if(value==null || (value is String&&value.isBlank()&&key !in listOf("category","phone"))) valid=false else body[key]=value!!
        }
        if(kind=="routes") {val id=driver.toIntOrNull();if(id==null)valid=false else body["driver_id"]=id}
        if(!valid) error="Completa los campos requeridos con valores válidos." else vm.write(kind,id=original["id"] as? Int,body=body,done=close)
    }) {Text("Guardar")}},dismissButton={TextButton(onClick=close,enabled=!s.busy){Text("Cancelar")}})
}

@Composable
fun GoalEditor(s: UiState,vm: AppViewModel) {
    var open by remember {mutableStateOf(false)}
    var value by remember(s.data.goal) {mutableStateOf(s.data.goal.toString())}
    TextButton(onClick={open=true}) {Text("Configurar meta comercial")}
    if(open) AlertDialog(onDismissRequest={open=false},title={Text("Meta de ventas")},text={Column {
        OutlinedTextField(value,{value=it},label={Text("Importe en pesos; 0 sin meta")})
        Text(s.message)
    }},confirmButton={Button(enabled=!s.busy&&!s.offline&&(value.toIntOrNull() ?: -1)>=0,onClick={vm.write("settings",body=mapOf("goal" to value.toInt()),done={open=false})}) {Text("Guardar")}},dismissButton={TextButton(onClick={open=false}){Text("Cancelar")}})
}
