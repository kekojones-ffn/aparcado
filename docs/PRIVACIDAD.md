# Privacidad

[English](PRIVACY.md) · [Volver a la portada](../README.es.md)

Aparcado no tiene servidor, cuentas, anuncios ni estadísticas.

**¿Puede el creador ver dónde aparco?** No. La app no le envía nada: ni ubicaciones, ni notas, ni fotos, ni quién la usa. Tampoco puede consultarlas a distancia, aunque te haya pasado la app o te conozca. Lo único que ve es cuántas veces se ha descargado cada versión en GitHub, sin saber quién. Solo conocerá una ubicación si tú se la compartes. El código es público, así que cualquiera puede comprobarlo.

**¿Y otras personas?** Quien tenga tu móvil desbloqueado puede abrir la app y ver el historial. El widget y las notificaciones también muestran datos del último sitio.

**Cuándo se obtiene la ubicación.** Solo cuando el móvil se desconecta de la radio que has elegido, o cuando pulsas «Guardar ahora», «Probar la pregunta» o el botón del widget de mapa que enseña dónde estás. La app la busca durante 9 segundos como máximo y no registra tus trayectos. Si no hay señal, usa la última posición conocida por el móvil, de hasta 15 minutos antes. Lo que obtiene el botón del widget no se guarda: se dibuja en el widget y se quita a los pocos minutos.

**Cómo se procesa.** La app elige en el propio móvil la posición más precisa. La posición la calcula Android con GPS, wifi y redes móviles. Según los ajustes de ubicación del móvil, Google o el fabricante pueden intervenir en ese cálculo, y eso no depende de Aparcado.

**Qué se guarda.** De cada sitio: coordenadas, fecha y hora, precisión, si está confirmado y, si las añades, una nota y una foto. También el nombre y la dirección Bluetooth de tu radio y tus ajustes.

**Dónde se guarda.** En el almacenamiento privado de la app, al que las demás apps no tienen acceso. Además, el historial, las notas, las fotos y los mapas se guardan cifrados (AES-256) con una clave protegida por Android Keystore, que no puede salir de tu móvil. Si alguien copia los archivos, no podrá leerlos sin ella. No van cifrados tus ajustes ni el nombre y la dirección Bluetooth de tu radio, y el nombre interno de las fotos y los mapas incluye la fecha del sitio. Nada se incluye en la copia de seguridad de Google. La copia de la foto que guarda Aparcado no aparece en la galería y no lleva metadatos. Las que haces con la cámara de la app nunca pasan por la galería; si eliges una ya hecha, la original sigue allí. El permiso de cámara es opcional y se pide al usarla. La app no tiene permiso para ver tus fotos: solo recibe la que elijas.

**Si cambias de móvil**, copiar los datos de la app no sirve, porque la clave se queda en el antiguo. Puedes exportar una copia de seguridad desde Ajustes: un archivo con los sitios, las notas, las fotos y el nombre y la dirección Bluetooth de tu radio, cifrado (AES-256) con una clave que se obtiene de tu contraseña. Lo guardas donde tú elijas, y si es una nube, ese servicio recibe el archivo cifrado. Su seguridad depende de la contraseña, que no se puede recuperar.

**Cuánto tiempo.** El sitio se guarda en cuanto se obtiene, antes de que respondas, para no perderlo:

- Si pulsas «Descartar», o el coche vuelve a conectarse antes de que llegue la pregunta, se borra.
- Si no respondes, queda como «sin confirmar».
- Se conservan los últimos 200 sitios. Puedes borrarlos uno a uno; la foto de un sitio borrado se elimina la próxima vez que se inicia la app.
- Del widget se guardan los mapas del último sitio y hasta 8 MB de imágenes de mapas recientes.
- Al desinstalar la app o borrar sus datos desde Android, se elimina todo, salvo las copias de seguridad que hayas exportado.

**Qué sale del móvil, y cuándo.**

| Destino | Cuándo | Qué recibe |
|---|---|---|
| GitHub | Al buscar o descargar versiones | Tu dirección IP. Ninguna ubicación |
| OpenStreetMap | Con el widget en modo mapa: al guardar un sitio, cargar el mapa, cambiar el zoom o ver dónde estás si hay que alejar el mapa. Y al usar «Corregir el punto», con o sin widget | Tu dirección IP y qué zona del mapa necesitas (desde unas calles hasta unos kilómetros alrededor del coche), no el punto exacto ni dónde estás tú |
| Tu app de mapas o Google Maps | Al pulsar «Mapa» o «Cómo llegar» | Las coordenadas del sitio |
| Donde tú lo guardes | Al exportar una copia de seguridad | El archivo cifrado |
| La app y la persona que elijas | Al pulsar «Compartir» | Un enlace a Google Maps con las coordenadas y la nota, no la foto |

Cada servicio trata esos datos según su propia política de privacidad.
