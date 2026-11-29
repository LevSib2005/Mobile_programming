package com.example.mygame.ui

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.Disposable
import com.example.mygame.entities.GroundEnemy.AttackVisual
import com.example.mygame.entities.GroundEnemy.State
import com.example.mygame.world.GameWorld
import kotlin.math.abs

class EnemyRenderer : Disposable {
    private enum class Clip(
        val folder: String,
        val count: Int,
        val anchorX: Float,
        val anchorY: Float,
        val frameSeconds: Float = 0f
    ) {
        IDLE("idle", 6, 106f, 231f, 0.12f),
        WALK("walk", 8, 119f, 241f, 0.10f),
        RUN("run", 8, 154f, 224f, 0.075f),
        SWING("attack", 12, 238f, 291f),
        CHARGE_WINDUP("charge_windup", 8, 180f, 238f),
        CHARGE("charge", 6, 163f, 181f),
        CHARGE_END("charge_end", 5, 180f, 249f),
        UP_WINDUP("jump_windup", 4, 123f, 225f),
        UP_SWING("jump_attack", 2, 236f, 291f),
        STAGGER("startle", 4, 130f, 235f),
        DEATH_AIR("death_air", 2, 82f, 164f),
        DEATH_LAND("death_land", 3, 77f, 154f)
    }

    private class Frame(val left: TextureRegion) {
        val right = TextureRegion(left).apply { flip(true, false) }
    }

    private val textures = mutableListOf<Texture>()
    private val clips = Clip.values().associateWith { clip ->
        List(clip.count) { index ->
            val number = index.toString().padStart(3, '0')
            val file = Gdx.files.internal("heavy-sentry/${clip.folder}/$number.png")
            if (file.exists()) {
                val texture = Texture(file)
                textures += texture
                texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
                Frame(TextureRegion(texture))
            } else {
                null
            }
        }
    }

    private var facingRight = false
    private var previousClip: Clip? = null
    private var clipStartedAt = 0f

    fun draw(batch: SpriteBatch, world: GameWorld, position: Vector2, alpha: Float): Boolean {
        val death = world.enemyDeathProgress
        val spawnProtected = world.enemySpawnProtectionRemaining > 0f
        val state = world.enemyState
        val velocityX = world.enemyVelocityX
        val moving = abs(velocityX) > 0.05f
        val attackFacesRight = world.enemyAttackFacesRight

        if (death == null) {
            facingRight = when {
                spawnProtected -> false
                attackFacesRight != null -> attackFacesRight
                moving && (state == State.PATROL || state == State.CHASE) -> velocityX > 0f
                else -> facingRight
            }
        }

        val progress = world.enemyAnimationProgress
        val clip = when {
            death != null -> if (death < 0.4f) Clip.DEATH_AIR else Clip.DEATH_LAND
            spawnProtected -> Clip.IDLE
            else -> selectClip(state, world.enemyAttackVisual, moving, progress)
        }

        val now = world.roundElapsedTime
        if (clip != previousClip || now < clipStartedAt) {
            previousClip = clip
            clipStartedAt = now
        }

        val index = when {
            clip.frameSeconds > 0f -> ((now - clipStartedAt) / clip.frameSeconds).toInt() % clip.count
            clip == Clip.DEATH_AIR -> frameAt(checkNotNull(death) / 0.4f, clip.count)
            clip == Clip.DEATH_LAND -> frameAt((checkNotNull(death) - 0.4f) / 0.6f, clip.count)
            clip == Clip.SWING && state == State.WINDUP -> frameAt(progress, 8)
            clip == Clip.SWING && state == State.ATTACK -> 8 + frameAt(progress, 4)
            clip == Clip.SWING -> clip.count - 1
            clip == Clip.UP_SWING && state == State.RECOVERY -> clip.count - 1
            else -> frameAt(progress, clip.count)
        }

        val frame = clips.getValue(clip)[index] ?: return false
        val region = if (facingRight) frame.right else frame.left
        val scale = world.enemyHeight / BODY_HEIGHT_PIXELS
        val anchorX = if (facingRight) region.regionWidth - clip.anchorX else clip.anchorX
        val feetY = position.y - world.enemyHeight / 2f

        val tint = if (world.enemyFlashing && death == null) 0.52f else 1f
        batch.setColor(1f, tint, tint, alpha)
        batch.draw(
            region,
            position.x - anchorX * scale,
            feetY - (region.regionHeight - clip.anchorY) * scale,
            region.regionWidth * scale,
            region.regionHeight * scale
        )
        batch.color = Color.WHITE
        return true
    }

    private fun selectClip(state: State, attack: AttackVisual, moving: Boolean, progress: Float): Clip =
        when (state) {
            State.PATROL -> if (moving) Clip.WALK else Clip.IDLE
            State.CHASE -> if (moving) Clip.RUN else Clip.IDLE
            State.WINDUP -> when (attack) {
                AttackVisual.SWING -> Clip.SWING
                AttackVisual.CHARGE -> Clip.CHARGE_WINDUP
                AttackVisual.UPWARD_STRIKE -> Clip.UP_WINDUP
                AttackVisual.VOLLEY -> Clip.IDLE
            }
            State.ATTACK -> when (attack) {
                AttackVisual.SWING -> Clip.SWING
                AttackVisual.CHARGE -> Clip.CHARGE
                AttackVisual.UPWARD_STRIKE -> Clip.UP_SWING
                AttackVisual.VOLLEY -> Clip.IDLE
            }
            State.RECOVERY -> when {
                attack == AttackVisual.CHARGE -> Clip.CHARGE_END
                attack == AttackVisual.SWING && progress < 0.2f -> Clip.SWING
                attack == AttackVisual.UPWARD_STRIKE && progress < 0.2f -> Clip.UP_SWING
                else -> Clip.IDLE
            }
            State.STAGGER -> Clip.STAGGER
        }

    private fun frameAt(progress: Float, count: Int): Int =
        (progress * count).toInt().coerceIn(0, count - 1)

    override fun dispose() {
        textures.forEach { it.dispose() }
        textures.clear()
    }

    private companion object {
        const val BODY_HEIGHT_PIXELS = 205f
    }
}
