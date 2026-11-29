package com.example.mygame.ui

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator
import com.badlogic.gdx.math.Circle
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.utils.Disposable
import com.badlogic.gdx.utils.viewport.ScreenViewport
import com.example.mygame.entities.EnemyDifficulty
import com.example.mygame.entities.EnemyProfile
import com.example.mygame.input.MobileArenaControls
import com.example.mygame.world.RoundStatus
import kotlin.math.roundToInt

class MobileArenaHud(
    private val batch: SpriteBatch,
    private val pixel: Texture
) : Disposable {
    private val viewport = ScreenViewport()
    val controls = MobileArenaControls(viewport)

    private val layout = GlyphLayout()
    private val circle = createCircleTexture()
    private val outline = createCircleTexture(outlineOnly = true)
    private lateinit var font: BitmapFont
    private var fontPixels = 0

    private var left = 0f
    private var right = 0f
    private var top = 0f
    private var bottom = 0f
    private var previousWidth = 0
    private var previousHeight = 0
    private var insetLeft = -1
    private var insetRight = -1
    private var insetTop = -1
    private var insetBottom = -1

    fun resize(width: Int, height: Int) {
        val graphics = Gdx.graphics
        val cutoutLeft = graphics.safeInsetLeft
        val cutoutRight = graphics.safeInsetRight
        val cutoutTop = graphics.safeInsetTop
        val cutoutBottom = graphics.safeInsetBottom
        if (width <= 0 || height <= 0) return
        if (width == previousWidth && height == previousHeight &&
            cutoutLeft == insetLeft && cutoutRight == insetRight &&
            cutoutTop == insetTop && cutoutBottom == insetBottom
        ) return

        previousWidth = width
        previousHeight = height
        insetLeft = cutoutLeft
        insetRight = cutoutRight
        insetTop = cutoutTop
        insetBottom = cutoutBottom

        val safeWidth = (width - insetLeft - insetRight).coerceAtLeast(1)
        val safeHeight = (height - insetTop - insetBottom).coerceAtLeast(1)
        val pixelsPerUnit = minOf(graphics.density.coerceAtLeast(1f), safeWidth / 500f, safeHeight / 290f)
        val unitsPerPixel = 1f / pixelsPerUnit
        viewport.unitsPerPixel = unitsPerPixel
        viewport.update(width, height, true)

        left = insetLeft * unitsPerPixel + 20f
        right = viewport.worldWidth - insetRight * unitsPerPixel - 20f
        top = viewport.worldHeight - insetTop * unitsPerPixel - 16f
        bottom = insetBottom * unitsPerPixel + 24f
        val centerX = (left + right) / 2f
        val centerY = (bottom + top) / 2f

        controls.directionPad.set(left + 56f, bottom + 56f, 56f)
        controls.jumpButton.set(right - 37f, bottom + 37f, 37f)
        controls.hitButton.set(right - 123f, bottom + 66f, 35f)
        controls.pauseButton.set(centerX - 26f, top - 48f, 52f, 48f)
        controls.dialogButton.set(centerX - 129f, centerY - 55f, 156f, 50f)
        controls.exitButton.set(centerX + 39f, centerY - 55f, 90f, 50f)
        controls.reset()

        val newFontPixels = (FONT_SIZE * pixelsPerUnit).roundToInt().coerceAtLeast(12)
        if (newFontPixels != fontPixels) {
            if (::font.isInitialized) font.dispose()
            font = createFont(newFontPixels)
            fontPixels = newFontPixels
        }
    }

    fun render(
        status: RoundStatus,
        health: Int,
        maxHealth: Int,
        difficulty: EnemyDifficulty,
        enemy: EnemyProfile?,
        paused: Boolean
    ) {
        // Insets can arrive one frame after the surface is resized.
        resize(Gdx.graphics.width, Gdx.graphics.height)
        if (!::font.isInitialized) return
        viewport.apply()
        batch.projectionMatrix = viewport.camera.combined
        batch.begin()
        drawRound(status, difficulty)
        drawHealth(health, maxHealth, enemy)

        when {
            status.finished -> drawDialog("Раунд окончен", "Ещё раунд", status)
            paused -> drawDialog("Пауза", "Продолжить", status)
            else -> drawControls()
        }
        batch.color = Color.WHITE
        batch.end()
    }

    private fun drawRound(status: RoundStatus, difficulty: EnemyDifficulty) {
        fill(left, top - 93f, 176f, 93f, PANEL)
        val minutes = status.remainingSeconds / 60
        val seconds = (status.remainingSeconds % 60).toString().padStart(2, '0')
        label("$minutes:$seconds", left + 13f, top - 10f, 26f)
        label("Очки ${status.score}  ·  Смерти ${status.deaths}", left + 13f, top - 43f, 16f)
        val level = when (difficulty) {
            EnemyDifficulty.LOW -> "Низкая"
            EnemyDifficulty.MEDIUM -> "Средняя"
            EnemyDifficulty.HARD -> "Высокая"
        }
        label("Сложность  $level", left + 13f, top - 67f, 14f, MUTED)
    }

    private fun drawHealth(health: Int, maximum: Int, enemy: EnemyProfile?) {
        val x = right - 164f
        fill(x, top - 78f, 164f, 78f, PANEL)
        label("Здоровье  $health/$maximum", x + 12f, top - 12f, 15f)
        fill(x + 12f, top - 45f, 140f, 10f, EMPTY_HEALTH)
        val fraction = if (maximum > 0) (health.toFloat() / maximum).coerceIn(0f, 1f) else 0f
        val color = when {
            fraction > 0.5f -> HEALTHY
            fraction > 0.25f -> HURT
            else -> CRITICAL
        }
        fill(x + 12f, top - 45f, 140f * fraction, 10f, color)
        val variant = when (enemy) {
            EnemyProfile.BASIC -> "Базовый"
            EnemyProfile.STANDARD -> "Стандартный"
            EnemyProfile.ANTI_AIR -> "Залп вверх"
            EnemyProfile.LONG_LUNGE -> "Длинный выпад"
            EnemyProfile.HARD -> "Сложный"
            else -> null
        }
        if (variant != null) label(variant, x + 12f, top - 53f, 14f, MUTED)
    }

    private fun drawControls() {
        val pad = controls.directionPad
        plate(pad, controls.left || controls.right || controls.up || controls.down)
        arrow(pad.x - 35f, pad.y, 180f, controls.left)
        arrow(pad.x + 35f, pad.y, 0f, controls.right)
        arrow(pad.x, pad.y + 35f, 90f, controls.up)
        arrow(pad.x, pad.y - 35f, -90f, controls.down)
        drawCircle(pad.x, pad.y, 9f, INACTIVE_ICON)

        val jump = controls.jumpButton
        plate(jump, controls.jumpHeld)
        arrow(jump.x, jump.y + 8f, 90f, controls.jumpHeld)
        label("Прыжок", jump.x, jump.y - 5f, 15f, TEXT, centered = true)

        val hit = controls.hitButton
        plate(hit, controls.hitHeld)
        val cx = hit.x
        val cy = hit.y + 10f
        stroke(cx - 9f, cy - 9f, cx + 8f, cy + 8f, 3f, TEXT)
        stroke(cx - 8f, cy, cx, cy - 8f, 2.5f, TEXT)
        label("Удар", hit.x, hit.y - 4f, 15f, TEXT, centered = true)

        val pause = controls.pauseButton
        panel(pause)
        val x = pause.x + pause.width / 2f
        val y = pause.y + 13f
        fill(x - 8f, y, 5f, 22f, TEXT)
        fill(x + 3f, y, 5f, 22f, TEXT)
    }

    private fun drawDialog(title: String, button: String, status: RoundStatus) {
        fill(0f, 0f, viewport.worldWidth, viewport.worldHeight, DIM)
        val action = controls.dialogButton
        val exit = controls.exitButton
        val centerX = (action.x + exit.x + exit.width) / 2f
        fill(centerX - 145f, action.y - 20f, 290f, 156f, DIALOG)
        label(title, centerX, action.y + 118f, 25f, TEXT, centered = true)
        label("Очки ${status.score}  ·  Смерти ${status.deaths}", centerX, action.y + 82f, 17f, MUTED, centered = true)
        panel(action)
        label(button, action.x + action.width / 2f, action.y + 34f, 19f, TEXT, centered = true)
        panel(exit)
        label("Выйти", exit.x + exit.width / 2f, exit.y + 34f, 19f, TEXT, centered = true)
    }

    private fun plate(button: Circle, pressed: Boolean) {
        drawCircle(button.x, button.y, button.radius, if (pressed) ACTIVE_PLATE else PLATE)
        batch.color = if (pressed) ACTIVE_RING else RING
        val size = button.radius * 2f
        batch.draw(outline, button.x - button.radius, button.y - button.radius, size, size)
    }

    private fun drawCircle(x: Float, y: Float, radius: Float, color: Color) {
        batch.color = color
        batch.draw(circle, x - radius, y - radius, radius * 2f, radius * 2f)
    }

    private fun panel(bounds: Rectangle) {
        fill(bounds.x, bounds.y, bounds.width, bounds.height, RING)
        fill(bounds.x + 1f, bounds.y + 1f, bounds.width - 2f, bounds.height - 2f, BUTTON_FILL)
    }

    private fun arrow(x: Float, y: Float, angle: Float, pressed: Boolean) {
        val color = if (pressed) TEXT else MUTED
        val dx = MathUtils.cosDeg(angle)
        val dy = MathUtils.sinDeg(angle)
        val tipX = x + dx * 7f
        val tipY = y + dy * 7f
        val baseX = x - dx * 4f
        val baseY = y - dy * 4f
        stroke(baseX - dy * 7f, baseY + dx * 7f, tipX, tipY, 3f, color)
        stroke(baseX + dy * 7f, baseY - dx * 7f, tipX, tipY, 3f, color)
    }

    private fun stroke(x: Float, y: Float, toX: Float, toY: Float, width: Float, color: Color) {
        val dx = toX - x
        val dy = toY - y
        val length = kotlin.math.sqrt(dx * dx + dy * dy)
        batch.color = color
        batch.draw(pixel, x, y - width / 2f, 0f, width / 2f, length, width, 1f, 1f,
            MathUtils.atan2Deg(dy, dx), 0, 0, 1, 1, false, false)
    }

    private fun fill(x: Float, y: Float, width: Float, height: Float, color: Color) {
        batch.color = color
        batch.draw(pixel, x, y, width, height)
    }

    private fun label(value: String, x: Float, y: Float, size: Float, color: Color = TEXT, centered: Boolean = false) {
        font.data.setScale(size / fontPixels)
        font.color = color
        if (centered) {
            layout.setText(font, value)
            font.draw(batch, layout, x - layout.width / 2f, y)
        } else {
            font.draw(batch, value, x, y)
        }
    }

    private fun createCircleTexture(outlineOnly: Boolean = false): Texture {
        val map = Pixmap(128, 128, Pixmap.Format.RGBA8888)
        return try {
            map.setColor(Color.WHITE)
            map.fillCircle(64, 64, 62)
            if (outlineOnly) {
                map.setBlending(Pixmap.Blending.None)
                map.setColor(0f, 0f, 0f, 0f)
                map.fillCircle(64, 64, 58)
            }
            Texture(map).apply { setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear) }
        } finally {
            map.dispose()
        }
    }

    private fun createFont(size: Int): BitmapFont {
        val generator = FreeTypeFontGenerator(Gdx.files.internal("fonts/ofont.ru_Roboto.ttf"))
        return try {
            generator.generateFont(FreeTypeFontGenerator.FreeTypeFontParameter().apply {
                this.size = size
                characters = FreeTypeFontGenerator.DEFAULT_CHARS + ('А'..'я').joinToString("") + "Ёё·"
                minFilter = Texture.TextureFilter.Linear
                magFilter = Texture.TextureFilter.Linear
            })
        } finally {
            generator.dispose()
        }
    }

    override fun dispose() {
        circle.dispose()
        outline.dispose()
        if (::font.isInitialized) font.dispose()
    }

    private companion object {
        const val FONT_SIZE = 26f
        val TEXT = Color.valueOf("F4F5FA")
        val MUTED = Color.valueOf("C6D2EA")
        val PANEL = Color.valueOf("0D1420D9")
        val PLATE = Color.valueOf("11192596")
        val RING = Color.valueOf("B9CCE3A6")
        val ACTIVE_RING = Color.valueOf("E4F1FFFF")
        val ACTIVE_PLATE = Color.valueOf("344D6BE8")
        val BUTTON_FILL = Color.valueOf("192638F2")
        val INACTIVE_ICON = Color.valueOf("B9CCE366")
        val DIALOG = Color.valueOf("111A28F5")
        val DIM = Color.valueOf("060810B8")
        val EMPTY_HEALTH = Color.valueOf("401C28")
        val HEALTHY = Color.valueOf("65D8A5")
        val HURT = Color.valueOf("F4BF67")
        val CRITICAL = Color.valueOf("F27B7A")
    }
}
