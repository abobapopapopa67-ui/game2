package com.blockcraft.entities

import com.blockcraft.world.World
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

class Mob(world: World, val type: MobType) : Body(world, type.w, type.h) {
    var hp = type.hp
    var yaw = 0f
    var dead = false
    var hurt = 0f
    var fuse = 0f
    var phase = 0f
    private var knock = 0f
    private var wanderT = 0f
    private var wanderYaw = 0f
    private var walking = false
    private var atkCd = 0f
    private var burn = 0f
    private val rnd = java.util.Random()

    val parts: List<Part> get() = MobModels.get(type)

    fun hurtBy(dmg: Int, fx: Double, fz: Double) {
        hp -= dmg
        hurt = 0.4f
        val dx = x - fx
        val dz = z - fz
        val l = max(0.01, sqrt(dx * dx + dz * dz))
        vx = (dx / l * 6.0).toFloat()
        vz = (dz / l * 6.0).toFloat()
        vy = 5f
        knock = 0.3f
        if (hp <= 0) dead = true
    }

    private fun turn(a: Float, t: Float, m: Float): Float {
        var d = ((t - a + 540f) % 360f) - 180f
        if (d > m) d = m
        if (d < -m) d = -m
        return a + d
    }

    fun update(dt: Float, p: Player, day: Float) {
        hurt = max(0f, hurt - dt)
        atkCd = max(0f, atkCd - dt)
        val dx = p.x - x
        val dz = p.z - z
        val dist = sqrt(dx * dx + dz * dz)
        var speed = 0f
        val chase = type.hostile && dist < 22.0 && !p.dead && !p.creative

        if (knock > 0f) {
            knock -= dt
            vx *= (1f - min(1f, dt * 3f))
            vz *= (1f - min(1f, dt * 3f))
        } else {
            if (chase) {
                val ty = Math.toDegrees(atan2(-dx, -dz)).toFloat()
                yaw = turn(yaw, ty, 360f * dt)
                speed = if (type == MobType.CREEPER && fuse > 0f) 0f else type.speed
            } else {
                wanderT -= dt
                if (wanderT <= 0f) {
                    wanderT = 2f + rnd.nextFloat() * 4f
                    walking = rnd.nextInt(3) != 0
                    wanderYaw = rnd.nextFloat() * 360f
                }
                if (walking) {
                    yaw = turn(yaw, wanderYaw, 200f * dt)
                    speed = type.speed * 0.5f
                }
            }
            val yr = Math.toRadians(yaw.toDouble())
            vx = (-sin(yr) * speed).toFloat()
            vz = (-cos(yr) * speed).toFloat()
        }
        if ((hitX || hitZ) && onGround && speed > 0f) vy = 8.3f
        if (inWater) vy = max(vy, 1.5f)
        step(dt)
        phase += sqrt(vx * vx + vz * vz) * dt * 2.5f

        if (type == MobType.ZOMBIE) {
            if (dist < 1.0 && abs(p.y - y) < 1.6 && atkCd <= 0f && !p.dead) {
                atkCd = 1f
                p.damage(3)
            }
            if (day > 0.7f && !inWater && world.isSkyExposed(floor(x).toInt(), floor(y + 1).toInt(), floor(z).toInt())) {
                burn += dt
                if (burn >= 1f) {
                    burn = 0f
                    hp -= 2
                    hurt = 0.3f
                    if (hp <= 0) dead = true
                }
            }
        }
        if (type == MobType.CREEPER) {
            if (chase && dist < 3.0) fuse += dt else fuse = max(0f, fuse - dt * 1.5f)
            if (fuse >= 1.5f) {
                world.explode(x, y + 0.8, z, 3.2f)
                val ddx = p.x - x
                val ddy = p.y - y
                val ddz = p.z - z
                val d = sqrt(ddx * ddx + ddy * ddy + ddz * ddz)
                if (d < 7.0) p.damage(((7.0 - d) * 1.6).toInt())
                dead = true
            }
        }
        if (y < -10.0) dead = true
    }
}
