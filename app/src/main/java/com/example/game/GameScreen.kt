package com.example.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.hypot
import kotlin.random.Random

// Compose state wrappers for rendering since properties are mutating
@Composable
fun GameScreen(engine: GameEngine, onGameOver: (Int) -> Unit) {
    var width by remember { mutableFloatStateOf(1080f) }
    var height by remember { mutableFloatStateOf(1920f) }
    
    // We need a state that triggers recomposition every frame
    var frameTrigger by remember { mutableIntStateOf(0) }
    
    LaunchedEffect(Unit) {
        var lastTime = System.nanoTime()
        while (!engine.isGameOver || engine.cameraY < engine.body.y - height) {
            withFrameNanos { time ->
                val dt = (time - lastTime) / 1_000_000_000f
                lastTime = time
                engine.update(dt.coerceAtMost(0.05f))
                frameTrigger++ // trigger recompose
            }
        }
        delay(1000)
        onGameOver(engine.score)
    }

    // Weather effects state
    val raindrops = remember { Array(100) { Offset(Random.nextFloat() * 2000f, Random.nextFloat() * 2000f) } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F1113))
    ) {
        val dummy = frameTrigger
        
        // --- Top HUD ---
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(percent = 50))
                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(percent = 50))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = engine.weather.name,
                        color = Color(0xFF38BDF8),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }
                
                Row(
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(percent = 50))
                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(percent = 50))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "ВЫСОТА",
                        color = Color(0xFF94A3B8),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = "${engine.score}м",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            
            val staminaFraction = (engine.stamina / engine.maxStamina).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
                    .background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(percent = 50))
                    .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(percent = 50))
                    .padding(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fraction = staminaFraction)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFFF97316), Color(0xFFDC2626))
                            ),
                            RoundedCornerShape(percent = 50)
                        )
                )
                Text(
                    text = "СТАМИНА",
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }
        
        // --- Game Surface ---
        Box(
            modifier = Modifier
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp, top = 96.dp)
                .fillMaxSize()
                .clip(RoundedCornerShape(40.dp))
                .border(2.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(40.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF2C2E33), Color(0xFF1A1C1E))))
                .onSizeChanged {
                    width = it.width.toFloat()
                    height = it.height.toFloat()
                    engine.screenWidth = width
                    engine.screenHeight = height
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            val worldX = offset.x
                            val worldY = offset.y + engine.cameraY
                            val distL = hypot(worldX - engine.leftHand.x, worldY - engine.leftHand.y)
                            val distR = hypot(worldX - engine.rightHand.x, worldY - engine.rightHand.y)
                            if (distL < 150f && distL <= distR) {
                                engine.draggedHand = engine.leftHand
                                engine.leftHand.pinned = false
                            } else if (distR < 150f) {
                                engine.draggedHand = engine.rightHand
                                engine.rightHand.pinned = false
                            }
                        },
                        onDragEnd = { engine.draggedHand?.let { engine.releaseHand(it) } },
                        onDragCancel = { engine.draggedHand?.let { engine.releaseHand(it) } },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            engine.draggedHand?.let { engine.onHandDrag(it, dragAmount.x, dragAmount.y) }
                        }
                    )
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val dotColor = Color.White.copy(alpha = 0.1f)
                val spacing = 80f
                var cx = 0f
                while (cx < size.width) {
                    var cy = (engine.cameraY % spacing)
                    while (cy < size.height + spacing) {
                        drawCircle(dotColor, radius = 2f, center = Offset(cx, cy))
                        cy += spacing
                    }
                    cx += spacing
                }
                
                if (engine.weather == Weather.RAIN || engine.weather == Weather.STORM) {
                    val speedY = if (engine.weather == Weather.STORM) 40f else 20f
                    val speedX = if (engine.weather == Weather.STORM) 15f else 5f
                    val dropAlpha = if (engine.weather == Weather.STORM) 0.6f else 0.4f
                    val dropColor = Color(0xFF38BDF8).copy(alpha = dropAlpha)
                    
                    for (i in raindrops.indices) {
                        val drop = raindrops[i]
                        var rY = drop.y + speedY + (dummy % 10)
                        var rX = drop.x + speedX
                        if (rY > height) rY = 0f
                        if (rX > width) rX = 0f
                        raindrops[i] = Offset(rX, rY)
                        drawLine(dropColor, start = Offset(rX, rY), end = Offset(rX - speedX/2, rY - speedY), strokeWidth = 3f)
                    }
                }
            
                withTransform({
                    translate(top = -engine.cameraY)
                }) {
                    for (hold in engine.holds) {
                        drawCircle(Color(0xFF111111), radius = hold.radius + 2f, center = Offset(hold.x, hold.y + 4f))
                        drawCircle(Color(0xFF1E2024), radius = hold.radius, center = Offset(hold.x, hold.y))
                        drawCircle(Color.White.copy(alpha = 0.1f), radius = hold.radius, style = androidx.compose.ui.graphics.drawscope.Stroke(2f), center = Offset(hold.x, hold.y))
                    }
                    
                    val leftColor = if (engine.leftHand.pinned) Color.White.copy(alpha=0.1f) else Color(0xFFF97316).copy(alpha=0.1f)
                    val rightColor = if (engine.rightHand.pinned) Color.White.copy(alpha=0.1f) else Color(0xFFF97316).copy(alpha=0.1f)
                    val leftStroke = if (engine.leftHand.pinned) Color(0xFF38BDF8).copy(alpha=0.5f) else Color(0xFFF97316).copy(alpha=0.8f)
                    val rightStroke = if (engine.rightHand.pinned) Color(0xFF38BDF8).copy(alpha=0.5f) else Color(0xFFF97316).copy(alpha=0.8f)
                    
                    drawLine(leftStroke.copy(alpha=0.4f), start = Offset(engine.body.x, engine.body.y), end = Offset(engine.leftHand.x, engine.leftHand.y), strokeWidth = 10f)
                    drawLine(rightStroke.copy(alpha=0.4f), start = Offset(engine.body.x, engine.body.y), end = Offset(engine.rightHand.x, engine.rightHand.y), strokeWidth = 10f)
                    
                    drawCircle(Color(0xFF38BDF8).copy(alpha=0.2f), radius = 45f, center = Offset(engine.body.x, engine.body.y))
                    drawCircle(Color(0xFF38BDF8).copy(alpha=0.5f), radius = 45f, style = androidx.compose.ui.graphics.drawscope.Stroke(4f), center = Offset(engine.body.x, engine.body.y))
                    
                    drawCircle(leftColor, radius = 28f, center = Offset(engine.leftHand.x, engine.leftHand.y))
                    drawCircle(leftStroke, radius = 28f, style = androidx.compose.ui.graphics.drawscope.Stroke(4f), center = Offset(engine.leftHand.x, engine.leftHand.y))
                    
                    drawCircle(rightColor, radius = 28f, center = Offset(engine.rightHand.x, engine.rightHand.y))
                    drawCircle(rightStroke, radius = 28f, style = androidx.compose.ui.graphics.drawscope.Stroke(4f), center = Offset(engine.rightHand.x, engine.rightHand.y))
                    
                    drawCircle(leftStroke, radius = 8f, center = Offset(engine.leftHand.x, engine.leftHand.y))
                    drawCircle(rightStroke, radius = 8f, center = Offset(engine.rightHand.x, engine.rightHand.y))
                }
            }
            
            if (engine.stamina < 30f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 32.dp)
                        .background(Color(0xFFEF4444).copy(alpha=0.2f), RoundedCornerShape(16.dp))
                        .border(1.dp, Color(0xFFEF4444).copy(alpha=0.5f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "ВЫСОКОЕ НАПРЯЖЕНИЕ",
                        color = Color(0xFFFCA5A5),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }
            }
            
            if (engine.isGameOver) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.7f)), contentAlignment = Alignment.Center) {
                    Text("СРЫВ!", color = Color(0xFFF97316), fontSize = 64.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}
