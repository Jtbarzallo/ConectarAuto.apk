package ec.jat.conectar

import android.content.Context
import android.os.Environment
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Ajustes de la app. Regla JAT: todo tiene respaldo.
 * Se guardan en la app y también en Descargas/ConectarAutoJAT/respaldo_conectar_auto.json
 * para que sobrevivan si se desinstala la app.
 */
object Datos {

    private const val PREFS = "conectar"

    var radioMac = ""
    var radioNombre = ""
    var reiniciarBluetooth = true
    var prenderWifi = true
    var modoAuto = false
    val historial = ArrayList<String>()   // últimos intentos, el más nuevo primero

    fun cargar(ctx: Context) {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!p.contains("radioMac")) {
            // Primera vez (o app reinstalada): intentar recuperar del respaldo
            if (leerRespaldo(ctx)) return
        }
        radioMac = p.getString("radioMac", "") ?: ""
        radioNombre = p.getString("radioNombre", "") ?: ""
        reiniciarBluetooth = p.getBoolean("reiniciarBluetooth", true)
        prenderWifi = p.getBoolean("prenderWifi", true)
        modoAuto = p.getBoolean("modoAuto", false)
        historial.clear()
        try {
            val a = JSONArray(p.getString("historial", "[]"))
            for (i in 0 until a.length()) historial.add(a.getString(i))
        } catch (_: Exception) { }
    }

    fun guardar(ctx: Context) {
        val a = JSONArray(); historial.take(30).forEach { a.put(it) }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("radioMac", radioMac)
            .putString("radioNombre", radioNombre)
            .putBoolean("reiniciarBluetooth", reiniciarBluetooth)
            .putBoolean("prenderWifi", prenderWifi)
            .putBoolean("modoAuto", modoAuto)
            .putString("historial", a.toString())
            .apply()
        escribirRespaldo()
    }

    fun anotar(ctx: Context, texto: String) {
        val hora = SimpleDateFormat("dd/MM HH:mm", Locale("es")).format(Date())
        historial.add(0, "$hora  $texto")
        while (historial.size > 30) historial.removeAt(historial.size - 1)
        guardar(ctx)
    }

    // ---------- Respaldo en Descargas ----------

    private fun archivo(): File {
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "ConectarAutoJAT")
        return File(dir, "respaldo_conectar_auto.json")
    }

    fun rutaRespaldo(): String = "Descargas/ConectarAutoJAT/respaldo_conectar_auto.json"

    private fun escribirRespaldo(): Boolean = try {
        val f = archivo()
        f.parentFile?.mkdirs()
        val o = JSONObject()
        o.put("app", "Conectar Auto JAT")
        o.put("radioMac", radioMac)
        o.put("radioNombre", radioNombre)
        o.put("reiniciarBluetooth", reiniciarBluetooth)
        o.put("prenderWifi", prenderWifi)
        o.put("modoAuto", modoAuto)
        val a = JSONArray(); historial.take(30).forEach { a.put(it) }
        o.put("historial", a)
        f.writeText(o.toString(2))
        true
    } catch (_: Exception) { false }

    /** Devuelve true si encontró y cargó un respaldo. */
    fun leerRespaldo(ctx: Context): Boolean = try {
        val f = archivo()
        if (!f.exists()) false else {
            val o = JSONObject(f.readText())
            radioMac = o.optString("radioMac", "")
            radioNombre = o.optString("radioNombre", "")
            reiniciarBluetooth = o.optBoolean("reiniciarBluetooth", true)
            prenderWifi = o.optBoolean("prenderWifi", true)
            modoAuto = o.optBoolean("modoAuto", false)
            historial.clear()
            val a = o.optJSONArray("historial")
            if (a != null) for (i in 0 until a.length()) historial.add(a.getString(i))
            guardar(ctx)
            radioMac.isNotEmpty()
        }
    } catch (_: Exception) { false }
}
