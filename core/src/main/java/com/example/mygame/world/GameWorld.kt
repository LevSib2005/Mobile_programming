package com.example.mygame.world

import com.badlogic.gdx.math.Circle
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.physics.box2d.BodyDef
import com.badlogic.gdx.physics.box2d.Box2D
import com.badlogic.gdx.physics.box2d.Box2DDebugRenderer
import com.badlogic.gdx.physics.box2d.FixtureDef
import com.badlogic.gdx.physics.box2d.PolygonShape
import com.badlogic.gdx.physics.box2d.RayCastCallback
import com.badlogic.gdx.physics.box2d.World
import com.badlogic.gdx.utils.Disposable
import com.example.mygame.audio.ArenaSound
import com.example.mygame.combat.AttackDirection
import com.example.mygame.combat.MeleeAttack
import com.example.mygame.entities.EnemyDifficulty
import com.example.mygame.entities.EnemyProfile
import com.example.mygame.entities.GroundEnemy
import com.example.mygame.entities.Player
import com.example.mygame.entities.PlayerConfig
import com.example.mygame.input.ControlsState
import com.example.mygame.physics.CollisionBits

data class RoundStatus(
    val roundNumber: Int,
    val durationSeconds: Int,
    val remainingSeconds: Int,
    val score: Int,
    val deaths: Int
) {
    val finished: Boolean get() = remainingSeconds == 0
}

class GameWorld(
    private val controls: ControlsState,
    private val playerConfig: PlayerConfig = PlayerConfig(),
    private val roundDurationSeconds: Int = DEFAULT_ROUND_DURATION_SECONDS,
    private val onSound: (ArenaSound) -> Unit = {}
) : Disposable {
    init {
        require(roundDurationSeconds in 1..Int.MAX_VALUE / STEPS_PER_SECOND)
    }

    private val world: World
    private var player: Player
    private val enemy: GroundEnemy
    private var playerAttack = MeleeAttack()

    private var roundDifficulty = RoundDifficulty()
    private var nextEnemyProfile = EnemyProfile.BASIC
    val difficulty: EnemyDifficulty get() = enemy.profile.difficulty

    private var disposed = false
    private var accumulator = 0f
    private var renderAlpha = 0f
    private val roundStepCount = roundDurationSeconds * STEPS_PER_SECOND
    private var roundStepsRemaining = roundStepCount
    private var roundNumber = 1
    private var playerRespawnSteps = 0
    private var enemyRespawnSteps = 0
    private var playerSpawnProtectionSteps = 0
    private var enemySpawnProtectionSteps = 0

    var playerScore = 0
        private set
    var playerDeaths = 0
        private set
    var playerSpawnId = 0
        private set

    val roundFinished: Boolean get() = roundStepsRemaining == 0
    val remainingSeconds: Int
        get() = if (roundFinished) 0 else (roundStepsRemaining - 1) / STEPS_PER_SECOND + 1

    fun roundStatus() = RoundStatus(
        roundNumber, roundDurationSeconds, remainingSeconds, playerScore, playerDeaths
    )

    private val previousPlayerPos = Vector2()
    private val renderPlayerPos = Vector2()

    private val previousEnemyPos = Vector2()
    private val renderEnemyPos = Vector2()
    private val enemyBounds = Rectangle()

    private val rayFrom = Vector2()
    private val rayTo = Vector2()
    private var groundHit = false
    private val groundRayCallback: RayCastCallback
    private val playerContactBounds = Rectangle()

    val playerWidth: Float get() = player.width
    val playerHeight: Float get() = player.height
    val playerHealth: Int get() = player.health.current
    val playerMaxHealth: Int get() = player.health.maximum
    val playerAlive: Boolean get() = !player.health.isDead
    var playerGrounded = false
        private set
    var playerFacingRight = true
        private set
    val playerInHurtRecoil: Boolean get() = player.isInHurtRecoil
    val activePlayerAttack: AttackDirection?
        get() = if (playerAlive && !roundFinished && playerAttack.isActive) playerAttack.direction else null

    val enemyWidth: Float get() = enemy.width
    val enemyHeight: Float get() = enemy.height
    val enemyHealth: Int get() = enemy.health.current
    val enemyMaxHealth: Int get() = enemy.health.maximum
    val enemyAlive: Boolean get() = enemyRespawnSteps == 0 && !enemy.health.isDead
    val activeEnemyProfile: EnemyProfile? get() = if (enemyAlive) enemy.profile else null
    val enemyFlashing: Boolean get() = enemy.isFlashing
    val enemySpawnProtectionRemaining: Float get() = enemySpawnProtectionSteps * PHYSICS_STEP
    private val enemyCanAct: Boolean get() = enemyAlive && enemySpawnProtectionSteps == 0

    val attackAlpha: Float get() = playerAttack.visualAlpha

    val attackDirection: AttackDirection
        get() = playerAttack.direction

    init {
        Box2D.init()
        world = World(Vector2(0f, -20f), true)

        createArena()

        player = createPlayer()
        enemy = GroundEnemy(world, ENEMY_SPAWN_X, spawnY)

        previousPlayerPos.set(player.body.position)
        renderPlayerPos.set(player.body.position)

        previousEnemyPos.set(enemy.body.position)
        renderEnemyPos.set(enemy.body.position)

        groundRayCallback = RayCastCallback { fixture, _, normal, _ ->
            val isTerrain = (
                fixture.filterData.categoryBits.toInt() and
                    CollisionBits.TERRAIN.toInt()
                ) != 0

            if (!isTerrain || fixture.isSensor || normal.y < 0.5f) {
                -1f
            } else {
                groundHit = true
                0f
            }
        }
        playerGrounded = isGrounded()
    }

    fun update(delta: Float): Int {
        if (roundFinished) return 0

        var steps = 0
        accumulator += delta.coerceIn(0f, MAX_FRAME_TIME)

        while (accumulator >= PHYSICS_STEP && !roundFinished) {
            updateRespawns()
            previousPlayerPos.set(player.body.position)
            previousEnemyPos.set(enemy.body.position)

            if (playerAlive) {
                player.setGrounded(isGrounded())
                if (player.isInHurtRecoil) {
                    controls.attackPressed = false
                } else if (controls.left != controls.right) {
                    playerFacingRight = controls.right
                }
                val previousVelocityY = player.body.linearVelocity.y
                player.update(PHYSICS_STEP)
                if (player.body.linearVelocity.y > maxOf(2f, previousVelocityY + 2f)) {
                    onSound(ArenaSound.PLAYER_JUMP)
                }
            }
            if (enemyCanAct) {
                val target = player.body.position
                val previousState = enemy.state
                enemy.update(
                    delta = PHYSICS_STEP,
                    playerX = target.x,
                    playerY = target.y,
                    playerAlive = playerAlive,
                    playerWidth = player.width,
                    playerHeight = player.height
                )
                if (previousState != enemy.state) {
                    when (enemy.state) {
                        GroundEnemy.State.WINDUP -> onSound(ArenaSound.ENEMY_WINDUP)
                        GroundEnemy.State.ATTACK -> {
                            roundDifficulty.recordEnemyAttack()
                            onSound(
                                if (enemy.attackVisual == GroundEnemy.AttackVisual.VOLLEY) {
                                    ArenaSound.ENEMY_VOLLEY
                                } else {
                                    ArenaSound.ENEMY_SWING
                                }
                            )
                        }
                        else -> Unit
                    }
                }
            }

            val fallingBeforeStep = playerAlive && player.body.linearVelocity.y < -0.8f
            world.step(PHYSICS_STEP, 6, 2)

            if (playerAlive) {
                val wasGrounded = playerGrounded
                playerGrounded = isGrounded()
                if (!wasGrounded && playerGrounded && fallingBeforeStep) {
                    onSound(ArenaSound.PLAYER_LAND)
                }
                val attackWasActive = playerAttack.isActive
                playerAttack.update(
                    delta = PHYSICS_STEP,
                    controls = controls,
                    grounded = playerGrounded
                )
                if (!attackWasActive && playerAttack.isActive) onSound(ArenaSound.PLAYER_SWING)

                val bouncedFromEnemy = checkAttackHit()
                if (!bouncedFromEnemy) checkEnemyDamage()
            }

            registerDeaths()
            playerSpawnProtectionSteps = (playerSpawnProtectionSteps - 1).coerceAtLeast(0)
            if (enemySpawnProtectionSteps > 0) {
                enemySpawnProtectionSteps--
                if (enemySpawnProtectionSteps == 0) enemy.body.isActive = true
            }
            roundStepsRemaining--
            accumulator -= PHYSICS_STEP
            steps++
        }

        renderAlpha = if (roundFinished) {
            controls.reset()
            playerAttack.cancel()
            accumulator = 0f
            1f
        } else {
            (accumulator / PHYSICS_STEP).coerceIn(0f, 1f)
        }

        renderPlayerPos
            .set(previousPlayerPos)
            .lerp(player.body.position, renderAlpha)

        renderEnemyPos
            .set(previousEnemyPos)
            .lerp(enemy.body.position, renderAlpha)

        return steps
    }

    private fun registerDeaths() {
        if (!enemyAlive && enemyRespawnSteps == 0) {
            playerScore += when (difficulty) {
                EnemyDifficulty.LOW -> 1
                EnemyDifficulty.MEDIUM -> 5
                EnemyDifficulty.HARD -> 10
            }
            nextEnemyProfile = roundDifficulty.winFight()
            enemyRespawnSteps = RESPAWN_DELAY_STEPS
        }

        if (!playerAlive && playerRespawnSteps == 0) {
            playerDeaths++
            playerRespawnSteps = RESPAWN_DELAY_STEPS
            player.body.isActive = false
            playerAttack.cancel()
            controls.reset()

            nextEnemyProfile = roundDifficulty.loseFight(enemy.profile)
            enemy.body.isActive = false
            enemySpawnProtectionSteps = 0
            enemyRespawnSteps = RESPAWN_DELAY_STEPS
        }
    }

    private fun updateRespawns() {
        if (playerRespawnSteps > 0) {
            playerRespawnSteps--
            if (playerRespawnSteps == 0) respawnPlayer()
        }

        if (enemyRespawnSteps > 0) {
            enemyRespawnSteps--
            if (enemyRespawnSteps == 0) respawnEnemy()
        }
    }

    fun restartRound() {
        if (!roundFinished) return

        resetDifficulty()
        playerScore = 0
        playerDeaths = 0
        roundStepsRemaining = roundStepCount
        roundNumber++
        accumulator = 0f
        respawnPlayer(withProtection = false)
        respawnEnemy(withProtection = false)
    }

    private fun resetDifficulty() {
        roundDifficulty = RoundDifficulty()
        nextEnemyProfile = EnemyProfile.BASIC
    }

    private val spawnY: Float get() = TrainingArena.FLOOR_Y + 0.8f

    private fun createPlayer(): Player =
        Player(world, PLAYER_SPAWN_X, spawnY, controls, playerConfig)

    private fun respawnPlayer(withProtection: Boolean = true) {
        world.destroyBody(player.body)
        player = createPlayer()
        playerAttack = MeleeAttack()
        playerGrounded = isGrounded()
        playerFacingRight = true
        if (withProtection) {
            // Сохраняем зажатое направление, но отбрасываем нажатия за время гибели.
            controls.jumpPressed = false
            controls.attackPressed = false
        } else {
            controls.reset()
        }

        playerRespawnSteps = 0
        playerSpawnProtectionSteps = if (withProtection) SPAWN_PROTECTION_STEPS else 0
        playerSpawnId++
        previousPlayerPos.set(player.body.position)
        renderPlayerPos.set(player.body.position)
    }

    private fun respawnEnemy(withProtection: Boolean = true) {
        enemy.reset(nextEnemyProfile)
        enemyRespawnSteps = 0
        enemySpawnProtectionSteps = if (withProtection) SPAWN_PROTECTION_STEPS else 0
        // Во время появления рисуем врага, но его тело стоит на месте.
        enemy.body.isActive = !withProtection
        previousEnemyPos.set(enemy.body.position)
        renderEnemyPos.set(enemy.body.position)
    }

    private fun checkAttackHit(): Boolean {
        if (!playerAttack.isActive || !enemyAlive || enemySpawnProtectionSteps > 0) {
            return false
        }

        val position = player.body.position
        enemy.writeBounds(enemyBounds)

        val overlaps = playerAttack.overlapsTarget(
            playerX = position.x,
            playerY = position.y,
            playerWidth = player.width,
            playerHeight = player.height,
            target = enemyBounds
        )

        if (!overlaps || !playerAttack.registerHit(enemy.health)) {
            return false
        }

        val direction = playerAttack.direction
        val enemyPosition = enemy.body.position
        val dx = position.x - enemyPosition.x
        val dy = position.y - enemyPosition.y
        val healthBefore = enemy.health.current

        enemy.takeHit(
            damage = playerAttack.damage,
            directionX = direction.dx,
            directionY = direction.dy
        )

        if (enemy.health.current < healthBefore) {
            roundDifficulty.recordHit(direction, dx, dy)
            onSound(if (enemy.health.isDead) ArenaSound.ENEMY_DEATH else ArenaSound.ENEMY_HIT)
        }

        when (direction) {
            AttackDirection.LEFT,
            AttackDirection.RIGHT ->
                player.applyAttackRecoil(direction.dx)

            AttackDirection.DOWN ->
                player.bounceFromAttack()

            AttackDirection.UP -> Unit
        }

        return direction == AttackDirection.DOWN
    }

    private fun checkEnemyDamage() {
        if (!enemyCanAct || player.health.isDead) return

        val position = player.body.position
        playerContactBounds.set(
            position.x - player.width / 2f,
            position.y - player.height / 2f,
            player.width,
            player.height
        )

        val enemyX = enemy.body.position.x

        if (enemy.tryLandAttack(playerContactBounds)) {
            damagePlayer(enemy.attackDamage, sourceX = enemyX)
            return
        }

        enemy.writeBounds(enemyBounds)
        if (playerContactBounds.overlaps(enemyBounds)) {
            damagePlayer(enemy.contactDamage, sourceX = enemyX)
        }
    }

    val enemyState: GroundEnemy.State get() = enemy.state
    val enemyAttackVisual: GroundEnemy.AttackVisual get() = enemy.attackVisual
    val enemyAnimationProgress: Float get() = enemy.animationProgress
    val enemyAttackFacesRight: Boolean? get() = enemy.attackFacesRight
    val enemyVelocityX: Float get() = enemy.body.linearVelocity.x

    val roundElapsedTime: Float
        get() = (roundStepCount - roundStepsRemaining) * PHYSICS_STEP

    val enemyDeathProgress: Float?
        get() = if (enemy.health.isDead) {
            (1f - enemyRespawnSteps.toFloat() / RESPAWN_DELAY_STEPS).coerceIn(0f, 1f)
        } else {
            null
        }

    val enemyAttackActive: Boolean
        get() = enemy.state == GroundEnemy.State.ATTACK

    val standardEnemyWindupProgress: Float?
        get() = if (enemy.profile == EnemyProfile.STANDARD && enemy.state == GroundEnemy.State.WINDUP) {
            enemy.windupProgress
        } else {
            null
        }

    fun copyEnemyAttackRenderBounds(out: Rectangle): Boolean {
        if (!enemyCanAct || roundFinished) return false

        val state = enemy.state
        if (state != GroundEnemy.State.WINDUP && state != GroundEnemy.State.ATTACK) {
            return false
        }

        return enemy.writeAttackBounds(renderEnemyPos.x, renderEnemyPos.y, out)
    }

    fun copyEnemyVolleyWindup(out: Rectangle): Boolean =
        enemyCanAct && !roundFinished && enemy.copyVolleyWindup(renderEnemyPos.x, renderEnemyPos.y, out)

    fun copyEnemyProjectile(index: Int, out: Circle): Boolean =
        enemyCanAct && !roundFinished && enemy.copyProjectile(index, renderAlpha, out)

    fun copyRenderPlayerPosition(out: Vector2): Vector2 =
        out.set(renderPlayerPos)

    fun copyPlayerVelocity(out: Vector2): Vector2 =
        out.set(player.body.linearVelocity)

    fun copyRenderEnemyPosition(out: Vector2): Vector2 =
        out.set(renderEnemyPos)

    fun copyAttackRenderBounds(out: Rectangle): Boolean {
        if (!playerAlive || !playerAttack.isActive || roundFinished) return false

        playerAttack.writeBounds(
            playerX = renderPlayerPos.x,
            playerY = renderPlayerPos.y,
            playerWidth = player.width,
            playerHeight = player.height,
            out = out
        )

        return true
    }

    private fun damagePlayer(
        amount: Int,
        sourceX: Float = enemy.body.position.x,
        knockbackSpeed: Float = enemy.contactKnockbackSpeed
    ) {
        if (playerSpawnProtectionSteps > 0) return

        val healthBefore = player.health.current
        if (player.tryTakeHit(amount, sourceX, knockbackSpeed)) {
            playerAttack.cancel()
            controls.attackPressed = false
        }
        if (player.health.current < healthBefore) {
            roundDifficulty.recordPlayerDamage()
            onSound(if (player.health.isDead) ArenaSound.PLAYER_DEATH else ArenaSound.PLAYER_HURT)
        }
    }

    val playerInvulnerabilityRemaining: Float
        get() = maxOf(player.hitInvulnerabilityRemaining, playerSpawnProtectionSteps * PHYSICS_STEP)

    fun renderDebug(renderer: Box2DDebugRenderer, projection: Matrix4) {
        renderer.render(world, projection)
    }

    private fun createArena() {
        val shape = PolygonShape()

        try {
            val fixture = FixtureDef()
            fixture.shape = shape
            fixture.filter.categoryBits = CollisionBits.TERRAIN

            for (wall in TrainingArena.walls) {
                val definition = BodyDef()
                definition.type = BodyDef.BodyType.StaticBody
                definition.position.set(
                    wall.x + wall.width / 2f,
                    wall.y + wall.height / 2f
                )

                shape.setAsBox(wall.width / 2f, wall.height / 2f)
                world.createBody(definition).createFixture(fixture)
            }
        } finally {
            shape.dispose()
        }
    }

    private fun isGrounded(): Boolean {
        if (player.body.linearVelocity.y > 0.1f) return false

        val position = player.body.position
        val feetY = position.y - player.height / 2f

        for (index in -1..1) {
            val x = position.x + index * player.width * 0.4f

            rayFrom.set(x, feetY + 0.04f)
            rayTo.set(x, feetY - 0.08f)

            groundHit = false
            world.rayCast(groundRayCallback, rayFrom, rayTo)

            if (groundHit) return true
        }

        return false
    }

    override fun dispose() {
        if (disposed) return
        disposed = true
        world.dispose()
    }

    companion object {
        const val DEFAULT_ROUND_DURATION_SECONDS = 60
        private const val STEPS_PER_SECOND = 60
        private const val PHYSICS_STEP = 1f / STEPS_PER_SECOND
        private const val MAX_FRAME_TIME = 0.25f
        private const val RESPAWN_DELAY_STEPS = 36
        private const val SPAWN_PROTECTION_STEPS = 60
        private const val PLAYER_SPAWN_X = -6f
        private const val ENEMY_SPAWN_X = 6f
    }
}
