package com.example.farkle

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.farkle.ui.theme.FarkleTheme

class MainActivity : ComponentActivity() {
    private val viewModel: FarkleViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FarkleTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    FarkleApp(viewModel)
                }
            }
        }
    }
}

@Composable
fun FarkleApp(viewModel: FarkleViewModel) {
    var gameState by remember { mutableStateOf("SETUP") } // SETUP, GAME, SETTINGS

    when (gameState) {
        "SETUP" -> SetupScreen(onStart = { names ->
            viewModel.startGame(names)
            gameState = "GAME"
        })
        "GAME" -> GameScreen(viewModel, onOpenSettings = { gameState = "SETTINGS" })
        "SETTINGS" -> SettingsScreen(viewModel, onBack = { gameState = "GAME" })
    }
}

@Composable
fun SetupScreen(onStart: (List<String>) -> Unit) {
    var playerCount by remember { mutableIntStateOf(2) }
    var names by remember { mutableStateOf(List(6) { "Player ${it + 1}" }) }

    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp).statusBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Farkle", fontSize = 48.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(32.dp))
        
        Text("Number of Players: $playerCount")
        Slider(
            value = playerCount.toFloat(),
            onValueChange = { playerCount = it.toInt() },
            valueRange = 2f..6f,
            steps = 3
        )

        LazyColumn(modifier = Modifier.weight(1f)) {
            items(playerCount) { index ->
                TextField(
                    value = names[index],
                    onValueChange = { newName ->
                        val newNames = names.toMutableList()
                        newNames[index] = newName
                        names = newNames
                    },
                    label = { Text("Player ${index + 1} Name") },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                )
            }
        }

        Button(
            onClick = { onStart(names.take(playerCount)) },
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp).navigationBarsPadding()
        ) {
            Text("Start Game")
        }
    }
}

@Composable
fun GameScreen(viewModel: FarkleViewModel, onOpenSettings: () -> Unit) {
    val currentPlayer = viewModel.players.getOrNull(viewModel.currentPlayerIndex) ?: return
    val showF = !viewModel.isShaking && (!viewModel.hasShakenThisTurn || viewModel.dice.all { it.isSaved })

    Box(modifier = Modifier.fillMaxSize().padding(16.dp).statusBarsPadding()) {
        IconButton(onClick = onOpenSettings, modifier = Modifier.align(Alignment.TopEnd)) {
            Icon(Icons.Default.Settings, contentDescription = "Settings")
        }

        Column(
            modifier = Modifier.fillMaxSize().padding(top = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(currentPlayer.name, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text("Total Score: ${currentPlayer.totalScore}", fontSize = 18.sp)
            Spacer(modifier = Modifier.height(16.dp))
            
            Text("Turn Score: ${viewModel.currentTurnScore + viewModel.selectedScore}", fontSize = 20.sp, color = Color.Blue)
            
            Spacer(modifier = Modifier.height(32.dp))

            // Dice Grid
            DiceGrid(viewModel.dice, viewModel.isShaking, showF) { index ->
                viewModel.toggleDieSelection(index)
            }

            if (viewModel.dice.all { it.isSaved } && viewModel.hasShakenThisTurn) {
                Spacer(modifier = Modifier.height(16.dp))
                Text("HOT DICE!", color = Color.Red, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                Text("Shake to keep going!", color = Color.Gray)
            } else if (!viewModel.hasShakenThisTurn) {
                Spacer(modifier = Modifier.height(16.dp))
                Text("Shake your phone to roll!", color = Color.Gray, fontWeight = FontWeight.Medium)
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Player Scores Table
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Scores", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    viewModel.players.forEachIndexed { index, player ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = player.name,
                                fontWeight = if (index == viewModel.currentPlayerIndex) FontWeight.ExtraBold else FontWeight.Normal,
                                color = if (index == viewModel.currentPlayerIndex) MaterialTheme.colorScheme.primary else Color.Unspecified
                            )
                            Text(
                                text = player.totalScore.toString(),
                                fontWeight = if (index == viewModel.currentPlayerIndex) FontWeight.ExtraBold else FontWeight.Normal
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Row(modifier = Modifier.fillMaxWidth().navigationBarsPadding(), horizontalArrangement = Arrangement.Center) {
                val hasIllegalSelection = viewModel.dice.any { it.isSelected && !it.isLegal }
                Button(
                    onClick = { viewModel.bankScore() }, 
                    enabled = !viewModel.isShaking && viewModel.hasShakenThisTurn && !hasIllegalSelection && viewModel.selectedScore > 0
                ) {
                    Text("Bank")
                }
            }
            
            if (viewModel.showFarkleMessage) {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("FARKLE!", color = Color.Red, fontSize = 64.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
            
            if (viewModel.isGameOver) {
                AlertDialog(
                    onDismissRequest = {},
                    title = { Text("Game Over!") },
                    text = { Text("${currentPlayer.name} wins with ${currentPlayer.totalScore} points!") },
                    confirmButton = {
                        Button(onClick = { viewModel.resetGame() }) {
                            Text("Play Again")
                        }
                    },
                    dismissButton = {
                        Button(onClick = { onOpenSettings() }) {
                            Text("Settings")
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun DiceGrid(dice: List<Die>, isShaking: Boolean, showF: Boolean, onDieClick: (Int) -> Unit) {
    val shakeTransition = rememberInfiniteTransition(label = "shake")
    val shakeRotation by shakeTransition.animateFloat(
        initialValue = -10f,
        targetValue = 10f,
        animationSpec = infiniteRepeatable(
            animation = tween(100, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shakeRotate"
    )
    val shakeOffset by shakeTransition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(80, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shakeOffset"
    )

    Column {
        for (row in 0 until 2) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                for (col in 0 until 3) {
                    val index = row * 3 + col
                    val die = dice[index]
                    DieView(
                        die = die,
                        showF = showF,
                        modifier = Modifier
                            .padding(8.dp)
                            .then(
                                if (isShaking && !die.isSelected && !die.isSaved) Modifier
                                    .rotate(shakeRotation)
                                    .offset(x = shakeOffset.dp, y = shakeOffset.dp)
                                else Modifier
                            )
                            .clickable { onDieClick(index) }
                    )
                }
            }
        }
    }
}

@Composable
fun DieView(die: Die, modifier: Modifier = Modifier, showF: Boolean = false) {
    Box(
        modifier = modifier
            .size(80.dp)
            .graphicsLayer {
                // Add some 3D perspective
                rotationX = if (die.isSaved || showF) 0f else 5f
                rotationY = if (die.isSaved || showF) 0f else 5f
                cameraDistance = 12f
            }
            .background(
                color = when {
                    showF -> Color.White
                    die.isSaved -> Color(0xFF2E7D32) // Dark Green (Saved from previous throws)
                    die.isSelected && die.isLegal -> Color.Green // Bright Green (Legal selection)
                    die.isSelected -> Color.Gray // Grey (Illegal selection)
                    else -> Color.White
                },
                shape = RoundedCornerShape(8.dp)
            )
            .border(2.dp, Color.Black, RoundedCornerShape(8.dp))
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        DieFace(value = die.value, showF = showF)
    }
}

@Composable
fun DieFace(value: Int, showF: Boolean = false) {
    if (showF) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "F",
                fontSize = 40.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black
            )
        }
    } else {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val dotSize = maxWidth / 5
            val positions = when (value) {
                1 -> listOf(Alignment.Center)
                2 -> listOf(Alignment.TopEnd, Alignment.BottomStart)
                3 -> listOf(Alignment.TopEnd, Alignment.Center, Alignment.BottomStart)
                4 -> listOf(Alignment.TopStart, Alignment.TopEnd, Alignment.BottomStart, Alignment.BottomEnd)
                5 -> listOf(Alignment.TopStart, Alignment.TopEnd, Alignment.Center, Alignment.BottomStart, Alignment.BottomEnd)
                6 -> listOf(Alignment.TopStart, Alignment.TopEnd, Alignment.CenterStart, Alignment.CenterEnd, Alignment.BottomStart, Alignment.BottomEnd)
                else -> emptyList()
            }

            positions.forEach { alignment ->
                Box(
                    modifier = Modifier
                        .align(alignment)
                        .size(dotSize)
                        .background(Color.Black, shape = RoundedCornerShape(50))
                )
            }
        }
    }
}

@Composable
fun SettingsScreen(viewModel: FarkleViewModel, onBack: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp).statusBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Settings", fontSize = 32.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(32.dp))
        
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Sound Effects")
            Spacer(modifier = Modifier.weight(1f))
            Switch(
                checked = viewModel.soundEnabled,
                onCheckedChange = { viewModel.toggleSound(it) }
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Column {
            Text("Winning Score: ${viewModel.winningScore}")
            Slider(
                value = viewModel.winningScore.toFloat(),
                onValueChange = { viewModel.updateWinningScore(it.toInt()) },
                valueRange = 1000f..20000f,
                steps = 18
            )
        }
        
        Spacer(modifier = Modifier.height(32.dp))
        Button(onClick = onBack, modifier = Modifier.navigationBarsPadding()) {
            Text("Back to Game")
        }
    }
}
