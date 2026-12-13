package com.blockcraft.entities

import com.blockcraft.blocks.Block
import com.blockcraft.world.World
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

/** Физическое тело (AABB) с раздельным по осям движением и столкновениями с блоками. */
open class Body(val world: World, var w: Float, var h: Float) {
    var x = 0.0
    var y = 0.0
    var z = 0.0
    var vx = 0f
    var vy = 0f
    var vz = 0f
    var onGround = false
    var hitX = false
    var hitZ = false
    var inWater = false
    var inLava = false

    fun collides(px: Double, py: Double, pz: Double): Boolean {
        val hw = w / 2.0
        val x0 = floor(px - hw).toInt()
        val x1 = floor(px + hw - 1e-4).toInt()
        val y0 = floor(py).toInt()
        val y1 = floor(py + h - 1e-4).toInt()
        val z0 = floor(pz - hw).toInt()
        val z1 = floor(pz + hw - 1e-4).toInt()
        for (yy in y0..y1) for (zz in z0..z1) for (xx in x0..x1) {
            if (world.isSolidAt(xx, yy, zz)) return true
        }
        return false
    }

    private fun moveAxis(d: Double, axis: Int): Boolean {
        if (d == 0.0) return false
        val n = max(1, ceil(abs(d) / 0.2).toInt())
        val s = d / n
        for (i in 0 until n) {
            val nx = if (axis == 0) x + s else x
            val ny = if (axis == 1) y + s else y
            val nz = if (axis == 2) z + s else z
            if (collides(nx, ny, nz)) {
                // уточняем положение у стены бинарным поиском
                var lo = 0.0
                var hi = s
                repeat(8) {
                    val mid = (lo + hi) / 2
                    val mx = if (axis == 0) x + mid else x
                    val my = if (axis == 1) y + mid else y
                    val mz = if (axis == 2) z + mid else z
                    if (collides(mx, my, mz)) hi = mid else lo = mid
                }
                if (axis == 0) x += lo else if (axis == 1) y += lo else z += lo
                return true
            }
            x = nx; y = ny; z = nz
        }
        return false
    }

    fun step(dt: Float, gravity: Boolean = true) {
        val bx = floor(x).toInt()
        val bz = floor(z).toInt()
        val by = floor(y + 0.4).toInt()
        val bl = world.getBlock(bx, by, bz)
        inWater = bl == Block.WATER
        inLava = bl == Block.LAVA
        if (gravity) {
            if (inWater || inLava) {
                vy -= 9f * dt
                if (vy < -3f) vy = -3f
            } else {
                vy -= 28f * dt
                if (vy < -55f) vy = -55f
            }
        }
        hitX = moveAxis(vx * dt.toDouble(), 0)
        hitZ = moveAxis(vz * dt.toDouble(), 2)
        val blocked = moveAxis(vy * dt.toDouble(), 1)
        onGround = false
        if (blocked) {
            if (vy < 0f) onGround = true
            vy = 0f
        }
    }
}
