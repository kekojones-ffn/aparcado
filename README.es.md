<div align="center">

<img src="docs/img/portada-es.webp" width="860" alt="Aparcado: aparca y olvídate. Tu móvil recuerda dónde está el coche">

<br><br>

**Al dejar el coche, tu móvil te pregunta si quieres guardar el sitio.**<br>Un toque, y luego te lleva de vuelta.

<a href="https://github.com/kekojones-ffn/aparcado/releases/download/v1.13/aparcado-1.13.apk"><img src="https://img.shields.io/badge/Descargar_APK-0,1_MB-7650F5?style=for-the-badge&logo=android&logoColor=white" height="42" alt="Descargar el APK"></a>

<a href="https://github.com/kekojones-ffn/aparcado/releases/latest"><img src="https://img.shields.io/github/v/release/kekojones-ffn/aparcado?style=flat&color=0B8799&label=versi%C3%B3n" alt="Última versión"></a>
<img src="https://img.shields.io/badge/Android-13%2B-3DDC84?style=flat&logo=android&logoColor=white" alt="Android 13+">
<img src="https://img.shields.io/badge/anuncios-ninguno-C43B8E?style=flat" alt="Sin anuncios">

<sub><a href="README.md">English</a> · <b>Español</b></sub>

<br>

<img src="docs/img/1-es.webp" width="196" alt="Te pregunta solo">
<img src="docs/img/2-es.webp" width="196" alt="Planta, plaza y foto">
<img src="docs/img/3-es.webp" width="196" alt="En tu pantalla de inicio">
<img src="docs/img/4-es.webp" width="196" alt="Ve en la oscuridad">

</div>

## Cómo funciona

1. **Aparcas y te vas.** El móvil se desconecta del Bluetooth del coche.
2. **Aparcado te pregunta.** Busca la ubicación y te manda una notificación en unos 10 segundos. Si solo ha sido un corte, desaparece al volver a conectarse el coche.
3. **Tocas «Guardar».** Cuando vuelvas, «Cómo llegar» te lleva hasta el coche.

Solo reacciona a la radio que elijas. **En el coche de otra persona no hace nada.**

## Qué puedes hacer

<table>
<tr>
<td width="50%" valign="top">

### 📍 Encontrar el coche

- Abrir la ruta en tu app de mapas
- Compartir el sitio por WhatsApp, Telegram o la app que quieras
- Guardar el sitio a mano con «Guardar ahora»
- Corregir el punto moviendo el mapa, si el GPS ha fallado
- Consultar tus últimos 200 aparcamientos, por meses o con el buscador

</td>
<td width="50%" valign="top">

### 🅿️ Recordar la plaza

- Apuntar una nota, como «planta −2, plaza 45», desde la propia notificación
- Hacer una foto con la cámara de la app
- Flash automático y luz fija para garajes oscuros

</td>
</tr>
<tr>
<td width="50%" valign="top">

### 🗺️ Verlo de un vistazo

- Widget de mapa con botones para acercar, alejar y ver dónde estás
- Widget de datos con la hora y los botones
- Tu nota, a la vista en los dos

</td>
<td width="50%" valign="top">

### 🎨 Ponerlo a tu gusto

- Cinco temas, claros y oscuros, o el del móvil
- En español y en inglés
- Copia de seguridad de sitios, notas y fotos en un archivo con contraseña
- Actualizaciones desde la propia app

</td>
</tr>
</table>

<p align="center"><img src="docs/img/temas-es.webp" width="860" alt="Los cinco temas: Aurora, Atardecer, Costa, Niebla y Pizarra"></p>

## Pesa menos que una foto

| | Ocupa |
|---|---|
| Descarga | **0,1 MB** |
| 200 aparcamientos con sus notas | Menos de 0,1 MB |
| Mapas del widget, si lo usas | 10 MB como mucho |
| Cada foto | Unos 0,2 MB, con un máximo de 50 MB entre todas |

## Privacidad

**Nadie más ve dónde aparcas, tampoco quien creó la app.** No hay servidor, cuentas, anuncios ni estadísticas.

- El historial, las notas y las fotos se guardan **cifrados en tu móvil**.
- La ubicación se consulta **solo al aparcar** o cuando tú lo pides. No registra tus trayectos.
- Un sitio sale del móvil si lo compartes o lo abres en un mapa. Con el widget de mapa, OpenStreetMap ve la zona aproximada.

[**Todos los detalles, incluido qué sale del móvil y cuándo →**](docs/PRIVACIDAD.md)

## Instalar

Necesitas **Android 13 o posterior** y un coche con Bluetooth.

1. [Descarga el APK](https://github.com/kekojones-ffn/aparcado/releases/download/v1.13/aparcado-1.13.apk) y ábrelo.
2. Da los permisos. La ubicación tiene que quedar en **«Permitir siempre»**, porque la app trabaja cerrada.
3. Elige la radio de tu coche. Ya está.

<details>
<summary><b>Android me avisa de que la app puede ser peligrosa</b></summary>
<br>

Es normal al instalar una app que no viene de una tienda. Play Protect puede ofrecerte analizarla, y en los Xiaomi aparece además un aviso de Mi Protect por la «fuente de instalación». Puedes analizarla sin problema, y el código está aquí para quien quiera revisarlo.

</details>

<details>
<summary><b>La pregunta no llega</b></summary>
<br>

Suele ser el ahorro de batería. La app te muestra qué falta por activar. En Xiaomi, Redmi y POCO hay que permitir también el **inicio automático**. Con «Probar la pregunta» compruebas que todo funciona.

</details>

<details>
<summary><b>¿Y si cambio de móvil?</b></summary>
<br>

Exporta una copia de seguridad en Ajustes y restáurala en el móvil nuevo. Va protegida con tu contraseña; sin ella no se puede abrir.

</details>

## Licencia

Gratis y de código abierto, con licencia [GNU GPL 3.0](LICENSE). Puedes usarlo, estudiarlo, cambiarlo y compartirlo; si distribuyes una versión modificada, su código también debe estar disponible con la misma licencia.

## Desarrollo

Java puro, sin librerías externas ni Gradle.

<details>
<summary><b>Compilar y publicar</b></summary>
<br>

Hacen falta JDK 17 y Android SDK 35 (`platforms;android-35` y `build-tools;35.0.0`), en `.herramientas/jdk` y `.herramientas/sdk` o en `JAVA_HOME` y `ANDROID_HOME`.

- `./compilar.sh` genera `aparcado.apk`. La primera vez crea una clave en `firma/`, que no se sube al repositorio.
- `./publicar.sh` sube el código y crea la release: `v1.N` si trae novedades y `v1.N.C` si solo corrige errores. Lee el token de GitHub de `.env` (`GITHUB_TOKEN=...`), que tampoco se sube. Antes hay que aumentar `VERSION` en `compilar.sh`, añadir los cambios a `novedades/es.txt` y `novedades/en.txt` (secciones Novedad, Corregido y Eliminado, contando solo lo que hace la versión) y confirmar los cambios en git.
- `docs/pantallas.py` dibuja las imágenes de esta página.

</details>

---

<sub>Mapas © colaboradores de [OpenStreetMap](https://www.openstreetmap.org/copyright). Las imágenes recrean la app con un mapa y unos sitios inventados.</sub>
