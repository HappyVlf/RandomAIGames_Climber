package com.example.game

import kotlin.math.hypot
import kotlin.random.Random

enum class Weather { SUNNY, RAIN, STORM }

class Point(var x: Float, var y: Float, var pinned: Boolean = false) {
    var prevX: Float = x
    var prevY: Float = y
}

class Constraint(val p1: Point, val p2: Point, val length: Float)

data class Hold(val x: Float, val y: Float, val radius: Float = 30f)

class GameEngine {
    var screenWidth = 1080f
    var screenHeight = 1920f
    
    var stamina = 100f
    var maxStamina = 100f
    var isGameOver = false
    var score = 0
    var weather = Weather.SUNNY
    var cameraY = 0f
    var seed = System.currentTimeMillis()
    
    var body = Point(screenWidth/2, 1600f)
    var leftHand = Point(screenWidth/2 - 100f, 1300f, true)
    var rightHand = Point(screenWidth/2 + 100f, 1300f, true)
    
    var points = listOf(body, leftHand, rightHand)
    var constraints = listOf(
        Constraint(body, leftHand, 300f),
        Constraint(body, rightHand, 300f)
    )
    
    val holds = mutableListOf<Hold>()
    private var nextHoldY = 1400f
    private var random = Random(seed)
    
    var timeElapsed = 0f
    var draggedHand: Point? = null
    
    fun reset(newSeed: Long = System.currentTimeMillis()) {
        seed = newSeed
        random = Random(seed)
        stamina = maxStamina
        isGameOver = false
        score = 0
        weather = Weather.SUNNY
        cameraY = 0f
        nextHoldY = 1400f
        
        body = Point(screenWidth/2, 1600f)
        leftHand = Point(screenWidth/2 - 100f, 1300f, true)
        rightHand = Point(screenWidth/2 + 100f, 1300f, true)
        points = listOf(body, leftHand, rightHand)
        constraints = listOf(
            Constraint(body, leftHand, 300f),
            Constraint(body, rightHand, 300f)
        )
        
        holds.clear()
        holds.add(Hold(leftHand.x, leftHand.y))
        holds.add(Hold(rightHand.x, rightHand.y))
        generateHolds()
    }
    
    fun generateHolds() {
        while (nextHoldY > cameraY - screenHeight * 1.5f) {
            val hx = random.nextFloat() * (screenWidth - 200f) + 100f
            val minGap = 80f
            val maxGap = 200f
            val gap = random.nextFloat() * (maxGap - minGap) + minGap 
            nextHoldY -= gap
            holds.add(Hold(hx, nextHoldY, radius = random.nextFloat() * 15f + 25f))
        }
        holds.removeAll { it.y > cameraY + screenHeight + 500f } // Cleanup below
    }
    
    fun update(dt: Float) {
        if (isGameOver) return
        timeElapsed += dt
        
        // Random weather events
        if (timeElapsed.toInt() % 20 == 0 && dt < 1f && random.nextFloat() < 0.05f) {
            weather = Weather.values()[random.nextInt(Weather.values().size)]
        }
        
        val gravity = 980f
        val friction = 0.98f
        
        for (p in points) {
            if (!p.pinned && p != draggedHand) {
                val vx = (p.x - p.prevX) * friction
                val vy = (p.y - p.prevY) * friction
                p.prevX = p.x
                p.prevY = p.y
                p.x += vx
                p.y += vy
                p.y += gravity * dt * dt
            } else if (p == draggedHand) {
                p.prevX = p.x
                p.prevY = p.y
            }
        }
        
        repeat(5) {
            for (c in constraints) {
                val dx = c.p2.x - c.p1.x
                val dy = c.p2.y - c.p1.y
                val dist = hypot(dx, dy)
                if (dist == 0f) continue
                val diff = dist - c.length
                val percent = diff / dist / 2f
                val offsetX = dx * percent
                val offsetY = dy * percent
                
                if (!c.p1.pinned && c.p1 != draggedHand) { c.p1.x += offsetX; c.p1.y += offsetY }
                if (!c.p2.pinned && c.p2 != draggedHand) { c.p2.x -= offsetX; c.p2.y -= offsetY }
            }
        }
        
        val isLeftPinned = leftHand.pinned
        val isRightPinned = rightHand.pinned
        
        var drainRate = 1.5f
        if (!isLeftPinned || !isRightPinned) drainRate = 7f
        if (weather == Weather.RAIN) drainRate *= 1.5f
        if (weather == Weather.STORM) drainRate *= 2f
        if (!isLeftPinned && !isRightPinned && draggedHand == null) drainRate = 0f
        
        stamina -= drainRate * dt
        if (stamina <= 0f) {
            stamina = 0f
            leftHand.pinned = false
            rightHand.pinned = false
            draggedHand = null
        }
        
        if (!leftHand.pinned && !rightHand.pinned && draggedHand == null) {
            if (body.y > cameraY + screenHeight) {
                isGameOver = true
            }
        }
        
        val heightScore = ((1600f - body.y) / 50f).toInt()
        if (heightScore > score) {
            score = heightScore
        }
        
        val targetCameraY = body.y - screenHeight * 0.75f
        if (targetCameraY < cameraY && !isGameOver) {
            cameraY -= (cameraY - targetCameraY) * 3f * dt
            generateHolds()
        } else if (isGameOver) {
             // Camera follows falling body
             cameraY += (body.y - screenHeight * 0.5f - cameraY) * 3f * dt
        }
    }
    
    fun onHandDrag(hand: Point, dx: Float, dy: Float) {
        if (stamina <= 0f || isGameOver) return
        hand.pinned = false
        if (draggedHand == null) {
            draggedHand = hand
        }
        if (draggedHand == hand) {
            hand.x += dx
            hand.y += dy
            
            // Constrain dragging to arm length max (rough approximation so user can't drag infinitely)
            val c = constraints.find { it.p1 == hand || it.p2 == hand }
            if (c != null) {
                val other = if (c.p1 == hand) c.p2 else c.p1
                val dist = hypot(hand.x - other.x, hand.y - other.y)
                val maxDragDist = c.length * 1.8f
                if (dist > maxDragDist) {
                    val ratio = maxDragDist / dist
                    hand.x = other.x + (hand.x - other.x) * ratio
                    hand.y = other.y + (hand.y - other.y) * ratio
                }
            }
        }
    }
    
    fun releaseHand(hand: Point) {
        if (draggedHand == hand) {
            draggedHand = null
            val closest = holds.minByOrNull { hypot(it.x - hand.x, it.y - hand.y) }
            if (closest != null) {
                val dist = hypot(closest.x - hand.x, closest.y - hand.y)
                if (dist < closest.radius + 50f) {
                    hand.x = closest.x
                    hand.y = closest.y
                    hand.pinned = true
                }
            }
        }
    }
}
