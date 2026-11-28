package ec.jat.conectar

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.Looper
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Lógica para enlazar el celular con la radio (Zlink / Android Auto inalámbrico).
 * Todo se ejecuta en un hilo aparte; nunca en el hilo de la pantalla.
 */
@SuppressLint("MissingPermission")
@Suppress("DEPRECATION")
object Conexion {

    @Volatile var ocupado = false
        private set

    fun adaptador(): BluetoothAdapter? = BluetoothAdapter.getDefaultAdapter()

    /** Equipos Bluetooth ya emparejados con el celular (nombre, MAC). */
    fun emparejados(): List<Pair<String, String>> = try {
        adaptador()?.bondedDevices?.map { (it.name ?: it.address) to it.address }
            ?.sortedBy { it.first.lowercase() } ?: emptyList()
    } catch (_: Exception) { emptyList() }

    // ---------- Perfiles Bluetooth (audio y llamadas) ----------

    private class Perfiles(val a2dp: BluetoothProfile?, val manos: BluetoothProfile?) {
        fun cerrar(ad: BluetoothAdapter) {
            try { if (a2dp != null) ad.closeProfileProxy(BluetoothProfile.A2DP, a2dp) } catch (_: Exception) { }
            try { if (manos != null) ad.closeProfileProxy(BluetoothProfile.HEADSET, manos) } catch (_: Exception) { }
        }
    }

    private fun perfiles(ctx: Context, ad: BluetoothAdapter): Perfiles {
        var a2dp: BluetoothProfile? = null
        var manos: BluetoothProfile? = null
        val espera = CountDownLatch(2)
        val oyente = object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(perfil: Int, proxy: BluetoothProfile) {
                if (perfil == BluetoothProfile.A2DP) a2dp = proxy else manos = proxy
                espera.countDown()
            }
            override fun onServiceDisconnected(perfil: Int) { }
        }
        val okA = try { ad.getProfileProxy(ctx.applicationContext, oyente, BluetoothProfile.A2DP) } catch (_: Exception) { false }
        val okH = try { ad.getProfileProxy(ctx.applicationContext, oyente, BluetoothProfile.HEADSET) } catch (_: Exception) { false }
        if (!okA) espera.countDown()
        if (!okH) espera.countDown()
        espera.await(5, TimeUnit.SECONDS)
        return Perfiles(a2dp, manos)
    }

    private fun conectadoEn(p: BluetoothProfile?, mac: String): Boolean = try {
        p?.connectedDevices?.any { it.address.equals(mac, true) } == true
    } catch (_: Exception) { false }

    /** Pide al perfil que se conecte al equipo (función oculta de Android, por eso se llama así). */
    private fun pedirConexion(p: BluetoothProfile?, d: BluetoothDevice): Boolean = try {
        if (p == null) false else {
            val m = p.javaClass.getMethod("connect", BluetoothDevice::class.java)
            (m.invoke(p, d) as? Boolean) ?: false
        }
    } catch (_: Exception) { false }

    /** ¿La radio está conectada ahora mismo? */
    fun radioConectada(ctx: Context): Boolean {
        val ad = adaptador() ?: return false
        if (Datos.radioMac.isEmpty() || !ad.isEnabled) return false
        val p = perfiles(ctx, ad)
        val si = conectadoEn(p.a2dp, Datos.radioMac) || conectadoEn(p.manos, Datos.radioMac)
        p.cerrar(ad)
        return si
    }

    /** Intento suave: solo pide conectar (sin apagar nada). Lo usa el modo automático. */
    fun intentoSuave(ctx: Context): Boolean {
        val ad = adaptador() ?: return false
        if (Datos.radioMac.isEmpty()) return false
        if (!ad.isEnabled) { try { ad.enable() } catch (_: Exception) { }; esperarEstado(ad, BluetoothAdapter.STATE_ON, 10) }
        if (!ad.isEnabled) return false
        val d = try { ad.getRemoteDevice(Datos.radioMac) } catch (_: Exception) { return false }
        val p = perfiles(ctx, ad)
        var listo = conectadoEn(p.a2dp, Datos.radioMac) || conectadoEn(p.manos, Datos.radioMac)
        if (!listo) {
            pedirConexion(p.manos, d)
            pedirConexion(p.a2dp, d)
            for (i in 0 until 12) {
                Thread.sleep(1000)
                if (conectadoEn(p.a2dp, Datos.radioMac) || conectadoEn(p.manos, Datos.radioMac)) { listo = true; break }
            }
        }
        p.cerrar(ad)
        return listo
    }

    private fun esperarEstado(ad: BluetoothAdapter, estado: Int, segundos: Int): Boolean {
        for (i in 0 until segundos * 2) {
            if (ad.state == estado) return true
            Thread.sleep(500)
        }
        return ad.state == estado
    }

    /**
     * Conexión completa (botón grande). Avisa cada paso con [aviso] en el hilo principal.
     * Al final llama [fin] con true si quedó conectada.
     */
    fun conectar(ctx: Context, aviso: (String) -> Unit, fin: (Boolean, String) -> Unit) {
        if (ocupado) { aviso("Ya se está conectando, espera…"); return }
        ocupado = true
        val principal = Handler(Looper.getMainLooper())
        val decir: (String) -> Unit = { t -> principal.post { aviso(t) } }
        Thread {
            var ok = false
            var mensaje: String
            try {
                mensaje = pasos(ctx, decir).also { ok = it.startsWith("✅") }
            } catch (e: Exception) {
                mensaje = "❌ Error: ${e.message}"
            }
            ocupado = false
            Datos.anotar(ctx, mensaje.lines().first())
            principal.post { fin(ok, mensaje) }
        }.start()
    }

    private fun pasos(ctx: Context, decir: (String) -> Unit): String {
        val ad = adaptador() ?: return "❌ Este celular no tiene Bluetooth."
        if (Datos.radioMac.isEmpty()) return "❌ Primero elige tu radio en la lista de abajo."
        val nombre = Datos.radioNombre.ifEmpty { "la radio" }

        // 1) WiFi: Android Auto inalámbrico va por WiFi
        if (Datos.prenderWifi) {
            val wifi = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            if (wifi != null && !wifi.isWifiEnabled) {
                decir("1/4  Prendiendo el WiFi…")
                try { wifi.setWifiEnabled(true) } catch (_: Exception) { }
                Thread.sleep(2000)
            } else decir("1/4  WiFi prendido ✔")
        } else decir("1/4  WiFi: sin cambios")

        // 2) Reiniciar Bluetooth (lo mismo que apagar y prender la radio, pero del lado del celular)
        if (Datos.reiniciarBluetooth && ad.isEnabled) {
            decir("2/4  Apagando Bluetooth…")
            try { ad.disable() } catch (_: Exception) { }
            esperarEstado(ad, BluetoothAdapter.STATE_OFF, 8)
            Thread.sleep(1500)
        }
        if (!ad.isEnabled) {
            decir("2/4  Prendiendo Bluetooth…")
            try { ad.enable() } catch (_: Exception) { }
            if (!esperarEstado(ad, BluetoothAdapter.STATE_ON, 12))
                return "❌ No se pudo prender el Bluetooth.\nPréndelo a mano y vuelve a tocar CONECTAR."
            Thread.sleep(2500)  // dar tiempo a que el celular se reconecte solo
        } else decir("2/4  Bluetooth prendido ✔")

        // 3) Pedir conexión a la radio
        decir("3/4  Llamando a $nombre…")
        val d = try { ad.getRemoteDevice(Datos.radioMac) } catch (_: Exception) {
            return "❌ La radio guardada no es válida. Elígela otra vez."
        }
        val p = perfiles(ctx, ad)
        try {
            for (vuelta in 1..3) {
                if (conectadoEn(p.a2dp, Datos.radioMac) || conectadoEn(p.manos, Datos.radioMac)) break
                if (vuelta > 1) decir("3/4  Llamando a $nombre… (intento $vuelta de 3)")
                pedirConexion(p.manos, d)
                pedirConexion(p.a2dp, d)
                // 4) Esperar respuesta
                for (s in 1..10) {
                    Thread.sleep(1000)
                    if (conectadoEn(p.a2dp, Datos.radioMac) || conectadoEn(p.manos, Datos.radioMac)) break
                    decir("4/4  Esperando a $nombre…  ${(vuelta - 1) * 10 + s} s")
                }
            }
            val listo = conectadoEn(p.a2dp, Datos.radioMac) || conectadoEn(p.manos, Datos.radioMac)
            return if (listo)
                "✅ ¡Conectado con $nombre!\nEn unos segundos la radio abre Android Auto."
            else
                "❌ $nombre no respondió.\n• Revisa que la radio esté prendida y en la pantalla de Zlink.\n" +
                    "• Si sigue igual, toca ABRIR BLUETOOTH y toca el nombre de la radio."
        } finally {
            p.cerrar(ad)
        }
    }
}
