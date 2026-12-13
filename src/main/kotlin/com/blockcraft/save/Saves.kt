package com.blockcraft.save

import com.badlogic.gdx.Gdx
import com.blockcraft.blocks.Block
import com.blockcraft.entities.Player
import com.blockcraft.items.Inventory
import com.blockcraft.world.World
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream

object Saves {
    private const val MAGIC = 0x0B10C001

    class Loaded(
        val seed: Long, val creative: Boolean, val time: Float,
        val x: Double, val y: Double, val z: Double,
        val yaw: Float, val pitch: Float, val health: Int,
        val blocks: IntArray, val counts: IntArray,
        val edits: HashMap<Long, HashMap<Int, Byte>>
    )

    fun list(): List<String> {
        val d = Gdx.files.local("worlds")
        if (!d.exists()) return emptyList()
        return d.list().filter { it.isDirectory }.map { it.name() }.sorted()
    }

    fun delete(name: String) {
        Gdx.files.local("worlds/$name").deleteDirectory()
    }

    fun newName(): String {
        val ex = list().toSet()
        var i = 1
        while (ex.contains("World $i")) i++
        return "World $i"
    }

    fun save(name: String, world: World, p: Player, inv: Inventory, creative: Boolean, time: Float) {
        try {
            val lv = Gdx.files.local("worlds/$name/level.dat")
            DataOutputStream(BufferedOutputStream(lv.write(false))).use { o ->
                o.writeInt(MAGIC)
                o.writeLong(world.seed)
                o.writeBoolean(creative)
                o.writeFloat(time)
                o.writeDouble(p.x); o.writeDouble(p.y); o.writeDouble(p.z)
                o.writeFloat(p.yaw); o.writeFloat(p.pitch)
                o.writeInt(p.health)
                for (i in 0 until 9) {
                    val b = inv.block[i]
                    o.writeByte(if (b == null) -1 else b.ordinal)
                    o.writeByte(inv.count[i])
                }
            }
            val ed = Gdx.files.local("worlds/$name/edits.dat")
            DataOutputStream(BufferedOutputStream(ed.write(false))).use { o ->
                synchronized(world.edits) {
                    o.writeInt(world.edits.size)
                    for ((k, m) in world.edits) {
                        o.writeLong(k)
                        o.writeInt(m.size)
                        for ((i, v) in m) {
                            o.writeInt(i)
                            o.writeByte(v.toInt())
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Gdx.app.error("save", e.toString())
        }
    }

    fun load(name: String): Loaded? {
        try {
            val lv = Gdx.files.local("worlds/$name/level.dat")
            if (!lv.exists()) return null
            val blocks = IntArray(9)
            val counts = IntArray(9)
            val edits = HashMap<Long, HashMap<Int, Byte>>()
            var seed = 0L
            var creative = true
            var time = 0f
            var x = 0.0; var y = 80.0; var z = 0.0
            var yaw = 0f; var pitch = 0f
            var health = 20
            DataInputStream(BufferedInputStream(lv.read())).use { i ->
                if (i.readInt() != MAGIC) return null
                seed = i.readLong()
                creative = i.readBoolean()
                time = i.readFloat()
                x = i.readDouble(); y = i.readDouble(); z = i.readDouble()
                yaw = i.readFloat(); pitch = i.readFloat()
                health = i.readInt()
                for (k in 0 until 9) {
                    blocks[k] = i.readByte().toInt()
                    counts[k] = i.readByte().toInt()
                }
            }
            val ed = Gdx.files.local("worlds/$name/edits.dat")
            if (ed.exists()) {
                DataInputStream(BufferedInputStream(ed.read())).use { i ->
                    val n = i.readInt()
                    for (c in 0 until n) {
                        val key = i.readLong()
                        val cnt = i.readInt()
                        val m = HashMap<Int, Byte>()
                        for (e in 0 until cnt) {
                            val idx = i.readInt()
                            m[idx] = i.readByte()
                        }
                        edits[key] = m
                    }
                }
            }
            return Loaded(seed, creative, time, x, y, z, yaw, pitch, health, blocks, counts, edits)
        } catch (e: Exception) {
            Gdx.app.error("load", e.toString())
            return null
        }
    }

    fun blockOf(id: Int): Block? = if (id < 0) null else Block.of(id)
}
