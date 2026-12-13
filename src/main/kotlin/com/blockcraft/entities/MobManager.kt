package com.blockcraft.entities

import com.blockcraft.blocks.Block
import com.blockcraft.world.World
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

class MobHit(val mob: Mob, val dist: Float)

class MobManager(private val world: World) {
    val mobs = ArrayList<Mob>()
    private var timer = 0f
    private val rnd = java.util.Random()

    fun update(dt: Float, p: Player, day: Float) {
        timer += dt
        if (timer > 1.5f) {
            timer = 0f
            trySpawn(p, day)
        }
        val iter = mobs.iterator()
        while (iter.hasNext()) {
            val m = iter.next()
            m.update(dt, p, day)
            val dx = m.x - p.x
            val dz = m.z - p.z
            if (m.dead || dx * dx + dz * dz > 90.0 * 90.0) iter.remove()
        }
    }

    private fun trySpawn(p: Player, day: Float) {
        val hostileN = mobs.count { it.type.hostile }
        val passiveN = mobs.size - hostileN
        val ang = rnd.nextDouble() * Math.PI * 2
        val dist = 20.0 + rnd.nextDouble() * 18.0
        val x = floor(p.x + cos(ang) * dist).toInt()
        val z = floor(p.z + sin(ang) * dist).toInt()
        val c = world.chunks[World.key(x shr 4, z shr 4)] ?: return
        if (!c.generated) return
        var y = World.H - 1
        while (y > 0 && !world.getBlock(x, y, z).solid) y--
        val ground = world.getBlock(x, y, z)
        if (ground.leaves) return
        if (world.getBlock(x, y + 1, z) != Block.AIR || world.getBlock(x, y + 2, z) != Block.AIR) return
        val exposed = world.isSkyExposed(x, y + 1, z)
        if (day > 0.6f) {
            if (passiveN < 8 && exposed && (ground == Block.GRASS || ground == Block.SNOWY_GRASS)) {
                spawn(MobType.PIG, x + 0.5, y + 1.0, z + 0.5)
            }
        } else if (day < 0.5f && hostileN < 8 && ground != Block.ICE) {
            spawn(if (rnd.nextInt(3) == 0) MobType.CREEPER else MobType.ZOMBIE, x + 0.5, y + 1.0, z + 0.5)
        }
    }

    fun spawn(t: MobType, x: Double, y: Double, z: Double): Mob {
        val m = Mob(world, t)
        m.x = x; m.y = y; m.z = z
        m.yaw = rnd.nextFloat() * 360f
        mobs.add(m)
        return m
    }

    private fun slab(o: Float, d: Float, mn: Float, mx: Float, r: FloatArray): Boolean {
        if (abs(d) < 1e-6f) return o >= mn && o <= mx
        var t1 = (mn - o) / d
        var t2 = (mx - o) / d
        if (t1 > t2) { val t = t1; t1 = t2; t2 = t }
        r[0] = max(r[0], t1)
        r[1] = min(r[1], t2)
        return r[0] <= r[1]
    }

    fun raycast(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float, maxD: Float): MobHit? {
        var best: MobHit? = null
        val r = FloatArray(2)
        for (m in mobs) {
            r[0] = 0f; r[1] = 1e9f
            val hw = m.w / 2f
            val ok = slab(ox, dx, (m.x - hw).toFloat(), (m.x + hw).toFloat(), r) &&
                slab(oy, dy, m.y.toFloat(), (m.y + m.h).toFloat(), r) &&
                slab(oz, dz, (m.z - hw).toFloat(), (m.z + hw).toFloat(), r)
            if (ok && r[0] <= maxD && (best == null || r[0] < best.dist)) best = MobHit(m, r[0])
        }
        return best
    }
}
