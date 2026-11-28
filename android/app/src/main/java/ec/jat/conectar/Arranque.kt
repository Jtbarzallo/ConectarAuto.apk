package ec.jat.conectar

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Al prender el teléfono, vuelve a activar el modo automático si estaba encendido. */
class Arranque : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Datos.cargar(ctx)
        if (Datos.modoAuto && Datos.radioMac.isNotEmpty()) {
            try { Servicio.iniciar(ctx, Servicio.ACCION_AUTO) } catch (_: Exception) { }
        }
    }
}
