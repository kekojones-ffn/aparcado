# Aparcado

**English:** Android app that asks whether to save where you parked when your phone disconnects from your car's Bluetooth. It does nothing in other cars. It requires Android 13 or later. Download `aparcado.apk` from [the latest release](https://github.com/kekojones-ffn/aparcado/releases/latest), grant the permissions (location must be “Allow all the time”) and choose your car stereo. Your history stays on your phone. The app only goes online to check for updates on GitHub and, if you use the map widget, to get map images from OpenStreetMap. The app is in English and Spanish.

**Español:**

App Android que pregunta si quieres guardar dónde has aparcado cuando el móvil se desconecta del Bluetooth de tu coche. En otros coches no hace nada.

## Ligera

- **La descarga pesa unos 0,1 MB**, menos que una foto normal. No usa librerías externas.
- **El historial apenas ocupa:** 200 aparcamientos con sus notas no llegan a 0,1 MB.
- **Los mapas del widget** ocupan unos 10 MB como mucho, y solo si usas ese modo.
- **Las fotos son opcionales** y se reducen al guardarlas: unos 0,2 MB de media cada una. Entre todas no pasan de 50 MB: al llegar a ese límite se borran las más antiguas, pero se conservan el sitio y su nota.

**Lightweight:** the download is about 0.1 MB, with no external libraries. A history of 200 spots with notes takes less than 0.1 MB, and widget maps about 10 MB at most, only if you use them. Photos are optional and are shrunk when saved, to about 0.2 MB each on average. Together they never exceed 50 MB: at that limit the oldest ones are deleted, but the spot and its note are kept.

## Instalar

Requiere Android 13 o posterior y un coche con Bluetooth.

1. Descarga `aparcado.apk` desde [la última versión](https://github.com/kekojones-ffn/aparcado/releases/latest) y ábrelo.
2. Da los permisos que pide la app. La ubicación tiene que quedar en «Permitir siempre».
3. Elige la radio de tu coche.

La app busca versiones nuevas una vez al día y avisa con una notificación.

## Widget

Hay un widget para la pantalla de inicio con dos modos: los datos del último aparcamiento o un mapa. Se elige al colocarlo y se cambia en Ajustes. Mapas: © colaboradores de [OpenStreetMap](https://www.openstreetmap.org/copyright).

## Privacidad

[English version below](#privacy)

Aparcado no tiene servidor, cuentas, anuncios ni estadísticas.

**¿Puede el creador ver dónde aparco?** No. La app no le envía nada: ni ubicaciones, ni notas, ni fotos, ni quién la usa. Tampoco puede consultarlas a distancia, aunque te haya pasado la app o te conozca. Lo único que ve es cuántas veces se ha descargado cada versión en GitHub, sin saber quién. Solo conocerá una ubicación si tú se la compartes. El código es público, así que cualquiera puede comprobarlo.

**¿Y otras personas?** Quien tenga tu móvil desbloqueado puede abrir la app y ver el historial. El widget y las notificaciones también muestran datos del último sitio.

**Cuándo se obtiene la ubicación.** Solo cuando el móvil se desconecta de la radio que has elegido, o cuando pulsas «Guardar ahora» o «Probar la pregunta». La app la busca durante 45 segundos como máximo y no registra tus trayectos. Si no hay señal, usa la última posición conocida por el móvil, de hasta 15 minutos antes.

**Cómo se procesa.** La app elige en el propio móvil la posición más precisa. La posición la calcula Android con GPS, wifi y redes móviles. Según los ajustes de ubicación del móvil, Google o el fabricante pueden intervenir en ese cálculo, y eso no depende de Aparcado.

**Qué se guarda.** De cada sitio: coordenadas, fecha y hora, precisión, si está confirmado y, si las añades, una nota y una foto. También el nombre y la dirección Bluetooth de tu radio y tus ajustes.

**Dónde se guarda.** En el almacenamiento privado de la app, al que las demás apps no tienen acceso. Además, el historial, las notas, las fotos y los mapas se guardan cifrados (AES-256) con una clave protegida por Android Keystore, que no puede salir de tu móvil. Si alguien copia los archivos, no podrá leerlos sin ella. No van cifrados tus ajustes ni el nombre y la dirección Bluetooth de tu radio, y el nombre interno de las fotos y los mapas incluye la fecha del sitio. Nada se incluye en la copia de seguridad de Google. La copia de la foto que guarda Aparcado no aparece en la galería y no lleva metadatos. Las que haces con la cámara de la app nunca pasan por la galería; si eliges una ya hecha, la original sigue allí. El permiso de cámara es opcional y se pide al usarla. La app no tiene permiso para ver tus fotos: solo recibe la que elijas.

**Si cambias de móvil**, el historial no se puede recuperar en el nuevo, aunque copies los datos, porque la clave se queda en el antiguo.

**Cuánto tiempo.** El sitio se guarda en cuanto se obtiene, antes de que respondas, para no perderlo:

- Si pulsas «Descartar», o el coche vuelve a conectarse antes de que llegue la pregunta, se borra.
- Si no respondes, queda como «sin confirmar».
- Se conservan los últimos 200 sitios. Puedes borrarlos uno a uno; la foto de un sitio borrado se elimina la próxima vez que se inicia la app.
- Del widget se guardan los mapas del último sitio y hasta 8 MB de imágenes de mapas recientes.
- Al desinstalar la app o borrar sus datos desde Android, se elimina todo.

**Qué sale del móvil, y cuándo.**

| Destino | Cuándo | Qué recibe |
|---|---|---|
| GitHub | Al buscar o descargar versiones | Tu dirección IP. Ninguna ubicación |
| OpenStreetMap | Solo con el widget en modo mapa: al guardar un sitio, cargar el mapa o cambiar el zoom | Tu dirección IP y qué zona del mapa necesitas (unas calles alrededor), no el punto exacto |
| Tu app de mapas o Google Maps | Al pulsar «Mapa» o «Cómo llegar» | Las coordenadas del sitio |
| La app y la persona que elijas | Al pulsar «Compartir» | Un enlace a Google Maps con las coordenadas y la nota, no la foto |

Cada servicio trata esos datos según su propia política de privacidad.

### Privacy

Aparcado has no server, accounts, ads or analytics.

**Can the creator see where I park?** No. The app sends them nothing: no locations, notes or photos, and not who uses it. They cannot look them up remotely either, even if they gave you the app or know you. All they can see is how many times each version has been downloaded from GitHub, not by whom. They will only know a location if you share it with them. The code is public, so anyone can check this.

**What about other people?** Anyone holding your unlocked phone can open the app and see the history. The widget and notifications also show details of the last spot.

**When location is obtained.** Only when your phone disconnects from the car stereo you chose, or when you tap “Save now” or “Test the question”. The app looks for it for up to 45 seconds and does not record your trips. If there is no signal, it uses the phone's last known position, up to 15 minutes old.

**How it is processed.** The app picks the most accurate position on the phone itself. Android works out the position using GPS, Wi-Fi and mobile networks. Depending on your phone's location settings, Google or the manufacturer may take part in that, which Aparcado does not control.

**What is stored.** For each spot: coordinates, date and time, accuracy, whether it is confirmed and, if you add them, a note and a photo. Also your car stereo's name and Bluetooth address, and your settings.

**Where it is stored.** In the app's private storage, which other apps cannot access. In addition, the history, notes, photos and maps are stored encrypted (AES-256) with a key protected by Android Keystore, which cannot leave your phone. Anyone who copies the files cannot read them without it. Your settings and your car stereo's name and Bluetooth address are not encrypted, and the internal names of photos and maps include the date of the spot. Nothing is included in Google's backup. The copy of the photo that Aparcado keeps does not appear in your gallery and has no metadata. Photos taken with the app's camera never go through the gallery; if you choose an existing one, the original stays there. Camera permission is optional and requested when you use it. The app has no permission to see your photos: it only receives the one you choose.

**If you change phones**, the history cannot be recovered on the new one, even if you copy the data, because the key stays on the old one.

**For how long.** A spot is stored as soon as it is obtained, before you answer, so that it is not lost:

- If you tap “Discard”, or the car reconnects before the question arrives, it is deleted.
- If you do not answer, it stays as “Not confirmed”.
- The last 200 spots are kept. You can delete them one by one; a deleted spot's photo is removed the next time the app starts.
- For the widget, the app keeps the maps of the last spot and up to 8 MB of recent map images.
- Uninstalling the app, or clearing its data in Android, deletes everything.

**What leaves your phone, and when.**

| Destination | When | What it receives |
|---|---|---|
| GitHub | When checking for or downloading updates | Your IP address. No location |
| OpenStreetMap | Only with the widget in map mode: when you save a spot, load the map or change the zoom | Your IP address and which map area you need (a few streets around), not the exact spot |
| Your maps app or Google Maps | When you tap “Map” or “Directions” | The spot's coordinates |
| The app and person you choose | When you tap “Share” | A Google Maps link with the coordinates, and the note, not the photo |

Each service handles that data under its own privacy policy.

## Desarrollo

Java sin librerías externas. Hacen falta JDK 17 y Android SDK 35 (`platforms;android-35` y `build-tools;35.0.0`), en `.herramientas/jdk` y `.herramientas/sdk` o en `JAVA_HOME` y `ANDROID_HOME`.

- `./compilar.sh` genera `aparcado.apk`. La primera vez crea una clave en `firma/`, que no se sube al repositorio.
- `./publicar.sh` sube el código y crea la release: `v1.N` si trae novedades y `v1.N.C` si solo corrige errores. Lee el token de GitHub de `.env` (`GITHUB_TOKEN=...`), que tampoco se sube. Antes hay que aumentar `VERSION` en `compilar.sh`, añadir los cambios a `novedades/es.txt` y `novedades/en.txt` (secciones Novedad, Corregido y Eliminado, contando solo lo que hace la versión) y confirmar los cambios en git.
