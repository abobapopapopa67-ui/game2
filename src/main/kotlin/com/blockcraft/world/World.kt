package com.blockcraft.world

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.VertexAttribute
import com.badlogic.gdx.graphics.VertexAttributes
import com.blockcraft.blocks.Block
import com.blockcraft.render.Mesher
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sqrt

class Hit(val x: Int, val y: Int, val z: Int, val nx: Int, val ny: Int, val nz: Int, val dist: Float)

class MeshResult(
    val chunk: Chunk,
    val solid: FloatArray, val solidLen: Int,
    val water: FloatArray, val waterLen: Int
)

class World(val seed: Long) {
    companion object {
        const val H = 112
        const val SEA = 36

        fun key(cx: Int, cz: Int): Long = (cx.toLong() shl 32) or (cz.toLong() and 0xffffffffL)

        val ATTRS = VertexAttributes(
            VertexAttribute(VertexAttributes.Usage.Position, 3, "a_position"),
            VertexAttribute(VertexAttributes.Usage.TextureCoordinates, 2, "a_texCoord0"),
            VertexAttribute(VertexAttributes.Usage.Generic, 2, "a_light")
        )
    }

    val gen = TerrainGen(seed)
    val chunks = ConcurrentHashMap<Long, Chunk>()
    /** Все изменения игрока: ключ чанка -> (индекс блока -> id). Сохраняются в файл. */
    val edits = HashMap<Long, HashMap<Int, Byte>>()

    val results = ConcurrentLinkedQueue<MeshResult>()
    private val urgentQ = ConcurrentLinkedQueue<Chunk>()
    private val pendingGen = AtomicInteger(0)
    private val pendingMesh = AtomicInteger(0)

    private fun pool(n: Int): ExecutorService = Executors.newFixedThreadPool(n) { r ->
        val t = Thread(r)
        t.isDaemon = true
        t
    }

    private val genPool = pool(2)
    private val meshPool = pool(2)
    private val urgentPool = pool(1)

    // ---------------- доступ к блокам ----------------

    fun getBlock(x: Int, y: Int, z: Int): Block {
        if (y < 0 || y >= H) return Block.AIR
        val c = chunks[key(x shr 4, z shr 4)] ?: return Block.AIR
        if (!c.generated) return Block.AIR
        return Block.all[c.blocks[(y * 16 + (z and 15)) * 16 + (x and 15)].toInt()]
    }

    /** Для физики: незагруженные чанки и низ мира считаются твёрдыми. */
    fun isSolidAt(x: Int, y: Int, z: Int): Boolean {
        if (y < 0) return true
        if (y >= H) return false
        val c = chunks[key(x shr 4, z shr 4)] ?: return true
        if (!c.generated) return true
        return Block.all[c.blocks[(y * 16 + (z and 15)) * 16 + (x and 15)].toInt()].solid
    }

    fun setBlock(x: Int, y: Int, z: Int, b: Block) {
        if (y < 0 || y >= H) return
        val cx = x shr 4
        val cz = z shr 4
        val c = chunks[key(cx, cz)] ?: return
        if (!c.generated) return
        val lx = x and 15
        val lz = z and 15
        val i = (y * 16 + lz) * 16 + lx
        c.blocks[i] = b.ordinal.toByte()
        synchronized(edits) {
            edits.getOrPut(key(cx, cz)) { HashMap() }[i] = b.ordinal.toByte()
        }
        for (dx in -1..1) for (dz in -1..1) chunks[key(cx + dx, cz + dz)]?.dirty = true
        c.urgent = true
        urgentQ.add(c)
        if (lx == 0) markUrgent(cx - 1, cz)
        if (lx == 15) markUrgent(cx + 1, cz)
        if (lz == 0) markUrgent(cx, cz - 1)
        if (lz == 15) markUrgent(cx, cz + 1)
    }

    private fun markUrgent(cx: Int, cz: Int) {
        val n = chunks[key(cx, cz)] ?: return
        n.dirty = true
        n.urgent = true
        urgentQ.add(n)
    }

    fun isSkyExposed(x: Int, y: Int, z: Int): Boolean {
        for (yy in (y + 1) until H) if (getBlock(x, yy, z).opaque) return false
        return true
    }

    fun surfaceY(x: Int, z: Int): Int {
        for (y in (H - 1) downTo 0) {
            val b = getBlock(x, y, z)
            if (b.solid && !b.leaves) return y
        }
        return SEA
    }

    // ---------------- обновление/стриминг ----------------

    fun update(px: Double, pz: Double, radius: Int) {
        val pcx = floor(px / 16.0).toInt()
        val pcz = floor(pz / 16.0).toInt()
        val need = radius + 2

        // 1. генерация (от ближних к дальним)
        var d = 0
        while (d <= need && pendingGen.get() < 6) {
            for (dx in -d..d) for (dz in -d..d) {
                if (max(abs(dx), abs(dz)) != d) continue
                if (pendingGen.get() >= 6) break
                requestGen(pcx + dx, pcz + dz)
            }
            d++
        }

        // 2. срочные перестройки (после правки блока)
        if (!urgentQ.isEmpty()) {
            val retry = ArrayList<Chunk>()
            while (true) {
                val c = urgentQ.poll() ?: break
                if (c.disposed) continue
                if (!c.dirty) continue
                if (c.meshing || !neighborsReady(c)) { retry.add(c); continue }
                submitMesh(c, urgentPool, false)
            }
            urgentQ.addAll(retry)
        }

        // 3. обычные перестройки, ближние первыми
        if (pendingMesh.get() < 3) {
            var dd = 0
            loop@ while (dd <= radius) {
                for (dx in -dd..dd) for (dz in -dd..dd) {
                    if (max(abs(dx), abs(dz)) != dd) continue
                    val c = chunks[key(pcx + dx, pcz + dz)] ?: continue
                    if (c.generated && c.dirty && !c.meshing && neighborsReady(c)) {
                        submitMesh(c, meshPool, true)
                        if (pendingMesh.get() >= 3) break@loop
                    }
                }
                dd++
            }
        }

        // 4. выгрузка далёких чанков
        val unloadR = radius + 4
        for (c in chunks.values) {
            if (abs(c.cx - pcx) > unloadR || abs(c.cz - pcz) > unloadR) {
                chunks.remove(key(c.cx, c.cz))
                c.disposed = true
                c.disposeMeshes()
            }
        }
    }

    private fun requestGen(cx: Int, cz: Int) {
        val k = key(cx, cz)
        if (chunks.containsKey(k)) return
        val c = Chunk(cx, cz)
        if (chunks.putIfAbsent(k, c) != null) return
        pendingGen.incrementAndGet()
        genPool.execute {
            try {
                gen.generate(c)
                applyEdits(c)
            } catch (e: Throwable) {
                Gdx.app.error("gen", e.toString())
            }
            c.generated = true
            pendingGen.decrementAndGet()
        }
    }

    private fun applyEdits(c: Chunk) {
        val m: HashMap<Int, Byte>? = synchronized(edits) {
            val e = edits[key(c.cx, c.cz)]
            if (e == null) null else HashMap(e)
        }
        if (m == null) return
        for ((i, v) in m) c.blocks[i] = v
    }

    private fun neighborsReady(c: Chunk): Boolean {
        for (dx in -1..1) for (dz in -1..1) {
            val n = chunks[key(c.cx + dx, c.cz + dz)] ?: return false
            if (!n.generated) return false
        }
        return true
    }

    private fun submitMesh(c: Chunk, pool: ExecutorService, counted: Boolean) {
        c.meshing = true
        c.dirty = false
        c.urgent = false
        if (counted) pendingMesh.incrementAndGet()
        pool.execute {
            try {
                results.add(Mesher.build(this, c))
            } catch (e: Throwable) {
                Gdx.app.error("mesh", e.toString())
                c.meshing = false
            }
            if (counted) pendingMesh.decrementAndGet()
        }
    }

    /** Вызывать из GL-потока: загрузка готовых мешей в видеопамять. */
    fun uploadMeshes(maxPerFrame: Int) {
        var n = 0
        while (n < maxPerFrame) {
            val r = results.poll() ?: break
            n++
            val c = r.chunk
            c.meshing = false
            if (c.disposed) continue
            c.solidMesh?.dispose()
            c.waterMesh?.dispose()
            c.solidMesh = makeMesh(r.solid, r.solidLen)
            c.waterMesh = makeMesh(r.water, r.waterLen)
        }
    }

    private fun makeMesh(arr: FloatArray, len: Int): Mesh? {
        if (len <= 0) return null
        val m = Mesh(true, len / 7, 0, ATTRS)
        m.setVertices(arr, 0, len)
        return m
    }

    // ---------------- лучи и взрывы ----------------

    fun raycast(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float, maxD: Float): Hit? {
        var x = floor(ox).toInt()
        var y = floor(oy).toInt()
        var z = floor(oz).toInt()
        val stepX = if (dx > 0f) 1 else -1
        val stepY = if (dy > 0f) 1 else -1
        val stepZ = if (dz > 0f) 1 else -1
        val big = 1e30f
        val tDX = if (dx != 0f) abs(1f / dx) else big
        val tDY = if (dy != 0f) abs(1f / dy) else big
        val tDZ = if (dz != 0f) abs(1f / dz) else big
        var tMX = if (dx > 0f) (x + 1 - ox) / dx else if (dx < 0f) (ox - x) / (-dx) else big
        var tMY = if (dy > 0f) (y + 1 - oy) / dy else if (dy < 0f) (oy - y) / (-dy) else big
        var tMZ = if (dz > 0f) (z + 1 - oz) / dz else if (dz < 0f) (oz - z) / (-dz) else big
        var nx = 0
        var ny = 0
        var nz = 0
        var t = 0f
        while (t <= maxD) {
            if (getBlock(x, y, z).targetable) return Hit(x, y, z, nx, ny, nz, t)
            if (tMX < tMY && tMX < tMZ) {
                x += stepX; t = tMX; tMX += tDX; nx = -stepX; ny = 0; nz = 0
            } else if (tMY < tMZ) {
                y += stepY; t = tMY; tMY += tDY; nx = 0; ny = -stepY; nz = 0
            } else {
                z += stepZ; t = tMZ; tMZ += tDZ; nx = 0; ny = 0; nz = -stepZ
            }
        }
        return null
    }

    fun explode(cx: Double, cy: Double, cz: Double, r: Float) {
        val ri = r.toInt() + 1
        val bx = floor(cx).toInt()
        val by = floor(cy).toInt()
        val bz = floor(cz).toInt()
        for (x in -ri..ri) for (y in -ri..ri) for (z in -ri..ri) {
            val d = sqrt((x * x + y * y + z * z).toFloat())
            if (d > r) continue
            val b = getBlock(bx + x, by + y, bz + z)
            if (b == Block.AIR || b == Block.BEDROCK || b == Block.OBSIDIAN) continue
            setBlock(bx + x, by + y, bz + z, Block.AIR)
        }
    }

    fun dispose() {
        genPool.shutdownNow()
        meshPool.shutdownNow()
        urgentPool.shutdownNow()
        for (c in chunks.values) { c.disposed = true; c.disposeMeshes() }
        chunks.clear()
    }
}
