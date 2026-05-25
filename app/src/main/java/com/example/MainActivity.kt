package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppDatabase
import com.example.data.RecordEntity
import com.example.game.GameEngine
import com.example.game.GameScreen
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                RockClimberApp()
            }
        }
    }
}

enum class ScreenState { MENU, GAME, LEADERBOARD }

@Composable
fun RockClimberApp() {
    var currentScreen by remember { mutableStateOf(ScreenState.MENU) }
    var currentEngine by remember { mutableStateOf<GameEngine?>(null) }
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val recordDao = remember { AppDatabase.getDatabase(context).recordDao() }
    
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color(0xFF0F1113)
    ) {
        when (currentScreen) {
            ScreenState.MENU -> {
                MenuScreen(
                    onPlay = {
                        val engine = GameEngine()
                        engine.reset()
                        currentEngine = engine
                        currentScreen = ScreenState.GAME
                    },
                    onLeaderboard = {
                        currentScreen = ScreenState.LEADERBOARD
                    }
                )
            }
            ScreenState.GAME -> {
                currentEngine?.let { engine ->
                    GameScreen(
                        engine = engine,
                        onGameOver = { finalScore ->
                            coroutineScope.launch {
                                recordDao.insertRecord(
                                    RecordEntity(
                                        score = finalScore,
                                        date = System.currentTimeMillis(),
                                        routeSeed = engine.seed
                                    )
                                )
                                currentScreen = ScreenState.LEADERBOARD
                            }
                        }
                    )
                }
            }
            ScreenState.LEADERBOARD -> {
                LeaderboardScreen(
                    recordDao = recordDao,
                    onBack = { currentScreen = ScreenState.MENU }
                )
            }
        }
    }
}

@Composable
fun MenuScreen(onPlay: () -> Unit, onLeaderboard: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F1113)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "СКАЛОЛАЗ",
            color = Color(0xFFF1F5F9),
            fontSize = 48.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 8.sp,
            modifier = Modifier.padding(bottom = 64.dp)
        )
        
        OutlinedButton(
            onClick = onPlay,
            modifier = Modifier.padding(bottom = 16.dp).size(width = 240.dp, height = 56.dp),
            colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White.copy(alpha = 0.05f)),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.padding(end = 8.dp), tint = Color(0xFF38BDF8))
            Text("ИГРАТЬ", fontSize = 20.sp, color = Color(0xFFF1F5F9))
        }
        
        OutlinedButton(
            onClick = onLeaderboard,
            modifier = Modifier.size(width = 240.dp, height = 56.dp),
            colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White.copy(alpha = 0.05f)),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))
        ) {
            Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.padding(end = 8.dp), tint = Color(0xFF94A3B8))
            Text("РЕКОРДЫ", fontSize = 20.sp, color = Color(0xFFF1F5F9))
        }
    }
}

@Composable
fun LeaderboardScreen(recordDao: com.example.data.RecordDao, onBack: () -> Unit) {
    val records by recordDao.getTopRecords().collectAsState(initial = emptyList())
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F1113))
            .padding(16.dp)
            .padding(top = 48.dp)
    ) {
        Text(
            text = "РЕКОРДЫ",
            color = Color(0xFFF1F5F9),
            fontSize = 28.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 4.sp,
            modifier = Modifier.padding(bottom = 24.dp).align(Alignment.CenterHorizontally)
        )
        
        Spacer(modifier = Modifier.height(16.dp))
        
        LazyColumn(modifier = Modifier.weight(1f)) {
            itemsIndexed(records) { index, record ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.05f)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "#${index + 1}",
                            color = Color(0xFF38BDF8),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Высота: ${record.score} м",
                            color = Color(0xFFF1F5F9),
                            fontSize = 20.sp
                        )
                    }
                }
            }
            if (records.isEmpty()) {
                item {
                    Text(
                        text = "Пока нет рекордов. Станьте первым!",
                        color = Color(0xFF94A3B8),
                        modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 32.dp)
                    )
                }
            }
        }
        
        OutlinedButton(
            onClick = onBack,
            modifier = Modifier.fillMaxWidth().height(56.dp).padding(top = 16.dp),
            colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White.copy(alpha = 0.05f)),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))
        ) {
            Text("В МЕНЮ", fontSize = 20.sp, color = Color(0xFFF1F5F9))
        }
    }
}
