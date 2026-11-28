package ec.jat.conectar

import android.content.Intent
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** Botón "Conectar radio" en el panel de ajustes rápidos: un toque y conecta. */
class Mosaico : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        qsTile?.let {
            it.state = Tile.STATE_INACTIVE
            it.label = "Conectar radio"
            it.updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        Datos.cargar(this)
        if (Datos.radioMac.isEmpty()) {
            val i = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            @Suppress("DEPRECATION")
            startActivityAndCollapse(i)
            return
        }
        qsTile?.let { it.state = Tile.STATE_ACTIVE; it.label = "Conectando…"; it.updateTile() }
        Servicio.iniciar(this, Servicio.ACCION_CONECTAR)
    }
}
