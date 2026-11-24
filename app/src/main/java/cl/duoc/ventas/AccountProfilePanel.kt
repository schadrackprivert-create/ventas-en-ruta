package cl.duoc.ventas

import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cl.duoc.ventas.delivery.EvidencePhotos
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun AccountProfilePanel(s: UiState, vm: AppViewModel) {
    val account=com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
    val profile=s.data.profile
    val name=profile?.name ?: account?.displayName ?: s.user!!.username
    val email=profile?.email?.takeIf { it.isNotBlank() } ?: account?.email.orEmpty()
    val photo=remember(profile?.image_base64,account?.photoUrl) {
        profile?.image_base64?.let { runCatching { Base64.decode(it,Base64.DEFAULT) }.getOrNull() } ?: account?.photoUrl
    }
    var viewing by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    Panel(name,s.user!!.role) {
        if(photo!=null) {
            AsyncImage(photo,"Foto de perfil de $name",Modifier.size(112.dp).clickable { viewing=true })
            TextButton(onClick={viewing=true}) { Text("Ver foto") }
        } else Icon(Icons.Default.AccountCircle,"Sin fotografía",Modifier.size(96.dp))
        Text(email)
        Text("Empresa: ${profile?.company_name ?: "Ventas en Ruta"}")
        Text("Cuenta activa · ${s.user.role}")
        Button(onClick={editing=true},enabled=!s.busy && !s.offline) { Text("Editar perfil") }
    }
    if(viewing) AlertDialog(onDismissRequest={viewing=false},title={Text("Foto de perfil")},text={AsyncImage(photo,"Foto de perfil ampliada",Modifier.fillMaxWidth().height(360.dp))},confirmButton={TextButton(onClick={viewing=false}){Text("Cerrar")}})
    if(editing) ProfileEditor(name,s,vm) { editing=false }
}

@Composable
private fun ProfileEditor(initialName: String,s: UiState,vm: AppViewModel,close:()->Unit) {
    val context=LocalContext.current
    val photos=remember { EvidencePhotos(context.applicationContext) }
    val scope=rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf(initialName) }
    var path by rememberSaveable { mutableStateOf<String?>(null) }
    var capture by rememberSaveable { mutableStateOf<String?>(null) }
    var preparing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val busy=s.busy||preparing
    fun importPhoto(uri:Uri,camera:Boolean=false) {
        preparing=true;error=""
        scope.launch {
            try {val next=photos.prepare(uri);photos.discard(path);path=next}
            catch(e:Exception){if(e is CancellationException)throw e;error="No se pudo preparar la fotografía"}
            finally {if(camera)photos.discardCapture(uri);capture=null;preparing=false}
        }
    }
    val camera=rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()){ok->capture?.let {if(ok)importPhoto(Uri.parse(it),true)else{photos.discardCapture(Uri.parse(it));capture=null}}}
    val gallery=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->uri?.let{importPhoto(it)}}
    fun dismiss(){if(!busy){photos.discard(path);capture?.let{photos.discardCapture(Uri.parse(it))};close()}}
    AlertDialog(onDismissRequest=::dismiss,title={Text("Editar perfil")},text={
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(name,{name=it.take(100)},label={Text("Nombre")},enabled=!busy,singleLine=true)
            path?.let{AsyncImage(File(it),"Nueva foto",Modifier.fillMaxWidth().height(180.dp))}
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                OutlinedButton(enabled=!busy,onClick={try{val uri=photos.capture();capture=uri.toString();camera.launch(uri)}catch(_:Exception){error="No se pudo abrir la cámara"}}){Text("Cámara")}
                OutlinedButton(enabled=!busy,onClick={try{gallery.launch(arrayOf("image/*"))}catch(_:Exception){error="No se pudo abrir la galería"}}){Text("Galería")}
            }
            Text("Tu nombre y foto se guardan en tu cuenta. El correo y el rol no se cambian desde aquí.")
            if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
            if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
            if(s.message.isNotBlank())Text(s.message)
        }
    },confirmButton={Button(enabled=!busy&&!s.offline&&name.trim().length>=2,onClick={
        preparing=true;scope.launch {
            try {
                val body=mutableMapOf<String,Any>("name" to name.trim())
                path?.let{val encoded=withContext(Dispatchers.IO){Base64.encodeToString(File(it).readBytes(),Base64.NO_WRAP)};body["image_base64"]=encoded}
                vm.write("profile",body=body){photos.discard(path);close()}
            }catch(e:Exception){if(e is CancellationException)throw e;error="No se pudo guardar el perfil"}finally{preparing=false}
        }
    }){Text("Guardar")}},dismissButton={TextButton(onClick=::dismiss,enabled=!busy){Text("Cancelar")}})
}
