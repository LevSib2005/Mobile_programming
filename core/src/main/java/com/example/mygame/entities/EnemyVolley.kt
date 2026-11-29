package com.example.mygame.entities

import com.badlogic.gdx.math.Circle
import com.badlogic.gdx.math.Intersector
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.math.Vector2
import com.example.mygame.world.TrainingArena

internal class EnemyVolley {
    private class Projectile {
        val previous = Vector2()
        val bounds = Circle()
        var velocityX = 0f
        var active = false
    }

    private val projectiles = Array(PROJECTILE_COUNT) { Projectile() }
    private val wallBounds = Rectangle()
    private var timeRemaining = 0f
    private var velocityY = 0f
    private var hitSpent = false

    fun launch(shot: EnemyAttackSpec.FanShot, x: Float, y: Float) {
        timeRemaining = shot.flightTime
        velocityY = shot.rise / shot.flightTime
        hitSpent = false
        for ((index, projectile) in projectiles.withIndex()) {
            projectile.previous.set(x, y)
            projectile.bounds.set(x, y, shot.radius)
            projectile.velocityX = (index - 1) * shot.halfSpread / shot.flightTime
            projectile.active = true
        }
    }

    fun update(delta: Float) {
        if (timeRemaining <= 0f) return
        timeRemaining -= delta
        if (timeRemaining <= 0f) {
            clear()
            return
        }

        for (projectile in projectiles) {
            if (!projectile.active) continue
            val circle = projectile.bounds
            projectile.previous.set(circle.x, circle.y)
            circle.x += projectile.velocityX * delta
            circle.y += velocityY * delta

            if (TrainingArena.walls.any { wall ->
                    wallBounds.set(wall.x, wall.y, wall.width, wall.height)
                    Intersector.overlaps(circle, wallBounds)
                }) {
                projectile.active = false
            }
        }
    }

    fun tryHit(target: Rectangle): Boolean {
        if (timeRemaining <= 0f || hitSpent) return false
        if (projectiles.none { it.active && Intersector.overlaps(it.bounds, target) }) return false
        hitSpent = true
        return true
    }

    fun copyCircle(index: Int, alpha: Float, out: Circle): Boolean {
        val projectile = projectiles[index]
        if (!projectile.active) return false
        val from = projectile.previous
        val to = projectile.bounds
        out.set(from.x + (to.x - from.x) * alpha, from.y + (to.y - from.y) * alpha, to.radius)
        return true
    }

    fun clear() {
        timeRemaining = 0f
        for (projectile in projectiles) projectile.active = false
    }

    companion object {
        const val PROJECTILE_COUNT = 3
    }
}
