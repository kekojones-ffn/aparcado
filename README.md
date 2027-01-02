<div align="center">

<img src="docs/img/portada-en.webp" width="860" alt="Aparcado: park and forget it. Your phone remembers where the car is">

<br><br>

**When you leave your car, your phone asks whether to save the spot.**<br>One tap, and later it takes you back.

<a href="https://github.com/kekojones-ffn/aparcado/releases/download/v1.13/aparcado-1.13.apk"><img src="https://img.shields.io/badge/Download_APK-0.1_MB-7650F5?style=for-the-badge&logo=android&logoColor=white" height="42" alt="Download the APK"></a>

<a href="https://github.com/kekojones-ffn/aparcado/releases/latest"><img src="https://img.shields.io/github/v/release/kekojones-ffn/aparcado?style=flat&color=0B8799&label=version" alt="Latest version"></a>
<img src="https://img.shields.io/badge/Android-13%2B-3DDC84?style=flat&logo=android&logoColor=white" alt="Android 13+">
<img src="https://img.shields.io/badge/ads-none-C43B8E?style=flat" alt="No ads">

<sub><b>English</b> · <a href="README.es.md">Español</a></sub>

<br>

<img src="docs/img/1-en.webp" width="196" alt="It asks by itself">
<img src="docs/img/2-en.webp" width="196" alt="Level, space and photo">
<img src="docs/img/3-en.webp" width="196" alt="On your home screen">
<img src="docs/img/4-en.webp" width="196" alt="Sees in the dark">

</div>

## How it works

1. **You park and walk away.** Your phone disconnects from the car's Bluetooth.
2. **Aparcado asks.** It finds the location and sends you a notification in about 10 seconds. If it was just a brief disconnection, it goes away when the car reconnects.
3. **You tap “Save”.** When you return, “Directions” takes you to the car.

It only reacts to the stereo you choose. **In someone else's car it does nothing.**

<sub>*Aparcado* is Spanish for “parked”.</sub>

## What you can do

<table>
<tr>
<td width="50%" valign="top">

### 📍 Find the car

- Open the route in your maps app
- Share the spot through WhatsApp, Telegram or any app you like
- Save a spot by hand with “Save now”
- Correct the spot by moving the map, if the GPS got it wrong
- Look back at your last 200 parking spots, by month or with search

</td>
<td width="50%" valign="top">

### 🅿️ Remember the space

- Write a note, such as “level −2, space 45”, right in the notification
- Take a photo with the built-in camera
- Auto flash and a steady light for dark garages

</td>
</tr>
<tr>
<td width="50%" valign="top">

### 🗺️ See it at a glance

- Map widget with buttons to zoom and see where you are
- Details widget with the time and buttons
- Your note, visible on both

</td>
<td width="50%" valign="top">

### 🎨 Make it yours

- Five themes, light and dark, or follow your phone
- In English and Spanish
- Back up your spots, notes and photos to a password-protected file
- Updates from the app itself

</td>
</tr>
</table>

<p align="center"><img src="docs/img/temas-en.webp" width="860" alt="The five themes: Aurora, Sunset, Coast, Mist and Slate"></p>

## Smaller than a photo

| | Size |
|---|---|
| Download | **0.1 MB** |
| 200 parking spots with notes | Less than 0.1 MB |
| Widget maps, if you use them | 10 MB at most |
| Each photo | About 0.2 MB, with a maximum of 50 MB in total |

<a id="privacidad"></a>

## Privacy

<sub>[En español](docs/PRIVACIDAD.md)</sub>

**Nobody else sees where you park, not even the app's creator.** There is no server, account, ads or analytics.

- Your history, notes and photos are stored **encrypted on your phone**.
- Location is checked **only when you park** or when you ask for it. It does not record your trips.
- A spot leaves your phone if you share it or open it in a map. With the map widget, OpenStreetMap sees the approximate area.

[**All the details, including what leaves your phone and when →**](docs/PRIVACY.md)

## Install

You need **Android 13 or later** and a car with Bluetooth.

1. [Download the APK](https://github.com/kekojones-ffn/aparcado/releases/download/v1.13/aparcado-1.13.apk) and open it.
2. Grant the permissions. Location must be **“Allow all the time”**, because the app works while closed.
3. Choose your car stereo. That's it.

<details>
<summary><b>Android warns me that the app may be dangerous</b></summary>
<br>

This is normal when you install an app from outside a store. Play Protect may offer to scan it, and Xiaomi phones also show a Mi Protect warning about the “installation source”. Feel free to scan it, and the code is here for anyone who wants to check it.

</details>

<details>
<summary><b>The question does not arrive</b></summary>
<br>

It is usually the battery saver. The app shows what still needs to be turned on. On Xiaomi, Redmi and POCO phones you also have to allow **autostart**. Use “Test the question” to check that everything works.

</details>

<details>
<summary><b>What if I change phones?</b></summary>
<br>

Export a backup in Settings and restore it on the new phone. It is protected with your password; without it, it cannot be opened.

</details>

## License

Free and open source, under the [GNU GPL 3.0](LICENSE). You may use, study, change and share it; if you distribute a modified version, its code must also be available under the same license.

## Development

Plain Java, with no external libraries and no Gradle.

<details>
<summary><b>Build and publish</b></summary>
<br>

You need JDK 17 and Android SDK 35 (`platforms;android-35` and `build-tools;35.0.0`), in `.herramientas/jdk` and `.herramientas/sdk` or in `JAVA_HOME` and `ANDROID_HOME`.

- `./compilar.sh` builds `aparcado.apk`. The first time, it creates a signing key in `firma/`, which is not uploaded.
- `./publicar.sh` pushes the code and creates the release.
- `docs/pantallas.py` draws the images on this page.

</details>

---

<sub>Maps © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors. The images recreate the app with a made-up map and spots.</sub>
