package com.example.mygame.combat

enum class AttackDirection(
    val dx: Float,
    val dy: Float,
    val angle: Float
) {
    RIGHT(1f, 0f, 0f),
    LEFT(-1f, 0f, 180f),
    UP(0f, 1f, 90f),
    DOWN(0f, -1f, 270f)
}
