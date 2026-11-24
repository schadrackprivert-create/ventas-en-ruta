# Registro y autenticación real

La pantalla inicial es **Crea tu cuenta**, con fondo oscuro, formulario redondeado, contraseña visible/oculta, aceptación de políticas, botón azul y acceso con Google/Apple. La referencia recibida solo muestra la parte inferior; los campos superiores se adaptaron a nombre, correo y contraseña.

## Estado actual

**Integración del 12 de noviembre:** implementado el acceso comercial desde la cuenta Firebase mediante ID tokens verificados por la API y asignación explícita de UID a usuario comercial. Ver [ACCESO_UNIFICADO.md](ACCESO_UNIFICADO.md). El acceso con cuenta real está pendiente de la asignación del UID y prueba de extremo a extremo. Las descripciones anteriores sobre separación total de autenticaciones son históricas; el modo demo sigue siendo independiente.

**12 de noviembre de 2026:** `google-services (8).json` es idéntico al archivo (7): cliente web y Android release presentes, Android debug ausente. La captura del usuario confirma ambas huellas en Firebase. El JSON del proyecto anterior (5) contiene el cliente debug para el mismo paquete y certificado; un conflicto entre proyectos es una hipótesis respaldada por la restricción de unicidad de OAuth, pero no se ha confirmado el mensaje en Google Cloud. No se debe pedir al usuario repetir la misma huella indefinidamente ni inventar un cliente en el JSON. Se prepara un emulador separado `Ventas_Ruta_Release` para probar la firma válida sin desinstalar debug ni borrar sus datos.

**Actualización posterior del 11 de noviembre:** incorporado `google-services (7).json`, verificado para `ventas-en-ruta-a996f` y `cl.duoc.ventas`. Incluye cliente OAuth web y cliente Android con SHA-1 release `71:29:32:5C:C8:A1:3B:8D:28:7B:82:29:06:E1:C5:78:46:02:62:32`. No incluye todavía el cliente Android con la SHA-1 debug `49:52:01:E9:4D:50:2E:DB:B2:8B:32:F9:2C:F1:05:4E:5F:DD:3B:A6`. Añadirla en Firebase y descargar de nuevo. La configuración de Google release está presente; el acceso real aún requiere prueba con una cuenta del usuario. Correo/contraseña habilitado según captura y Google guardado según confirmación del usuario.

**11 de noviembre de 2026 — nuevo proyecto:** se incorporó `google-services (6).json` del proyecto `ventas-en-ruta-a996f`, paquete `cl.duoc.ventas`, creado con la cuenta indicada por el usuario como ventasrutas. Se conservó una copia local ignorada de la configuración anterior en `tmp/google-services-anterior.json`. El archivo nuevo todavía no contiene clientes OAuth: falta habilitar Google, añadir las huellas debug/release y volver a descargar la configuración. También debe habilitarse correo/contraseña en este proyecto. Los registros del proyecto anterior no se trasladan automáticamente. Los párrafos siguientes documentan la configuración histórica, ya reemplazada.

Actualización del 28 de octubre: se incorporó `google-services (5).json`, con un cliente web OAuth y la huella SHA-1 debug correcta. `assembleDebug` volvió a compilar exitosamente. El usuario confirmó la habilitación de Google y la captura de consola confirma correo/contraseña habilitado. Falta realizar el acceso Google y la verificación de un correo desde la app con una cuenta del usuario. Apple sigue pendiente de configuración.

El código integra Firebase Authentication para crear una cuenta por correo, iniciar sesión, enviar y reenviar la verificación, comprobarla con el servidor, recuperar contraseña y cerrar sesión. Google usa Credential Manager; Apple usa OAuth mediante Firebase, incluyendo recuperación del resultado pendiente al recrear la actividad.

**Proyecto conectado el 28 de octubre de 2026:** `ventas-en-ruta-30a6b`, paquete `cl.duoc.ventas`. Se incorporó el archivo descargado `google-services (4).json` como `app/google-services.json` y `assembleDebug` compiló correctamente. Falta verificar/habilitar los proveedores en la consola. El archivo todavía no contiene un cliente web OAuth de Google, por lo que ese acceso permanece deshabilitado. No se han probado registros remotos ni entrega de correos. Sin archivo de configuración, la app sigue explicando la configuración pendiente sin simular éxito.

Huellas de la firma debug de este equipo, obtenidas con `signingReport`:

```text
SHA-1: 49:52:01:E9:4D:50:2E:DB:B2:8B:32:F9:2C:F1:05:4E:5F:DD:3B:A6
SHA-256: D1:EA:B8:3C:61:F7:56:B3:3E:3A:54:5C:AA:CF:7B:AE:C8:23:F6:8A:A9:5D:04:B8:6F:81:06:0B:EC:D1:A2:29
```

El acceso comercial sigue usando la API Python y sus cuentas de demostración. Una cuenta Firebase no recibe roles administrativos o comerciales y no se envía su token a esa API. Integrar ambos sistemas requiere verificar tokens de Firebase en el backend y definir cómo un administrador asigna roles. Los perfiles Room siguen siendo un ejercicio local independiente.

## Activar correo y Google

1. En Firebase Console crea o selecciona el proyecto que corresponda a Ventas en Ruta. Registra una aplicación Android con paquete **cl.duoc.ventas**.
2. Obtén las huellas de firma ejecutando `./gradlew.bat signingReport`. Añade SHA-1 y SHA-256 de la variante que vas a instalar. Para distribución, añade también las de la firma de publicación.
3. En Authentication → Sign-in method, habilita **Correo electrónico/contraseña** y **Google**. Configura el correo de soporte solicitado por Google.
4. Descarga el archivo actualizado `google-services.json` y colócalo en `app/google-services.json`. El plugin se aplica automáticamente cuando existe el archivo. Debe contener el cliente web OAuth para Google.
5. Sincroniza Gradle y vuelve a ejecutar la app. Usa una cuenta de prueba bajo tu control. Crea la cuenta, abre el enlace recibido y pulsa **Ya verifiqué · Comprobar**. Prueba también recuperación, cierre y reapertura de sesión.
6. Para Google, usa un dispositivo/emulador con Google Play Services y una cuenta Google añadida.

La contraseña no se guarda en Room, preferencias ni estado serializable de la pantalla. Firebase administra la sesión. El estado verificado se comprueba con el servidor antes de mostrar la cuenta como confirmada tras abrir la aplicación.

## Activar Apple

Se requiere Apple Developer Program. Configura Sign in with Apple, un Service ID y la URL de retorno de Firebase `https://TU_PROYECTO.firebaseapp.com/__/auth/handler`. En el proveedor Apple de Firebase configura Service ID, Team ID, Key ID y clave privada. La clave `.p8` se carga en la consola del proveedor: **no debe añadirse al APK ni compartirse en el chat**. Configura también el relay de correo privado si usarás esos correos. Habilitar Firebase por sí solo no habilita Apple.

## Verificación pendiente y límites

Las pruebas de validación local y compilación no sustituyen las pruebas reales con proveedores. Sin configuración de este proyecto no se pueden verificar creación remota, entrega de correos ni OAuth Google/Apple de extremo a extremo. La app no vincula automáticamente cuentas de distintos proveedores. La política visible describe el prototipo académico; responsable, contacto, conservación, eliminación de cuentas y permisos comerciales deben definirse antes de un uso público.

## Referencias oficiales

- [Correo y contraseña](https://firebase.google.com/docs/auth/android/password-auth)
- [Verificación y recuperación](https://firebase.google.com/docs/auth/android/manage-users)
- [Google](https://firebase.google.com/docs/auth/android/google-signin)
- [Apple](https://firebase.google.com/docs/auth/android/apple)
