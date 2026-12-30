package com.kiko.aparcado;

import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.provider.MediaStore;
import java.util.HashSet;
import java.util.Set;

/**
 * La cámara de fábrica puede entregar la foto directamente. Otras, como GCam, pueden fallar al pedírselo, y Android no
 * las ofrece para eso: se abren de forma normal, con el menú «Abrir con» del sistema, y luego se elige la foto.
 */
class Camaras {
    static boolean soloLaDeFabrica(Context c) {
        PackageManager pm = c.getPackageManager();
        if (pedirFoto().resolveActivity(pm) == null) return false;
        Set<String> camaras = new HashSet<>();
        for (ResolveInfo i : pm.queryIntentActivities(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
                PackageManager.ResolveInfoFlags.of(0))) camaras.add(i.activityInfo.packageName);
        return camaras.size() <= 1;
    }

    static Intent pedirFoto() {
        Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, Foto.DESTINO)
                .addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        i.setClipData(ClipData.newRawUri("", Foto.DESTINO));
        return i;
    }
}
