package com.example.bloqueadopamina

import android.content.Context

object Prefs {
    private const val FILE = "bloquea_prefs"
    const val IG_REELS = "ig_reels"
    const val IG_FEED = "ig_feed"
    const val YT_SHORTS = "yt_shorts"
    const val DEBUG = "debug"
    private const val DUMP = "dump"

    fun get(ctx: Context, key: String, default: Boolean = true): Boolean =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(key, default)

    fun set(ctx: Context, key: String, value: Boolean) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(key, value).apply()
    }

    fun saveDump(ctx: Context, text: String) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(DUMP, text).apply()
    }

    fun getDump(ctx: Context): String =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(DUMP, "") ?: ""
}
