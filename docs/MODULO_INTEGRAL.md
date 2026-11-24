# Módulo integral de perfiles locales

La Guía 14 se integra como un módulo de registro de perfiles de prueba dentro de Ventas en Ruta. Los perfiles se guardan únicamente en el teléfono y no crean credenciales para la API comercial.

## Acceso y uso

En la pantalla de acceso, pulsa **Registro y perfiles offline**. Si ya ingresaste a ventas, pulsa el icono de persona de la barra superior. No es necesario iniciar `start-api.ps1` para este módulo.

1. Pulsa **Registrar y ver Resumen** con campos vacíos para ver los errores.
2. Completa nombre, correo, clave de práctica y dirección ficticios. Acepta los términos de demostración.
3. Usa **Galería** para importar una imagen ficticia o **Cámara** para fotografiar un objeto de prueba.
4. Activa Premium: el botón cambia de gris a verde, aparece la tarjeta y se muestra una confirmación durante dos segundos.
5. Guarda. Solo después de que Room confirme la inserción se abre el resumen.
6. Abre **Listado**, busca por correo, consulta el detalle o elimina un registro con confirmación.
7. Cierra y abre la app sin Internet. Accede nuevamente al módulo: el listado mantiene los perfiles y la preferencia Premium se recupera.

La clave se valida pero no se almacena en Room, DataStore ni estado persistente. Tras guardar o tras la muerte del proceso se solicita nuevamente si vas a registrar otro perfil. La rotación normal conserva la clave en el ViewModel. Los datos del formulario no sensibles se restauran con SavedStateHandle.

## Implementación por requisito

| Parte de la guía | Archivos en `app/src/main/java/cl/duoc/ventas/profile/` |
| --- | --- |
| Estado y errores | `ui/UsuarioUiState.kt` |
| Room, DAO, singleton y convertidores Date/Uri | `data/UsuarioEntity.kt`, `UsuarioDao.kt`, `AppDatabase.kt`, `Converters.kt` |
| Entidad relacionada con ForeignKey | `data/RegistroEvento.kt`: evento de alta asociado al usuario, con eliminación en cascada |
| Preferencia persistente | `data/PreferencesManager.kt`: DataStore booleano |
| Repositorio y ViewModel compartido | `data/UsuarioRepository.kt`, `ui/UsuarioViewModel.kt` y su Factory |
| Validaciones reactivas | Nombre mínimo 3, correo válido, clave mínimo 6, dirección, términos y foto existente; después del primer intento se actualizan al escribir |
| Cámara y galería | `data/PhotoStore.kt`, launchers TakePicture y GetContent en `ui/RegistroIntegralScreen.kt` |
| Foto circular con Coil | `ui/components/ImagenInteligente.kt` |
| Animaciones | `animateColorAsState`, `AnimatedVisibility`, `derivedStateOf`, `rememberSaveable` y `PremiumCard.kt` |
| Carga | Espera inicial de 1500 ms y CircularProgressIndicator; operaciones de almacenamiento fuera del hilo de UI |
| Pantallas y navegación | `RegistroIntegralScreen.kt`, `ResumenScreen.kt`, `ListadoOfflineScreen.kt`, `AppNavigation.kt`; rutas registro, resumen, listado y ventas |

El resumen presenta el registro que efectivamente se guardó o se seleccionó del listado, mediante el mismo ViewModel. Así, un cambio posterior de la preferencia global no altera retroactivamente el modo guardado en cada usuario.

## Imágenes y permisos

La captura usa un archivo temporal en `getExternalFilesDir(Pictures)/capturas` y un FileProvider no exportado con permisos URI temporales. La cámara se delega a la aplicación del sistema mediante TakePicture: no se abre directamente el sensor y no se solicita el permiso CAMERA. GetContent tampoco requiere acceso general al almacenamiento. Si no hay una aplicación capaz de resolver la acción, se muestra un error.

Las imágenes se copian a `files/fotos` después de comprobar que son imágenes y no exceden 20 MB. No se depende de un permiso temporal de galería para verlas después. Cancelar el selector mantiene la foto anterior; cancelar cámara elimina su archivo temporal. Los archivos importados permanecen privados; desinstalar la app o borrar sus datos los elimina. Eliminar un perfil borra el registro y su evento, pero no elimina las copias de fotos que podrían seguir siendo usadas por otro perfil o borrador.

## Room y evolución del esquema

Base: `perfiles.db`. Tablas: `usuarios` y `registro_eventos`. El esquema inicial se exporta a `app/schemas/cl.duoc.ventas.profile.data.AppDatabase/1.json`.

No había Room en la versión anterior: esta es la versión 1, por lo que no corresponde inventar una migración. Cuando se cambie el esquema, se deberá añadir Migration(1, 2), registrar la migración en el builder y probar la conservación de datos. No se usa fallbackToDestructiveMigration.

## Pruebas y evidencia académica

```powershell
.\gradlew.bat testDebugUnitTest connectedDebugAndroidTest lintDebug assembleDebug
```

Las pruebas unitarias verifican los límites de validación. Las instrumentadas verifican Room tras reabrir la base, búsqueda, eliminación en cascada, DataStore tras recrear la instancia, fotos importadas, rechazo de archivos inválidos y descarte de captura cancelada.

Para la entrega del curso falta que la pareja ejecute el flujo en un teléfono físico y tome las evidencias requeridas:

1. Registro con errores.
2. Imagen seleccionada desde galería.
3. Foto capturada con cámara.
4. **App Inspection → Database Inspector → perfiles.db → usuarios**, junto con listado offline.

Las capturas de emulador no sustituyen las pruebas físicas. La captura de una tabla mediante herramientas de prueba no equivale a una captura del panel Database Inspector.

La carpeta no tenía repositorio Git. No se publicó código ni se creó una tarjeta en cuentas externas. Para completar la evidencia colaborativa se necesita el repositorio y tablero del equipo: rama `feature/modulo-integral-room`, commit `Módulo integral ROOM + Cámara + Animaciones funcional` y tarjeta `Módulo Integral ROOM` con el checklist de la guía.

Referencias técnicas: [DataStore](https://developer.android.com/topic/libraries/architecture/datastore), [Activity Result APIs](https://developer.android.com/training/basics/intents/result) y [conversiones Room](https://developer.android.com/training/data-storage/room/referencing-data).
