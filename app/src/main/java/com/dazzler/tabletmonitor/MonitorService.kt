package com.dazzler.tabletmonitor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

class MonitorService : Service() {

    companion object {
        const val CHANNEL_ID = "tablet_monitor_channel"
        const val NOTIF_ID = 1001
        const val ACTION_RUN_ONCE = "com.dazzler.tabletmonitor.RUN_ONCE"
        const val ACTION_STATUS_UPDATED = "com.dazzler.tabletmonitor.STATUS_UPDATED"
    }

    private val scheduler = Executors.newSingleThreadScheduledExecutor()
    private var task: ScheduledFuture<*>? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        val notif = buildNotification("Iniciando monitor...")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIF_ID, notif)
        }

        task = scheduler.scheduleAtFixedRate({
            runCatching { runCheckAndReport() }
        }, 1, 60, TimeUnit.SECONDS)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_RUN_ONCE) {
            scheduler.execute {
                runCatching { runCheckAndReport() }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        task?.cancel(true)
        scheduler.shutdownNow()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun runCheckAndReport() {
        val equipo = ConfigStore.getEquipo(this)
        val local = ConfigStore.getLocal(this)
        val targetUrl = ConfigStore.getTargetUrl(this)
        val reportUrl = ConfigStore.getReportUrl(this)
        val token = ConfigStore.getToken(this)

        val now = Date()
        val isoFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val localFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

        val enviadoIso = isoFmt.format(now)
        val horaLocal = localFmt.format(now)

        val targetProbe = probeUrl(targetUrl, horaLocal)
        val googleProbe = probeUrl("https://www.google.com/", horaLocal)

        val bm = getSystemService(BATTERY_SERVICE) as? BatteryManager
        val batteryPct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1

        val payload = JSONObject().apply {
            put("tipo", "medicion")
            put("local", local)
            put("equipo", equipo)
            put("enviado", enviadoIso)
            put("datos", JSONObject().apply {
                put("pruebas", JSONArray().apply {
                    put(targetProbe.json)
                    put(googleProbe.json)
                })
                put("battery_pct", batteryPct)
                put("newpos_abierto", true)
            })
        }

        val sendOk = postJson(reportUrl, token, payload.toString())
        val summary = buildString {
            append("$horaLocal · $equipo\n")
            append("NewHotel: ${targetProbe.summary}\n")
            append("Google: ${googleProbe.summary}\n")
            if (batteryPct >= 0) append("Batería: $batteryPct% · ")
            append(if (sendOk) "Enviado OK" else "Error enviando reporte")
        }

        ConfigStore.setLastStatus(this, summary)
        updateNotification("$equipo · ${targetProbe.summary}")
        sendBroadcast(Intent(ACTION_STATUS_UPDATED).setPackage(packageName))
    }

    private data class ProbeResult(val json: JSONObject, val summary: String)

    private fun probeUrl(urlStr: String, horaLocal: String): ProbeResult {
        val parsedUrl = runCatching { URL(urlStr) }.getOrNull()
        val host = parsedUrl?.host ?: urlStr
        var dns = ""
        var status: Any = JSONObject.NULL
        var ms: Any = JSONObject.NULL
        var message = ""
        var verdict = "OK"

        val t0 = System.nanoTime()
        try {
            dns = InetAddress.getByName(host).hostAddress ?: ""
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                instanceFollowRedirects = true
            }
            val code = conn.responseCode
            val elapsed = ((System.nanoTime() - t0) / 1_000_000L).toInt()
            conn.disconnect()
            status = code
            ms = elapsed
            verdict = if (code >= 500) "Error HTTP $code" else "OK ($code)"
        } catch (e: Exception) {
            val elapsed = ((System.nanoTime() - t0) / 1_000_000L).toInt()
            ms = elapsed
            message = e.message ?: e.javaClass.simpleName
            verdict = "Sin respuesta"
        }

        val obj = JSONObject().apply {
            put("Hora", horaLocal)
            put("Url", urlStr)
            put("DNS", dns)
            put("Estado", status)
            put("ms", ms)
            put("CfRay", "")
            put("AzureRef", "")
            put("Mensaje", message)
            put("Veredicto", verdict)
        }

        val summary = if (status == JSONObject.NULL) {
            "SIN RESP. (${ms} ms)"
        } else {
            "HTTP $status (${ms} ms)"
        }
        return ProbeResult(obj, summary)
    }

    private fun postJson(urlStr: String, token: String, body: String): Boolean {
        return try {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10000
                readTimeout = 10000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Authorization", "Bearer $token")
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body) }
            val code = conn.responseCode
            conn.disconnect()
            code in 200..299
        } catch (_: Exception) {
            false
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Monitor Tablets",
                NotificationManager.IMPORTANCE_LOW
            )
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun updateNotification(text: String) {
        val nm = getSystemService(NotificationManager::class.java)
        nm?.notify(NOTIF_ID, buildNotification(text))
    }

    private fun buildNotification(text: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setContentTitle("Monitor Tablets")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .build()
    }
}
