package com.example.mygame.entities

import com.badlogic.gdx.math.Circle
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.physics.box2d.Body
import com.badlogic.gdx.physics.box2d.BodyDef
import com.badlogic.gdx.physics.box2d.FixtureDef
import com.badlogic.gdx.physics.box2d.PolygonShape
import com.badlogic.gdx.physics.box2d.World
import com.example.mygame.combat.Health
import com.example.mygame.physics.CollisionBits
import com.example.mygame.world.TrainingArena
import kotlin.math.abs

class GroundEnemy(
    world: World,
    private val spawnX: Float,
    private val spawnY: Float
) {
    enum class State {
        PATROL, CHASE, WINDUP, ATTACK, RECOVERY, STAGGER
    }
    enum class AttackVisual {
        SWING, CHARGE, UPWARD_STRIKE, VOLLEY
    }


    val width = 1.2f
    val height = 1.5f
    var profile = EnemyProfile.BASIC
        private set
    var health = Health(maximum = profile.difficulty.maxHealth)
        private set
    val contactKnockbackSpeed = 10.5f
    val attackDamage: Int get() = profile.difficulty.attackDamage
    val contactDamage = 10

    val body: Body = world.createBody(BodyDef().apply {
        type = BodyDef.BodyType.DynamicBody
        position.set(spawnX, spawnY)
        fixedRotation = true
    })

    var state: State = State.PATROL
        private set

    val windupProgress: Float
        get() = if (state == State.WINDUP) {
            (1f - stateTime / currentAttack.windupTime).coerceIn(0f, 1f)
        } else {
            0f
        }

    val isFlashing: Boolean
        get() = flashTime > 0f

    private val minCenterX = TrainingArena.LEFT_X + width / 2f + WALL_CLEARANCE
    private val maxCenterX = TrainingArena.RIGHT_X - width / 2f - WALL_CLEARANCE
    private val patrolLeft = (spawnX - PATROL_HALF_RANGE).coerceIn(minCenterX, maxCenterX)
    private val patrolRight = (spawnX + PATROL_HALF_RANGE).coerceIn(minCenterX, maxCenterX)
    private val attackBounds = Rectangle()
    private val volley = EnemyVolley()

    private var stateTime = 0f
    private var stateDuration = 0f
    private var patrolDirection = -1f
    private var attackDirection = 1f
    private var lungeTargetX = spawnX
    private var currentAttack: EnemyAttackSpec = profile.lunge
    private var attackSpent = false
    private var isFollowUp = false
    private var flashTime = 0f

    val attackVisual: AttackVisual
        get() = when (val attack = currentAttack) {
            is EnemyAttackSpec.Lunge -> if (
                profile == EnemyProfile.LONG_LUNGE || profile.difficulty == EnemyDifficulty.HARD
            ) AttackVisual.CHARGE else AttackVisual.SWING

            is EnemyAttackSpec.Upward ->
                if (attack.fan == null) AttackVisual.UPWARD_STRIKE else AttackVisual.VOLLEY
        }

    val animationProgress: Float
        get() = if (stateDuration > 0f) {
            (1f - stateTime / stateDuration).coerceIn(0f, 1f)
        } else {
            0f
        }

    val attackFacesRight: Boolean?
        get() = if (currentAttack is EnemyAttackSpec.Lunge &&
            (state == State.WINDUP || state == State.ATTACK || state == State.RECOVERY)
        ) {
            attackDirection > 0f
        } else {
            null
        }

    init {
        val shape = PolygonShape()
        try {
            shape.setAsBox(width / 2f, height / 2f)
            val fixture = FixtureDef().apply {
                this.shape = shape
                density = 1f
                friction = 0f
                restitution = 0f
                filter.categoryBits = CollisionBits.ENEMY
                filter.maskBits = CollisionBits.TERRAIN
            }
            body.createFixture(fixture)
        } finally {
            shape.dispose()
        }
    }

    fun update(
        delta: Float, playerX: Float, playerY: Float,
        playerAlive: Boolean, playerWidth: Float, playerHeight: Float
    ) {
        if (health.isDead || delta <= 0f) return

        flashTime = (flashTime - delta).coerceAtLeast(0f)
        stateTime = (stateTime - delta).coerceAtLeast(0f)
        volley.update(delta)

        val velocity = body.linearVelocity
        if (!playerAlive && state != State.STAGGER) {
            isFollowUp = false
            enter(State.PATROL)
            body.setLinearVelocity(0f, velocity.y)
            return
        }

        val position = body.position
        val dx = playerX - position.x
        val dy = playerY - position.y
        val moveX = when (state) {
            State.PATROL, State.CHASE -> approachOrPatrol(
                position.x, dx, dy, playerWidth, playerHeight, delta
            )

            State.WINDUP -> {
                if (stateTime > 0f) {
                    0f
                } else {
                    enter(State.ATTACK, currentAttack.activeTime)
                    attackSpent = false
                    val fan = (currentAttack as? EnemyAttackSpec.Upward)?.fan
                    if (fan != null) {
                        volley.launch(fan, position.x, position.y + height / 2f + fan.radius)
                    }
                    lungeVelocity(position.x, delta)
                }
            }

            State.ATTACK -> {
                if (stateTime > 0f) {
                    lungeVelocity(position.x, delta)
                } else {
                    if (profile.difficulty == EnemyDifficulty.HARD && !isFollowUp &&
                        tryStartFollowUp(position.x, dx, dy, playerWidth, playerHeight)
                    ) {
                        isFollowUp = true
                    } else {
                        isFollowUp = false
                        val recoveryDuration = when {
                            profile.difficulty == EnemyDifficulty.HARD -> HARD_RECOVERY_DURATION
                            profile == EnemyProfile.STANDARD -> STANDARD_RECOVERY_DURATION
                            else -> RECOVERY_DURATION
                        }
                        enter(State.RECOVERY, recoveryDuration)
                    }
                    0f
                }
            }

            State.RECOVERY -> {
                if (stateTime == 0f) enter(State.PATROL)
                0f
            }

            State.STAGGER -> {
                val brake = 30f * delta
                val vx = velocity.x + (-velocity.x).coerceIn(-brake, brake)
                if (stateTime == 0f) enter(State.PATROL)
                vx
            }
        }

        body.setLinearVelocity(moveX, velocity.y)
    }

    private fun approachOrPatrol(
        positionX: Float, dx: Float, dy: Float,
        playerWidth: Float, playerHeight: Float, delta: Float
    ): Float {
        val distanceX = abs(dx)
        if (distanceX > DETECTION_DISTANCE) {
            enter(State.PATROL)
            return patrolVelocity(positionX, delta)
        }

        enter(State.CHASE)
        val up = profile.upward
        if (up != null && canAttackUpward(up, dx, dy, playerWidth, playerHeight)) {
            startWindup(up, positionX, dx)
            return 0f
        }

        val lunge = profile.lunge
        if (distanceX > lunge.startDistance) {
            val speed = profile.difficulty.chaseSpeed
            return (dx / delta).coerceIn(-speed, speed)
        }

        if (abs(dy) <= WINDUP_HEIGHT_DIFFERENCE) {
            startWindup(lunge, positionX, dx)
        }
        return 0f
    }

    private fun canAttackUpward(
        attack: EnemyAttackSpec.Upward,
        dx: Float, dy: Float, playerWidth: Float, playerHeight: Float
    ): Boolean {
        val playerFeetAboveHead = dy - (height + playerHeight) / 2f
        return dy > height / 2f && playerFeetAboveHead < attack.height &&
            abs(dx) < (attack.width + playerWidth) / 2f
    }

    private fun startWindup(attack: EnemyAttackSpec, positionX: Float, dx: Float) {
        if (attack is EnemyAttackSpec.Lunge) {
            if (abs(dx) > POSITION_EPSILON) {
                attackDirection = if (dx < 0f) -1f else 1f
            }
            lungeTargetX = (positionX + attackDirection * attack.travel).coerceIn(minCenterX, maxCenterX)
        }
        currentAttack = attack
        enter(State.WINDUP, attack.windupTime)
    }

    private fun tryStartFollowUp(
        positionX: Float, dx: Float, dy: Float, playerWidth: Float, playerHeight: Float
    ): Boolean {
        val followUp = when (currentAttack) {
            is EnemyAttackSpec.Lunge -> profile.upward?.takeIf {
                canAttackUpward(it, dx, dy, playerWidth, playerHeight)
            }
            is EnemyAttackSpec.Upward -> profile.lunge.takeIf {
                abs(dx) <= it.startDistance && abs(dy) <= WINDUP_HEIGHT_DIFFERENCE
            }
        } ?: return false

        startWindup(followUp, positionX, dx)
        return true
    }

    private fun patrolVelocity(positionX: Float, delta: Float): Float {
        if (positionX <= patrolLeft + POSITION_EPSILON) {
            patrolDirection = 1f
        } else if (positionX >= patrolRight - POSITION_EPSILON) {
            patrolDirection = -1f
        }

        val targetX = if (patrolDirection > 0f) patrolRight else patrolLeft
        val speed = profile.difficulty.patrolSpeed
        return ((targetX - positionX) / delta).coerceIn(-speed, speed)
    }

    private fun lungeVelocity(positionX: Float, delta: Float): Float {
        // Цель задана в начале замаха. Во время выпада игрока больше не отслеживаем.
        val lunge = currentAttack as? EnemyAttackSpec.Lunge ?: return 0f
        val remaining = (lungeTargetX - positionX) * attackDirection
        val speed = (remaining / delta).coerceIn(0f, lunge.speed)
        return attackDirection * speed
    }

    private fun enter(next: State, duration: Float = 0f) {
        state = next
        stateTime = duration
        stateDuration = duration
    }

    fun writeAttackBounds(centerX: Float, centerY: Float, out: Rectangle): Boolean {
        when (val attack = currentAttack) {
            is EnemyAttackSpec.Upward -> {
                if (attack.fan != null) return false
                val left = maxOf(TrainingArena.LEFT_X, centerX - attack.width / 2f)
                val right = minOf(TrainingArena.RIGHT_X, centerX + attack.width / 2f)
                out.set(left, centerY + height / 2f, right - left, attack.height)
            }
            is EnemyAttackSpec.Lunge -> writeLungeBounds(attack, centerX, centerY, out)
        }
        return true
    }

    fun copyVolleyWindup(centerX: Float, centerY: Float, out: Rectangle): Boolean {
        if (state != State.WINDUP) return false
        val fan = (currentAttack as? EnemyAttackSpec.Upward)?.fan ?: return false
        val startY = centerY + height / 2f + fan.radius
        out.set(centerX - fan.halfSpread, startY, 2f * fan.halfSpread, fan.rise)
        return true
    }

    fun copyProjectile(index: Int, alpha: Float, out: Circle): Boolean =
        volley.copyCircle(index, alpha, out)

    private fun writeLungeBounds(attack: EnemyAttackSpec.Lunge, centerX: Float, centerY: Float, out: Rectangle) {
        val frontX = centerX + attackDirection * width / 2f
        val feetY = centerY - height / 2f

        val spaceToWall = if (attackDirection > 0f) {
            TrainingArena.RIGHT_X - frontX
        } else {
            frontX - TrainingArena.LEFT_X
        }
        val reach = minOf(attack.reach, spaceToWall.coerceAtLeast(0f))
        val left = if (attackDirection > 0f) frontX else frontX - reach

        out.set(left, feetY, reach, height + attack.aboveHead)
    }

    fun tryLandAttack(target: Rectangle): Boolean {
        if (health.isDead) return false
        if (volley.tryHit(target)) return true
        if (state != State.ATTACK || attackSpent) return false

        val position = body.position
        if (!writeAttackBounds(position.x, position.y, attackBounds)) return false
        if (attackBounds.width <= 0f || !attackBounds.overlaps(target)) return false

        attackSpent = true
        return true
    }

    fun writeBounds(out: Rectangle) {
        val position = body.position
        out.set(position.x - width / 2f, position.y - height / 2f, width, height)
    }

    fun takeHit(damage: Int, directionX: Float, directionY: Float) {
        if (health.isDead) return

        health.takeDamage(damage)
        if (health.isDead) {
            volley.clear()
            body.isActive = false
            return
        }

        val isAttacking = state == State.WINDUP || state == State.ATTACK
        val canResistHit = profile != EnemyProfile.STANDARD || isAttacking
        if (canResistHit && profile.hitResistance.resists(directionX, directionY)) {
            flashTime = 0.12f
            return
        }

        flashTime = 0.08f
        // Попадание во время паузы не должно приближать следующий замах.
        val remainingPause = if (profile == EnemyProfile.STANDARD &&
            (state == State.RECOVERY || state == State.STAGGER)
        ) {
            stateTime
        } else {
            0f
        }
        enter(State.STAGGER, maxOf(HIT_STAGGER_DURATION, remainingPause))

        // Удар вверх сбивает атаку наземного врага без подбрасывания.
        if (directionY > 0f) return

        val velocityY = if (directionY < 0f) -4f else 1.5f
        body.setLinearVelocity(directionX * 9f, velocityY)
    }

    fun reset(profile: EnemyProfile = EnemyProfile.BASIC) {
        this.profile = profile
        currentAttack = profile.lunge
        health = Health(maximum = profile.difficulty.maxHealth)
        volley.clear()
        flashTime = 0f
        attackSpent = false
        isFollowUp = false
        patrolDirection = -1f
        attackDirection = 1f
        lungeTargetX = spawnX
        enter(State.PATROL)

        body.isActive = true
        body.setTransform(spawnX, spawnY, 0f)
        body.setLinearVelocity(0f, 0f)
    }

    private companion object {
        const val PATROL_HALF_RANGE = 2.5f
        const val DETECTION_DISTANCE = 8f
        const val WINDUP_HEIGHT_DIFFERENCE = 1.15f
        const val RECOVERY_DURATION = 0.45f
        const val STANDARD_RECOVERY_DURATION = 0.85f
        const val HARD_RECOVERY_DURATION = 1f
        const val HIT_STAGGER_DURATION = 0.30f
        const val WALL_CLEARANCE = 0.03f
        const val POSITION_EPSILON = 0.02f
    }
}
