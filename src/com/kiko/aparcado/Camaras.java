package com.kiko.aparcado;

import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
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

    /** Una foto de la galería y su tamaño, que cambia mientras la cámara la procesa. */
    static class Hallazgo {
        final Uri uri;
        final long bytes;
        Hallazgo(Uri uri, long bytes) { this.uri = uri; this.bytes = bytes; }
        boolean igual(Hallazgo h) { return h != null && uri.equals(h.uri) && bytes == h.bytes; }
    }

    /** La última foto hecha en los 10 minutos siguientes a «desde» (segundos), sin capturas de pantalla ni RAW, o null. */
    static Hallazgo reciente(Context c, long desde) {
        Bundle q = new Bundle();
        q.putString(ContentResolver.QUERY_ARG_SQL_SELECTION, "date_added BETWEEN ? AND ? AND _size > 0"
                + " AND (relative_path LIKE 'DCIM/%' OR relative_path LIKE 'Pictures/%') AND relative_path NOT LIKE '%screenshot%'"
                + " AND mime_type NOT LIKE '%dng%' AND mime_type NOT LIKE '%raw%'");
        q.putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS,
                new String[]{String.valueOf(desde), String.valueOf(desde + 600)});
        q.putString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER, "date_added DESC, _id DESC");
        Uri fotos = MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
        try (Cursor r = c.getContentResolver().query(fotos, new String[]{"_id", "_size"}, q, null)) {
            if (r == null || !r.moveToFirst()) return null;
            return new Hallazgo(ContentUris.withAppendedId(fotos, r.getLong(0)), r.getLong(1));
        }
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
