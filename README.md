# Aparcado

**English:** Android app that asks whether to save where you parked when your phone disconnects from your car's Bluetooth. It does nothing in other cars. It requires Android 13 or later. Download `aparcado.apk` from [the latest release](https://github.com/kekojones-ffn/aparcado/releases/latest), grant the permissions (location must be “Allow all the time”) and choose your car stereo. Your history stays on your phone. The app only goes online to check for updates on GitHub and, if you use the map widget, to get map images from OpenStreetMap. The app is in English and Spanish.

**Español:**

App Android que pregunta si quieres guardar dónde has aparcado cuando el móvil se desconecta del Bluetooth de tu coche. En otros coches no hace nada.

## Instalar

Requiere Android 13 o posterior y un coche con Bluetooth.

1. Descarga `aparcado.apk` desde [la última versión](https://github.com/kekojones-ffn/aparcado/releases/latest) y ábrelo.
2. Da los permisos que pide la app. La ubicación tiene que quedar en «Permitir siempre».
3. Elige la radio de tu coche.

La app busca versiones nuevas una vez al día y avisa con una notificación.

## Widget

Hay un widget para la pantalla de inicio con dos modos: los datos del último aparcamiento o un mapa. Se elige al colocarlo y se cambia en Ajustes. Mapas: © colaboradores de [OpenStreetMap](https://www.openstreetmap.org/copyright).

## Privacidad

El historial, las notas y las fotos se guardan solo en el móvil. Al compartir un sitio se envían un enlace al mapa y la nota, no la foto. La app usa internet para consultar y descargar versiones desde GitHub. Si pones el widget en modo mapa, también pide a OpenStreetMap las imágenes de la zona cuando guardas un aparcamiento o pulsas «Cargar mapa»: verá tu dirección IP y la zona aproximada, no el punto exacto. Al abrir un sitio en el mapa, su ubicación pasa a la app de mapas.

## Desarrollo

Java sin librerías externas. Hacen falta JDK 17 y Android SDK 35 (`platforms;android-35` y `build-tools;35.0.0`), en `.herramientas/jdk` y `.herramientas/sdk` o en `JAVA_HOME` y `ANDROID_HOME`.

- `./compilar.sh` genera `aparcado.apk`. La primera vez crea una clave en `firma/`, que no se sube al repositorio.
- `./publicar.sh` sube el código y crea la release `v1.N`. Lee el token de GitHub de `.env` (`GITHUB_TOKEN=...`), que tampoco se sube. Antes hay que aumentar `VERSION` en `compilar.sh`, añadir los cambios a `novedades/es.txt` y `novedades/en.txt` y confirmar los cambios en git.
