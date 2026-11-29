package com.example.mygame.screens

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.ScreenAdapter
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.Stage
import com.badlogic.gdx.scenes.scene2d.ui.Skin
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.ui.TextButton
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.badlogic.gdx.utils.viewport.ScreenViewport
import com.example.mygame.MainGame

class MenuScreen(private val game: MainGame) : ScreenAdapter() {
    private lateinit var stage: Stage
    private lateinit var skin: Skin
    private lateinit var bgTexture: Texture
    private var initialized = false
    private var disposed = false

    override fun show() {
        check(!disposed) { "Cannot show a disposed MenuScreen" }
        if (!initialized) {
            createInterface()
            initialized = true
        }
        Gdx.input.inputProcessor = stage
    }

    private fun createInterface() {
        stage = Stage(ScreenViewport())
        skin = Skin()

        val fontGenerator = FreeTypeFontGenerator(
            Gdx.files.internal("fonts/ofont.ru_Roboto.ttf")
        )
        val fontParameter = FreeTypeFontGenerator.FreeTypeFontParameter()
        fontParameter.size = 48
        fontParameter.color = Color.WHITE
        val font = try {
            fontGenerator.generateFont(fontParameter)
        } finally {
            fontGenerator.dispose()
        }
        // Skin владеет добавленным шрифтом и освободит его при dispose().
        skin.add("default-font", font)

        val pixmap = Pixmap(1, 1, Pixmap.Format.RGBA8888)
        pixmap.setColor(Color.DARK_GRAY)
        pixmap.fill()
        bgTexture = Texture(pixmap)
        pixmap.dispose()

        val buttonStyle = TextButton.TextButtonStyle()
        buttonStyle.font = font
        buttonStyle.up = TextureRegionDrawable(bgTexture)
        buttonStyle.down = TextureRegionDrawable(bgTexture).tint(Color.LIGHT_GRAY)
        skin.add("default", buttonStyle)

        val table = Table()
        table.setFillParent(true)
        stage.addActor(table)

        val startButton = TextButton("Start", skin)
        startButton.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                game.showGame()
            }
        })
        table.add(startButton).width(300f).height(100f)
    }

    override fun render(delta: Float) {
        Gdx.gl.glClearColor(0.15f, 0.15f, 0.2f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)
        stage.act(delta)
        stage.draw()
    }

    override fun resize(width: Int, height: Int) {
        if (initialized) stage.viewport.update(width, height, true)
    }

    override fun hide() {
        if (::stage.isInitialized && Gdx.input.inputProcessor === stage) {
            Gdx.input.inputProcessor = null
        }
    }

    override fun dispose() {
        if (disposed) return
        disposed = true
        hide()
        if (::stage.isInitialized) stage.dispose()
        if (::skin.isInitialized) skin.dispose()
        if (::bgTexture.isInitialized) bgTexture.dispose()
    }
}
