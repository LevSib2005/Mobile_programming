package com.example.mygame.ui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.utils.Disposable
import com.example.mygame.combat.AttackDirection

class SlashRenderer : Disposable {

    private val texture: Texture
    private val region: TextureRegion

    init {
        val size = 256
        val pixmap = Pixmap(size, size, Pixmap.Format.RGBA8888)

        pixmap.setBlending(Pixmap.Blending.None)
        pixmap.setColor(1f, 1f, 1f, 0f)
        pixmap.fill()
        pixmap.setColor(Color.WHITE)

        // Правая половина эллипса с сужающейся к концам полосой.
        for (y in 0 until size) {
            val v = 1f - 2f * y / (size - 1f)

            for (x in 0 until size) {
                val u = x / (size - 1f)
                val radiusSquared = u * u + v * v
                val innerRadius = 1f - 0.3f * u

                if (
                    radiusSquared <= 1f &&
                    radiusSquared >= innerRadius * innerRadius
                ) {
                    pixmap.drawPixel(x, y)
                }
            }
        }

        texture = try {
            Texture(pixmap)
        } finally {
            pixmap.dispose()
        }

        texture.setFilter(
            Texture.TextureFilter.Linear,
            Texture.TextureFilter.Linear
        )

        region = TextureRegion(texture)
    }

    fun draw(
        batch: SpriteBatch,
        bounds: Rectangle,
        direction: AttackDirection,
        alpha: Float
    ) {
        val horizontal = direction.dx != 0f

        // Размеры до поворота текстуры.
        val width = if (horizontal) bounds.width else bounds.height
        val height = if (horizontal) bounds.height else bounds.width

        val centerX = bounds.x + bounds.width / 2f
        val centerY = bounds.y + bounds.height / 2f

        batch.setColor(1f, 1f, 1f, alpha)

        batch.draw(
            region,
            centerX - width / 2f,
            centerY - height / 2f,
            width / 2f,
            height / 2f,
            width,
            height,
            1f,
            1f,
            direction.angle
        )

        batch.color = Color.WHITE
    }

    override fun dispose() {
        texture.dispose()
    }
}
