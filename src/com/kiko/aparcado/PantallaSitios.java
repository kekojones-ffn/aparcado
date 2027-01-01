package com.kiko.aparcado;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.InputFilter;
import android.text.InputType;
import android.util.Log;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/** Pantallas que enseñan aparcamientos: la tarjeta con sus acciones, la nota y la foto. */
abstract class PantallaSitios extends Pantalla {
    private static final int CAMARA = 7, GALERIA = 8;
    private long fotoId; // sitio para el que está abierta la cámara
    private long abierto; // sitio con las acciones desplegadas

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (b != null) fotoId = b.getLong("foto");
    }

    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putLong("foto", fotoId);
    }

    void pintarSitio(LinearLayout en, Sitio s) {
        LinearLayout p = crearPanel();
        en.addView(new Deslizable(this, p, () -> {
            datos.borrar(s.id);
            ofrecerDeshacer(getString(R.string.eliminada), () -> datos.restaurar(s));
        }), margen(LLENO, 0, 12));
        cabecera(p, s.confirmado ? R.drawable.ic_lugar : R.drawable.ic_reloj,
                s.confirmado ? tema.icono1 : tema.icono2, s.fechaCorta(this),
                !s.confirmado ? getString(R.string.sin_confirmar) : s.nota.isEmpty() ? s.detalle(this) : s.nota);
        p.setOnClickListener(v -> { abierto = abierto == s.id ? 0 : s.id; repintar(); });
        if (abierto != s.id) return;
        pintarNotaYFoto(p, s);
        LinearLayout f = fila(p, 12);
        boton(f, R.drawable.ic_mapa, getString(R.string.mapa), false, () -> abrir(s.mapa(this)));
        boton(f, R.drawable.ic_ruta, getString(R.string.como_llegar), false, () -> abrir(s.comoLlegar()));
        botonesNotaYFoto(p, s);
        botonCorregir(p, s);
        LinearLayout g = fila(p, 8);
        if (!s.confirmado) boton(g, R.drawable.ic_ok, getString(R.string.guardar), true, () -> confirmar(s));
        else boton(g, R.drawable.ic_compartir, getString(R.string.compartir), false, () -> abrir(s.compartir(this)));
        boton(g, R.drawable.ic_borrar, getString(R.string.borrar), false, () -> dialogo()
                .setMessage(getString(R.string.borrar_pregunta, s.fecha(this)))
                .setPositiveButton(getString(R.string.borrar), (d, w) -> datos.borrar(s.id))
                .setNegativeButton(getString(R.string.cancelar), null).show());
    }

    void botonCorregir(LinearLayout p, Sitio s) {
        boton(fila(p, 8), R.drawable.ic_lugar, getString(R.string.corregir), false, () -> startActivity(PuntoActivity.de(this, s.id)));
    }

    void pintarNotaYFoto(LinearLayout p, Sitio s) {
        if (!s.nota.isEmpty()) texto(p, s.nota, 16, false, tema.texto).setPadding(0, dp(12), 0, 0);
        Bitmap b = Foto.hay(this, s.id) ? Foto.miniatura(this, s.id) : null;
        if (b == null) return;
        ImageView v = new ImageView(this);
        v.setImageBitmap(b);
        v.setScaleType(ImageView.ScaleType.CENTER_CROP);
        redondear(v);
        v.setContentDescription(getString(R.string.ver_foto));
        v.setOnClickListener(x -> verFoto(s));
        LinearLayout.LayoutParams l = margen(LLENO, 0, 12);
        l.height = dp(150);
        p.addView(v, l);
    }

    void botonesNotaYFoto(LinearLayout p, Sitio s) {
        LinearLayout f = fila(p, 8);
        boton(f, R.drawable.ic_nota, getString(R.string.nota), false, () -> escribirNota(s));
        boton(f, R.drawable.ic_foto, getString(R.string.foto), false, () -> {
            if (!Foto.hay(this, s.id)) { hacerFoto(s.id); return; }
            dialogo().setItems(new String[]{getString(R.string.ver_foto), getString(R.string.cambiar_foto),
                    getString(R.string.quitar_foto)}, (d, i) -> {
                if (i == 0) verFoto(s);
                else if (i == 1) hacerFoto(s.id);
                else { Foto.borrar(this, s.id); repintar(); }
            }).show();
        });
    }

    private void escribirNota(Sitio s) {
        AlertDialog.Builder d = dialogo();
        EditText e = new EditText(d.getContext());
        e.setText(s.nota);
        e.setSelection(s.nota.length());
        e.setHint(R.string.nota_ejemplo);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(200)});
        FrameLayout m = new FrameLayout(this);
        m.setPadding(dp(20), dp(8), dp(20), 0);
        m.addView(e);
        AlertDialog a = d.setTitle(R.string.nota).setView(m)
                .setPositiveButton(R.string.guardar, (x, w) -> {
                    Sitio n = datos.anotar(s.id, e.getText().toString());
                    if (n != null) Avisos.refrescar(this, n);
                })
                .setNegativeButton(R.string.cancelar, null).create();
        a.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        a.show();
        e.requestFocus();
    }

    private void verFoto(Sitio s) {
        ImageView v = new ImageView(this);
        v.setImageBitmap(Foto.entera(this, s.id));
        v.setAdjustViewBounds(true);
        v.setContentDescription(getString(R.string.foto));
        redondear(v);
        Dialog d = flotar(v);
        v.setOnClickListener(x -> d.dismiss());
    }

    void hacerFoto(long id) {
        if (datos.buscar(id) == null) return;
        fotoId = id;
        Foto.temporal(this).delete();
        startActivityForResult(new Intent(this, CamaraActivity.class), CAMARA);
    }

    private void elegirFoto() {
        try {
            startActivityForResult(new Intent(MediaStore.ACTION_PICK_IMAGES).setType("image/*"), GALERIA);
        } catch (ActivityNotFoundException e) {
            aviso(getString(R.string.sin_app));
        }
    }

    @Override protected void onActivityResult(int codigo, int resultado, Intent i) {
        Uri elegida = codigo == GALERIA && i != null ? i.getData() : null;
        if (codigo != CAMARA && codigo != GALERIA) { super.onActivityResult(codigo, resultado, i); return; }
        if (codigo == CAMARA && resultado == CamaraActivity.GALERIA) { elegirFoto(); return; }
        long id = fotoId;
        fotoId = 0;
        if (resultado != RESULT_OK || elegida == null && Foto.temporal(this).length() == 0) {
            Foto.temporal(this).delete();
            return;
        }
        guardarFoto(id, elegida);
    }

    /** Guarda la elegida o, si es null, la que ha dejado la cámara en el temporal. */
    private void guardarFoto(long id, Uri elegida) {
        new Thread(() -> {
            boolean bien = false;
            try {
                if (elegida != null) try (InputStream in = getContentResolver().openInputStream(elegida)) {
                    Files.copy(in, Foto.temporal(this).toPath(), StandardCopyOption.REPLACE_EXISTING);
                }
                Foto.guardar(getApplicationContext(), id);
                bien = true;
            } catch (IOException | RuntimeException e) {
                Log.e("Aparcado", "No se pudo guardar la foto", e);
            }
            boolean ok = bien;
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                if (ok) repintar();
                else aviso(getString(R.string.fallo_foto));
            });
        }).start();
    }

    void confirmar(Sitio s) { datos.confirmar(s.id); }
}
