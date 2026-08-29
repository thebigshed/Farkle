package com.example.farkle

import android.app.Application
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.random.Random

class FarkleViewModel(application: Application) : AndroidViewModel(application), SensorEventListener {

    var players by mutableStateOf(listOf<Player>())
    var currentPlayerIndex by mutableStateOf(0)
    var dice by mutableStateOf(List(6) { Die(Random.nextInt(1, 7)) })
    var currentTurnScore by mutableStateOf(0)
    var selectedScore by mutableStateOf(0)
    var isShaking by mutableStateOf(false)
    var isGameOver by mutableStateOf(false)
    var soundEnabled by mutableStateOf(true)
    var winningScore by mutableIntStateOf(10000)
    var hasShakenThisTurn by mutableStateOf(false)
    var showFarkleMessage by mutableStateOf(false)

    private val prefs = application.getSharedPreferences("farkle_prefs", Context.MODE_PRIVATE)
    private val sensorManager = application.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val toneGenerator = ToneGenerator(AudioManager.STREAM_MUSIC, 100)

    init {
        sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI)
        winningScore = prefs.getInt("winning_score", 10000)
        soundEnabled = prefs.getBoolean("sound_enabled", true)
    }

    fun updateWinningScore(score: Int) {
        winningScore = score
        prefs.edit().putInt("winning_score", score).apply()
    }

    fun toggleSound(enabled: Boolean) {
        soundEnabled = enabled
        prefs.edit().putBoolean("sound_enabled", enabled).apply()
    }

    fun startGame(playerNames: List<String>) {
        players = playerNames.map { Player(it) }
        currentPlayerIndex = 0
        isGameOver = false
        resetTurn()
    }

    fun resetGame() {
        val names = players.map { it.name }
        startGame(names)
    }

    private fun resetTurn() {
        dice = List(6) { Die(Random.nextInt(1, 7)) }
        currentTurnScore = 0
        selectedScore = 0
        hasShakenThisTurn = false
    }

    fun toggleDieSelection(index: Int) {
        if (!hasShakenThisTurn) return // Cannot select dice until shaken
        val die = dice[index]
        if (!die.isSaved) {
            dice = dice.mapIndexed { i, d ->
                if (i == index) d.copy(isSelected = !d.isSelected) else d
            }
            updateSelectedScore()
            if (soundEnabled) {
                toneGenerator.startTone(ToneGenerator.TONE_PROP_BEEP, 50)
            }
        }
    }

    private fun updateSelectedScore() {
        val selectedDice = dice.filter { it.isSelected }
        val selectedValues = selectedDice.map { it.value }
        selectedScore = FarkleRules.calculateScore(selectedValues)

        // Update isLegal for each die
        dice = dice.map { die ->
            if (die.isSelected) {
                val value = die.value
                val count = selectedValues.count { it == value }
                
                val sorted = selectedValues.distinct().sorted()
                val isShortStraight = selectedValues.size == 5 && sorted.size == 5 && 
                    (sorted == listOf(1, 2, 3, 4, 5) || sorted == listOf(2, 3, 4, 5, 6))

                // A die is legal if it's a 1, a 5, or part of a triplet (or more)
                // Also check for 5 and 6-dice specials
                val isSpecial = (selectedValues.size == 6 && (
                    selectedValues.distinct().size == 6 || // Straight
                    (selectedValues.groupingBy { it }.eachCount().size == 3 &&
                            selectedValues.groupingBy { it }.eachCount().values.all { it == 2 }) // Three Pairs
                )) || isShortStraight

                die.copy(isLegal = value == 1 || value == 5 || count >= 3 || isSpecial)
            } else {
                die.copy(isLegal = false)
            }
        }
    }

    private fun isFarkle(): Boolean {
        val rollableDice = dice.filter { !it.isSaved }.map { it.value }
        if (rollableDice.isEmpty()) return false
        return FarkleRules.getScoringCount(rollableDice) == 0
    }

    private fun farkle() {
        viewModelScope.launch {
            showFarkleMessage = true
            delay(2000)
            showFarkleMessage = false
            nextTurn(farkled = true)
        }
    }

    fun bankScore() {
        if (FarkleRules.isValidSelection(dice.filter { it.isSelected }.map { it.value })) {
            players[currentPlayerIndex].totalScore += currentTurnScore + selectedScore
            if (players[currentPlayerIndex].totalScore >= winningScore) {
                isGameOver = true
            } else {
                nextTurn()
            }
        }
    }

    private fun nextTurn(farkled: Boolean = false) {
        currentPlayerIndex = (currentPlayerIndex + 1) % players.size
        resetTurn()
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type == Sensor.TYPE_ACCELEROMETER) {
            val z = event.values[2] // Z-axis: 9.8 when flat, ~0 when vertical
            val y = event.values[1] // Y-axis: ~9.8 when upright
            
            val isVertical = abs(z) < 5.0 && abs(y) > 7.0
            
            if (isVertical && !isShaking) {
                val selectedDice = dice.filter { it.isSelected }
                val allSaved = dice.all { it.isSaved }
                val canRoll = !hasShakenThisTurn || FarkleRules.isValidSelection(selectedDice.map { it.value }) || allSaved
                
                if (canRoll) {
                    // Commit previous selection or handle Hot Dice
                    if (hasShakenThisTurn) {
                        if (allSaved) {
                            // Hot dice - reset saved status for the new shake
                            dice = dice.map { it.copy(isSaved = false, isSelected = false) }
                        } else {
                            currentTurnScore += selectedScore
                            selectedScore = 0
                            dice = dice.map { 
                                if (it.isSelected) it.copy(isSelected = false, isSaved = true, isLegal = true) 
                                else it 
                            }
                        }
                    }
                    
                    isShaking = true
                    if (soundEnabled) {
                        toneGenerator.startTone(ToneGenerator.TONE_CDMA_PIP, 100)
                    }
                    viewModelScope.launch {
                        while (isShaking) {
                            dice = dice.map { 
                                if (!it.isSaved && !it.isSelected) it.copy(value = Random.nextInt(1, 7)) else it 
                            }
                            delay(100)
                        }
                    }
                }
            } else if (!isVertical && isShaking) {
                isShaking = false
                hasShakenThisTurn = true
                if (isFarkle()) {
                    farkle()
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    override fun onCleared() {
        super.onCleared()
        sensorManager.unregisterListener(this)
    }
}
