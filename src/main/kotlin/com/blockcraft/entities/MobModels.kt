package com.blockcraft.entities

import com.badlogic.gdx.graphics.Mesh
import com.blockcraft.blocks.T
import com.blockcraft.render.Mesher
import com.blockcraft.world.World

enum class MobType(val hp: Int, val w: Float, val h: Float, val hostile: Boolean, val speed: Float) {
    PIG(10, 0.8f, 0.9f, false, 1.4f),
    ZOMBIE(20, 0.6f, 1.8f, true, 2.6f),
    CREEPER(20, 0.6f, 1.7f, true, 2.3f),
    PLAYER(20, 0.6f, 1.8f, false, 0f)
}

/** Часть модели: меш + точка вращения + фаза качания + базовый угол по X. */
class Part(val mesh: Mesh, val px: Float, val py: Float, val pz: Float, val swing: Float, val base: Float)

object MobModels {
    private val cache = HashMap<MobType, List<Part>>()

    fun get(t: MobType): List<Part> = cache.getOrPut(t) { build(t) }

    /** Бокс, подвешенный на верхней грани; "перед" существа — грань -Z. */
    private fun box(w: Float, h: Float, d: Float, front: Int, other: Int): Mesh {
        val buf = Mesher.FBuf()
        for (f in 0 until 6) {
            Mesher.quad(buf, f, if (f == 5) front else other, -w / 2, -h, -d / 2, w, h, d, 1f, Mesher.SHADE[f], 0f)
        }
        val m = Mesh(true, buf.n / 7, 0, World.ATTRS)
        m.setVertices(buf.a, 0, buf.n)
        return m
    }

    private fun humanoid(skin: Int, face: Int, shirt: Int, pants: Int, armBase: Float): List<Part> = listOf(
        Part(box(0.5f, 0.45f, 0.5f, face, skin), 0f, 1.85f, 0f, 0f, 0f),
        Part(box(0.5f, 0.7f, 0.25f, shirt, shirt), 0f, 1.4f, 0f, 0f, 0f),
        Part(box(0.2f, 0.7f, 0.2f, skin, shirt), -0.36f, 1.4f, 0f, 1f, armBase),
        Part(box(0.2f, 0.7f, 0.2f, skin, shirt), 0.36f, 1.4f, 0f, -1f, armBase),
        Part(box(0.22f, 0.7f, 0.22f, pants, pants), -0.13f, 0.7f, 0f, -1f, 0f),
        Part(box(0.22f, 0.7f, 0.22f, pants, pants), 0.13f, 0.7f, 0f, 1f, 0f)
    )

    private fun build(t: MobType): List<Part> = when (t) {
        MobType.ZOMBIE -> humanoid(T.ZOMBIE_SKIN, T.ZOMBIE_FACE, T.SHIRT, T.PANTS, 90f)
        MobType.PLAYER -> humanoid(T.PLAYER_SKIN, T.PLAYER_FACE, T.SHIRT, T.PANTS, 0f)
        MobType.PIG -> listOf(
            Part(box(0.6f, 0.5f, 0.9f, T.PIG, T.PIG), 0f, 0.8f, 0f, 0f, 0f),
            Part(box(0.5f, 0.45f, 0.45f, T.PIG_FACE, T.PIG), 0f, 0.82f, -0.62f, 0f, 0f),
            Part(box(0.2f, 0.3f, 0.2f, T.PIG, T.PIG), -0.2f, 0.3f, -0.3f, 1f, 0f),
            Part(box(0.2f, 0.3f, 0.2f, T.PIG, T.PIG), 0.2f, 0.3f, -0.3f, -1f, 0f),
            Part(box(0.2f, 0.3f, 0.2f, T.PIG, T.PIG), -0.2f, 0.3f, 0.3f, -1f, 0f),
            Part(box(0.2f, 0.3f, 0.2f, T.PIG, T.PIG), 0.2f, 0.3f, 0.3f, 1f, 0f)
        )
        MobType.CREEPER -> listOf(
            Part(box(0.5f, 0.5f, 0.5f, T.CREEPER_FACE, T.CREEPER), 0f, 1.7f, 0f, 0f, 0f),
            Part(box(0.5f, 0.8f, 0.3f, T.CREEPER, T.CREEPER), 0f, 1.2f, 0f, 0f, 0f),
            Part(box(0.22f, 0.4f, 0.22f, T.CREEPER, T.CREEPER), -0.14f, 0.4f, -0.2f, 1f, 0f),
            Part(box(0.22f, 0.4f, 0.22f, T.CREEPER, T.CREEPER), 0.14f, 0.4f, -0.2f, -1f, 0f),
            Part(box(0.22f, 0.4f, 0.22f, T.CREEPER, T.CREEPER), -0.14f, 0.4f, 0.2f, -1f, 0f),
            Part(box(0.22f, 0.4f, 0.22f, T.CREEPER, T.CREEPER), 0.14f, 0.4f, 0.2f, 1f, 0f)
        )
    }

    fun dispose() {
        for (l in cache.values) for (p in l) p.mesh.dispose()
        cache.clear()
    }
}
