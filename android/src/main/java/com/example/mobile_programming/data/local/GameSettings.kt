package com.example.mobile_programming.data.local

import android.content.Context
import com.example.mygame.world.GameWorld

class GameSettings(context: Context) {
    private val preferences = context.getSharedPreferences("arena_settings", Context.MODE_PRIVATE)

    var roundDurationSeconds: Int
        get() = preferences.getInt(KEY_DURATION, GameWorld.DEFAULT_ROUND_DURATION_SECONDS)
            .coerceIn(MIN_DURATION, MAX_DURATION)
        set(value) {
            preferences.edit()
                .putInt(KEY_DURATION, value.coerceIn(MIN_DURATION, MAX_DURATION))
                .apply()
        }

    companion object {
        const val MIN_DURATION = 15
        const val MAX_DURATION = 180
        const val DURATION_STEP = 5
        private const val KEY_DURATION = "round_duration_seconds"
    }
}
