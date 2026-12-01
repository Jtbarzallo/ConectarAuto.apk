package ec.jat.conectar

import android.Manifest
import android.app.Activity
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    companion object {
        private const val FONDO = 0xFF0F1524.toInt()
        private const val TARJETA = 0xFF1C2540.toInt()
        private const val TARJETA_SEL = 0xFF3B4D86.toInt()
        private const val ACENTO = 0xFFFFC857.toInt()
        private const val VERDE = 0xFF7BE495.toInt()
        private const val TEXTO = 0xFFFFFFFF.toInt()
        private const val TENUE = 0xFFC9D2E6.toInt()
        private const val ROJO = 0xFFFF7B7B.toInt()
        private const val PEDIR_PERMISOS = 10
    }

    private val manejador = Handler(Looper.getMainLooper())
    private val tic = object : Runnable {
        override fun run() { revisarEstado(); manejador.postDelayed(this, 4000) }
    }

    private lateinit var txtRadio: TextView
    private lateinit var txtEstado: TextView
    private lateinit var btnConectar: TextView
    private lateinit var txtPaso: TextView
    private lateinit var btnReiniciar: TextView
    private lateinit var btnWifi: TextView
    private lateinit var btnAuto: TextView
    private lateinit var contRadios: LinearLayout
    private lateinit var contHistorial: LinearLayout
    @Volatile private var revisando = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Datos.cargar(this)
        window.statusBarColor = FONDO
        window.navigationBarColor = FONDO
        Firma.poner(this, armarPantalla(), FONDO, TEXTO)
        pedirPermisos()
    }

    override fun onResume() {
        super.onResume()
        Datos.cargar(this)
        pintarTodo()
        manejador.post(tic)
    }

    override fun onPause() {
        super.onPause()
        manejador.removeCallbacks(tic)
    }

    // ---------------- Pantalla ----------------

    private fun dp(v: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

    private fun fondo(color: Int, radio: Int = 18) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radio).toFloat()
    }

    private fun texto(t: String, tam: Float, color: Int = TEXTO, negrita: Boolean = true) = TextView(this).apply {
        text = t; textSize = tam; setTextColor(color)
        typeface = if (negrita) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    private fun margen(v: View, arriba: Int = 12): View {
        v.layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            .apply { topMargin = dp(arriba) }
        return v
    }

    private fun boton(t: String, color: Int, colorTexto: Int = FONDO, tam: Float = 20f, alto: Int = 18, accion: () -> Unit) =
        texto(t, tam, colorTexto).apply {
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(alto), dp(12), dp(alto))
            background = fondo(color)
            setOnClickListener { accion() }
        }

    private fun titulo(t: String) = margen(texto(t, 20f, ACENTO), 26)

    private fun armarPantalla(): View {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(22), dp(18), dp(40))
        }

        col.addView(texto("🚗 Conectar Auto JAT", 28f, ACENTO))
        col.addView(margen(texto("Enlaza rápido el celular con la radio del carro (Zlink / Android Auto).", 17f, TENUE), 4))

        // Tarjeta de estado
        val tarjeta = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(16))
            background = fondo(TARJETA)
        }
        txtRadio = texto("", 22f)
        txtEstado = margen(texto("", 22f, TENUE), 6) as TextView
        tarjeta.addView(txtRadio); tarjeta.addView(txtEstado)
        col.addView(margen(tarjeta, 18))

        // Botón grande
        btnConectar = boton("CONECTAR", ACENTO, tam = 34f, alto = 30) { conectar() }
        col.addView(margen(btnConectar, 18))
        txtPaso = margen(texto("", 21f, TEXTO), 12) as TextView
        txtPaso.gravity = Gravity.CENTER
        col.addView(txtPaso)

        col.addView(margen(boton("ABRIR BLUETOOTH", TARJETA, TEXTO) {
            try { startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) } catch (_: Exception) { }
        }, 14))

        if (Build.VERSION.SDK_INT >= 33) {
            col.addView(margen(boton("➕ PONER BOTÓN EN EL PANEL RÁPIDO", TARJETA, TEXTO, tam = 17f) { agregarMosaico() }, 10))
        }

        // Opciones
        col.addView(titulo("Opciones"))
        btnReiniciar = boton("", TARJETA, TEXTO, tam = 18f) {
            Datos.reiniciarBluetooth = !Datos.reiniciarBluetooth; Datos.guardar(this); pintarOpciones()
        }
        btnWifi = boton("", TARJETA, TEXTO, tam = 18f) {
            Datos.prenderWifi = !Datos.prenderWifi; Datos.guardar(this); pintarOpciones()
        }
        btnAuto = boton("", TARJETA, TEXTO, tam = 18f) { cambiarAuto() }
        col.addView(margen(btnReiniciar, 8))
        col.addView(margen(btnWifi, 8))
        col.addView(margen(btnAuto, 8))
        col.addView(margen(texto("Modo automático: el celular busca la radio cada 30 segundos y se conecta solo. Gasta un poco más de batería.", 16f, TENUE, false), 6))

        // Elegir radio
        col.addView(titulo("Tu radio (equipos emparejados)"))
        col.addView(margen(texto("Toca el nombre de la radio del Versa. Si no aparece, emparéjala primero en ABRIR BLUETOOTH.", 16f, TENUE, false), 4))
        contRadios = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(contRadios)

        // Historial
        col.addView(titulo("Últimos intentos"))
        contHistorial = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(contHistorial)
        col.addView(margen(texto("Respaldo: ${Datos.rutaRespaldo()}", 14f, TENUE, false), 18))

        return ScrollView(this).apply {
            setBackgroundColor(FONDO)
            isFillViewport = true
            addView(col)
        }
    }

    private fun pintarTodo() {
        txtRadio.text = if (Datos.radioMac.isEmpty()) "Radio: sin elegir" else "Radio: ${Datos.radioNombre}"
        pintarOpciones()
        pintarRadios()
        pintarHistorial()
    }

    private fun pintarOpciones() {
        btnReiniciar.text = (if (Datos.reiniciarBluetooth) "✅" else "⬜") + "  Apagar y prender Bluetooth al conectar"
        btnWifi.text = (if (Datos.prenderWifi) "✅" else "⬜") + "  Prender WiFi si está apagado"
        btnAuto.text = (if (Datos.modoAuto) "✅" else "⬜") + "  Modo automático (conectar solo)"
        btnAuto.background = fondo(if (Datos.modoAuto) TARJETA_SEL else TARJETA)
    }

    private fun pintarRadios() {
        contRadios.removeAllViews()
        val lista = Conexion.emparejados()
        if (lista.isEmpty()) {
            contRadios.addView(margen(texto("No hay equipos emparejados (o el Bluetooth está apagado).", 18f, ROJO), 8))
            return
        }
        for ((nombre, mac) in lista) {
            val elegido = mac.equals(Datos.radioMac, true)
            val b = boton((if (elegido) "📻  " else "") + nombre, if (elegido) TARJETA_SEL else TARJETA, TEXTO, tam = 19f, alto = 16) {
                Datos.radioMac = mac; Datos.radioNombre = nombre; Datos.guardar(this)
                Toast.makeText(this, "Radio elegida: $nombre", Toast.LENGTH_SHORT).show()
                pintarTodo(); revisarEstado()
            }
            b.gravity = Gravity.START or Gravity.CENTER_VERTICAL
            contRadios.addView(margen(b, 8))
        }
    }

    private fun pintarHistorial() {
        contHistorial.removeAllViews()
        if (Datos.historial.isEmpty()) {
            contHistorial.addView(margen(texto("Todavía no hay intentos.", 17f, TENUE, false), 6))
            return
        }
        for (h in Datos.historial.take(10)) {
            contHistorial.addView(margen(texto(h, 17f, if (h.contains("✅")) VERDE else TENUE), 6))
        }
    }

    // ---------------- Acciones ----------------

    private fun revisarEstado() {
        if (Datos.radioMac.isEmpty()) {
            txtEstado.text = "👇 Elige tu radio abajo"; txtEstado.setTextColor(ACENTO); return
        }
        if (revisando || Conexion.ocupado) return
        revisando = true
        Thread {
            val si = Conexion.radioConectada(this)
            manejador.post {
                revisando = false
                if (si) { txtEstado.text = "✅ CONECTADA"; txtEstado.setTextColor(VERDE) }
                else { txtEstado.text = "❌ No conectada"; txtEstado.setTextColor(ROJO) }
            }
        }.start()
    }

    private fun conectar() {
        if (Datos.radioMac.isEmpty()) {
            txtPaso.text = "Primero elige tu radio en la lista de abajo 👇"; txtPaso.setTextColor(ACENTO); return
        }
        btnConectar.text = "CONECTANDO…"
        btnConectar.background = fondo(TARJETA_SEL)
        txtPaso.setTextColor(TEXTO)
        Conexion.conectar(this,
            aviso = { t -> txtPaso.text = t },
            fin = { ok, msg ->
                btnConectar.text = "CONECTAR"
                btnConectar.background = fondo(ACENTO)
                txtPaso.text = msg
                txtPaso.setTextColor(if (ok) VERDE else ROJO)
                pintarHistorial(); pintarRadios(); revisarEstado()
            })
    }

    private fun cambiarAuto() {
        if (Datos.radioMac.isEmpty()) {
            Toast.makeText(this, "Primero elige tu radio", Toast.LENGTH_LONG).show(); return
        }
        Datos.modoAuto = !Datos.modoAuto
        Datos.guardar(this)
        try {
            if (Datos.modoAuto) Servicio.iniciar(this, Servicio.ACCION_AUTO)
            else Servicio.iniciar(this, Servicio.ACCION_PARAR)
        } catch (_: Exception) { }
        pintarOpciones()
    }

    private fun agregarMosaico() {
        if (Build.VERSION.SDK_INT < 33) return
        try {
            val sbm = getSystemService(StatusBarManager::class.java)
            sbm.requestAddTileService(
                ComponentName(this, Mosaico::class.java),
                "Conectar radio",
                Icon.createWithResource(this, R.drawable.ic_noti),
                mainExecutor
            ) { }
        } catch (_: Exception) {
            Toast.makeText(this, "Desliza el panel de arriba, toca el lápiz y arrastra \"Conectar radio\"", Toast.LENGTH_LONG).show()
        }
    }

    private fun pedirPermisos() {
        val faltan = arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE, Manifest.permission.READ_EXTERNAL_STORAGE)
            .filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (faltan.isNotEmpty()) requestPermissions(faltan.toTypedArray(), PEDIR_PERMISOS)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PEDIR_PERMISOS && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
            // Con permiso: recuperar respaldo si la app está vacía, o escribirlo
            if (Datos.radioMac.isEmpty()) Datos.leerRespaldo(this) else Datos.guardar(this)
            pintarTodo()
        }
    }
}
