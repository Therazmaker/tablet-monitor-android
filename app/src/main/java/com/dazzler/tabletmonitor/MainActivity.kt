package com.dazzler.tabletmonitor

import android.Manifest
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var etEquipo: EditText
    private lateinit var etLocal: EditText
    private lateinit var etTargetUrl: EditText
    private lateinit var etReportUrl: EditText
    private lateinit var etToken: EditText
    private lateinit var tvStatus: TextView

    private val statusReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            tvStatus.text = ConfigStore.getLastStatus(this@MainActivity)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
            }
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0B1120"))
            setPadding(40, 48, 40, 48)
        }

        val title = TextView(this).apply {
            text = "Monitor Tablets · NewHotel"
            textSize = 20f
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, 24)
        }
        root.addView(title)

        fun addField(label: String, initial: String): EditText {
            val tv = TextView(this).apply {
                text = label
                textSize = 12f
                setTextColor(Color.parseColor("#94A3B8"))
                setPadding(0, 12, 0, 4)
            }
            val et = EditText(this).apply {
                setText(initial)
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.parseColor("#1E293B"))
                setPadding(24, 18, 24, 18)
                textSize = 14f
            }
            root.addView(tv)
            root.addView(et)
            return et
        }

        etEquipo = addField("Nombre de Tablet (ej. TABLET-01)", ConfigStore.getEquipo(this))
        etLocal = addField("Local / Área", ConfigStore.getLocal(this))
        etTargetUrl = addField("URL / Puerto a vigilar", ConfigStore.getTargetUrl(this))
        etReportUrl = addField("Endpoint del Gestor", ConfigStore.getReportUrl(this))
        etToken = addField("Token Bearer", ConfigStore.getToken(this))

        val btnStart = Button(this).apply {
            text = "Guardar e Iniciar Monitor (cada 60 s)"
            setBackgroundColor(Color.parseColor("#4F46E5"))
            setTextColor(Color.WHITE)
            setOnClickListener {
                saveFromInputs()
                ConfigStore.setEnabled(this@MainActivity, true)
                startMonitor(runOnce = true)
            }
        }

        val btnTest = Button(this).apply {
            text = "Probar ahora"
            setBackgroundColor(Color.parseColor("#0F766E"))
            setTextColor(Color.WHITE)
            setOnClickListener {
                saveFromInputs()
                startMonitor(runOnce = true)
            }
        }

        val btnStop = Button(this).apply {
            text = "Detener Monitor"
            setBackgroundColor(Color.parseColor("#991B1B"))
            setTextColor(Color.WHITE)
            setOnClickListener {
                ConfigStore.setEnabled(this@MainActivity, false)
                stopService(Intent(this@MainActivity, MonitorService::class.java))
                tvStatus.text = "Monitor detenido"
            }
        }

        val spacer = {
            TextView(this).apply { height = 16 }
        }

        root.addView(spacer())
        root.addView(btnStart)
        root.addView(spacer())
        root.addView(btnTest)
        root.addView(spacer())
        root.addView(btnStop)

        tvStatus = TextView(this).apply {
            text = ConfigStore.getLastStatus(this@MainActivity)
            textSize = 13f
            setTextColor(Color.parseColor("#CBD5E1"))
            setBackgroundColor(Color.parseColor("#0F172A"))
            setPadding(24, 24, 24, 24)
        }
        root.addView(spacer())
        root.addView(tvStatus)

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#0B1120"))
            addView(root)
        }
        setContentView(scroll)

        if (ConfigStore.isEnabled(this)) {
            startMonitor(runOnce = false)
        }
    }

    override fun onResume() {
        super.onResume()
        val filter = IntentFilter(MonitorService.ACTION_STATUS_UPDATED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(statusReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(statusReceiver, filter)
        }
        tvStatus.text = ConfigStore.getLastStatus(this)
    }

    override fun onPause() {
        unregisterReceiver(statusReceiver)
        super.onPause()
    }

    private fun saveFromInputs() {
        ConfigStore.saveConfig(
            this,
            etEquipo.text.toString(),
            etLocal.text.toString(),
            etTargetUrl.text.toString(),
            etReportUrl.text.toString(),
            etToken.text.toString()
        )
    }

    private fun startMonitor(runOnce: Boolean) {
        val svc = Intent(this, MonitorService::class.java).apply {
            if (runOnce) action = MonitorService.ACTION_RUN_ONCE
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(svc)
        } else {
            startService(svc)
        }
    }
}
