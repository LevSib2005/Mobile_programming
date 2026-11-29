package com.example.mygame.entities

enum class EnemyDifficulty(
    val maxHealth: Int,
    val attackDamage: Int,
    val patrolSpeed: Float,
    val chaseSpeed: Float
) {
    LOW(maxHealth = 60, attackDamage = 15, patrolSpeed = 2f, chaseSpeed = 4f),
    MEDIUM(maxHealth = 80, attackDamage = 25, patrolSpeed = 2.4f, chaseSpeed = 5f),
    HARD(maxHealth = 80, attackDamage = 25, patrolSpeed = 2.4f, chaseSpeed = 5f)
}

/** Расстояния заданы в единицах мира, время — в секундах. */
sealed class EnemyAttackSpec {
    abstract val windupTime: Float
    abstract val activeTime: Float

    data class Lunge(
        val startDistance: Float, // Расстояние между центрами, при котором начинается замах.
        val reach: Float,         // Длина хитбокса от переднего края тела.
        val aboveHead: Float,
        val travel: Float,
        val speed: Float,
        override val windupTime: Float,
        override val activeTime: Float
    ) : EnemyAttackSpec()

    data class Upward(
        val width: Float,
        val height: Float,        // Высота хитбокса от макушки врага.
        override val windupTime: Float,
        override val activeTime: Float,
        val fan: FanShot? = null
    ) : EnemyAttackSpec()

    data class FanShot(
        val radius: Float,
        val halfSpread: Float,
        val rise: Float,
        val flightTime: Float
    )
}

private val basicLunge = EnemyAttackSpec.Lunge(
    startDistance = 2.6f, reach = 1.4f, aboveHead = 0.35f,
    travel = 1.25f, speed = 8f, windupTime = 0.42f, activeTime = 0.18f
)
private val mediumLunge = basicLunge.copy(
    startDistance = 3.0f, reach = 1.8f, aboveHead = 0.50f, travel = 1.5f, speed = 9f
)
private val standardLunge = mediumLunge.copy(
    startDistance = 4.3f, reach = 2.1f, travel = 1.6f, windupTime = 0.72f, activeTime = 0.20f
)
private val longLunge = mediumLunge.copy(
    startDistance = 5.5f, travel = 6.5f, speed = 18f, windupTime = 0.55f, activeTime = 0.40f
)
private val upwardStrike = EnemyAttackSpec.Upward(
    width = 2.2f, height = 2.4f, windupTime = 0.38f, activeTime = 0.18f
)
private val standardUpwardStrike = upwardStrike.copy(width = 2.5f, height = 2.7f, windupTime = 0.66f)
private val fanShot = EnemyAttackSpec.FanShot(
    radius = 0.44f, halfSpread = 2.5f, rise = 5.0f, flightTime = 0.55f
)
private val upwardVolley = upwardStrike.copy(
    width = 3.2f,
    height = 3.3f,
    windupTime = 0.25f,
    activeTime = fanShot.flightTime,
    fan = fanShot
)
private val hardLunge = longLunge.copy(speed = 22f, windupTime = 0.45f, activeTime = 0.32f)
private val hardFanShot = fanShot.copy(flightTime = 0.45f)
private val hardVolley = upwardVolley.copy(
    windupTime = 0.30f,
    activeTime = hardFanShot.flightTime,
    fan = hardFanShot
)

enum class EnemyHitResistance {
    NONE, SIDES, ABOVE, ALL;

    fun resists(directionX: Float, directionY: Float): Boolean = when (this) {
        NONE -> false
        SIDES -> directionY == 0f && directionX != 0f
        ABOVE -> directionY < 0f // Удар игрока направлен вниз.
        ALL -> true
    }
}

enum class EnemyProfile(
    val difficulty: EnemyDifficulty,
    val lunge: EnemyAttackSpec.Lunge,
    val upward: EnemyAttackSpec.Upward? = null,
    val hitResistance: EnemyHitResistance = EnemyHitResistance.NONE
) {
    BASIC(EnemyDifficulty.LOW, basicLunge),
    STANDARD(EnemyDifficulty.MEDIUM, standardLunge, standardUpwardStrike, EnemyHitResistance.ALL),
    ANTI_AIR(EnemyDifficulty.MEDIUM, mediumLunge, upwardVolley, EnemyHitResistance.ABOVE),
    LONG_LUNGE(EnemyDifficulty.MEDIUM, longLunge, upwardStrike, EnemyHitResistance.SIDES),
    HARD(EnemyDifficulty.HARD, hardLunge, hardVolley, EnemyHitResistance.ALL)
}
