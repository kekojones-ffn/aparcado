package com.kiko.aparcado;

import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.provider.MediaStore;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * La cámara de fábrica puede entregar la foto directamente. Las demás se abren y luego se elige la foto. Se abren como
 * desde su icono: algunas GCam se cierran con la orden que usa el menú «Completar la acción» de Android.
 */
class Camaras {
    static boolean soloLaDeFabrica(Context c) {
        return pedirFoto().resolveActivity(c.getPackageManager()) != null && paquetes(c).size() <= 1;
    }

    static List<String> paquetes(Context c) {
        PackageManager pm = c.getPackageManager();
        Set<String> r = new LinkedHashSet<>();
        for (ResolveInfo i : pm.queryIntentActivities(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
                PackageManager.ResolveInfoFlags.of(0)))
            if (pm.getLaunchIntentForPackage(i.activityInfo.packageName) != null) r.add(i.activityInfo.packageName);
        return new ArrayList<>(r);
    }

    static Intent icono(Context c, String paquete) {
        Intent i = c.getPackageManager().getLaunchIntentForPackage(paquete);
        if (i == null) throw new ActivityNotFoundException(paquete);
        return i.addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
    }

    static String nombre(Context c, String paquete) {
        PackageManager pm = c.getPackageManager();
        try {
            return pm.getApplicationInfo(paquete, 0).loadLabel(pm).toString();
        } catch (PackageManager.NameNotFoundException e) {
            return paquete;
        }
    }

    static Intent pedirFoto() {
        Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, Foto.DESTINO)
                .addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        i.setClipData(ClipData.newRawUri("", Foto.DESTINO));
        return i;
    }
}
