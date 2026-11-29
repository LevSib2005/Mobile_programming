package com.example.mygame.entities

import com.badlogic.gdx.physics.box2d.Body
import com.badlogic.gdx.physics.box2d.BodyDef
import com.badlogic.gdx.physics.box2d.FixtureDef
import com.badlogic.gdx.physics.box2d.PolygonShape
import com.badlogic.gdx.physics.box2d.World
import com.example.mygame.input.ControlsState
import com.example.mygame.combat.Health
import com.example.mygame.physics.CollisionBits

class Player(
    world: World,
    x: Float,
    y: Float,
    private val controls: ControlsState,
    private val config: PlayerConfig = PlayerConfig()
) {
    val body: Body
    val width = 1f
    val height = 1.5f

    val health = Health(maximum = 100)

    private var grounded = false
    private var coyoteTimer = 0f
    private var jumpBufferTimer = 0f
    private var bufferedJumpReleased = false
    private var jumpActive = false
    private var jumpCutApplied = false
    private var attackRecoilRemaining = 0f
    private var attackRecoilVelocity = 0f

    var hitInvulnerabilityRemaining = 0f
        private set

    private var hurtRecoilRemaining = 0f
    private var hurtRecoilVelocityX = 0f

    val isInHurtRecoil: Boolean
        get() = hurtRecoilRemaining > 0f

    init {
        val definition = BodyDef()
        definition.type = BodyDef.BodyType.DynamicBody
        definition.position.set(x, y)
        definition.fixedRotation = true
        definition.gravityScale = 0f
        body = world.createBody(definition)

        val shape = PolygonShape()
        shape.setAsBox(width / 2f, height / 2f)
        val fixture = FixtureDef()
        fixture.shape = shape
        fixture.density = 1f
        fixture.friction = 0f
        fixture.restitution = 0f
        fixture.filter.categoryBits = CollisionBits.PLAYER
        fixture.filter.maskBits = CollisionBits.TERRAIN
        body.createFixture(fixture)
        shape.dispose()
    }

    fun update(delta: Float) {
        hitInvulnerabilityRemaining = (hitInvulnerabilityRemaining - delta)
            .coerceAtLeast(0f)

        if (isInHurtRecoil) {
            controls.jumpPressed = false
        }
        val currentVx = body.linearVelocity.x
        val direction = (if (controls.right) 1f else 0f) -
            (if (controls.left) 1f else 0f)
        val targetVx = direction * config.runSpeed
        val turning = currentVx * targetVx < 0f
        val responseTime = when {
            targetVx == 0f -> config.stopTime
            turning -> config.turnTime
            grounded -> config.groundAccelerationTime
            else -> config.airAccelerationTime
        }
        val vx = if (responseTime <= 0f) {
            targetVx
        } else {
            val speedRange = if (turning) config.runSpeed * 2f else config.runSpeed
            val maxChange = speedRange / responseTime * delta
            currentVx + (targetVx - currentVx).coerceIn(-maxChange, maxChange)
        }

        // Сначала старим таймеры, затем регистрируем новое нажатие целиком.
        jumpBufferTimer = (jumpBufferTimer - delta).coerceAtLeast(0f)
        if (controls.jumpPressed) {
            jumpBufferTimer = config.jumpBufferTime
            bufferedJumpReleased = !controls.jumpHeld
            controls.jumpPressed = false
        }
        if (jumpBufferTimer > 0f && !controls.jumpHeld) {
            bufferedJumpReleased = true
        }

        if (grounded) {
            coyoteTimer = config.coyoteTime
            jumpActive = false
        } else {
            coyoteTimer = (coyoteTimer - delta).coerceAtLeast(0f)
        }

        var vy = body.linearVelocity.y
        val canJump = grounded || coyoteTimer > 0f
        var jumpStarted = false
        val releaseBuffered = bufferedJumpReleased
        if (jumpBufferTimer > 0f && canJump) {
            // Полушаг компенсирует применение гравитации перед world.step().
            // Это приближает дискретную траекторию к заданным высоте и времени.
            vy = config.jumpVelocity + config.riseGravity * delta * 0.5f
            jumpBufferTimer = 0f
            bufferedJumpReleased = false
            coyoteTimer = 0f
            grounded = false
            jumpActive = true
            jumpCutApplied = false
            jumpStarted = true
        }

        val cutRequested = !controls.jumpHeld || (jumpStarted && releaseBuffered)
        if (jumpActive && vy > 0f && cutRequested && !jumpCutApplied) {
            vy = minOf(vy, config.jumpCutVelocity)
            jumpCutApplied = true
        }

        val gravityMultiplier = when {
            vy <= 0f -> config.fallGravityMultiplier
            jumpActive && jumpCutApplied -> config.releasedGravityMultiplier
            else -> 1f
        }
        vy = (vy - config.riseGravity * gravityMultiplier * delta)
            .coerceAtLeast(-config.maxFallSpeed)
        if (vy <= 0f) jumpActive = false

        val finalVx = when {
            isInHurtRecoil -> {
                hurtRecoilRemaining = (hurtRecoilRemaining - delta)
                    .coerceAtLeast(0f)
                hurtRecoilVelocityX
            }

            attackRecoilRemaining > 0f -> {
                attackRecoilRemaining = (attackRecoilRemaining - delta)
                    .coerceAtLeast(0f)
                attackRecoilVelocity
            }

            else -> vx
        }

        body.setLinearVelocity(finalVx, vy)
    }

    fun tryTakeHit(amount: Int, sourceX: Float, knockbackSpeed: Float): Boolean {
        if (amount <= 0 || health.isDead || hitInvulnerabilityRemaining > 0f) {
            return false
        }

        val playerX = body.position.x
        val awayFromSource = when {
            playerX < sourceX -> -1f
            playerX > sourceX -> 1f
            body.linearVelocity.x > 0f -> -1f
            else -> 1f
        }

        health.takeDamage(amount)
        hitInvulnerabilityRemaining = 1.30f
        hurtRecoilRemaining = 0.20f
        hurtRecoilVelocityX = awayFromSource * knockbackSpeed

        // Попадание прерывает обычный прыжок и отдачу от собственного удара.
        grounded = false
        coyoteTimer = 0f
        jumpBufferTimer = 0f
        bufferedJumpReleased = false
        jumpActive = false
        attackRecoilRemaining = 0f

        body.setLinearVelocity(hurtRecoilVelocityX, 5.5f)
        return true
    }

    fun bounceFromAttack(speed: Float = 18f) {
        grounded = false
        coyoteTimer = 0f
        jumpBufferTimer = 0f

        // Отскок не зависит от удержания Space.
        jumpActive = false
        jumpCutApplied = true

        attackRecoilRemaining = 0f

        body.setLinearVelocity(
            body.linearVelocity.x,
            speed
        )
    }
    fun applyAttackRecoil(attackDirection: Float) {
        attackRecoilRemaining = 0.06f
        attackRecoilVelocity = -attackDirection * 3f

        body.setLinearVelocity(
            attackRecoilVelocity,
            body.linearVelocity.y
        )
    }

    fun setGrounded(value: Boolean) {
        grounded = value
    }
}
