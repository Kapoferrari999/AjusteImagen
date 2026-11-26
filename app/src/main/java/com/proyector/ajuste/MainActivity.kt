package com.proyector.ajuste

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

/**
 * Pantalla de control. Todo con dpad/control remoto: se navega con las flechas,
 * y izquierda/derecha mueven las barras de a 5 %.
 */
class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var permBtn: Button
    private lateinit var enableSwitch: Switch
    private lateinit var dimLabel: TextView
    private lateinit var liftLabel: TextView
    private lateinit var dimBar: SeekBar
    private lateinit var liftBar: SeekBar
    private var updating = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        val pad = dp(24)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        root.addView(TextView(this).apply {
            text = "Ajuste de imagen"
            textSize = 28f
        })
        status = TextView(this).apply {
            textSize = 16f
            setPadding(0, dp(8), 0, dp(16))
        }
        root.addView(status)

        permBtn = Button(this).apply {
            text = "1. Dar permiso de superposición"
            setOnClickListener {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            }
        }
        root.addView(permBtn)

        enableSwitch = Switch(this).apply {
            text = "2. Activar ajuste"
            textSize = 20f
            setPadding(0, dp(16), 0, dp(16))
            setOnCheckedChangeListener { _, checked ->
                if (updating) return@setOnCheckedChangeListener
                if (checked && !Settings.canDrawOverlays(this@MainActivity)) {
                    refresh()
                    return@setOnCheckedChangeListener
                }
                Prefs.of(this@MainActivity).edit().putBoolean(Prefs.KEY_ENABLED, checked).apply()
                if (checked) OverlayService.start(this@MainActivity)
                else OverlayService.stop(this@MainActivity)
                refresh()
            }
        }
        root.addView(enableSwitch)

        dimLabel = TextView(this).apply { textSize = 18f }
        root.addView(dimLabel)
        dimBar = bar(Prefs.MAX_DIM) { v -> Prefs.of(this).edit().putInt(Prefs.KEY_DIM, v).apply() }
        root.addView(dimBar)

        liftLabel = TextView(this).apply {
            textSize = 18f
            setPadding(0, dp(16), 0, 0)
        }
        root.addView(liftLabel)
        liftBar = bar(Prefs.MAX_LIFT) { v -> Prefs.of(this).edit().putInt(Prefs.KEY_LIFT, v).apply() }
        root.addView(liftBar)

        root.addView(Button(this).apply {
            text = "Restablecer"
            setOnClickListener {
                Prefs.of(this@MainActivity).edit()
                    .putInt(Prefs.KEY_DIM, 0).putInt(Prefs.KEY_LIFT, 0).apply()
                refresh()
            }
        })

        root.addView(TextView(this).apply {
            text = "Nota: la capa solo puede bajar brillo y contraste, no subirlos " +
                "por encima del máximo del proyector."
            textSize = 14f
            gravity = Gravity.START
            setPadding(0, dp(16), 0, 0)
        })

        setContentView(ScrollView(this).apply { addView(root) })
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun bar(max: Int, onChange: (Int) -> Unit) = SeekBar(this).apply {
        this.max = max
        keyProgressIncrement = 5
        setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar, p: Int, fromUser: Boolean) {
                if (fromUser) {
                    onChange(p)
                    refresh()
                }
            }
            override fun onStartTrackingTouch(s: SeekBar) {}
            override fun onStopTrackingTouch(s: SeekBar) {}
        })
    }

    private fun refresh() {
        updating = true
        val granted = Settings.canDrawOverlays(this)
        val on = Prefs.enabled(this) && granted
        permBtn.isEnabled = !granted
        permBtn.text = if (granted) "1. Permiso concedido ✓" else "1. Dar permiso de superposición"
        enableSwitch.isChecked = on
        enableSwitch.isEnabled = granted
        status.text = when {
            !granted -> "Falta el permiso de superposición."
            on -> "Activo en segundo plano."
            else -> "Desactivado."
        }
        val dim = Prefs.dim(this)
        val lift = Prefs.lift(this)
        dimBar.progress = dim
        liftBar.progress = lift
        dimLabel.text = "Reducir brillo: $dim %"
        liftLabel.text = "Reducir contraste: $lift %"
        updating = false
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
