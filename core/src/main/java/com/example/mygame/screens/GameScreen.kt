package com.example.mygame.screens

import com.badlogic.gdx.Application
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.ScreenAdapter
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Circle
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.physics.box2d.Box2DDebugRenderer
import com.badlogic.gdx.utils.viewport.ExtendViewport
import com.example.mygame.MainGame
import com.example.mygame.audio.ArenaAudio
import com.example.mygame.camera.FollowCamera
import com.example.mygame.entities.EnemyVolley
import com.example.mygame.input.ControlsState
import com.example.mygame.input.KeyboardControls
import com.example.mygame.input.MobileArenaControls
import com.example.mygame.ui.ArenaRenderer
import com.example.mygame.ui.EnemyRenderer
import com.example.mygame.ui.HealthHud
import com.example.mygame.ui.MobileArenaHud
import com.example.mygame.ui.PlayerRenderer
import com.example.mygame.ui.RoundHud
import com.example.mygame.ui.SlashRenderer
import com.example.mygame.utils.Constants
import com.example.mygame.world.GameWorld
import com.example.mygame.world.RoundStatus

/** Связывает ввод, симуляцию, камеру и отрисовку. */
class GameScreen(
    private val game: MainGame,
    private val roundDurationSeconds: Int = GameWorld.DEFAULT_ROUND_DURATION_SECONDS,
    private val onRoundChanged: ((RoundStatus) -> Unit)? = null
) : ScreenAdapter() {
    private val controls = ControlsState()
    private val keyboardControls = KeyboardControls()
    private lateinit var gameWorld: GameWorld
    private lateinit var camera: OrthographicCamera
    private lateinit var followCamera: FollowCamera
    private lateinit var viewport: ExtendViewport
    private lateinit var debugRenderer: Box2DDebugRenderer
    private lateinit var pixelTexture: Texture
    private lateinit var healthHud: HealthHud
    private lateinit var roundHud: RoundHud
    private var mobileHud: MobileArenaHud? = null
    private lateinit var slashRenderer: SlashRenderer
    private lateinit var playerRenderer: PlayerRenderer
    private lateinit var enemyRenderer: EnemyRenderer
    private lateinit var arenaRenderer: ArenaRenderer
    private lateinit var arenaAudio: ArenaAudio
    private lateinit var volleyRenderer: ShapeRenderer

    private val playerRenderPosition = Vector2()
    private val playerVelocity = Vector2()
    private val enemyRenderPosition = Vector2()
    private val attackRenderBounds = Rectangle()
    private val enemyAttackRenderBounds = Rectangle()
    private val volleyWindup = Rectangle()
    private val volleyProjectiles = Array(EnemyVolley.PROJECTILE_COUNT) { Circle() }
    private var lastPlayerSpawnId = 0

    private var initialized = false
    private var disposed = false
    private var debugPhysics = false
    private var diagnosticTime = 0f
    private var diagnosticSteps = 0
    private var lastRoundStatus: RoundStatus? = null
    private var paused = false
    private var exitRequested = false

    override fun show() {
        check(!disposed) { "Cannot show a disposed GameScreen" }
        if (!initialized) {
            createResources()
            initialized = true
        }
        Gdx.input.inputProcessor = mobileHud?.controls
        if (!paused) arenaAudio.resume()
    }

    private fun createResources() {
        arenaAudio = ArenaAudio()
        gameWorld = GameWorld(
            controls, roundDurationSeconds = roundDurationSeconds, onSound = arenaAudio::play
        )
        val android = Gdx.app.type == Application.ApplicationType.Android
        camera = OrthographicCamera()
        viewport = ExtendViewport(Constants.WORLD_WIDTH, Constants.WORLD_HEIGHT, camera)
        updateWorldViewport(Gdx.graphics.width, Gdx.graphics.height)
        followCamera = FollowCamera(camera)
        gameWorld.copyRenderPlayerPosition(playerRenderPosition)
        followCamera.reset(playerRenderPosition)
        lastPlayerSpawnId = gameWorld.playerSpawnId
        debugRenderer = Box2DDebugRenderer()

        val pixmap = Pixmap(1, 1, Pixmap.Format.RGBA8888)
        try {
            pixmap.setColor(Color.WHITE)
            pixmap.fill()
            pixelTexture = Texture(pixmap)
        } finally {
            pixmap.dispose()
        }

        if (android) {
            mobileHud = MobileArenaHud(game.batch, pixelTexture).apply {
                resize(Gdx.graphics.width, Gdx.graphics.height)
            }
        } else {
            healthHud = HealthHud(game.batch)
            roundHud = RoundHud(game.batch, pixelTexture)
            roundHud.resize(Gdx.graphics.width, Gdx.graphics.height)
        }
        slashRenderer = SlashRenderer()
        playerRenderer = PlayerRenderer()
        enemyRenderer = EnemyRenderer()
        arenaRenderer = ArenaRenderer()
        volleyRenderer = ShapeRenderer()
    }

    override fun render(delta: Float) {
        if (exitRequested) return
        if (Gdx.input.isKeyJustPressed(Input.Keys.F3)) {
            debugPhysics = !debugPhysics
        }

        val touch = mobileHud?.controls
        val action = touch?.takeAction()
        if (action == MobileArenaControls.Action.EXIT) {
            exitRequested = true
            Gdx.app.exit()
            return
        }
        if (gameWorld.roundFinished &&
            (Gdx.input.isKeyJustPressed(Input.Keys.ENTER) || action == MobileArenaControls.Action.RESTART)
        ) {
            gameWorld.restartRound()
        }

        if (!gameWorld.roundFinished &&
            (Gdx.input.isKeyJustPressed(Input.Keys.P) || action == MobileArenaControls.Action.TOGGLE_PAUSE)
        ) {
            paused = !paused
            controls.reset()
            if (paused) arenaAudio.pause() else arenaAudio.resume()
        }

        val playing = !paused && !gameWorld.roundFinished
        if (playing) {
            keyboardControls.update(controls)
            touch?.mergeInto(controls)
            diagnosticSteps += gameWorld.update(delta)
        }
        touch?.setMode(when {
            gameWorld.roundFinished -> MobileArenaControls.Mode.FINISHED
            paused -> MobileArenaControls.Mode.PAUSED
            else -> MobileArenaControls.Mode.PLAYING
        })
        onRoundChanged?.let { publish ->
            val status = gameWorld.roundStatus()
            if (status != lastRoundStatus) {
                lastRoundStatus = status
                publish(status)
            }
        }

        gameWorld.copyRenderPlayerPosition(playerRenderPosition)
        gameWorld.copyPlayerVelocity(playerVelocity)
        if (lastPlayerSpawnId != gameWorld.playerSpawnId) {
            lastPlayerSpawnId = gameWorld.playerSpawnId
            followCamera.reset(playerRenderPosition)
        } else if (gameWorld.playerAlive && !paused && !gameWorld.roundFinished) {
            followCamera.update(playerRenderPosition, playerVelocity, delta)
        }
        playerRenderer.update(
            delta = if (paused || gameWorld.roundFinished) 0f else delta,
            spawnId = gameWorld.playerSpawnId,
            alive = gameWorld.playerAlive,
            grounded = gameWorld.playerGrounded,
            facingRight = gameWorld.playerFacingRight,
            velocityX = playerVelocity.x,
            velocityY = playerVelocity.y,
            attack = gameWorld.activePlayerAttack,
            hurt = gameWorld.playerInHurtRecoil
        )
        viewport.apply()

        drawGame()
        if (debugPhysics) {
            gameWorld.renderDebug(debugRenderer, camera.combined)
        }

        val mobile = mobileHud
        if (mobile != null) {
            mobile.render(
                status = gameWorld.roundStatus(),
                health = gameWorld.playerHealth,
                maxHealth = gameWorld.playerMaxHealth,
                difficulty = gameWorld.difficulty,
                enemy = gameWorld.activeEnemyProfile,
                paused = paused
            )
        } else {
            healthHud.render(current = gameWorld.playerHealth, maximum = gameWorld.playerMaxHealth)
            roundHud.render(
                seconds = gameWorld.remainingSeconds,
                playerScore = gameWorld.playerScore,
                playerDeaths = gameWorld.playerDeaths,
                difficulty = gameWorld.difficulty,
                enemyProfile = gameWorld.activeEnemyProfile,
                roundFinished = gameWorld.roundFinished,
                paused = paused
            )
        }
        updateDiagnostics(delta)
    }

    private fun drawGame() {
        Gdx.gl.glClearColor(0.018f, 0.024f, 0.042f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)

        val batch = game.batch
        batch.projectionMatrix = camera.combined
        batch.begin()
        arenaRenderer.draw(batch, camera, pixelTexture)

        drawEnemyAttack(batch)
        drawEnemy(batch)
        drawPlayer(batch)

        if (gameWorld.copyAttackRenderBounds(attackRenderBounds)) {
            val direction = gameWorld.attackDirection
            val alpha = gameWorld.attackAlpha
            if (!playerRenderer.drawSlash(batch, attackRenderBounds, direction, alpha)) {
                slashRenderer.draw(batch = batch, bounds = attackRenderBounds, direction = direction, alpha = alpha)
            }
        }

        batch.color = Color.WHITE
        batch.end()
        drawEnemyVolley()
    }

    private fun drawEnemy(batch: SpriteBatch) {
        if (!gameWorld.enemyAlive && gameWorld.enemyDeathProgress == null) return

        gameWorld.copyRenderEnemyPosition(enemyRenderPosition)
        val width = gameWorld.enemyWidth
        val height = gameWorld.enemyHeight
        val left = enemyRenderPosition.x - width / 2f
        val bottom = enemyRenderPosition.y - height / 2f
        val alpha = blinkAlpha(gameWorld.enemySpawnProtectionRemaining)

        val drawn = enemyRenderer.draw(batch, gameWorld, enemyRenderPosition, alpha)
        if (!gameWorld.enemyAlive) return

        if (!drawn) {
            if (gameWorld.enemyFlashing) {
                batch.setColor(1f, 1f, 1f, alpha)
            } else {
                batch.setColor(0.85f, 0.25f, 0.35f, alpha)
            }
            batch.draw(pixelTexture, left, bottom, width, height)
        }

        val healthBarY = bottom + height + 0.18f
        val healthFraction = gameWorld.enemyHealth.toFloat() / gameWorld.enemyMaxHealth
        batch.setColor(0.15f, 0.1f, 0.1f, 1f)
        batch.draw(pixelTexture, left, healthBarY, width, 0.12f)
        batch.setColor(0.9f, 0.25f, 0.25f, 1f)
        batch.draw(pixelTexture, left, healthBarY, width * healthFraction, 0.12f)
    }

    private fun drawEnemyAttack(batch: SpriteBatch) {
        if (!gameWorld.copyEnemyAttackRenderBounds(enemyAttackRenderBounds)) return

        val bounds = enemyAttackRenderBounds
        val charge = gameWorld.standardEnemyWindupProgress
        if (gameWorld.enemyAttackActive) {
            batch.setColor(1f, 0.25f, 0.15f, 0.55f)
        } else if (charge != null) {
            batch.setColor(1f, 0.65f, 0.15f, 0.38f + 0.30f * charge)
        } else {
            batch.setColor(1f, 0.65f, 0.15f, 0.30f)
        }
        batch.draw(pixelTexture, bounds.x, bounds.y, bounds.width, bounds.height)

        if (charge != null) {
            val lineHeight = 0.10f
            val lineY = bounds.y + bounds.height - lineHeight
            batch.setColor(1f, 0.81f, 0.32f, 0.38f)
            batch.draw(pixelTexture, bounds.x, lineY, bounds.width, lineHeight)
            batch.setColor(1f, 0.9f, 0.45f, 1f)
            batch.draw(pixelTexture, bounds.x, lineY, bounds.width * charge, lineHeight)
        }
    }

    private fun drawEnemyVolley() {
        val windingUp = gameWorld.copyEnemyVolleyWindup(volleyWindup)
        var hasProjectile = false
        for (index in volleyProjectiles.indices) {
            val circle = volleyProjectiles[index]
            if (gameWorld.copyEnemyProjectile(index, circle)) {
                hasProjectile = true
            } else {
                circle.radius = 0f
            }
        }
        if (!windingUp && !hasProjectile) return

        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        volleyRenderer.projectionMatrix = camera.combined
        volleyRenderer.begin(ShapeRenderer.ShapeType.Filled)

        if (windingUp) {
            val top = volleyWindup.y + volleyWindup.height
            volleyRenderer.setColor(1f, 0.65f, 0.15f, 0.28f)
            volleyRenderer.triangle(
                volleyWindup.x + volleyWindup.width / 2f, volleyWindup.y,
                volleyWindup.x + volleyWindup.width, top,
                volleyWindup.x, top
            )
        }

        volleyRenderer.setColor(1f, 0.33f, 0.19f, 0.95f)
        for (circle in volleyProjectiles) {
            if (circle.radius > 0f) volleyRenderer.circle(circle.x, circle.y, circle.radius, 24)
        }

        volleyRenderer.end()
        Gdx.gl.glDisable(GL20.GL_BLEND)
    }

    private fun drawPlayer(batch: SpriteBatch) {
        val feetY = playerRenderPosition.y - gameWorld.playerHeight / 2f
        val alpha = blinkAlpha(gameWorld.playerInvulnerabilityRemaining)
        val drawn = playerRenderer.draw(
            batch, playerRenderPosition.x, feetY, gameWorld.playerHeight,
            if (gameWorld.playerAlive) alpha else 1f
        )
        batch.color = Color.WHITE
        if (drawn) return
        if (!gameWorld.playerAlive) return

        batch.setColor(0f, 1f, 0f, alpha)
        batch.draw(
            pixelTexture,
            playerRenderPosition.x - gameWorld.playerWidth / 2f,
            feetY,
            gameWorld.playerWidth,
            gameWorld.playerHeight
        )
        batch.color = Color.WHITE
    }

    private fun blinkAlpha(remaining: Float): Float {
        val phase = (remaining / 0.15f).toInt()
        return if (remaining > 0f && phase % 2 == 0) 0.45f else 1f
    }

    private fun updateDiagnostics(delta: Float) {
        diagnosticTime += delta
        if (diagnosticTime >= 1f) {
            if (Gdx.app.type == Application.ApplicationType.Desktop) {
                val stepsPerSecond = (diagnosticSteps / diagnosticTime).toInt()
                val title = "FPS: ${Gdx.graphics.framesPerSecond} | Physics: $stepsPerSecond steps/s"
                Gdx.graphics.setTitle(title + if (debugPhysics) " | DEBUG ON" else "")
            }
            diagnosticTime = 0f
            diagnosticSteps = 0
        }
    }

    private fun updateWorldViewport(width: Int, height: Int) {
        viewport.update(width, height, false)
        camera.zoom = if (Gdx.app.type == Application.ApplicationType.Android) {
            // На узком экране в кадре должно остаться место для обоих бойцов.
            (25.6f / viewport.worldWidth).coerceIn(1.04f, 1.20f)
        } else {
            1.20f
        }
        camera.update()
    }

    override fun resize(width: Int, height: Int) {
        if (!initialized) return
        updateWorldViewport(width, height)
        mobileHud?.resize(width, height)
        if (::healthHud.isInitialized) healthHud.resize(width, height)
        if (::roundHud.isInitialized) roundHud.resize(width, height)
    }

    override fun hide() {
        controls.reset()
        mobileHud?.let {
            it.controls.reset()
            if (Gdx.input.inputProcessor === it.controls) Gdx.input.inputProcessor = null
        }
        if (::arenaAudio.isInitialized) arenaAudio.pause()
    }

    override fun pause() {
        controls.reset()
        mobileHud?.controls?.reset()
        if (::arenaAudio.isInitialized) arenaAudio.pause()
    }

    override fun resume() {
        if (initialized && !disposed && !paused) arenaAudio.resume()
    }

    override fun dispose() {
        if (disposed) return
        disposed = true
        hide()
        if (::roundHud.isInitialized) roundHud.dispose()
        if (::healthHud.isInitialized) healthHud.dispose()
        mobileHud?.dispose()
        if (::slashRenderer.isInitialized) slashRenderer.dispose()
        if (::playerRenderer.isInitialized) playerRenderer.dispose()
        if (::enemyRenderer.isInitialized) enemyRenderer.dispose()
        if (::arenaRenderer.isInitialized) arenaRenderer.dispose()
        if (::arenaAudio.isInitialized) arenaAudio.dispose()
        if (::volleyRenderer.isInitialized) volleyRenderer.dispose()
        if (::gameWorld.isInitialized) gameWorld.dispose()
        if (::debugRenderer.isInitialized) debugRenderer.dispose()
        if (::pixelTexture.isInitialized) pixelTexture.dispose()
    }
}
