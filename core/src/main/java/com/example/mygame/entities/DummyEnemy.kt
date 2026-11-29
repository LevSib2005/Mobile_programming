package com.example.mygame.entities

import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.physics.box2d.Body
import com.badlogic.gdx.physics.box2d.BodyDef
import com.badlogic.gdx.physics.box2d.FixtureDef
import com.badlogic.gdx.physics.box2d.PolygonShape
import com.badlogic.gdx.physics.box2d.World
import com.example.mygame.combat.Health
import com.example.mygame.physics.CollisionBits

class DummyEnemy(
    world: World,
    private val spawnX: Float,
    private val spawnY: Float
) {
    val width = 1.2f
    val height = 1.5f

    val health = Health(maximum = 100)
    val body: Body

    private var flashRemaining = 0f

    private val receivedKnockbackSpeed = 9f
    val contactKnockbackSpeed = 10.5f

    val isFlashing: Boolean
        get() = flashRemaining > 0f

    init {
        val definition = BodyDef()
        definition.type = BodyDef.BodyType.DynamicBody
        definition.position.set(spawnX, spawnY)
        definition.fixedRotation = true

        body = world.createBody(definition)

        val shape = PolygonShape()
        shape.setAsBox(width / 2f, height / 2f)

        val fixture = FixtureDef()
        fixture.shape = shape
        fixture.density = 1f
        fixture.friction = 0f
        fixture.restitution = 0f

        fixture.filter.categoryBits = CollisionBits.ENEMY
        fixture.filter.maskBits = CollisionBits.TERRAIN

        body.createFixture(fixture)
        shape.dispose()
    }

    fun update(delta: Float) {
        if (health.isDead) return

        flashRemaining =
            (flashRemaining - delta).coerceAtLeast(0f)

        // Постепенно гасим горизонтальное отбрасывание.
        val vx = body.linearVelocity.x
        val maxChange = 30f * delta
        val newVx = vx + (-vx).coerceIn(-maxChange, maxChange)

        body.setLinearVelocity(newVx, body.linearVelocity.y)
    }

    fun takeHit(
        damage: Int,
        directionX: Float,
        directionY: Float
    ) {
        if (health.isDead) return

        health.takeDamage(damage)

        if (health.isDead) {
            body.isActive = false
            return
        }

        flashRemaining = 0.08f

        if (directionY > 0f) return

        val velocityY = if (directionY < 0f) -4f else 1.5f

        body.setLinearVelocity(directionX * receivedKnockbackSpeed, velocityY)
    }

    fun writeBounds(out: Rectangle): Rectangle {
        val position = body.position

        return out.set(
            position.x - width / 2f,
            position.y - height / 2f,
            width,
            height
        )
    }

    fun reset() {
        health.restore()
        flashRemaining = 0f

        body.isActive = true
        body.setTransform(spawnX, spawnY, 0f)
        body.setLinearVelocity(0f, 0f)
    }
}
