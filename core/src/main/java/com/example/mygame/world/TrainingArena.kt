package com.example.mygame.world

object TrainingArena {
    const val LEFT_X = -14f
    const val RIGHT_X = 14f
    const val FLOOR_Y = -6f
    const val CEILING_Y = 4f

    private const val THICKNESS = 0.3f
    private const val WIDTH = RIGHT_X - LEFT_X
    private const val HEIGHT = CEILING_Y - FLOOR_Y

    val centerX = (LEFT_X + RIGHT_X) / 2f
    val centerY = (FLOOR_Y + CEILING_Y) / 2f

    data class Wall(
        val x: Float,
        val y: Float,
        val width: Float,
        val height: Float
    )

    val walls = listOf(
        // Пол и потолок перекрывают ширину комнаты вместе со стенами.
        Wall(LEFT_X - THICKNESS, FLOOR_Y - THICKNESS, WIDTH + 2f * THICKNESS, THICKNESS),
        Wall(LEFT_X - THICKNESS, CEILING_Y, WIDTH + 2f * THICKNESS, THICKNESS),

        // Левая и правая стены.
        Wall(LEFT_X - THICKNESS, FLOOR_Y, THICKNESS, HEIGHT),
        Wall(RIGHT_X, FLOOR_Y, THICKNESS, HEIGHT)
    )
}
