package com.kiko.aparcado;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Log;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Cifrado AES-256-GCM de los datos. La clave de datos se guarda envuelta con otra de Android Keystore, que no
 * puede salir del móvil. No exige desbloquear: el widget y el aviso al aparcar funcionan con el móvil bloqueado.
 */
class Cifra {
    private static final String ALIAS = "aparcado";
    private static final int IV = 12;
    private static SecretKey clave;

    static byte[] cifrar(Context c, byte[] claro, String uso) throws GeneralSecurityException {
        return cifrar(clave(c), claro, uso);
    }

    static byte[] descifrar(Context c, byte[] cifrado, String uso) throws GeneralSecurityException {
        return descifrar(clave(c), cifrado, uso);
    }

    /** Resultado: IV + texto cifrado. «uso» impide que un dato se haga pasar por otro. */
    static byte[] cifrar(SecretKey k, byte[] claro, String uso) throws GeneralSecurityException {
        Cipher x = Cipher.getInstance("AES/GCM/NoPadding");
        x.init(Cipher.ENCRYPT_MODE, k); // el IV lo genera el sistema; Keystore no admite otro
        x.updateAAD(uso.getBytes(StandardCharsets.UTF_8));
        byte[] t = x.doFinal(claro), iv = x.getIV();
        if (iv.length != IV) throw new GeneralSecurityException("IV inesperado");
        byte[] r = Arrays.copyOf(iv, IV + t.length);
        System.arraycopy(t, 0, r, IV, t.length);
        return r;
    }

    static byte[] descifrar(SecretKey k, byte[] d, String uso) throws GeneralSecurityException {
        if (d.length < IV + 16) throw new AEADBadTagException("Dato incompleto");
        Cipher x = Cipher.getInstance("AES/GCM/NoPadding");
        x.init(Cipher.DECRYPT_MODE, k, new GCMParameterSpec(128, d, 0, IV));
        x.updateAAD(uso.getBytes(StandardCharsets.UTF_8));
        return x.doFinal(d, IV, d.length - IV);
    }

    /** Nombre de archivo que no revela lo que contiene. */
    static String nombre(Context c, String texto) throws GeneralSecurityException {
        Mac m = Mac.getInstance("HmacSHA256");
        m.init(new SecretKeySpec(clave(c).getEncoded(), "HmacSHA256"));
        byte[] h = m.doFinal(("nombre:" + texto).getBytes(StandardCharsets.UTF_8));
        return Base64.getUrlEncoder().withoutPadding().encodeToString(Arrays.copyOf(h, 18));
    }

    private static synchronized SecretKey clave(Context c) throws GeneralSecurityException {
        for (int intento = 1; clave == null; intento++) {
            try {
                clave = cargar(c);
            } catch (IOException | GeneralSecurityException | RuntimeException e) {
                // Keystore falla a veces de forma pasajera: nunca se borra nada por eso.
                if (intento == 3) throw new GeneralSecurityException("Keystore no responde", e);
                Log.w("Aparcado", "Keystore, intento " + intento, e);
                try { Thread.sleep(100L * intento); } catch (InterruptedException x) { Thread.currentThread().interrupt(); }
            }
        }
        return clave;
    }

    private static SecretKey cargar(Context c) throws IOException, GeneralSecurityException {
        SharedPreferences p = c.getSharedPreferences("clave", Context.MODE_PRIVATE);
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        SecretKey maestra = (SecretKey) ks.getKey(ALIAS, null);
        String envuelta = p.getString("datos", null);
        if (envuelta != null && maestra != null) {
            try {
                return new SecretKeySpec(descifrar(maestra, Base64.getDecoder().decode(envuelta), "clave"), "AES");
            } catch (AEADBadTagException e) {
                Log.e("Aparcado", "La clave no corresponde a estos datos", e);
            }
        }
        // Primera vez, o datos traídos de otro móvil: lo cifrado con la clave perdida no se puede recuperar.
        if (maestra == null) {
            KeyGenerator g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
            g.init(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build());
            maestra = g.generateKey();
        }
        byte[] nueva = new byte[32];
        new SecureRandom().nextBytes(nueva);
        byte[] e = cifrar(maestra, nueva, "clave");
        if (!Arrays.equals(nueva, descifrar(maestra, e, "clave"))) throw new GeneralSecurityException("Clave no verificada");
        if (!p.edit().putString("datos", Base64.getEncoder().encodeToString(e)).commit())
            throw new IOException("No se pudo guardar la clave");
        return new SecretKeySpec(nueva, "AES");
    }
}
