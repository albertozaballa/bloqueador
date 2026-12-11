package com.example.bloqueadopamina

import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.CompoundButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        status = findViewById(R.id.status)
        findViewById<Button>(R.id.btnAccessibility).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        findViewById<Button>(R.id.btnRefresh).setOnClickListener { refreshStatus() }

        bindSwitch(R.id.swIgReels, Prefs.IG_REELS, true)
        bindSwitch(R.id.swIgFeed, Prefs.IG_FEED, true)
        bindSwitch(R.id.swYtShorts, Prefs.YT_SHORTS, true)
        bindSwitch(R.id.swDebug, Prefs.DEBUG, false)

        findViewById<Button>(R.id.btnShare).setOnClickListener { shareDump() }
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    private fun refreshStatus() {
        val sb = StringBuilder()
        sb.append(
            if (isServiceEnabled()) "✅ Activado en Accesibilidad"
            else "⚠️ No activado en Accesibilidad (Ajustes > Accesibilidad > Bloquea Dopamina)"
        ).append('\n')
        sb.append(
            if (BlockerService.connected) "✅ Servicio funcionando"
            else "⚠️ Servicio sin arrancar: apágalo y enciéndelo en Accesibilidad"
        ).append('\n')
        sb.append("Última actividad vista: ")
        if (BlockerService.lastEventAt == 0L) {
            sb.append("ninguna todavía")
        } else {
            sb.append(appName(BlockerService.lastEventPkg)).append(", ").append(ago(BlockerService.lastEventAt))
        }
        sb.append('\n').append("Último bloqueo: ")
        if (BlockerService.lastBlockAt == 0L) {
            sb.append("ninguno todavía")
        } else {
            sb.append(BlockerService.lastBlockReason).append(", ").append(ago(BlockerService.lastBlockAt))
        }
        status.text = sb.toString()
    }

    private fun ago(at: Long): String {
        val s = (System.currentTimeMillis() - at) / 1000
        return if (s < 60) "hace $s s" else "hace ${s / 60} min"
    }

    private fun appName(pkg: String): String = when (pkg) {
        "com.instagram.android" -> "Instagram"
        "com.google.android.youtube" -> "YouTube"
        else -> "—"
    }

    private fun bindSwitch(id: Int, key: String, default: Boolean) {
        val sw = findViewById<CompoundButton>(id)
        sw.isChecked = Prefs.get(this, key, default)
        sw.setOnCheckedChangeListener { _, checked -> Prefs.set(this, key, checked) }
    }

    private fun shareDump() {
        val text = Prefs.getDump(this)
        if (text.isBlank()) {
            Toast.makeText(
                this,
                "Aún no hay datos: activa el diagnóstico y abre Instagram o YouTube unos segundos",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(send, "Compartir diagnóstico"))
    }

    private fun isServiceEnabled(): Boolean {
        val enabled = Settings.Secure.getString(
            contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val me = ComponentName(this, BlockerService::class.java).flattenToString()
        return enabled.split(':').any { it.equals(me, ignoreCase = true) }
    }
}
