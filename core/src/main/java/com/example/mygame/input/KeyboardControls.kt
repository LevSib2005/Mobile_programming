package com.example.mygame.input

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input

class KeyboardControls {

    fun update(state: ControlsState) {
        state.left = Gdx.input.isKeyPressed(Input.Keys.A) ||
            Gdx.input.isKeyPressed(Input.Keys.LEFT)

        state.right = Gdx.input.isKeyPressed(Input.Keys.D) ||
            Gdx.input.isKeyPressed(Input.Keys.RIGHT)

        state.up = Gdx.input.isKeyPressed(Input.Keys.W) ||
            Gdx.input.isKeyPressed(Input.Keys.UP)

        state.down = Gdx.input.isKeyPressed(Input.Keys.S) ||
            Gdx.input.isKeyPressed(Input.Keys.DOWN)

        state.jumpHeld = Gdx.input.isKeyPressed(Input.Keys.SPACE)

        if (Gdx.input.isKeyJustPressed(Input.Keys.SPACE)) {
            state.jumpPressed = true
        }

        if (Gdx.input.isKeyJustPressed(Input.Keys.X)) {
            state.attackPressed = true
        }
    }
}
