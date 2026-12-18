package com.nothing.quickswipe

import android.content.Context

enum class HandlePosition(val id: Int, val label: String) {
    TOP(0, "TOP"),
    LEFT(1, "LEFT"),
    RIGHT(2, "RIGHT"),
    FULL_TOP(3, "FULL TOP"),
    BOTH_EDGES(4, "BOTH 2/3");

    companion object {
        fun fromId(id: Int): HandlePosition = values().firstOrNull { it.id == id } ?: BOTH_EDGES
    }
}

object Prefs {
    private const val PREF_NAME = "quickswipe_prefs"
    private const val KEY_POSITION = "position"
    private const val KEY_WIDTH_DP = "width_dp"
    private const val KEY_HEIGHT_DP = "height_dp"
    private const val KEY_OFFSET_DP = "offset_dp"
    private const val KEY_OPACITY = "opacity_percent"
    private const val KEY_SERVICE_WANTED = "service_wanted"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun getPosition(context: Context): HandlePosition =
        HandlePosition.fromId(prefs(context).getInt(KEY_POSITION, HandlePosition.BOTH_EDGES.id))

    fun setPosition(context: Context, position: HandlePosition) {
        prefs(context).edit().putInt(KEY_POSITION, position.id).apply()
    }

    fun getWidthDp(context: Context): Int =
        prefs(context).getInt(KEY_WIDTH_DP, 26).coerceIn(10, 300)

    fun setWidthDp(context: Context, widthDp: Int) {
        prefs(context).edit().putInt(KEY_WIDTH_DP, widthDp.coerceIn(10, 300)).apply()
    }

    fun getHeightDp(context: Context): Int =
        prefs(context).getInt(KEY_HEIGHT_DP, 480).coerceIn(12, 800)

    fun setHeightDp(context: Context, heightDp: Int) {
        prefs(context).edit().putInt(KEY_HEIGHT_DP, heightDp.coerceIn(12, 800)).apply()
    }

    fun getOffsetDp(context: Context): Int =
        prefs(context).getInt(KEY_OFFSET_DP, 0).coerceIn(0, 300)

    fun setOffsetDp(context: Context, offsetDp: Int) {
        prefs(context).edit().putInt(KEY_OFFSET_DP, offsetDp.coerceIn(0, 300)).apply()
    }

    fun getOpacity(context: Context): Int =
        prefs(context).getInt(KEY_OPACITY, 25).coerceIn(0, 100)

    fun setOpacity(context: Context, opacityPercent: Int) {
        prefs(context).edit().putInt(KEY_OPACITY, opacityPercent.coerceIn(0, 100)).apply()
    }

    fun isServiceWanted(context: Context): Boolean =
        prefs(context).getBoolean(KEY_SERVICE_WANTED, false)

    fun setServiceWanted(context: Context, wanted: Boolean) {
        prefs(context).edit().putBoolean(KEY_SERVICE_WANTED, wanted).apply()
    }
}
