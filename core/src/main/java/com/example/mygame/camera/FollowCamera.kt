package com.example.mygame.camera

import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.math.Vector2
import kotlin.math.exp

/** Следует за сглаженным изображением, не меняя физику игрока. */
class FollowCamera(
    private val camera: OrthographicCamera,
    private val config: CameraConfig = CameraConfig()
) {
    private var lookAhead = 0f

    fun reset(playerPosition: Vector2) {
        lookAhead = 0f
        camera.position.set(
            playerPosition.x,
            playerPosition.y + config.verticalOffset,
            0f
        )
        camera.update()
    }

    fun update(playerPosition: Vector2, playerVelocity: Vector2, delta: Float) {
        val dt = delta.coerceIn(0f, 0.25f)
        if (dt <= 0f) return

        val desiredLookAhead = (playerVelocity.x * config.lookAheadSeconds)
            .coerceIn(-config.maxLookAhead, config.maxLookAhead)
        lookAhead += (desiredLookAhead - lookAhead) *
            blend(config.lookAheadSmoothTime, dt)

        val targetX = playerPosition.x + lookAhead
        camera.position.x += (targetX - camera.position.x) *
            blend(config.horizontalSmoothTime, dt)

        // Маленький прыжок не должен заставлять весь экран ходить вверх-вниз.
        val desiredY = playerPosition.y + config.verticalOffset
        val targetY = when {
            desiredY > camera.position.y + config.verticalDeadZone ->
                desiredY - config.verticalDeadZone
            desiredY < camera.position.y - config.verticalDeadZone ->
                desiredY + config.verticalDeadZone
            else -> camera.position.y
        }
        val verticalTime = if (playerVelocity.y < 0f) {
            config.fallingSmoothTime
        } else {
            config.verticalSmoothTime
        }
        camera.position.y += (targetY - camera.position.y) * blend(verticalTime, dt)
        camera.update()
    }

    private fun blend(smoothTime: Float, delta: Float): Float {
        if (smoothTime <= 0f) return 1f
        // Доля оставшегося расстояния зависит от времени, а не числа кадров.
        return 1f - exp(-delta / smoothTime)
    }
}
