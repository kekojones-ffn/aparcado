package com.kiko.aparcado;

import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Escucha solo a tu coche: cualquier otro dispositivo Bluetooth se ignora. */
public class CocheReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        BluetoothDevice d = i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice.class);
        String mac = new Datos(c).cocheMac();
        if (d == null || mac == null || !mac.equals(d.getAddress())) return;
        // La radio puede abrir también un enlace de baja energía; su corte no significa nada.
        if (i.getIntExtra(BluetoothDevice.EXTRA_TRANSPORT, 0) == BluetoothDevice.TRANSPORT_LE) return;

        if (BluetoothDevice.ACTION_ACL_CONNECTED.equals(i.getAction())) {
            new Datos(c).conectado(true);
            RevisionJob.programar(c);
            UbicacionService.cancelar(c);
            Avisos.quitar(c);
        } else if (BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(i.getAction())) {
            new Datos(c).conectado(false);
            UbicacionService.iniciar(c, UbicacionService.AUTO);
        }
    }
}
