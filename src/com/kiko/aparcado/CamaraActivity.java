package com.kiko.aparcado;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.graphics.SurfaceTexture;
import android.graphics.drawable.GradientDrawable;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureFailure;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.CaptureResult;
import android.hardware.camera2.TotalCaptureResult;
import android.hardware.camera2.params.OutputConfiguration;
import android.hardware.camera2.params.SessionConfiguration;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.Image;
import android.media.ImageReader;
import android.os.Bundle;
import android.util.Log;
import android.util.Size;
import android.view.Gravity;
import android.view.OrientationEventListener;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.util.List;

/**
 * Cámara sencilla: se hace la foto, se ve y se acepta, sin salir de la app ni dejarla en la galería.
 * La foto aceptada queda en {@link Foto#temporal}. Todo ocurre en el hilo principal salvo guardar y leer la foto.
 */
public class CamaraActivity extends Activity implements TextureView.SurfaceTextureListener {
    /** Resultado: el usuario prefiere elegir una foto de la galería. */
    static final int GALERIA = RESULT_FIRST_USER;
    private static final int LLENO = LinearLayout.LayoutParams.MATCH_PARENT, JUSTO = LinearLayout.LayoutParams.WRAP_CONTENT;

    private TextureView vista;
    private ImageView revision;
    private LinearLayout mandos, decision;
    private View disparador;
    private ImageView linterna;
    private TextView modo;
    private OrientationEventListener giro;

    private CameraDevice camara;
    private CameraCaptureSession sesion;
    private ImageReader lector;
    private Surface superficie;
    private int sensor; // grados que está girado el sensor
    private int grados; // cómo se sujeta el móvil
    private boolean activa, abriendo, revisando;

    private static final int AUTO = 0, FIJA = 1, SIN = 2;
    private int flash = AUTO;
    /**
     * ISO × segundos con que la cámara compensa la falta de luz. 40 equivale a unos 20 lux: una habitación en penumbra.
     * No basta con CONTROL_AE_STATE_FLASH_REQUIRED, porque hay móviles que apenas lo indican.
     */
    private static final double OSCURO = 40, CLARO = 28; // dos límites, para que el aviso no parpadee
    private boolean oscuro, disparando;
    private int medicion; // midiendo con el flash antes de la foto: 0 no, 1 pedida, 2 en marcha
    private final Runnable sinEsperar = this::tomar;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        FrameLayout raiz = new FrameLayout(this);
        raiz.setBackgroundColor(0xFF000000);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        raiz.addView(col);
        raiz.setOnApplyWindowInsetsListener((v, in) -> {
            android.graphics.Insets s = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(s.left, s.top, s.right, s.bottom);
            return WindowInsets.CONSUMED;
        });

        // Encuadre 4:3 en vertical, lo más grande que quepa sobre los botones.
        FrameLayout marco = new FrameLayout(this);
        FrameLayout encuadre = new FrameLayout(this) {
            @Override protected void onMeasure(int w, int h) {
                int an = MeasureSpec.getSize(w), al = MeasureSpec.getSize(h);
                if (an * 4 > al * 3) an = al * 3 / 4; else al = an * 4 / 3;
                super.onMeasure(MeasureSpec.makeMeasureSpec(an, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(al, MeasureSpec.EXACTLY));
            }
        };
        vista = new TextureView(this);
        vista.setSurfaceTextureListener(this);
        encuadre.addView(vista);
        revision = new ImageView(this);
        revision.setBackgroundColor(0xFF000000);
        revision.setContentDescription(getString(R.string.foto));
        revision.setVisibility(View.GONE);
        encuadre.addView(revision);
        modo = new TextView(this);
        modo.setTextColor(0xFFFFFFFF);
        modo.setTextSize(13);
        modo.setPadding(dp(12), dp(6), dp(12), dp(6));
        GradientDrawable m = new GradientDrawable();
        m.setColor(0x80000000);
        m.setCornerRadius(dp(16));
        modo.setBackground(m);
        FrameLayout.LayoutParams lm = new FrameLayout.LayoutParams(JUSTO, JUSTO, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        lm.bottomMargin = dp(12);
        encuadre.addView(modo, lm);
        marco.addView(encuadre, new FrameLayout.LayoutParams(LLENO, LLENO, Gravity.CENTER));
        col.addView(marco, new LinearLayout.LayoutParams(LLENO, 0, 1));

        FrameLayout pie = new FrameLayout(this);
        col.addView(pie, new LinearLayout.LayoutParams(LLENO, dp(132)));
        mandos = fila(pie);
        mandos.addView(redondo(R.drawable.ic_galeria, R.string.elegir_hecha, v -> { setResult(GALERIA); finish(); }));
        disparador = new View(this);
        GradientDrawable g = circulo(0xFFFFFFFF);
        g.setStroke(dp(5), 0xFF8A8A8A);
        disparador.setBackground(g);
        disparador.setContentDescription(getString(R.string.hacer_foto));
        disparador.setOnClickListener(v -> disparar());
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(dp(76), dp(76));
        l.setMargins(dp(44), 0, dp(44), 0);
        mandos.addView(disparador, l);
        linterna = redondo(R.drawable.ic_flash_auto, R.string.flash_auto, v -> { flash = (flash + 1) % 3; pintarFlash(); previsualizar(); });
        mandos.addView(linterna);
        pintarFlash();

        decision = fila(pie);
        decision.addView(boton(R.string.repetir, 0x33FFFFFF, 0xFFFFFFFF, v -> repetir()), hueco());
        decision.addView(boton(R.string.usar_foto, 0xFFFFFFFF, 0xFF000000, v -> { setResult(RESULT_OK); finish(); }), hueco());
        decision.setVisibility(View.GONE);
        setContentView(raiz);
        getWindow().getInsetsController().setSystemBarsAppearance(0, // iconos claros sobre negro
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);

        giro = new OrientationEventListener(this) {
            @Override public void onOrientationChanged(int o) {
                if (o != ORIENTATION_UNKNOWN) grados = (o + 45) / 90 * 90 % 360;
            }
        };
        if (!permitida() && b == null) requestPermissions(new String[]{Manifest.permission.CAMERA}, 1);
    }

    private boolean permitida() { return checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED; }

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) {
        if (permitida()) { abrir(); return; }
        if (r.length == 0) return; // interrumpido, no contestado
        Toast.makeText(this, R.string.sin_permiso_camara, Toast.LENGTH_LONG).show();
        setResult(GALERIA);
        finish();
    }

    @Override protected void onResume() {
        super.onResume();
        activa = true;
        giro.enable();
        abrir();
    }

    @Override protected void onPause() {
        activa = false;
        giro.disable();
        cerrar();
        super.onPause();
    }

    private void abrir() {
        if (!activa || abriendo || revisando || camara != null || !vista.isAvailable() || !permitida()) return;
        CameraManager m = getSystemService(CameraManager.class);
        try {
            String id = null;
            for (String x : m.getCameraIdList()) {
                Integer lado = m.getCameraCharacteristics(x).get(CameraCharacteristics.LENS_FACING);
                if (id == null || lado != null && lado == CameraCharacteristics.LENS_FACING_BACK) id = x;
                if (lado != null && lado == CameraCharacteristics.LENS_FACING_BACK) break; // la primera trasera es la principal
            }
            if (id == null) { fallo(null); return; }
            CameraCharacteristics c = m.getCameraCharacteristics(id);
            StreamConfigurationMap mapa = c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
            sensor = c.get(CameraCharacteristics.SENSOR_ORIENTATION);
            boolean hayFlash = Boolean.TRUE.equals(c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE));
            if (!hayFlash) flash = SIN;
            linterna.setVisibility(hayFlash ? View.VISIBLE : View.INVISIBLE);
            modo.setVisibility(hayFlash ? View.VISIBLE : View.GONE);
            Size previa = elegir(mapa.getOutputSizes(SurfaceTexture.class), 1280);
            Size foto = elegir(mapa.getOutputSizes(android.graphics.ImageFormat.JPEG), 1920); // se guarda a 1280
            vista.getSurfaceTexture().setDefaultBufferSize(previa.getWidth(), previa.getHeight());
            superficie = new Surface(vista.getSurfaceTexture());
            lector = ImageReader.newInstance(foto.getWidth(), foto.getHeight(), android.graphics.ImageFormat.JPEG, 2);
            lector.setOnImageAvailableListener(this::recibir, null);
            abriendo = true;
            m.openCamera(id, getMainExecutor(), new CameraDevice.StateCallback() {
                @Override public void onOpened(CameraDevice d) {
                    abriendo = false;
                    if (!activa || lector == null) { d.close(); abrir(); return; }
                    camara = d;
                    conectar();
                }
                @Override public void onDisconnected(CameraDevice d) { abriendo = false; d.close(); if (camara == d) cerrar(); }
                @Override public void onError(CameraDevice d, int e) {
                    abriendo = false;
                    d.close();
                    fallo(new IOException("Error de cámara " + e));
                }
            });
        } catch (CameraAccessException | RuntimeException e) {
            abriendo = false;
            fallo(e);
        }
    }

    /** La 4:3 más pequeña cuyo lado largo llegue a «minimo»; si no hay, la mayor. */
    private static Size elegir(Size[] l, int minimo) {
        Size r = null;
        boolean bien = false;
        for (Size s : l) {
            boolean vale = s.getWidth() * 3 == s.getHeight() * 4 && s.getWidth() >= minimo;
            boolean mejor = r == null || (vale ? !bien || s.getWidth() < r.getWidth() : !bien && s.getWidth() > r.getWidth());
            if (mejor) { r = s; bien = vale; }
        }
        return r;
    }

    private void conectar() {
        CameraDevice d = camara;
        try {
            d.createCaptureSession(new SessionConfiguration(SessionConfiguration.SESSION_REGULAR,
                    List.of(new OutputConfiguration(superficie), new OutputConfiguration(lector.getSurface())),
                    getMainExecutor(), new CameraCaptureSession.StateCallback() {
                @Override public void onConfigured(CameraCaptureSession s) {
                    if (camara != d) return;
                    sesion = s;
                    disparador.setEnabled(true);
                    previsualizar();
                }
                @Override public void onConfigureFailed(CameraCaptureSession s) {
                    if (camara == d) fallo(new IOException("Sesión de cámara rechazada"));
                }
            }));
        } catch (CameraAccessException | RuntimeException e) {
            fallo(e);
        }
    }

    private CaptureRequest.Builder peticion(int plantilla, Surface destino) throws CameraAccessException {
        CaptureRequest.Builder r = camara.createCaptureRequest(plantilla);
        r.addTarget(destino);
        r.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);
        // En automático, el flash va con la exposición y se ignora FLASH_MODE.
        r.set(CaptureRequest.CONTROL_AE_MODE, flash != AUTO ? CaptureRequest.CONTROL_AE_MODE_ON
                : disparando && oscuro ? CaptureRequest.CONTROL_AE_MODE_ON_ALWAYS_FLASH : CaptureRequest.CONTROL_AE_MODE_ON_AUTO_FLASH);
        r.set(CaptureRequest.FLASH_MODE, flash == FIJA ? CaptureRequest.FLASH_MODE_TORCH : CaptureRequest.FLASH_MODE_OFF);
        return r;
    }

    private void previsualizar() {
        if (sesion == null) return;
        try {
            sesion.setRepeatingRequest(peticion(CameraDevice.TEMPLATE_PREVIEW, superficie).build(), medidor, null);
        } catch (CameraAccessException | RuntimeException e) {
            fallo(e);
        }
    }

    private void disparar() {
        if (sesion == null || !disparador.isEnabled()) return;
        disparador.setEnabled(false);
        disparador.setAlpha(0.4f);
        disparando = true; // desde aquí «oscuro» no cambia, aunque el flash ilumine la escena
        if (flash != AUTO || !oscuro) { tomar(); return; }
        // Con poca luz hay que medir antes con el flash; si no, la foto saldría quemada u oscura.
        try {
            CaptureRequest.Builder r = peticion(CameraDevice.TEMPLATE_PREVIEW, superficie);
            r.set(CaptureRequest.CONTROL_AE_PRECAPTURE_TRIGGER, CaptureRequest.CONTROL_AE_PRECAPTURE_TRIGGER_START);
            medicion = 1;
            sesion.capture(r.build(), medidor, null);
            vista.postDelayed(sinEsperar, 2500);
        } catch (CameraAccessException | RuntimeException e) {
            fallo(e);
        }
    }

    private final CameraCaptureSession.CaptureCallback medidor = new CameraCaptureSession.CaptureCallback() {
        @Override public void onCaptureCompleted(CameraCaptureSession s, CaptureRequest q, TotalCaptureResult r) {
            if (s != sesion) return;
            Integer ae = r.get(CaptureResult.CONTROL_AE_STATE);
            if (!disparando) medirLuz(ae, r);
            boolean midiendo = ae != null && ae == CaptureResult.CONTROL_AE_STATE_PRECAPTURE;
            if (medicion == 1 && midiendo) medicion = 2;
            else if (medicion == 2 && !midiendo) tomar();
        }
    };

    private void medirLuz(Integer ae, TotalCaptureResult r) {
        Integer iso = r.get(CaptureResult.SENSOR_SENSITIVITY), extra = r.get(CaptureResult.CONTROL_POST_RAW_SENSITIVITY_BOOST);
        Long ns = r.get(CaptureResult.SENSOR_EXPOSURE_TIME);
        double falta = iso == null || ns == null ? 0 : iso * (extra == null ? 1 : extra / 100.0) * ns / 1e9;
        boolean o = ae != null && ae == CaptureResult.CONTROL_AE_STATE_FLASH_REQUIRED || falta >= (oscuro ? CLARO : OSCURO);
        if (o == oscuro) return;
        oscuro = o;
        pintarFlash();
    }

    private void tomar() {
        vista.removeCallbacks(sinEsperar);
        medicion = 0;
        if (sesion == null) return;
        try {
            CaptureRequest.Builder r = peticion(CameraDevice.TEMPLATE_STILL_CAPTURE, lector.getSurface());
            r.set(CaptureRequest.JPEG_ORIENTATION, (sensor + grados) % 360);
            r.set(CaptureRequest.JPEG_QUALITY, (byte) 95);
            sesion.capture(r.build(), new CameraCaptureSession.CaptureCallback() {
                @Override public void onCaptureFailed(CameraCaptureSession s, CaptureRequest q, CaptureFailure f) {
                    if (activa) { listo(); avisar(R.string.fallo_foto); }
                }
            }, null);
        } catch (CameraAccessException | RuntimeException e) {
            fallo(e);
        }
    }

    private void listo() {
        disparando = false;
        disparador.setEnabled(true);
        disparador.setAlpha(1);
    }

    private void recibir(ImageReader l) {
        byte[] jpg;
        try (Image i = l.acquireLatestImage()) {
            if (i == null) return;
            ByteBuffer d = i.getPlanes()[0].getBuffer();
            jpg = new byte[d.remaining()];
            d.get(jpg);
        }
        revisando = true;
        new Thread(() -> {
            Bitmap b = null;
            try {
                Files.write(Foto.temporal(this).toPath(), jpg);
                b = ImageDecoder.decodeBitmap(ImageDecoder.createSource(Foto.temporal(this)));
            } catch (IOException | RuntimeException e) {
                Log.e("Aparcado", "No se pudo leer la foto", e);
            }
            Bitmap foto = b;
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                if (foto == null) { avisar(R.string.fallo_foto); repetir(); return; }
                revision.setImageBitmap(foto);
                revision.setVisibility(View.VISIBLE);
                mandos.setVisibility(View.GONE);
                modo.setVisibility(View.GONE);
                decision.setVisibility(View.VISIBLE);
                cerrar(); // apaga la cámara y la linterna mientras se decide
            });
        }).start();
    }

    private void repetir() {
        Foto.temporal(this).delete();
        revisando = false;
        revision.setVisibility(View.GONE);
        revision.setImageDrawable(null);
        decision.setVisibility(View.GONE);
        mandos.setVisibility(View.VISIBLE);
        listo();
        abrir();
    }

    private void cerrar() {
        vista.removeCallbacks(sinEsperar);
        medicion = 0;
        oscuro = false;
        pintarFlash();
        sesion = null;
        if (camara != null) camara.close();
        camara = null;
        if (lector != null) lector.close();
        lector = null;
        if (superficie != null) superficie.release();
        superficie = null;
        if (!revisando) listo();
    }

    private void fallo(Exception e) {
        Log.e("Aparcado", "Cámara", e);
        cerrar();
        if (!activa || isFinishing()) return;
        avisar(R.string.fallo_camara);
        setResult(GALERIA);
        finish();
    }

    // --- Interfaz ---

    private void avisar(int t) { Toast.makeText(this, t, Toast.LENGTH_LONG).show(); }
    private int dp(float n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    private static GradientDrawable circulo(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        return g;
    }

    private LinearLayout fila(FrameLayout en) {
        LinearLayout f = new LinearLayout(this);
        f.setGravity(Gravity.CENTER);
        f.setPadding(dp(16), 0, dp(16), 0);
        en.addView(f, new FrameLayout.LayoutParams(LLENO, LLENO));
        return f;
    }

    private ImageView redondo(int icono, int texto, View.OnClickListener r) {
        ImageView i = new ImageView(this);
        i.setImageResource(icono);
        i.setPadding(dp(14), dp(14), dp(14), dp(14));
        i.setBackground(circulo(0x33FFFFFF));
        i.setContentDescription(getString(texto));
        i.setOnClickListener(r);
        i.setLayoutParams(new LinearLayout.LayoutParams(dp(54), dp(54)));
        return i;
    }

    private void pintarFlash() {
        boolean fija = flash == FIJA;
        String t = getString(flash == AUTO ? oscuro ? R.string.flash_saltara : R.string.flash_auto : fija ? R.string.flash_fijo : R.string.flash_no);
        modo.setText(t);
        linterna.setImageResource(flash == AUTO ? R.drawable.ic_flash_auto : fija ? R.drawable.ic_linterna : R.drawable.ic_flash_no);
        linterna.setBackground(circulo(fija ? 0xFFFFFFFF : 0x33FFFFFF));
        linterna.setColorFilter(fija ? 0xFF000000 : 0xFFFFFFFF);
        linterna.setContentDescription(t);
    }

    private TextView boton(int texto, int fondo, int color, View.OnClickListener r) {
        TextView t = new TextView(this);
        t.setText(texto);
        t.setTextSize(16);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setColor(fondo);
        g.setCornerRadius(dp(20));
        t.setBackground(g);
        t.setOnClickListener(r);
        return t;
    }

    private LinearLayout.LayoutParams hueco() {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, JUSTO, 1);
        l.height = dp(56);
        l.setMargins(dp(6), 0, dp(6), 0);
        return l;
    }

    @Override public void onSurfaceTextureAvailable(SurfaceTexture s, int w, int h) { abrir(); }
    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture s, int w, int h) { }
    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture s) { cerrar(); return true; }
    @Override public void onSurfaceTextureUpdated(SurfaceTexture s) { }
}
