package com.dazzler.tabletmonitor

import android.content.Context

object ConfigStore {
    private const val PREFS = "tablet_monitor_prefs"
    private const val KEY_EQUIPO = "equipo"
    private const val KEY_LOCAL = "local"
    private const val KEY_TARGET_URL = "target_url"
    private const val KEY_REPORT_URL = "report_url"
    private const val KEY_TOKEN = "token"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_LAST_STATUS = "last_status"

    const val DEFAULT_TARGET_URL = "https://html5-api-prod.newhotelcloud.com:4043/"
    const val DEFAULT_REPORT_URL = "https://gestor-proyectos-dazzler.netlify.app/api/newpos/reportes"
    const val DEFAULT_TOKEN = "1ecebe975b84a34c327e1c8370d640e7bba4ab869d5782f63ffd324ca3c28345"
    const val DEFAULT_LOCAL = "Housekeeping"
    const val DEFAULT_EQUIPO = "TABLET-01"

    fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun getEquipo(ctx: Context): String =
        prefs(ctx).getString(KEY_EQUIPO, DEFAULT_EQUIPO) ?: DEFAULT_EQUIPO

    fun getLocal(ctx: Context): String =
        prefs(ctx).getString(KEY_LOCAL, DEFAULT_LOCAL) ?: DEFAULT_LOCAL

    fun getTargetUrl(ctx: Context): String =
        prefs(ctx).getString(KEY_TARGET_URL, DEFAULT_TARGET_URL) ?: DEFAULT_TARGET_URL

    fun getReportUrl(ctx: Context): String =
        prefs(ctx).getString(KEY_REPORT_URL, DEFAULT_REPORT_URL) ?: DEFAULT_REPORT_URL

    fun getToken(ctx: Context): String =
        prefs(ctx).getString(KEY_TOKEN, DEFAULT_TOKEN) ?: DEFAULT_TOKEN

    fun isEnabled(ctx: Context): Boolean =
        prefs(ctx).getBoolean(KEY_ENABLED, false)

    fun setEnabled(ctx: Context, enabled: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun saveConfig(
        ctx: Context,
        equipo: String,
        local: String,
        targetUrl: String,
        reportUrl: String,
        token: String
    ) {
        prefs(ctx).edit()
            .putString(KEY_EQUIPO, equipo.trim().ifEmpty { DEFAULT_EQUIPO })
            .putString(KEY_LOCAL, local.trim().ifEmpty { DEFAULT_LOCAL })
            .putString(KEY_TARGET_URL, targetUrl.trim().ifEmpty { DEFAULT_TARGET_URL })
            .putString(KEY_REPORT_URL, reportUrl.trim().ifEmpty { DEFAULT_REPORT_URL })
            .putString(KEY_TOKEN, token.trim().ifEmpty { DEFAULT_TOKEN })
            .apply()
    }

    fun getLastStatus(ctx: Context): String =
        prefs(ctx).getString(KEY_LAST_STATUS, "Sin pruebas aún") ?: "Sin pruebas aún"

    fun setLastStatus(ctx: Context, status: String) {
        prefs(ctx).edit().putString(KEY_LAST_STATUS, status).apply()
    }
}
