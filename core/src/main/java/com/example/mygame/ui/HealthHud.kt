package com.example.mygame.ui

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.utils.Disposable
import com.badlogic.gdx.utils.viewport.ScreenViewport

class HealthHud(
    private val batch: SpriteBatch
) : Disposable {

    // Собственная камера интерфейса: она не следует за игроком.
    private val viewport = ScreenViewport()

    private val font = BitmapFont()
    private val pixelTexture: Texture

    init {
        val pixmap = Pixmap(1, 1, Pixmap.Format.RGBA8888)
        pixmap.setColor(Color.WHITE)
        pixmap.fill()

        pixelTexture = try {
            Texture(pixmap)
        } finally {
            pixmap.dispose()
        }

        resize(Gdx.graphics.width, Gdx.graphics.height)
    }

    fun resize(width: Int, height: Int) {
        viewport.update(width, height, true)
    }

    fun render(current: Int, maximum: Int) {
        viewport.apply()

        val margin = 20f
        val barWidth = minOf(
            240f,
            (viewport.worldWidth - margin * 2f).coerceAtLeast(1f)
        )
        val barHeight = 28f
        val border = 2f

        val x = viewport.worldWidth - margin - barWidth
        val y = viewport.worldHeight - margin - barHeight

        val fraction = (current.toFloat() / maximum)
            .coerceIn(0f, 1f)

        batch.projectionMatrix = viewport.camera.combined
        batch.begin()

        // Внешняя рамка.
        batch.setColor(0.08f, 0.08f, 0.1f, 1f)
        batch.draw(
            pixelTexture,
            x - border,
            y - border,
            barWidth + border * 2f,
            barHeight + border * 2f
        )

        // Пустая часть полоски.
        batch.setColor(0.25f, 0.1f, 0.1f, 1f)
        batch.draw(pixelTexture, x, y, barWidth, barHeight)

        // Заполненная часть меняет цвет при снижении здоровья.
        when {
            fraction > 0.5f ->
                batch.setColor(0.2f, 0.8f, 0.3f, 1f)

            fraction > 0.25f ->
                batch.setColor(1f, 0.65f, 0.15f, 1f)

            else ->
                batch.setColor(0.9f, 0.2f, 0.2f, 1f)
        }

        batch.draw(
            pixelTexture,
            x,
            y,
            barWidth * fraction,
            barHeight
        )

        batch.color = Color.WHITE
        font.draw(
            batch,
            "HP: $current / $maximum",
            x + 8f,
            y + 20f
        )

        batch.end()
    }

    override fun dispose() {
        font.dispose()
        pixelTexture.dispose()

        // batch принадлежит MainGame, здесь его не освобождаем.
    }
}
