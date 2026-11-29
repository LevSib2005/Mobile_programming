package com.example.mygame.ui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.utils.Disposable
import com.badlogic.gdx.utils.viewport.ScreenViewport
import com.example.mygame.entities.EnemyDifficulty
import com.example.mygame.entities.EnemyProfile

class RoundHud(
    private val batch: SpriteBatch,
    private val pixelTexture: Texture
) : Disposable {
    private val viewport = ScreenViewport()
    private val font = BitmapFont()
    private val textLayout = GlyphLayout()

    fun resize(width: Int, height: Int) {
        viewport.update(width, height, true)
    }

    fun render(
        seconds: Int,
        playerScore: Int,
        playerDeaths: Int,
        difficulty: EnemyDifficulty,
        enemyProfile: EnemyProfile?,
        roundFinished: Boolean,
        paused: Boolean = false
    ) {
        val width = viewport.worldWidth
        val height = viewport.worldHeight
        val scoreLine = "SCORE $playerScore   |   DEATHS $playerDeaths"
        val top = height - if (width >= 480f) 24f else 62f

        viewport.apply()
        batch.projectionMatrix = viewport.camera.combined
        batch.color = Color.WHITE
        batch.begin()

        val minutes = seconds / 60
        val secondsPart = (seconds % 60).toString().padStart(2, '0')
        font.draw(batch, "TIME $minutes:$secondsPart", 20f, top)
        font.draw(batch, scoreLine, 20f, top - 22f)
        font.draw(batch, "DIFFICULTY ${difficulty.name}", 20f, top - 44f)

        if (roundFinished || paused) {
            batch.setColor(0f, 0f, 0f, 0.55f)
            batch.draw(pixelTexture, 0f, 0f, width, height)
            batch.color = Color.WHITE

            drawCentered(if (roundFinished) "ROUND OVER" else "PAUSED", width, height / 2f + 30f)
            drawCentered(scoreLine, width, height / 2f + 5f)
            val hint = if (roundFinished) "Press Enter to restart" else "Press P to continue"
            drawCentered(hint, width, height / 2f - 22f)
        } else if (enemyProfile != null) {
            drawEnemyProfile(enemyProfile, width)
        }

        batch.end()
    }

    private fun drawEnemyProfile(profile: EnemyProfile, width: Float) {
        val label = when (profile) {
            EnemyProfile.BASIC -> "ENEMY: BASIC"
            EnemyProfile.STANDARD -> "ENEMY: STANDARD"
            EnemyProfile.ANTI_AIR -> "ENEMY: UPWARD VOLLEY"
            EnemyProfile.LONG_LUNGE -> "ENEMY: LONG LUNGE"
            EnemyProfile.HARD -> "ENEMY: HARD"
        }
        textLayout.setText(font, label)

        val padding = 8f
        val bottom = 16f
        val boxWidth = textLayout.width + 2f * padding
        val left = width - 20f - boxWidth

        batch.setColor(0f, 0f, 0f, 0.72f)
        batch.draw(pixelTexture, left, bottom, boxWidth, textLayout.height + 2f * padding)
        batch.color = Color.WHITE
        font.draw(batch, textLayout, left + padding, bottom + padding + textLayout.height)
    }

    private fun drawCentered(text: String, width: Float, y: Float) {
        textLayout.setText(font, text)
        font.draw(batch, textLayout, (width - textLayout.width) / 2f, y)
    }

    override fun dispose() {
        font.dispose()
    }
}
