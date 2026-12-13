package com.blockcraft.render

import com.blockcraft.blocks.BT
import com.blockcraft.blocks.Block
import com.blockcraft.world.Chunk
import com.blockcraft.world.MeshResult
import com.blockcraft.world.World
import kotlin.math.max

/**
 * Строит меш чанка в рабочем потоке: отсечение скрытых граней,
 * свет неба и блоков (BFS по окну 3x3 чанка), затенение по нормалям.
 * Формат вершины: x y z u v skyLight blockLight (7 float), без индексов.
 */
object Mesher {
    const val W = 48
    private const val EPS = 0.0005f

    class FBuf {
        var a = FloatArray(1 shl 15)
        var n = 0
        fun put(x: Float, y: Float, z: Float, u: Float, v: Float, s: Float, b: Float) {
            if (n + 7 > a.size) a = a.copyOf(a.size * 2)
            a[n] = x; a[n + 1] = y; a[n + 2] = z; a[n + 3] = u; a[n + 4] = v; a[n + 5] = s; a[n + 6] = b
            n += 7
        }
    }

    class IntQ {
        var a = IntArray(8192)
        var head = 0
        var tail = 0
        fun push(v: Int) {
            if (tail == a.size) {
                if (head > 0) {
                    System.arraycopy(a, head, a, 0, tail - head)
                    tail -= head
                    head = 0
                } else a = a.copyOf(a.size * 2)
            }
            a[tail++] = v
        }
        fun pop(): Int = a[head++]
        fun isEmpty() = head == tail
    }

    // Порядок граней: 0:+X 1:-X 2:+Y 3:-Y 4:+Z 5:-Z. Вершины CCW снаружи: x y z u v
    val FACES: Array<FloatArray> = arrayOf(
        floatArrayOf(1f, 0f, 1f, 0f, 1f, 1f, 0f, 0f, 1f, 1f, 1f, 1f, 0f, 1f, 0f, 1f, 1f, 1f, 0f, 0f),
        floatArrayOf(0f, 0f, 0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f, 0f, 1f, 1f, 1f, 0f, 0f, 1f, 0f, 0f, 0f),
        floatArrayOf(0f, 1f, 1f, 0f, 1f, 1f, 1f, 1f, 1f, 1f, 1f, 1f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 0f),
        floatArrayOf(0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 1f, 0f, 1f, 1f, 1f, 0f, 0f, 1f, 0f, 1f),
        floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f, 1f, 1f, 1f, 1f, 1f, 1f, 0f, 0f, 1f, 1f, 0f, 0f),
        floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f, 1f, 0f, 1f, 0f, 1f, 0f, 1f, 1f, 0f, 0f, 0f)
    )
    val SHADE = floatArrayOf(0.8f, 0.8f, 1f, 0.5f, 0.65f, 0.65f)
    private val IDX = intArrayOf(0, 1, 2, 0, 2, 3)
    private val DX = intArrayOf(1, -1, 0, 0, 0, 0)
    private val DY = intArrayOf(0, 0, 1, -1, 0, 0)
    private val DZ = intArrayOf(0, 0, 0, 0, 1, -1)
    val LIGHT = FloatArray(16) { 0.035f + 0.965f * Math.pow(it / 15.0, 1.5).toFloat() }

    /** Универсальная грань: позиция = o + p*s (y верхних вершин умножается на hy). */
    fun quad(
        o: FBuf, face: Int, tile: Int,
        ox: Float, oy: Float, oz: Float,
        sx: Float, sy: Float, sz: Float,
        hy: Float, s: Float, b: Float
    ) {
        val f = FACES[face]
        val tx = (tile % 8) / 8f
        val ty = (tile / 8) / 8f
        val u0 = tx + EPS
        val u1 = tx + 0.125f - EPS
        val v0 = ty + EPS
        val v1 = ty + 0.125f - EPS
        for (k in IDX) {
            val i = k * 5
            val py = f[i + 1]
            o.put(
                ox + f[i] * sx,
                oy + (if (py > 0.5f) hy else 0f) * sy,
                oz + f[i + 2] * sz,
                if (f[i + 3] > 0.5f) u1 else u0,
                if (f[i + 4] > 0.5f) v1 else v0,
                s, b
            )
        }
    }

    private fun flood(arr: ByteArray, win: ByteArray, q: IntQ) {
        val H = World.H
        val op = BT.opaque
        while (!q.isEmpty()) {
            val i = q.pop()
            val l = arr[i].toInt() - 1
            if (l <= 0) continue
            val x = i % W
            val z = (i / W) % W
            val y = i / (W * W)
            if (x > 0) { val j = i - 1; if (!op[win[j].toInt()] && arr[j] < l) { arr[j] = l.toByte(); q.push(j) } }
            if (x < W - 1) { val j = i + 1; if (!op[win[j].toInt()] && arr[j] < l) { arr[j] = l.toByte(); q.push(j) } }
            if (z > 0) { val j = i - W; if (!op[win[j].toInt()] && arr[j] < l) { arr[j] = l.toByte(); q.push(j) } }
            if (z < W - 1) { val j = i + W; if (!op[win[j].toInt()] && arr[j] < l) { arr[j] = l.toByte(); q.push(j) } }
            if (y > 0) { val j = i - W * W; if (!op[win[j].toInt()] && arr[j] < l) { arr[j] = l.toByte(); q.push(j) } }
            if (y < H - 1) { val j = i + W * W; if (!op[win[j].toInt()] && arr[j] < l) { arr[j] = l.toByte(); q.push(j) } }
        }
    }

    fun build(world: World, c: Chunk): MeshResult {
        val H = World.H
        val win = ByteArray(W * H * W)
        for (dx in -1..1) for (dz in -1..1) {
            val n = world.chunks[World.key(c.cx + dx, c.cz + dz)] ?: continue
            val ox = (dx + 1) * 16
            val oz = (dz + 1) * 16
            for (y in 0 until H) for (z in 0 until 16) {
                System.arraycopy(n.blocks, (y * 16 + z) * 16, win, (y * W + z + oz) * W + ox, 16)
            }
        }
        val opaque = BT.opaque
        val sky = ByteArray(win.size)
        val blk = ByteArray(win.size)
        val top = IntArray(W * W)

        // карта высот непрозрачных блоков + прямой свет неба
        for (z in 0 until W) for (x in 0 until W) {
            var y = H - 1
            while (y >= 0 && !opaque[win[(y * W + z) * W + x].toInt()]) y--
            top[z * W + x] = y
            for (yy in (y + 1) until H) sky[(yy * W + z) * W + x] = 15
        }
        val q = IntQ()
        for (z in 0 until W) for (x in 0 until W) {
            val t = top[z * W + x]
            var m = t
            if (x > 0) m = max(m, top[z * W + x - 1])
            if (x < W - 1) m = max(m, top[z * W + x + 1])
            if (z > 0) m = max(m, top[(z - 1) * W + x])
            if (z < W - 1) m = max(m, top[(z + 1) * W + x])
            for (yy in (t + 1)..m) q.push((yy * W + z) * W + x)
        }
        flood(sky, win, q)

        val qb = IntQ()
        for (i in win.indices) {
            val e = BT.emit[win[i].toInt()]
            if (e > 0) { blk[i] = e.toByte(); qb.push(i) }
        }
        if (!qb.isEmpty()) flood(blk, win, qb)

        val solid = FBuf()
        val water = FBuf()
        val waterId = Block.WATER.ordinal

        for (y in 0 until H) for (lz in 0 until 16) for (lx in 0 until 16) {
            val x = lx + 16
            val z = lz + 16
            val i = (y * W + z) * W + x
            val id = win[i].toInt()
            if (id == 0) continue
            val b = Block.all[id]
            val out = if (b.translucent) water else solid
            val wx = (c.cx * 16 + lx).toFloat()
            val wz = (c.cz * 16 + lz).toFloat()
            var hy = 1f
            if (id == waterId) {
                val au = if (y + 1 < H) win[((y + 1) * W + z) * W + x].toInt() else 0
                if (au != waterId) hy = 0.88f
            }
            val own = BT.emit[id]
            for (f in 0 until 6) {
                val ny = y + DY[f]
                if (ny < 0) continue
                var nid = 0
                var sl = 15
                var bl = 0
                if (ny < H) {
                    val j = (ny * W + (z + DZ[f])) * W + (x + DX[f])
                    nid = win[j].toInt()
                    sl = sky[j].toInt()
                    bl = blk[j].toInt()
                }
                if (opaque[nid]) continue
                if (nid == id && b.cullSame) continue
                if (own > bl) bl = own
                val tile = when (f) { 2 -> b.top; 3 -> b.bottom; else -> b.side }
                val sh = SHADE[f]
                quad(
                    out, f, tile, wx, y.toFloat(), wz, 1f, 1f, 1f, hy,
                    LIGHT[sl] * sh, if (bl == 0) 0f else LIGHT[bl] * sh
                )
            }
        }
        return MeshResult(c, solid.a, solid.n, water.a, water.n)
    }
}
