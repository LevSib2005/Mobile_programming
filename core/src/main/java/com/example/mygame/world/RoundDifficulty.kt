package com.example.mygame.world

import com.example.mygame.combat.AttackDirection
import com.example.mygame.entities.EnemyDifficulty
import com.example.mygame.entities.EnemyProfile
import kotlin.math.abs

/** Оценивает попытки на текущей сложности и попадания за последние три победы. */
class RoundDifficulty {
    private class Fight {
        var hits = 0
        var fromAbove = 0
        var fromRange = 0
        var playerHitsTaken = 0
        var enemyAttacked = false
        var previousHitWasSide = false
        var hadConsecutiveSideHits = false
    }

    private data class Attempt(val won: Boolean, val playerHitsTaken: Int)

    private val recentVictories = ArrayDeque<Fight>()
    private val recentAttempts = ArrayDeque<Attempt>()
    private var current = Fight()
    private var difficulty = EnemyDifficulty.LOW

    fun recordHit(direction: AttackDirection, dx: Float, dy: Float) {
        current.hits++
        val isSideHit = direction == AttackDirection.LEFT || direction == AttackDirection.RIGHT
        if (isSideHit) {
            if (abs(dx) > EnemyProfile.BASIC.lunge.startDistance) current.fromRange++
            if (current.previousHitWasSide) current.hadConsecutiveSideHits = true
        }
        if (direction == AttackDirection.DOWN && dy > 0f) current.fromAbove++
        current.previousHitWasSide = isSideHit
    }

    fun recordEnemyAttack() {
        current.enemyAttacked = true
    }

    fun recordPlayerDamage() {
        current.playerHitsTaken++
    }

    fun winFight(): EnemyProfile {
        recentVictories.addLast(current)
        if (recentVictories.size > WINDOW_SIZE) recentVictories.removeFirst()
        recordAttempt(won = true)

        if (recentAttempts.size == WINDOW_SIZE && recentAttempts.all { it.won }) {
            val hitsTaken = recentAttempts.sumOf { it.playerHitsTaken }
            when (difficulty) {
                EnemyDifficulty.LOW -> if (hitsTaken == 0) changeDifficulty(EnemyDifficulty.MEDIUM)
                EnemyDifficulty.MEDIUM -> if (hitsTaken <= 1) changeDifficulty(EnemyDifficulty.HARD)
                EnemyDifficulty.HARD -> Unit
            }
        }

        return profileForDifficulty()
    }

    fun loseFight(currentProfile: EnemyProfile): EnemyProfile {
        recordAttempt(won = false)
        if (recentAttempts.count { !it.won } < DEFEATS_TO_LOWER_DIFFICULTY) return currentProfile

        val lowerDifficulty = when (difficulty) {
            EnemyDifficulty.HARD -> EnemyDifficulty.MEDIUM
            EnemyDifficulty.MEDIUM -> EnemyDifficulty.LOW
            EnemyDifficulty.LOW -> return currentProfile
        }
        changeDifficulty(lowerDifficulty)
        return profileForDifficulty()
    }

    private fun recordAttempt(won: Boolean) {
        recentAttempts.addLast(Attempt(won, current.playerHitsTaken))
        if (recentAttempts.size > WINDOW_SIZE) recentAttempts.removeFirst()
        current = Fight()
    }

    private fun changeDifficulty(next: EnemyDifficulty) {
        difficulty = next
        recentAttempts.clear()
    }

    private fun profileForDifficulty(): EnemyProfile = when (difficulty) {
        EnemyDifficulty.LOW -> EnemyProfile.BASIC
        EnemyDifficulty.MEDIUM -> mediumProfile()
        EnemyDifficulty.HARD -> EnemyProfile.HARD
    }

    private fun mediumProfile(): EnemyProfile {
        val hits = recentVictories.sumOf { it.hits }
        val fightsWithSidePressure = recentVictories.count { fight ->
            fight.fromRange >= 2 || (fight.hadConsecutiveSideHits && !fight.enemyAttacked)
        }
        return when {
            hits > 0 && 3 * recentVictories.sumOf { it.fromAbove } >= 2 * hits -> EnemyProfile.ANTI_AIR
            fightsWithSidePressure >= 2 -> EnemyProfile.LONG_LUNGE
            else -> EnemyProfile.STANDARD
        }
    }

    private companion object {
        const val WINDOW_SIZE = 3
        const val DEFEATS_TO_LOWER_DIFFICULTY = 2
    }
}
