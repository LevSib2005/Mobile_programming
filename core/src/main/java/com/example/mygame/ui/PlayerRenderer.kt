package com.example.mygame.ui

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.utils.Disposable
import com.badlogic.gdx.utils.GdxRuntimeException
import com.example.mygame.combat.AttackDirection
import kotlin.math.abs

/** Выбирает и рисует кадры игрока по состоянию симуляции. */
class PlayerRenderer : Disposable {
    private enum class Pose(
        val folder: String,
        val frameSeconds: Float,
        val frameCount: Int,
        val loop: Boolean = false,
        val prefix: String = "Knight_$folder",
        val firstFrame: Int = 0,
        val numberWidth: Int = 4
    ) {
        IDLE("idle_still", 0.09f, 9, loop = true, prefix = "Knight_idle_still_02"),
        RUN("run", 0.055f, 8, loop = true),
        JUMP("jump", 0.045f, 6, prefix = "Knight_jump_", firstFrame = 1, numberWidth = 2),
        FALL("fall", 0.06f, 6, prefix = "Knight_fall_", firstFrame = 1, numberWidth = 2),
        LAND("land", 0.035f, 3),
        SIDE("slash_left_longer", 0.028f, 5),
        UP("up_slash", 0.028f, 5),
        DOWN("down_slash_v2", 0.028f, 5, prefix = "Knight_down_slash_v02", numberWidth = 3),
        HURT("stun", 0.04f, 5),
        DEAD("death_anim", 0.04f, 14)
    }

    private class Frame(region: TextureRegion) {
        val left = region
        val right = TextureRegion(region).apply { flip(true, false) }

        fun region(facingRight: Boolean): TextureRegion = if (facingRight) right else left
    }

    private val textures = mutableListOf<Texture>()
    private val poses = Pose.values().associateWith { pose ->
        List(pose.frameCount) { offset ->
            val number = (pose.firstFrame + offset).toString().padStart(pose.numberWidth, '0')
            loadRegion("player/${pose.folder}/${pose.prefix}$number.png")?.let(::Frame)
        }.filterNotNull()
    }

    // У двух кадров каждой дуги общая рамка. Хвост взмаха остаётся на месте.
    private val sideEffect = loadEffect("slashes_effect", 1, 2, 46, 62, 157, 113)
    private val upEffect = loadEffect("up_slash_effect", 0, 1, 1, 0, 168, 188)
    private val downEffect = loadEffect("down_slash_effect", 1, 2, 0, 1, 180, 208)

    private var pose = Pose.IDLE
    private var poseTime = 0f
    private var wasGrounded = false
    private var faceRight = true
    private var lastSpawnId = -1

    fun update(
        delta: Float,
        spawnId: Int,
        alive: Boolean,
        grounded: Boolean,
        facingRight: Boolean,
        velocityX: Float,
        velocityY: Float,
        attack: AttackDirection?,
        hurt: Boolean
    ) {
        val respawned = lastSpawnId != spawnId
        lastSpawnId = spawnId
        val rising = velocityY > 0.1f
        val nextPose = when {
            !alive -> Pose.DEAD
            hurt -> Pose.HURT
            attack == AttackDirection.UP -> Pose.UP
            attack == AttackDirection.DOWN -> Pose.DOWN
            attack != null -> Pose.SIDE
            rising || !grounded -> if (rising) Pose.JUMP else Pose.FALL
            !respawned && (!wasGrounded || pose == Pose.LAND && poseTime < landDuration) -> Pose.LAND
            abs(velocityX) > 0.15f -> Pose.RUN
            else -> Pose.IDLE
        }
        poseTime = if (respawned || nextPose != pose) 0f else poseTime + delta.coerceIn(0f, 0.25f)
        pose = nextPose
        wasGrounded = grounded && !rising
        faceRight = when (attack) {
            AttackDirection.LEFT -> false
            AttackDirection.RIGHT -> true
            else -> facingRight
        }
    }

    private val landDuration: Float
        get() = Pose.LAND.frameSeconds * poses.getValue(Pose.LAND).size

    /** Возвращает false, если для живого игрока нужно нарисовать заглушку. */
    fun draw(batch: SpriteBatch, x: Float, feetY: Float, bodyHeight: Float, alpha: Float): Boolean {
        val frames = poses.getValue(pose)
        if (frames.isEmpty()) return pose == Pose.DEAD

        val elapsedFrames = (poseTime / pose.frameSeconds).toInt()
        val index = if (pose.loop) elapsedFrames % frames.size else elapsedFrames.coerceAtMost(frames.lastIndex)
        val frame = frames[index].region(faceRight)
        val scale = bodyHeight / STANDING_HEIGHT_PIXELS
        val width = frame.regionWidth * scale
        val height = frame.regionHeight * scale
        if (pose != Pose.DEAD || elapsedFrames < frames.size) {
            batch.setColor(1f, 1f, 1f, alpha)
            batch.draw(frame, x - width / 2f, feetY - FEET_INSET_PIXELS * scale, width, height)
        }
        return true
    }

    fun drawSlash(batch: SpriteBatch, bounds: Rectangle, direction: AttackDirection, alpha: Float): Boolean {
        val effect = when (direction) {
            AttackDirection.LEFT, AttackDirection.RIGHT -> sideEffect
            AttackDirection.UP -> upEffect
            AttackDirection.DOWN -> downEffect
        }
        if (effect.size != 2) return false

        val index = if (poseTime < 0.055f) 0 else 1
        batch.setColor(1f, 1f, 1f, alpha.coerceIn(0f, 1f))
        batch.draw(effect[index].region(faceRight), bounds.x, bounds.y, bounds.width, bounds.height)
        return true
    }

    private fun loadEffect(
        folder: String,
        first: Int,
        second: Int,
        x: Int,
        y: Int,
        width: Int,
        height: Int
    ): List<Frame> = listOf(first, second).mapNotNull { index ->
        val number = index.toString().padStart(4, '0')
        val path = "player/effects/$folder/Knight_${folder}$number.png"
        val source = loadRegion(path) ?: return@mapNotNull null
        if (x + width > source.regionWidth || y + height > source.regionHeight) {
            return@mapNotNull null
        }
        Frame(TextureRegion(source.texture, x, y, width, height))
    }

    private fun loadRegion(path: String): TextureRegion? {
        val file = Gdx.files.internal(path)
        if (!file.exists()) return null
        return try {
            val texture = Texture(file)
            textures += texture
            texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
            TextureRegion(texture)
        } catch (exception: GdxRuntimeException) {
            Gdx.app.error("PlayerRenderer", "Unable to load $path", exception)
            null
        }
    }

    override fun dispose() {
        textures.forEach { it.dispose() }
        textures.clear()
    }

    private companion object {
        const val STANDING_HEIGHT_PIXELS = 130f
        const val FEET_INSET_PIXELS = 3f
    }
}
