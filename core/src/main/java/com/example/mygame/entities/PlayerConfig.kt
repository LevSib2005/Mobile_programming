package com.example.mygame.entities

/** Наши настройки в метрах и секундах, а не извлечённые числа Hollow Knight. */
data class PlayerConfig(
    val runSpeed: Float = 12f,
    val jumpHeight: Float = 5.6f,
    val timeToApex: Float = 0.42f,
    val fallGravityMultiplier: Float = 1.5f,
    val releasedGravityMultiplier: Float = 1.25f,
    val jumpCutSpeedFraction: Float = 0.55f,
    val maxFallSpeed: Float = 30f,
    val coyoteTime: Float = 0.10f,
    val jumpBufferTime: Float = 0.12f,

    // 0 = мгновенная реакция, как принцип управления в Hollow Knight.
    // Например, 0.04f добавит короткий разгон. Время задаётся в секундах.
    val groundAccelerationTime: Float = 0f,
    val airAccelerationTime: Float = 0f,
    val stopTime: Float = 0f,
    val turnTime: Float = 0f
) {
    init {
        require(runSpeed > 0f && jumpHeight > 0f && timeToApex > 0f)
        require(fallGravityMultiplier > 0f && releasedGravityMultiplier > 0f)
        require(jumpCutSpeedFraction > 0f && jumpCutSpeedFraction <= 1f)
        require(maxFallSpeed > 0f && coyoteTime >= 0f && jumpBufferTime > 0f)
        require(groundAccelerationTime >= 0f && airAccelerationTime >= 0f)
        require(stopTime >= 0f && turnTime >= 0f)
    }

    // Для непрерывного подъёма: g = 2H/T², v = 2H/T.
    val riseGravity: Float = 2f * jumpHeight / (timeToApex * timeToApex)
    val jumpVelocity: Float = 2f * jumpHeight / timeToApex
    val jumpCutVelocity: Float = jumpVelocity * jumpCutSpeedFraction
}
