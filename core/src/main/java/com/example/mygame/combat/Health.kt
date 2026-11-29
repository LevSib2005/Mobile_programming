package com.example.mygame.combat

class Health(val maximum: Int) {

    var current: Int = maximum
        private set

    val isDead: Boolean
        get() = current == 0

    init {
        require(maximum > 0) {
            "Максимальное здоровье должно быть больше нуля"
        }
    }

    fun takeDamage(amount: Int) {
        require(amount >= 0) {
            "Урон не может быть отрицательным"
        }

        current = (current - amount).coerceAtLeast(0)
    }

    fun restore() {
        current = maximum
    }
}
