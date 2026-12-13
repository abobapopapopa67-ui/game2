package com.blockcraft.world

import com.blockcraft.blocks.Block
import java.util.Random
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

enum class Biome(val title: String) {
    PLAINS("Plains"), FOREST("Forest"), DESERT("Desert"),
    MOUNTAINS("Mountains"), TAIGA("Taiga"), OCEAN("Ocean")
}

class TerrainGen(val seed: Long) {
    private val nCont = Noise(seed)
    private val nHill = Noise(seed + 11)
    private val nMount = Noise(seed + 22)
    private val nTemp = Noise(seed + 33)
    private val nHum = Noise(seed + 44)
    private val nCaveA = Noise(seed + 55)
    private val nCaveB = Noise(seed + 66)
    private val nSurf = Noise(seed + 77)

    fun hash(x: Int, y: Int, z: Int): Int {
        var h = x * 374761393 + y * 668265263 + z * (-1274126177) + seed.toInt() * 31
        h = (h xor (h ushr 13)) * 1274126177
        return h xor (h ushr 16)
    }

    fun mountain(x: Int, z: Int): Float {
        val m = nMount.fbm2(x * 0.006f + 777f, z * 0.006f + 777f, 3)
        return ((m - 0.1f) * 2.6f).coerceIn(0f, 1f)
    }

    fun height(x: Int, z: Int): Int {
        val cont = nCont.fbm2(x * 0.0035f, z * 0.0035f, 3)
        val hills = nHill.fbm2(x * 0.015f, z * 0.015f, 4)
        val m = mountain(x, z)
        val h = World.SEA + 3f + cont * 18f + hills * 5f + m * m * 38f
        return h.toInt().coerceIn(3, World.H - 10)
    }

    fun temp(x: Int, z: Int): Float = nTemp.fbm2(x * 0.0025f, z * 0.0025f, 2)
    fun humid(x: Int, z: Int): Float = nHum.fbm2(x * 0.0025f + 500f, z * 0.0025f + 500f, 2)

    fun biome(x: Int, z: Int, h: Int): Biome {
        if (h < World.SEA - 1) return Biome.OCEAN
        if (mountain(x, z) > 0.3f) return Biome.MOUNTAINS
        val t = temp(x, z)
        val m = humid(x, z)
        return when {
            t < -0.12f -> Biome.TAIGA
            t > 0.14f && m < 0.1f -> Biome.DESERT
            m > 0.0f -> Biome.FOREST
            else -> Biome.PLAINS
        }
    }

    fun biomeAt(x: Int, z: Int): Biome = biome(x, z, height(x, z))

    /** Ищет сухое место для старта (x, z). */
    fun findSpawn(): IntArray {
        for (r in 0..250) {
            val n = if (r == 0) 1 else 8
            for (k in 0 until n) {
                val a = k * Math.PI * 2 / n
                val x = (cos(a) * r * 6).toInt()
                val z = (sin(a) * r * 6).toInt()
                val h = height(x, z)
                if (h > World.SEA + 1 && h < World.SEA + 14) {
                    val b = biome(x, z, h)
                    if (b != Biome.OCEAN && b != Biome.MOUNTAINS) return intArrayOf(x, z)
                }
            }
        }
        return intArrayOf(0, 0)
    }

    private fun topBlock(bio: Biome, h: Int, patch: Float): Block = when {
        bio == Biome.OCEAN || (h <= World.SEA + 1 && bio != Biome.MOUNTAINS) ->
            if (patch > 0.18f) Block.GRAVEL else Block.SAND
        bio == Biome.DESERT -> Block.SAND
        bio == Biome.TAIGA -> Block.SNOWY_GRASS
        bio == Biome.MOUNTAINS ->
            if (h > World.SEA + 38) Block.SNOW_BLOCK else if (h > World.SEA + 22) Block.STONE else Block.GRASS
        else -> Block.GRASS
    }

    private fun subBlock(bio: Biome, h: Int, patch: Float): Block = when {
        bio == Biome.OCEAN || (h <= World.SEA + 1 && bio != Biome.MOUNTAINS) ->
            if (patch > 0.18f) Block.GRAVEL else Block.SAND
        bio == Biome.DESERT -> Block.SAND
        bio == Biome.MOUNTAINS && h > World.SEA + 22 -> Block.STONE
        else -> Block.DIRT
    }

    fun generate(c: Chunk) {
        val R = 3
        val S = 16 + 2 * R
        val hs = IntArray(S * S)
        val bs = arrayOfNulls<Biome>(S * S)
        for (j in 0 until S) for (i in 0 until S) {
            val wx = c.cx * 16 + i - R
            val wz = c.cz * 16 + j - R
            val h = height(wx, wz)
            hs[j * S + i] = h
            bs[j * S + i] = biome(wx, wz, h)
        }
        val b = c.blocks
        for (lz in 0 until 16) for (lx in 0 until 16) {
            val wx = c.cx * 16 + lx
            val wz = c.cz * 16 + lz
            val h = hs[(lz + R) * S + lx + R]
            val bio = bs[(lz + R) * S + lx + R]!!
            val temp = temp(wx, wz)
            val patch = nSurf.fbm2(wx * 0.06f, wz * 0.06f, 2)
            for (y in 0..h) {
                val d = h - y
                val blk: Block = when {
                    y == 0 -> Block.BEDROCK
                    y <= 2 && (hash(wx, y, wz) and 3) == 0 -> Block.BEDROCK
                    d == 0 -> topBlock(bio, h, patch)
                    d <= 3 -> subBlock(bio, h, patch)
                    bio == Biome.DESERT && d <= 6 -> Block.SANDSTONE
                    else -> Block.STONE
                }
                b[(y * 16 + lz) * 16 + lx] = blk.ordinal.toByte()
            }
            // пещеры (червеобразные туннели из пересечения двух шумов)
            for (y in 5..(h - 3)) {
                val a = nCaveA.noise3(wx * 0.045f, y * 0.06f, wz * 0.045f)
                val bb = nCaveB.noise3(wx * 0.045f + 90f, y * 0.06f + 90f, wz * 0.045f + 90f)
                if (a * a + bb * bb < 0.011f) {
                    val blk = if (y <= 9) Block.LAVA else Block.AIR
                    b[(y * 16 + lz) * 16 + lx] = blk.ordinal.toByte()
                }
            }
            // вода (лёд в холодных регионах)
            for (y in (h + 1)..World.SEA) {
                val ice = (y == World.SEA && temp < -0.18f)
                b[(y * 16 + lz) * 16 + lx] = (if (ice) Block.ICE else Block.WATER).ordinal.toByte()
            }
        }
        ores(c)
        trees(c, hs, bs, R, S)
    }

    private fun ores(c: Chunk) {
        val rnd = Random(seed * 31 + c.cx * 341873128712L + c.cz * 132897987541L)
        veins(c, rnd, Block.COAL_ORE, 20, 8, 5, 80)
        veins(c, rnd, Block.IRON_ORE, 14, 5, 5, 60)
        veins(c, rnd, Block.GOLD_ORE, 3, 5, 5, 30)
        veins(c, rnd, Block.REDSTONE_ORE, 6, 6, 5, 16)
        veins(c, rnd, Block.DIAMOND_ORE, 2, 4, 5, 14)
        veins(c, rnd, Block.GRAVEL, 4, 18, 5, 50)
    }

    private fun veins(c: Chunk, rnd: Random, ore: Block, tries: Int, size: Int, ymin: Int, ymax: Int) {
        repeat(tries) {
            var x = rnd.nextInt(16)
            var y = ymin + rnd.nextInt(ymax - ymin + 1)
            var z = rnd.nextInt(16)
            repeat(size) {
                if (x in 0..15 && z in 0..15 && y in 1 until World.H && c.get(x, y, z) == Block.STONE) c.set(x, y, z, ore)
                x += rnd.nextInt(3) - 1
                y += rnd.nextInt(3) - 1
                z += rnd.nextInt(3) - 1
            }
        }
    }

    private fun put(c: Chunk, wx: Int, y: Int, wz: Int, b: Block) {
        val lx = wx - c.cx * 16
        val lz = wz - c.cz * 16
        if (lx < 0 || lx > 15 || lz < 0 || lz > 15 || y < 0 || y >= World.H) return
        val i = (y * 16 + lz) * 16 + lx
        val cur = Block.all[c.blocks[i].toInt()]
        if (cur == Block.AIR || (cur.leaves && !b.leaves)) c.blocks[i] = b.ordinal.toByte()
    }

    private fun trees(c: Chunk, hs: IntArray, bs: Array<Biome?>, R: Int, S: Int) {
        for (j in 0 until S) for (i in 0 until S) {
            val h = hs[j * S + i]
            if (h <= World.SEA + 1) continue
            val bio = bs[j * S + i] ?: continue
            val wx = c.cx * 16 + i - R
            val wz = c.cz * 16 + j - R
            val hv = hash(wx, 7, wz) and 0x7fffffff
            val r = (hv % 10000) / 10000f
            val chance = when (bio) {
                Biome.FOREST -> 0.05f
                Biome.PLAINS -> 0.004f
                Biome.TAIGA -> 0.035f
                Biome.MOUNTAINS -> if (h <= World.SEA + 22) 0.006f else 0f
                Biome.DESERT -> 0.006f
                else -> 0f
            }
            if (r >= chance) continue
            val v = (hv / 10000) % 8
            when (bio) {
                Biome.DESERT -> cactus(c, wx, h, wz, 1 + v % 3)
                Biome.TAIGA -> spruce(c, wx, h, wz, 5 + v % 3)
                else -> {
                    val birch = bio == Biome.FOREST && (v and 3) == 0
                    oak(c, wx, h, wz, 4 + v % 3, if (birch) Block.BIRCH_LOG else Block.OAK_LOG)
                }
            }
        }
    }

    private fun cactus(c: Chunk, wx: Int, h: Int, wz: Int, ch: Int) {
        for (k in 1..ch) put(c, wx, h + k, wz, Block.CACTUS)
    }

    private fun oak(c: Chunk, wx: Int, h: Int, wz: Int, th: Int, log: Block) {
        for (k in 1..th) put(c, wx, h + k, wz, log)
        for (dy in -2..1) {
            val r = if (dy >= 0) 1 else 2
            for (dx in -r..r) for (dz in -r..r) {
                val corner = abs(dx) == r && abs(dz) == r
                if (corner && (dy >= 0 || (hash(wx + dx, h + dy, wz + dz) and 1) == 0)) continue
                put(c, wx + dx, h + th + dy, wz + dz, Block.OAK_LEAVES)
            }
        }
    }

    private fun spruce(c: Chunk, wx: Int, h: Int, wz: Int, th: Int) {
        for (k in 1..th) put(c, wx, h + k, wz, Block.SPRUCE_LOG)
        val topY = h + th + 1
        for (y in (h + 2)..topY) {
            val dy = topY - y
            val r = if (dy == 0) 0 else if (dy % 2 == 1) 1 else 2
            for (dx in -r..r) for (dz in -r..r) {
                if (abs(dx) + abs(dz) > r + (if (r >= 2) 1 else 0)) continue
                put(c, wx + dx, y, wz + dz, Block.SPRUCE_LEAVES)
            }
        }
    }
}
