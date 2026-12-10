package com.example.bloqueadopamina

import android.content.Context

object Prefs {
    private const val FILE = "bloquea_prefs"
    const val IG_REELS = "ig_reels"
    const val IG_FEED = "ig_feed"
    const val YT_SHORTS = "yt_shorts"

    fun get(ctx: Context, key: String): Boolean =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(key, true)

    fun set(ctx: Context, key: String, value: Boolean) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(key, value).apply()
    }
}
