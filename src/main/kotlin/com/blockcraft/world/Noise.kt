package com.blockcraft.world

import kotlin.math.floor

/** Шум Перлина (улучшенный), 3D + фрактальная сумма в 2D. */
class Noise(seed: Long) {
    private val p = IntArray(512)

    init {
        val perm = IntArray(256) { it }
        val r = java.util.Random(seed)
        for (i in 255 downTo 1) {
            val j = r.nextInt(i + 1)
            val t = perm[i]; perm[i] = perm[j]; perm[j] = t
        }
        for (i in 0 until 512) p[i] = perm[i and 255]
    }

    private fun fade(t: Float) = t * t * t * (t * (t * 6f - 15f) + 10f)
    private fun lerp(t: Float, a: Float, b: Float) = a + t * (b - a)

    private fun grad(h: Int, x: Float, y: Float, z: Float): Float {
        val hh = h and 15
        val u = if (hh < 8) x else y
        val v = if (hh < 4) y else if (hh == 12 || hh == 14) x else z
        return (if ((hh and 1) == 0) u else -u) + (if ((hh and 2) == 0) v else -v)
    }

    fun noise3(xIn: Float, yIn: Float, zIn: Float): Float {
        val fx = floor(xIn); val fy = floor(yIn); val fz = floor(zIn)
        val xi = fx.toInt() and 255
        val yi = fy.toInt() and 255
        val zi = fz.toInt() and 255
        val x = xIn - fx; val y = yIn - fy; val z = zIn - fz
        val u = fade(x); val v = fade(y); val w = fade(z)
        val a = p[xi] + yi
        val aa = p[a] + zi
        val ab = p[a + 1] + zi
        val b = p[xi + 1] + yi
        val ba = p[b] + zi
        val bb = p[b + 1] + zi
        return lerp(
            w,
            lerp(
                v,
                lerp(u, grad(p[aa], x, y, z), grad(p[ba], x - 1f, y, z)),
                lerp(u, grad(p[ab], x, y - 1f, z), grad(p[bb], x - 1f, y - 1f, z))
            ),
            lerp(
                v,
                lerp(u, grad(p[aa + 1], x, y, z - 1f), grad(p[ba + 1], x - 1f, y, z - 1f)),
                lerp(u, grad(p[ab + 1], x, y - 1f, z - 1f), grad(p[bb + 1], x - 1f, y - 1f, z - 1f))
            )
        )
    }

    /** Фрактальный 2D шум, примерно в диапазоне [-1, 1]. */
    fun fbm2(x: Float, z: Float, octaves: Int): Float {
        var amp = 1f
        var f = 1f
        var sum = 0f
        var norm = 0f
        for (i in 0 until octaves) {
            sum += noise3(x * f, 0.37f, z * f) * amp
            norm += amp
            amp *= 0.5f
            f *= 2f
        }
        return sum / norm
    }
}
