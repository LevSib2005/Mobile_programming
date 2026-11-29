package com.example.mygame.input

/** Общее состояние для клавиатуры и будущих экранных кнопок. */
class ControlsState {
    var left = false
    var right = false
    var up = false
    var down = false
    var jumpHeld = false
    var attackPressed = false

    // Хранится до первого физического шага; потребляется в Player.update().
    var jumpPressed = false

    fun reset() {
        left = false
        right = false
        up = false
        down = false
        jumpHeld = false
        jumpPressed = false
        attackPressed = false
    }
}
