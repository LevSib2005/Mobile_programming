package com.example.mygame.combat

import com.badlogic.gdx.math.Rectangle
import com.example.mygame.input.ControlsState
import kotlin.math.abs

class MeleeAttack(
    val damage: Int = 20,
    private val cooldown: Float = 0.41f,
    private val activeDuration: Float = 0.35f,
    private val horizontalReach: Float = 3.0f,
    private val horizontalSweepWidth: Float = 1.8f,
    private val verticalReach: Float = 2.2f,
    private val verticalSweepWidth: Float = 2.3f,
    private val overlap: Float = 0.3f,
    private val inputBuffer: Float = 0.10f
) {
    private var cooldownRemaining = 0f
    private var activeRemaining = 0f
    private var bufferRemaining = 0f

    private var facing = AttackDirection.RIGHT
    private var bufferedDirection = AttackDirection.RIGHT

    var direction = AttackDirection.RIGHT
        private set

    private val reach: Float
        get() = if (direction.dx != 0f) horizontalReach else verticalReach

    private val sweepWidth: Float
        get() = if (direction.dx != 0f) horizontalSweepWidth else verticalSweepWidth

    private val hitTargets = HashSet<Health>()

    val isActive: Boolean
        get() = activeRemaining > 0f

    val visualAlpha: Float
        get() = (activeRemaining / activeDuration)
            .coerceIn(0.15f, 0.8f)

    init {
        require(damage > 0)
        require(cooldown > 0f && activeDuration > 0f)
        require(horizontalReach > 0f && horizontalSweepWidth > 0f)
        require(verticalReach > 0f && verticalSweepWidth > 0f)
        require(overlap >= 0f && inputBuffer > 0f)
    }

    fun update(
        delta: Float,
        controls: ControlsState,
        grounded: Boolean
    ) {
        cooldownRemaining =
            (cooldownRemaining - delta).coerceAtLeast(0f)

        activeRemaining =
            (activeRemaining - delta).coerceAtLeast(0f)

        bufferRemaining =
            (bufferRemaining - delta).coerceAtLeast(0f)

        if (controls.left && !controls.right) {
            facing = AttackDirection.LEFT
        } else if (controls.right && !controls.left) {
            facing = AttackDirection.RIGHT
        }

        // Уже начатый удар вниз заканчивается при приземлении.
        if (isActive && direction == AttackDirection.DOWN && grounded) {
            activeRemaining = 0f
        }

        if (controls.attackPressed) {
            bufferedDirection = when {
                controls.up && !controls.down ->
                    AttackDirection.UP

                controls.down && !controls.up ->
                    AttackDirection.DOWN

                else -> facing
            }

            bufferRemaining = inputBuffer
            controls.attackPressed = false
        }

        if (
            bufferRemaining > 0f &&
            cooldownRemaining <= 0f &&
            !isActive
        ) {
            direction = if (
                bufferedDirection == AttackDirection.DOWN && grounded
            ) {
                facing
            } else {
                bufferedDirection
            }

            activeRemaining = activeDuration
            cooldownRemaining = cooldown
            bufferRemaining = 0f
            hitTargets.clear()
        }
    }

    fun cancel() {
        activeRemaining = 0f
        bufferRemaining = 0f
    }

    // Прямоугольник, в который вписывается изображение взмаха.
    fun writeBounds(
        playerX: Float,
        playerY: Float,
        playerWidth: Float,
        playerHeight: Float,
        out: Rectangle
    ): Rectangle {
        return when (direction) {
            AttackDirection.RIGHT -> out.set(
                playerX + playerWidth / 2f - overlap,
                playerY - sweepWidth / 2f,
                reach,
                sweepWidth
            )

            AttackDirection.LEFT -> out.set(
                playerX - playerWidth / 2f + overlap - reach,
                playerY - sweepWidth / 2f,
                reach,
                sweepWidth
            )

            AttackDirection.UP -> out.set(
                playerX - sweepWidth / 2f,
                playerY + playerHeight / 2f - overlap,
                sweepWidth,
                reach
            )

            AttackDirection.DOWN -> out.set(
                playerX - sweepWidth / 2f,
                playerY - playerHeight / 2f + overlap - reach,
                sweepWidth,
                reach
            )
        }
    }

    // Проверка настоящей округлой области, а не её прямоугольных границ.
    fun overlapsTarget(
        playerX: Float,
        playerY: Float,
        playerWidth: Float,
        playerHeight: Float,
        target: Rectangle
    ): Boolean {
        val dx = direction.dx
        val dy = direction.dy

        val bodyHalfSize = if (dx != 0f) {
            playerWidth / 2f
        } else {
            playerHeight / 2f
        }

        val originX = playerX + dx * (bodyHalfSize - overlap)
        val originY = playerY + dy * (bodyHalfSize - overlap)

        val relativeX = target.x + target.width / 2f - originX
        val relativeY = target.y + target.height / 2f - originY

        // Координаты цели вдоль удара и поперёк него.
        val along = relativeX * dx + relativeY * dy
        val across = relativeX * -dy + relativeY * dx

        val halfAlong =
            (abs(dx) * target.width + abs(dy) * target.height) / 2f

        val halfAcross =
            (abs(dy) * target.width + abs(dx) * target.height) / 2f

        val minAlong = along - halfAlong
        val maxAlong = along + halfAlong

        if (maxAlong < 0f || minAlong > reach) return false

        val nearestAlong = maxOf(0f, minAlong)
        val nearestAcross = maxOf(0f, abs(across) - halfAcross)

        val normalizedAlong = nearestAlong / reach
        val normalizedAcross = nearestAcross / (sweepWidth / 2f)

        return normalizedAlong * normalizedAlong +
            normalizedAcross * normalizedAcross <= 1f
    }

    fun registerHit(target: Health): Boolean {
        return isActive &&
            !target.isDead &&
            hitTargets.add(target)
    }
}
