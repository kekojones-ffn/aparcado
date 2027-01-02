# Privacy

[Español](PRIVACIDAD.md) · [Back to the main page](../README.md)

Aparcado has no server, accounts, ads or analytics.

**Can the creator see where I park?** No. The app sends them nothing: no locations, notes or photos, and not who uses it. They cannot look them up remotely either, even if they gave you the app or know you. All they can see is how many times each version has been downloaded from GitHub, not by whom. They will only know a location if you share it with them. The code is public, so anyone can check this.

**What about other people?** Anyone holding your unlocked phone can open the app and see the history. The widget and notifications also show details of the last spot.

**When location is obtained.** Only when your phone disconnects from the car stereo you chose, or when you tap “Save now”, “Test the question” or the map widget button that shows where you are. The app looks for it for up to 9 seconds and does not record your trips. If there is no signal, it uses the phone's last known position, up to 15 minutes old. What the widget button obtains is not stored: it is drawn on the widget and removed after a few minutes.

**How it is processed.** The app picks the most accurate position on the phone itself. Android works out the position using GPS, Wi-Fi and mobile networks. Depending on your phone's location settings, Google or the manufacturer may take part in that, which Aparcado does not control.

**What is stored.** For each spot: coordinates, date and time, accuracy, whether it is confirmed and, if you add them, a note and a photo. Also your car stereo's name and Bluetooth address, and your settings.

**Where it is stored.** In the app's private storage, which other apps cannot access. In addition, the history, notes, photos and maps are stored encrypted (AES-256) with a key protected by Android Keystore, which cannot leave your phone. Anyone who copies the files cannot read them without it. Your settings and your car stereo's name and Bluetooth address are not encrypted, and the internal names of photos and maps include the date of the spot. Nothing is included in Google's backup. The copy of the photo that Aparcado keeps does not appear in your gallery and has no metadata. Photos taken with the app's camera never go through the gallery; if you choose an existing one, the original stays there. Camera permission is optional and requested when you use it. The app has no permission to see your photos: it only receives the one you choose.

**If you change phones**, copying the app's data is no use, because the key stays on the old one. You can export a backup from Settings: a file with your spots, notes, photos and your car stereo's name and Bluetooth address, encrypted (AES-256) with a key derived from your password. You save it wherever you choose, and if that is a cloud service, it receives the encrypted file. Its security depends on the password, which cannot be recovered.

**For how long.** A spot is stored as soon as it is obtained, before you answer, so that it is not lost:

- If you tap “Discard”, or the car reconnects before the question arrives, it is deleted.
- If you do not answer, it stays as “Not confirmed”.
- The last 200 spots are kept. You can delete them one by one; a deleted spot's photo is removed the next time the app starts.
- For the widget, the app keeps the maps of the last spot and up to 8 MB of recent map images.
- Uninstalling the app, or clearing its data in Android, deletes everything except the backups you have exported.

**What leaves your phone, and when.**

| Destination | When | What it receives |
|---|---|---|
| GitHub | When checking for or downloading updates | Your IP address. No location |
| OpenStreetMap | With the widget in map mode: when you save a spot, load the map, change the zoom or see where you are if the map has to zoom out. And when you use “Correct the spot”, with or without the widget | Your IP address and which map area you need (from a few streets to a few kilometres around the car), not the exact spot or where you are |
| Your maps app or Google Maps | When you tap “Map” or “Directions” | The spot's coordinates |
| Wherever you save it | When you export a backup | The encrypted file |
| The app and person you choose | When you tap “Share” | A Google Maps link with the coordinates, and the note, not the photo |

Each service handles that data under its own privacy policy.
