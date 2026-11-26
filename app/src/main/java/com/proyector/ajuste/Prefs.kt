package com.proyector.ajuste

import android.content.Context
import android.content.SharedPreferences

object Prefs {
    const val MAX_DIM = 80   // % máximo de oscurecimiento (brillo)
    const val MAX_LIFT = 50  // % máximo de lavado (reduce contraste)

    private const val NAME = "ajuste"
    const val KEY_ENABLED = "enabled"
    const val KEY_DIM = "dim"
    const val KEY_LIFT = "lift"

    fun of(ctx: Context): SharedPreferences =
        ctx.applicationContext.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun enabled(ctx: Context) = of(ctx).getBoolean(KEY_ENABLED, false)
    fun dim(ctx: Context) = of(ctx).getInt(KEY_DIM, 0)
    fun lift(ctx: Context) = of(ctx).getInt(KEY_LIFT, 0)
}
