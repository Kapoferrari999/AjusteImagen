package com.proyector.ajuste

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.View
import android.view.WindowManager

/**
 * Servicio en primer plano que dibuja dos capas sobre toda la pantalla:
 *  - capa negra  -> baja el brillo
 *  - capa gris   -> sube el nivel de negro, o sea baja el contraste
 * Las capas no reciben toques ni foco, así que no molestan a la app de abajo.
 */
class OverlayService : Service() {

    private lateinit var wm: WindowManager
    private var dimView: View? = null
    private var liftView: View? = null

    // Se guarda como campo: SharedPreferences solo mantiene una referencia débil.
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> apply() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        startInForeground()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        dimView = addLayer(Color.BLACK)
        liftView = addLayer(Color.rgb(128, 128, 128))
        apply()
        Prefs.of(this).registerOnSharedPreferenceChangeListener(listener)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        Prefs.of(this).unregisterOnSharedPreferenceChangeListener(listener)
        dimView?.let { runCatching { wm.removeView(it) } }
        liftView?.let { runCatching { wm.removeView(it) } }
        dimView = null
        liftView = null
        super.onDestroy()
    }

    private fun addLayer(color: Int): View {
        val v = View(this)
        v.setBackgroundColor(color)
        v.alpha = 0f
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        wm.addView(v, lp)
        return v
    }

    private fun apply() {
        dimView?.alpha = Prefs.dim(this).coerceIn(0, Prefs.MAX_DIM) / 100f
        liftView?.alpha = Prefs.lift(this).coerceIn(0, Prefs.MAX_LIFT) / 100f
    }

    private fun startInForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Ajuste de imagen", NotificationManager.IMPORTANCE_LOW)
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n: Notification = Notification.Builder(this, CHANNEL)
            .setContentTitle("Ajuste de imagen activo")
            .setContentText("Toca para cambiar brillo y contraste")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(ID, n)
        }
    }

    companion object {
        private const val CHANNEL = "ajuste_imagen"
        private const val ID = 1

        fun start(ctx: Context) {
            ctx.startForegroundService(Intent(ctx, OverlayService::class.java))
        }

        fun stop(ctx: Context) {
            ctx.stopService(Intent(ctx, OverlayService::class.java))
        }
    }
}
