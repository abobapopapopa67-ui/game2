package com.blockcraft.world

import com.badlogic.gdx.graphics.Mesh
import com.blockcraft.blocks.Block

class Chunk(val cx: Int, val cz: Int) {
    val blocks = ByteArray(16 * World.H * 16)

    @Volatile var generated = false
    @Volatile var dirty = true
    @Volatile var urgent = false
    @Volatile var meshing = false
    @Volatile var disposed = false

    var solidMesh: Mesh? = null
    var waterMesh: Mesh? = null

    fun get(x: Int, y: Int, z: Int): Block = Block.all[blocks[(y * 16 + z) * 16 + x].toInt()]
    fun set(x: Int, y: Int, z: Int, b: Block) {
        blocks[(y * 16 + z) * 16 + x] = b.ordinal.toByte()
    }

    fun disposeMeshes() {
        solidMesh?.dispose(); solidMesh = null
        waterMesh?.dispose(); waterMesh = null
    }
}
