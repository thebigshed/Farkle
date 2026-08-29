package com.example.farkle

import kotlin.random.Random

data class Player(
    val name: String,
    var totalScore: Int = 0
)

data class Die(
    val value: Int,
    val isSelected: Boolean = false,
    val isSaved: Boolean = false,
    val isLegal: Boolean = false
)

object FarkleRules {
    fun calculateScore(dice: List<Int>): Int {
        if (dice.isEmpty()) return 0
        val counts = dice.groupingBy { it }.eachCount()
        
        // Special 6-dice scores
        if (dice.size == 6) {
            // 1-6 Straight
            if (counts.size == 6) return 1500
            // Three pairs
            if (counts.size == 3 && counts.values.all { it == 2 }) return 1500
        }

        // Short straights (5 dice)
        if (dice.size == 5) {
            val sorted = dice.distinct().sorted()
            if (sorted.size == 5) {
                if (sorted == listOf(1, 2, 3, 4, 5) || sorted == listOf(2, 3, 4, 5, 6)) {
                    return 500
                }
            }
        }

        var score = 0
        val remainingDice = dice.toMutableList()

        // Three of a kind or more
        for (i in 1..6) {
            val count = counts[i] ?: 0
            if (count >= 3) {
                var tripletScore = if (i == 1) 1000 else i * 100
                // Each additional die doubles the score
                if (count > 3) {
                    repeat(count - 3) {
                        tripletScore *= 2
                    }
                }
                score += tripletScore
                repeat(count) { remainingDice.remove(i) }
            }
        }

        // Ones and Fives (remaining)
        for (die in remainingDice) {
            if (die == 1) score += 100
            else if (die == 5) score += 50
        }

        return score
    }

    fun isValidSelection(selectedDice: List<Int>): Boolean {
        if (selectedDice.isEmpty()) return false
        val score = calculateScore(selectedDice)
        if (score == 0) return false
        
        // In Farkle, every die you set aside must contribute to the score
        // We check if removing any die from the selection reduces the score correctly
        // Or more simply: is the count of scoring dice equal to the total selected?
        return getScoringCount(selectedDice) == selectedDice.size
    }

    fun getScoringCount(dice: List<Int>): Int {
        if (dice.isEmpty()) return 0
        val counts = dice.groupingBy { it }.eachCount()

        // Straights and 3 pairs use all 6
        if (dice.size == 6) {
            if (counts.size == 6 || (counts.size == 3 && counts.values.all { it == 2 })) {
                return 6
            }
        }

        // Short straights use 5
        if (dice.size == 5) {
            val sorted = dice.distinct().sorted()
            if (sorted.size == 5) {
                if (sorted == listOf(1, 2, 3, 4, 5) || sorted == listOf(2, 3, 4, 5, 6)) {
                    return 5
                }
            }
        }

        var count = 0
        for ((value, c) in counts) {
            if (value == 1 || value == 5) {
                count += c
            } else if (c >= 3) {
                count += c
            }
        }
        return count
    }
}
