package com.example.mygame.audio

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.utils.Disposable

enum class ArenaSound(val filename: String, val volume: Float) {
    PLAYER_SWING("player-swing.wav", 0.48f),
    PLAYER_HURT("player-hurt.wav", 0.55f),
    PLAYER_JUMP("player-jump.wav", 0.40f),
    PLAYER_LAND("player-land.wav", 0.38f),
    PLAYER_DEATH("player-death.wav", 0.52f),
    ENEMY_WINDUP("enemy-windup.wav", 0.32f),
    ENEMY_SWING("enemy-swing.wav", 0.46f),
    ENEMY_VOLLEY("enemy-volley.wav", 0.37f),
    ENEMY_HIT("enemy-hit.wav", 0.58f),
    ENEMY_DEATH("enemy-death.wav", 0.56f)
}

class ArenaAudio : Disposable {
    private val ambience = Gdx.audio.newMusic(Gdx.files.internal("audio/arena/cave-wind.ogg")).apply {
        setLooping(true)
        setVolume(0.55f)
    }
    private val sounds = ArenaSound.values().associateWith { cue ->
        Gdx.audio.newSound(Gdx.files.internal("audio/arena/${cue.filename}"))
    }
    private var playing = false

    fun play(cue: ArenaSound) {
        if (playing) sounds.getValue(cue).play(cue.volume)
    }

    fun resume() {
        if (playing) return
        playing = true
        ambience.play()
    }

    fun pause() {
        if (!playing) return
        playing = false
        ambience.pause()
        sounds.values.forEach { it.stop() }
    }

    override fun dispose() {
        pause()
        ambience.dispose()
        sounds.values.forEach { it.dispose() }
    }
}
