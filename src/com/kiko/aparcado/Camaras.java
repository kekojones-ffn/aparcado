package com.kiko.aparcado;

import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.provider.MediaStore;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Apps con las que añadir una foto. Android solo ofrece la cámara preinstalada; las demás, como GCam, hay que
 * buscarlas entre las que se anuncian como cámara y pedirles la foto por su nombre.
 */
class Camaras {
    static final String GALERIA = "galeria";

    /** De paquete a nombre visible. La última opción siempre es elegir una foto ya hecha. */
    static Map<String, String> disponibles(Context c) {
        PackageManager pm = c.getPackageManager();
        PackageManager.ResolveInfoFlags todas = PackageManager.ResolveInfoFlags.of(0);
        List<ResolveInfo> l = new ArrayList<>(pm.queryIntentActivities(new Intent(MediaStore.ACTION_IMAGE_CAPTURE), todas));
        l.addAll(pm.queryIntentActivities(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA), todas));
        Map<String, String> r = new LinkedHashMap<>();
        for (ResolveInfo i : l) {
            String paquete = i.activityInfo.packageName;
            if (!r.containsKey(paquete) && pedirFoto(paquete).resolveActivity(pm) != null)
                r.put(paquete, i.activityInfo.applicationInfo.loadLabel(pm).toString());
        }
        r.put(GALERIA, c.getString(R.string.elegir_hecha));
        return r;
    }

    static Intent pedirFoto(String paquete) {
        Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE).setPackage(paquete)
                .putExtra(MediaStore.EXTRA_OUTPUT, Foto.DESTINO)
                .addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        i.setClipData(ClipData.newRawUri("", Foto.DESTINO));
        return i;
    }
}
