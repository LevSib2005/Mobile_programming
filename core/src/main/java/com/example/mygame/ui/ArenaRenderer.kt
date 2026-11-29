package com.example.mygame.ui

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.utils.Disposable
import com.example.mygame.world.TrainingArena
import kotlin.math.roundToInt

/** Рисует оформление арены поверх её существующих границ. */
class ArenaRenderer : Disposable {
    private val background = loadTexture("arena/background.png")
    private val platform = loadTexture("arena/platform.png")

    // Срез охватывает камни на исходном PNG и ставит верх плит на линию пола.
    private val platformFace = TextureRegion(
        platform, 0, PLATFORM_TOP_PX, platform.width, PLATFORM_BOTTOM_PX - PLATFORM_TOP_PX
    )

    private val leftEdge = TrainingArena.LEFT_X
    private val rightEdge = TrainingArena.RIGHT_X
    private val floorY = TrainingArena.FLOOR_Y
    private val ceilingY = TrainingArena.walls
        .filter { it.y > floorY && it.width > it.height }
        .minOfOrNull { it.y }

    private val arenaWidth = rightEdge - leftEdge
    private val centerX = (leftEdge + rightEdge) / 2f
    private val floorSections = (arenaWidth / 11f).roundToInt().coerceAtLeast(1)
    private val sectionWidth = arenaWidth / floorSections
    private val sectionHeight = sectionWidth * platformFace.regionHeight / platformFace.regionWidth
    private val sideFadeWidth = minOf(4.5f, arenaWidth / 2f)

    private val ink = Color(0.018f, 0.024f, 0.042f, 1f)
    private val dark = ink.toFloatBits()
    private val clear = Color.toFloatBits(ink.r, ink.g, ink.b, 0f)
    private val vertices = FloatArray(Batch.V4 + 1)

    fun draw(batch: SpriteBatch, camera: OrthographicCamera, pixel: Texture) {
        val viewWidth = camera.viewportWidth * camera.zoom
        val viewHeight = camera.viewportHeight * camera.zoom
        val viewLeft = camera.position.x - viewWidth / 2f
        val viewBottom = camera.position.y - viewHeight / 2f

        drawBackground(batch, camera, viewWidth, viewHeight)
        drawFloor(batch, pixel, viewLeft, viewBottom, viewWidth)
        drawSideShadows(batch, pixel, viewLeft, viewBottom, viewWidth, viewHeight)
        drawCeilingShadow(batch, pixel, viewLeft, viewBottom, viewWidth, viewHeight)
        batch.color = Color.WHITE
    }

    private fun drawBackground(
        batch: SpriteBatch,
        camera: OrthographicCamera,
        viewWidth: Float,
        viewHeight: Float
    ) {
        val scale = 1.18f * maxOf(viewWidth / background.width, viewHeight / background.height)
        val width = background.width * scale
        val height = background.height * scale
        val spareX = (width - viewWidth) / 2f
        val spareY = (height - viewHeight) / 2f
        val driftX = ((camera.position.x - centerX) * 0.14f).coerceIn(-spareX, spareX)
        val driftY = ((camera.position.y - floorY - viewHeight / 3f) * 0.08f)
            .coerceIn(-spareY, spareY)

        batch.color = Color.WHITE
        batch.draw(
            background,
            camera.position.x - width / 2f - driftX,
            camera.position.y - height / 2f - driftY,
            width,
            height
        )
    }

    private fun drawFloor(
        batch: SpriteBatch, pixel: Texture,
        viewLeft: Float, viewBottom: Float, viewWidth: Float
    ) {
        fillInk(batch, pixel, viewLeft, viewBottom, viewWidth, floorY - viewBottom)
        batch.color = Color.WHITE
        for (section in 0 until floorSections) {
            batch.draw(
                platformFace, leftEdge + section * sectionWidth, floorY - sectionHeight,
                sectionWidth, sectionHeight
            )
        }
    }

    private fun drawSideShadows(
        batch: SpriteBatch, pixel: Texture,
        viewLeft: Float, viewBottom: Float, viewWidth: Float, viewHeight: Float
    ) {
        val viewRight = viewLeft + viewWidth
        if (viewLeft < leftEdge + sideFadeWidth) {
            fillInk(batch, pixel, viewLeft, viewBottom, leftEdge - viewLeft, viewHeight)
            drawFade(
                batch, pixel, leftEdge, viewBottom, sideFadeWidth, viewHeight,
                bottomLeft = dark, topLeft = dark, topRight = clear, bottomRight = clear
            )
        }
        if (viewRight > rightEdge - sideFadeWidth) {
            fillInk(batch, pixel, rightEdge, viewBottom, viewRight - rightEdge, viewHeight)
            drawFade(
                batch, pixel, rightEdge - sideFadeWidth, viewBottom, sideFadeWidth, viewHeight,
                bottomLeft = clear, topLeft = clear, topRight = dark, bottomRight = dark
            )
        }
    }

    private fun drawCeilingShadow(
        batch: SpriteBatch, pixel: Texture,
        viewLeft: Float, viewBottom: Float, viewWidth: Float, viewHeight: Float
    ) {
        val edge = ceilingY ?: return
        val viewTop = viewBottom + viewHeight
        if (viewTop <= edge - CEILING_FADE_HEIGHT) return

        fillInk(batch, pixel, viewLeft, edge, viewWidth, viewTop - edge)
        drawFade(
            batch, pixel, viewLeft, edge - CEILING_FADE_HEIGHT, viewWidth, CEILING_FADE_HEIGHT,
            bottomLeft = clear, topLeft = dark, topRight = dark, bottomRight = clear
        )
    }

    private fun fillInk(batch: SpriteBatch, pixel: Texture, x: Float, y: Float, w: Float, h: Float) {
        if (w <= 0f || h <= 0f) return
        batch.color = ink
        batch.draw(pixel, x, y, w, h)
    }

    private fun drawFade(
        batch: SpriteBatch, pixel: Texture,
        x: Float, y: Float, width: Float, height: Float,
        bottomLeft: Float, topLeft: Float, topRight: Float, bottomRight: Float
    ) {
        writeVertex(Batch.X1, x, y, bottomLeft)
        writeVertex(Batch.X2, x, y + height, topLeft)
        writeVertex(Batch.X3, x + width, y + height, topRight)
        writeVertex(Batch.X4, x + width, y, bottomRight)
        batch.draw(pixel, vertices, 0, vertices.size)
    }

    private fun writeVertex(offset: Int, x: Float, y: Float, color: Float) {
        vertices[offset] = x
        vertices[offset + 1] = y
        vertices[offset + 2] = color
        vertices[offset + 3] = 0.5f
        vertices[offset + 4] = 0.5f
    }

    override fun dispose() {
        background.dispose()
        platform.dispose()
    }

    private companion object {
        const val PLATFORM_TOP_PX = 267
        const val PLATFORM_BOTTOM_PX = 530
        const val CEILING_FADE_HEIGHT = 2.3f

        fun loadTexture(path: String): Texture = Texture(Gdx.files.internal(path)).apply {
            setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        }
    }
}
