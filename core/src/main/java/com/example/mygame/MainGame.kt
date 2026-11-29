package com.example.mygame

import com.badlogic.gdx.Application
import com.badlogic.gdx.Game
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Screen
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.example.mygame.screens.GameScreen
import com.example.mygame.screens.MenuScreen
import com.example.mygame.world.GameWorld
import com.example.mygame.world.RoundStatus

/** Владеет общим SpriteBatch и освобождает сменяемые экраны. */
class MainGame @JvmOverloads constructor(
    private val roundDurationSeconds: Int = GameWorld.DEFAULT_ROUND_DURATION_SECONDS,
    private val onRoundChanged: ((RoundStatus) -> Unit)? = null,
    private val startInArena: Boolean = false
) : Game() {
    lateinit var batch: SpriteBatch
        private set

    private var transitionPending = false
    private var disposed = false

    override fun create() {
        batch = SpriteBatch()
        if (Gdx.app.type == Application.ApplicationType.Desktop) {
            Gdx.graphics.setVSync(true)
        }
        setScreen(if (startInArena) arenaScreen() else MenuScreen(this))
    }

    fun showGame() = requestScreen(::arenaScreen)

    fun showMenu() = requestScreen { MenuScreen(this) }

    private fun arenaScreen() = GameScreen(this, roundDurationSeconds, onRoundChanged)

    private fun requestScreen(factory: () -> Screen) {
        if (disposed || transitionPending) return
        transitionPending = true
        // Завершаем обработку текущего события Stage до освобождения экрана.
        Gdx.app.postRunnable {
            transitionPending = false
            if (!disposed) setScreen(factory())
        }
    }

    override fun setScreen(screen: Screen?) {
        val previous = getScreen()
        if (previous === screen) return
        super.setScreen(screen)
        previous?.dispose()
    }

    override fun dispose() {
        if (disposed) return
        disposed = true
        setScreen(null) // hide() и dispose() текущего экрана выполняются здесь.
        if (::batch.isInitialized) batch.dispose()
    }
}
