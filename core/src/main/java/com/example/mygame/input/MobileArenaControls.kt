package com.example.mygame.input

import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.math.Circle
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.viewport.ScreenViewport
import kotlin.math.abs

/** На каждый палец отдельно хранится кнопка, которую он нажал. */
class MobileArenaControls(private val viewport: ScreenViewport) : InputAdapter() {
    enum class Mode { PLAYING, PAUSED, FINISHED }
    enum class Action { TOGGLE_PAUSE, RESTART, EXIT }

    private enum class Button { DIRECTION, JUMP, HIT }

    val directionPad = Circle()
    val jumpButton = Circle()
    val hitButton = Circle()
    val pauseButton = Rectangle()
    val dialogButton = Rectangle()
    val exitButton = Rectangle()

    private val touch = Vector2()
    private val pointers = mutableMapOf<Int, Button>()
    private val padOffset = Vector2()
    private var padPointer: Int? = null
    private var jumpPressed = false
    private var hitPressed = false
    private var action: Action? = null
    private var currentMode = Mode.PLAYING

    val jumpHeld get() = Button.JUMP in pointers.values
    val hitHeld get() = Button.HIT in pointers.values

    private val directionThreshold: Float
        get() = maxOf(directionPad.radius * 0.22f, maxOf(abs(padOffset.x), abs(padOffset.y)) * 0.54f)

    val left get() = padOffset.x < -directionThreshold
    val right get() = padOffset.x > directionThreshold
    val up get() = padOffset.y > directionThreshold
    val down get() = padOffset.y < -directionThreshold

    fun setMode(next: Mode) {
        if (currentMode == next) return
        currentMode = next
        reset()
    }

    fun mergeInto(state: ControlsState) {
        state.left = state.left || left
        state.right = state.right || right
        state.up = state.up || up
        state.down = state.down || down
        state.jumpHeld = state.jumpHeld || jumpHeld
        state.jumpPressed = state.jumpPressed || jumpPressed
        state.attackPressed = state.attackPressed || hitPressed
        jumpPressed = false
        hitPressed = false
    }

    fun takeAction(): Action? {
        val next = action
        action = null
        return next
    }

    fun reset() {
        pointers.clear()
        padPointer = null
        padOffset.setZero()
        jumpPressed = false
        hitPressed = false
        action = null
    }

    override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        viewport.unproject(touch.set(screenX.toFloat(), screenY.toFloat()))
        when (currentMode) {
            Mode.PAUSED -> {
                when {
                    exitButton.contains(touch) -> action = Action.EXIT
                    dialogButton.contains(touch) -> action = Action.TOGGLE_PAUSE
                }
                return true
            }
            Mode.FINISHED -> {
                when {
                    exitButton.contains(touch) -> action = Action.EXIT
                    dialogButton.contains(touch) -> action = Action.RESTART
                }
                return true
            }
            Mode.PLAYING -> Unit
        }

        when {
            pauseButton.contains(touch) -> action = Action.TOGGLE_PAUSE
            directionPad.contains(touch) && padPointer == null -> {
                padPointer = pointer
                pointers[pointer] = Button.DIRECTION
                updateDirection()
            }
            jumpButton.contains(touch) -> {
                if (!jumpHeld) jumpPressed = true
                pointers[pointer] = Button.JUMP
            }
            hitButton.contains(touch) -> {
                if (!hitHeld) hitPressed = true
                pointers[pointer] = Button.HIT
            }
            else -> return false
        }
        return true
    }

    override fun touchDragged(screenX: Int, screenY: Int, pointer: Int): Boolean {
        if (pointer == padPointer) {
            viewport.unproject(touch.set(screenX.toFloat(), screenY.toFloat()))
            updateDirection()
        }
        return pointer in pointers
    }

    override fun touchUp(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean = release(pointer)

    override fun touchCancelled(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean = release(pointer)

    private fun updateDirection() {
        padOffset.set(touch.x - directionPad.x, touch.y - directionPad.y).limit(directionPad.radius)
    }

    private fun release(pointer: Int): Boolean {
        if (pointer == padPointer) {
            padPointer = null
            padOffset.setZero()
        }
        return pointers.remove(pointer) != null
    }
}
