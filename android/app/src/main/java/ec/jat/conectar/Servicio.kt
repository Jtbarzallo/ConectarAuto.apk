package ec.jat.conectar

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder

/**
 * Servicio con notificación fija.
 * - ACCION_CONECTAR: hace la conexión completa una vez (lo usa el botón del panel rápido).
 * - Modo automático: cada 30 s, si la radio no está conectada, le pide conectarse (sin apagar nada).
 */
class Servicio : Service() {

    companion object {
        const val ACCION_CONECTAR = "ec.jat.conectar.CONECTAR"
        const val ACCION_AUTO = "ec.jat.conectar.AUTO"
        const val ACCION_PARAR = "ec.jat.conectar.PARAR"
        private const val CANAL = "conectar"
        private const val ID = 7

        fun iniciar(ctx: Context, accion: String) {
            val i = Intent(ctx, Servicio::class.java).setAction(accion)
            if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i)
        }
    }

    @Volatile private var vigilando = false
    private var hilo: Thread? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Datos.cargar(this)
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CANAL) == null) {
            nm.createNotificationChannel(NotificationChannel(CANAL, "Conexión con la radio", NotificationManager.IMPORTANCE_LOW))
        }
        startForeground(ID, aviso("Conectar Auto JAT", "Preparando…"))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACCION_PARAR -> {
                Datos.modoAuto = false; Datos.guardar(this)
                pararTodo(); return START_NOT_STICKY
            }
            ACCION_CONECTAR -> {
                mostrar("Conectando…", "Empezando")
                Conexion.conectar(this,
                    aviso = { t -> mostrar("Conectando…", t) },
                    fin = { _, msg ->
                        mostrar(msg.lines().first(), msg.lines().drop(1).joinToString(" "))
                        if (!Datos.modoAuto) pararPronto() else arrancarVigilancia()
                    })
            }
            else -> { // ACCION_AUTO o reinicio del sistema
                if (Datos.modoAuto) arrancarVigilancia() else pararTodo()
            }
        }
        return if (Datos.modoAuto) START_STICKY else START_NOT_STICKY
    }

    private fun arrancarVigilancia() {
        if (vigilando) return
        vigilando = true
        mostrar("Modo automático", "Buscando ${Datos.radioNombre.ifEmpty { "la radio" }}…")
        hilo = Thread {
            var antes = false
            while (vigilando) {
                try {
                    if (!Conexion.ocupado) {
                        val ahora = Conexion.radioConectada(this) || Conexion.intentoSuave(this)
                        if (ahora != antes) {
                            if (ahora) Datos.anotar(this, "✅ Conectado solo (modo automático)")
                            antes = ahora
                        }
                        val nombre = Datos.radioNombre.ifEmpty { "la radio" }
                        mostrar("Modo automático",
                            if (ahora) "✅ Conectado con $nombre" else "Buscando $nombre… (cada 30 s)")
                    }
                    Thread.sleep(30_000)
                } catch (_: InterruptedException) {
                    break
                } catch (_: Exception) { }
            }
        }.also { it.start() }
    }

    private fun pararPronto() {
        android.os.Handler(mainLooper).postDelayed({ if (!vigilando) pararTodo() }, 8000)
    }

    private fun pararTodo() {
        vigilando = false
        hilo?.interrupt(); hilo = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        vigilando = false
        hilo?.interrupt()
        super.onDestroy()
    }

    private fun mostrar(titulo: String, texto: String) {
        getSystemService(NotificationManager::class.java).notify(ID, aviso(titulo, texto))
    }

    private fun aviso(titulo: String, texto: String): Notification {
        val abrir = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CANAL)
                else @Suppress("DEPRECATION") Notification.Builder(this)
        b.setSmallIcon(R.drawable.ic_noti)
            .setContentTitle(titulo)
            .setContentText(texto)
            .setStyle(Notification.BigTextStyle().bigText(texto))
            .setContentIntent(abrir)
            .setOngoing(true)
        if (Datos.modoAuto) {
            val parar = PendingIntent.getService(this, 1,
                Intent(this, Servicio::class.java).setAction(ACCION_PARAR),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            b.addAction(Notification.Action.Builder(
                android.graphics.drawable.Icon.createWithResource(this, R.drawable.ic_noti),
                "Apagar modo automático", parar).build())
        }
        return b.build()
    }
}
