package com.kiko.aparcado;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Archivo de copia de seguridad: marca, sal, iteraciones y una serie de bloques AES-256-GCM con la clave derivada
 * de la contraseña. El primero es el índice; después, una foto por bloque. Cada bloque va atado a su posición.
 */
class Copia {
    static final int CONTRASENA_MINIMA = 8;
    private static final byte[] MARCA = "APARCADO1".getBytes(StandardCharsets.US_ASCII);
    private static final int ITERACIONES = 600_000, MAX_ITERACIONES = 5_000_000, MAX_BLOQUE = 5_000_000;

    private Copia() {}

    private static SecretKey clave(char[] contrasena, byte[] sal, int iteraciones) throws GeneralSecurityException {
        PBEKeySpec e = new PBEKeySpec(contrasena, sal, iteraciones, 256);
        try {
            return new SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(e).getEncoded(), "AES");
        } finally {
            e.clearPassword();
        }
    }

    static class Escritor {
        private final DataOutputStream out;
        private final SecretKey k;
        private int n;

        Escritor(OutputStream destino, char[] contrasena) throws IOException, GeneralSecurityException {
            byte[] sal = new byte[16];
            new SecureRandom().nextBytes(sal);
            k = clave(contrasena, sal, ITERACIONES);
            out = new DataOutputStream(destino);
            out.write(MARCA);
            out.write(sal);
            out.writeInt(ITERACIONES);
        }

        void bloque(byte[] datos) throws IOException, GeneralSecurityException {
            byte[] c = Cifra.cifrar(k, datos, "copia:" + n++);
            out.writeInt(c.length);
            out.write(c);
            out.flush();
        }
    }

    static class Lector {
        private final DataInputStream in;
        private final SecretKey k;
        private int n;

        /** IOException si no es una copia de Aparcado. La contraseña se comprueba al leer el primer bloque. */
        Lector(InputStream origen, char[] contrasena) throws IOException, GeneralSecurityException {
            in = new DataInputStream(origen);
            byte[] marca = new byte[MARCA.length], sal = new byte[16];
            in.readFully(marca);
            if (!Arrays.equals(marca, MARCA)) throw new IOException("No es una copia de Aparcado");
            in.readFully(sal);
            int iteraciones = in.readInt();
            if (iteraciones < 1 || iteraciones > MAX_ITERACIONES) throw new IOException("Copia dañada");
            k = clave(contrasena, sal, iteraciones);
        }

        /** AEADBadTagException si la contraseña no es esa o el archivo está alterado. */
        byte[] bloque() throws IOException, GeneralSecurityException {
            int largo = in.readInt();
            if (largo < 0 || largo > MAX_BLOQUE) throw new EOFException("Copia dañada");
            byte[] c = new byte[largo];
            in.readFully(c);
            return Cifra.descifrar(k, c, "copia:" + n++);
        }
    }
}
