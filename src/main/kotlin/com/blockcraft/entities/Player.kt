package com.blockcraft.entities

import com.blockcraft.blocks.Block
import com.blockcraft.world.World
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

class Player(world: World) : Body(world, 0.6f, 1.8f) {
    var yaw = 0f
    var pitch = 0f
    var sneaking = false
    var flying = false
    var creative = false
    var health = 20
    var dead = false
    var invuln = 0f
    var hurtFlash = 0f
    var air = 10f
    var walkPhase = 0f
    var hSpeed = 0f
    private var drownT = 0f
    private var falling = false
    private var peak = 0.0

    val eye: Float get() = if (sneaking) 1.27f else 1.62f

    fun setSneak(on: Boolean) {
        if (on == sneaking) return
        if (on) {
            sneaking = true
            h = 1.5f
        } else {
            val old = h
            h = 1.8f
            if (collides(x, y, z)) h = old else sneaking = false
        }
    }

    fun damage(n: Int) {
        if (creative || dead || invuln > 0f || n <= 0) return
        health -= n
        invuln = 0.5f
        hurtFlash = 0.35f
        if (health <= 0) { health = 0; dead = true }
    }

    fun update(dt: Float, mvF: Float, mvS: Float, jump: Boolean, sprintMode: Int = -1) {
        invuln = max(0f, invuln - dt)
        hurtFlash = max(0f, hurtFlash - dt)

        val yr = Math.toRadians(yaw.toDouble())
        val fx = (-sin(yr)).toFloat()
        val fz = (-cos(yr)).toFloat()
        val rx = cos(yr).toFloat()
        val rz = (-sin(yr)).toFloat()
        val len = sqrt(mvF * mvF + mvS * mvS)
        val mag = min(1f, len)
        var dirx = 0f
        var dirz = 0f
        if (len > 0.05f) {
            dirx = (fx * mvF + rx * mvS) / len
            dirz = (fz * mvF + rz * mvS) / len
        }
        val sprint = !sneaking && (if (sprintMode >= 0) (sprintMode == 1 && mvF > 0.1f) else (len > 0.92f && mvF > 0.5f))
        var speed = if (flying) 11f else if (sneaking) 1.6f else if (sprint) 5.8f else 4.3f
        if (inWater && !flying) speed *= 0.6f
        val k = if (onGround || flying || inWater) min(1f, dt * 14f) else min(1f, dt * 3f)
        vx += (dirx * mag * speed - vx) * k
        vz += (dirz * mag * speed - vz) * k

        if (flying) {
            val target = if (jump) 7f else if (sneaking) -7f else 0f
            vy += (target - vy) * min(1f, dt * 10f)
        } else if (inWater || inLava) {
            if (jump) vy = min(vy + 30f * dt, 3.5f)
        } else if (jump && onGround) {
            vy = 8.6f
        } else if ((hitX || hitZ) && onGround && len > 0.3f && !sneaking) {
            vy = 8.6f // авто-прыжок через препятствие в 1 блок
        }

        step(dt, !flying)

        hSpeed = sqrt(vx * vx + vz * vz)
        walkPhase += hSpeed * dt * 2.2f

        // падение
        if (flying || inWater || inLava) {
            falling = false
            peak = y
        } else if (onGround) {
            if (falling) {
                val d = peak - y
                if (d > 3.2) damage(ceil(d - 3.0).toInt())
                falling = false
            }
            peak = y
        } else {
            falling = true
            if (y > peak) peak = y
        }

        // утопление
        val headBlock = world.getBlock(floor(x).toInt(), floor(y + eye).toInt(), floor(z).toInt())
        if (headBlock == Block.WATER) {
            air -= dt
            if (air <= 0f) {
                air = 0f
                drownT += dt
                if (drownT >= 1f) { drownT = 0f; damage(2) }
            }
        } else {
            air = min(10f, air + dt * 5f)
            drownT = 0f
        }
        if (inLava) damage(4)
        if (y < -20.0) damage(100)
    }
}
