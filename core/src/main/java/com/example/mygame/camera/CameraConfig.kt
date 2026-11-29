package com.example.mygame.camera

data class CameraConfig(
    val verticalOffset: Float = 2.5f,
    val maxLookAhead: Float = 1f,
    val lookAheadSeconds: Float = 0.09f,
    val lookAheadSmoothTime: Float = 0.12f,
    val horizontalSmoothTime: Float = 0.06f,
    val verticalSmoothTime: Float = 0.08f,
    val fallingSmoothTime: Float = 0.05f,
    val verticalDeadZone: Float = 0.6f
) {
    init {
        require(maxLookAhead >= 0f && lookAheadSeconds >= 0f)
        require(lookAheadSmoothTime >= 0f && horizontalSmoothTime >= 0f)
        require(verticalSmoothTime >= 0f && fallingSmoothTime >= 0f)
        require(verticalDeadZone >= 0f)
    }
}
