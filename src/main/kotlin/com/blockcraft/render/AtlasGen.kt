package com.blockcraft.render

import com.badlogic.gdx.graphics.Pixmap
import com.blockcraft.blocks.T
import java.util.Random

/** Процедурная генерация 16x16 пиксель-арт текстур (свои, не ассеты Mojang). */
object AtlasGen {
    const val N = 8
    const val TS = 16

    private fun rgba(r: Int, g: Int, b: Int, a: Int = 255): Int =
        ((r and 255) shl 24) or ((g and 255) shl 16) or ((b and 255) shl 8) or (a and 255)

    private fun cl(v: Int) = if (v < 0) 0 else if (v > 255) 255 else v

    private class Tile(val pm: Pixmap, val t: Int) {
        val ox = (t % N) * TS
        val oy = (t / N) * TS

        fun px(x: Int, y: Int, c: Int) {
            if (x in 0 until TS && y in 0 until TS) pm.drawPixel(ox + x, oy + y, c)
        }

        fun noise(r: Int, g: Int, b: Int, v: Int, seed: Int = 1) {
            val rnd = Random((seed * 7919 + t).toLong())
            for (y in 0 until TS) for (x in 0 until TS) {
                val d = rnd.nextInt(v * 2 + 1) - v
                px(x, y, rgba(cl(r + d), cl(g + d), cl(b + d)))
            }
        }

        fun specks(r: Int, g: Int, b: Int, count: Int, seed: Int, size: Int = 2) {
            val rnd = Random((seed * 104729 + t).toLong())
            repeat(count) {
                val x = rnd.nextInt(TS - size + 1)
                val y = rnd.nextInt(TS - size + 1)
                for (dy in 0 until size) for (dx in 0 until size) {
                    val d = rnd.nextInt(21) - 10
                    px(x + dx, y + dy, rgba(cl(r + d), cl(g + d), cl(b + d)))
                }
            }
        }

        fun hline(y: Int, r: Int, g: Int, b: Int, x0: Int = 0, x1: Int = TS - 1) {
            for (x in x0..x1) px(x, y, rgba(r, g, b))
        }

        fun vline(x: Int, r: Int, g: Int, b: Int, y0: Int = 0, y1: Int = TS - 1) {
            for (y in y0..y1) px(x, y, rgba(r, g, b))
        }
    }

    fun build(): Pixmap {
        val pm = Pixmap(N * TS, N * TS, Pixmap.Format.RGBA8888)
        pm.setBlending(Pixmap.Blending.None)
        pm.setColor(0)
        pm.fill()

        fun tile(i: Int) = Tile(pm, i)

        tile(T.STONE).noise(125, 125, 125, 10)

        tile(T.COBBLE).apply {
            noise(112, 112, 112, 16)
            for (y in 0 until TS) for (x in 0 until TS) {
                if ((x + (y / 5) * 3) % 6 == 0 || y % 5 == 0) px(x, y, rgba(78, 78, 78))
            }
        }

        tile(T.DIRT).noise(134, 96, 67, 12)

        tile(T.GRASS_TOP).noise(95, 159, 53, 14)

        tile(T.GRASS_SIDE).apply {
            noise(134, 96, 67, 12)
            val rnd = Random(55)
            for (x in 0 until TS) {
                val depth = 3 + rnd.nextInt(3)
                for (y in 0 until depth) {
                    val d = rnd.nextInt(21) - 10
                    px(x, y, rgba(cl(95 + d), cl(159 + d), cl(53 + d)))
                }
            }
        }

        tile(T.SAND).noise(219, 207, 142, 8)
        tile(T.GRAVEL).noise(131, 126, 124, 22)

        tile(T.LOG_SIDE).apply {
            noise(102, 81, 50, 8)
            for (x in 0 until TS step 4) vline(x, 78, 60, 36)
        }
        tile(T.LOG_TOP).apply {
            noise(160, 130, 80, 8)
            for (y in 0 until TS) for (x in 0 until TS) {
                val dx = x - 7.5f; val dy = y - 7.5f
                val d = Math.sqrt((dx * dx + dy * dy).toDouble())
                if (d.toInt() % 3 == 1) px(x, y, rgba(120, 92, 54))
                if (d > 7.0) px(x, y, rgba(90, 70, 42))
            }
        }

        tile(T.LEAVES).apply {
            noise(52, 122, 42, 24)
            val rnd = Random(77)
            for (y in 0 until TS) for (x in 0 until TS) if (rnd.nextInt(100) < 16) px(x, y, rgba(0, 0, 0, 0))
        }
        tile(T.SPRUCE_LEAVES).apply {
            noise(32, 84, 52, 20)
            val rnd = Random(78)
            for (y in 0 until TS) for (x in 0 until TS) if (rnd.nextInt(100) < 16) px(x, y, rgba(0, 0, 0, 0))
        }

        tile(T.PLANKS).apply {
            noise(160, 130, 82, 6)
            for (y in 3 until TS step 4) hline(y, 110, 86, 52)
            vline(5, 120, 94, 58, 0, 3); vline(11, 120, 94, 58, 4, 7)
            vline(3, 120, 94, 58, 8, 11); vline(9, 120, 94, 58, 12, 15)
        }

        fun ore(i: Int, r: Int, g: Int, b: Int, seed: Int) {
            tile(i).apply { noise(125, 125, 125, 10); specks(r, g, b, 9, seed) }
        }
        ore(T.COAL, 28, 28, 28, 3)
        ore(T.IRON, 216, 175, 147, 4)
        ore(T.GOLD, 252, 238, 75, 5)
        ore(T.DIAMOND, 92, 219, 213, 6)
        ore(T.REDSTONE, 205, 20, 20, 7)

        tile(T.GLASS).apply {
            for (i in 0 until TS) {
                px(i, 0, rgba(210, 235, 245)); px(i, TS - 1, rgba(210, 235, 245))
                px(0, i, rgba(210, 235, 245)); px(TS - 1, i, rgba(210, 235, 245))
            }
            px(3, 3, rgba(255, 255, 255)); px(4, 4, rgba(255, 255, 255)); px(5, 5, rgba(255, 255, 255))
            px(3, 5, rgba(255, 255, 255)); px(5, 3, rgba(255, 255, 255))
        }

        tile(T.SANDSTONE).apply {
            noise(216, 203, 155, 6)
            hline(3, 190, 176, 130); hline(12, 190, 176, 130)
        }

        tile(T.BRICK).apply {
            noise(150, 80, 60, 10)
            for (y in 0 until TS step 4) hline(y, 185, 175, 165)
            for (row in 0 until 4) {
                val off = if (row % 2 == 0) 0 else 4
                var x = off
                while (x < TS) { vline(x, 185, 175, 165, row * 4, row * 4 + 3); x += 8 }
            }
        }

        tile(T.STONEBRICK).apply {
            noise(122, 122, 122, 6)
            for (y in 0 until TS step 8) hline(y, 88, 88, 88)
            vline(0, 88, 88, 88, 0, 7); vline(8, 88, 88, 88, 8, 15)
        }

        tile(T.OBSIDIAN).apply { noise(20, 16, 30, 8); specks(70, 36, 100, 5, 9) }
        tile(T.BEDROCK).noise(62, 62, 62, 30)
        tile(T.WATER).noise(40, 90, 205, 8)
        tile(T.SNOW).noise(245, 250, 252, 4)
        tile(T.ICE).noise(150, 200, 240, 8)

        tile(T.CACTUS_SIDE).apply {
            noise(22, 112, 42, 8)
            vline(0, 14, 80, 28); vline(15, 14, 80, 28)
            for (y in 2 until TS step 4) { px(4, y, rgba(190, 220, 160)); px(11, y + 2, rgba(190, 220, 160)) }
        }
        tile(T.CACTUS_TOP).apply {
            noise(32, 132, 52, 8)
            for (i in 0 until TS) { px(i, 0, rgba(14, 80, 28)); px(i, 15, rgba(14, 80, 28)); px(0, i, rgba(14, 80, 28)); px(15, i, rgba(14, 80, 28)) }
        }

        tile(T.BIRCH_SIDE).apply {
            noise(216, 211, 196, 6)
            val rnd = Random(21)
            repeat(7) {
                val x = rnd.nextInt(14); val y = rnd.nextInt(15)
                for (k in 0 until 3) px(x + k, y, rgba(52, 52, 52))
            }
        }
        tile(T.SPRUCE_SIDE).apply {
            noise(62, 42, 26, 8)
            for (x in 0 until TS step 3) vline(x, 40, 26, 14)
        }
        tile(T.GLOWSTONE).apply { noise(228, 178, 90, 24); specks(255, 240, 170, 8, 11) }

        tile(T.SNOW_SIDE).apply {
            noise(134, 96, 67, 12)
            val rnd = Random(56)
            for (x in 0 until TS) {
                val depth = 4 + rnd.nextInt(3)
                for (y in 0 until depth) {
                    val d = rnd.nextInt(9) - 4
                    px(x, y, rgba(cl(245 + d), cl(250 + d), cl(252 + d)))
                }
            }
        }

        tile(T.LAVA).apply { noise(220, 90, 10, 28); specks(255, 210, 60, 8, 13) }

        // Трещины: накопительные (каждая следующая стадия = предыдущая + новые пиксели)
        for (s in 0 until 10) {
            val tl = tile(T.CRACK0 + s)
            val rnd = Random(99)
            var x = 8
            var y = 8
            val pts = (s + 1) * 13
            repeat(pts) {
                if (rnd.nextInt(8) == 0) { x = 8 + rnd.nextInt(5) - 2; y = 8 + rnd.nextInt(5) - 2 }
                x += rnd.nextInt(3) - 1
                y += rnd.nextInt(3) - 1
                tl.px(x, y, rgba(0, 0, 0, 170))
            }
        }

        // Мобы
        tile(T.PIG).noise(238, 160, 160, 6)
        tile(T.PIG_FACE).apply {
            noise(238, 160, 160, 6)
            for (dy in 0 until 2) for (dx in 0 until 2) { px(3 + dx, 5 + dy, rgba(30, 20, 20)); px(11 + dx, 5 + dy, rgba(30, 20, 20)) }
            for (yy in 9..12) for (xx in 5..10) px(xx, yy, rgba(220, 120, 120))
            px(6, 10, rgba(110, 50, 50)); px(9, 10, rgba(110, 50, 50))
        }
        tile(T.ZOMBIE_SKIN).noise(84, 150, 72, 8)
        tile(T.ZOMBIE_FACE).apply {
            noise(84, 150, 72, 8)
            for (dy in 0 until 2) for (dx in 0 until 3) { px(2 + dx, 6 + dy, rgba(12, 12, 12)); px(11 + dx, 6 + dy, rgba(12, 12, 12)) }
            for (xx in 5..10) px(xx, 11, rgba(40, 70, 30))
        }
        tile(T.SHIRT).noise(40, 170, 190, 6)
        tile(T.PANTS).noise(50, 50, 160, 6)
        tile(T.CREEPER).noise(76, 172, 62, 22)
        tile(T.CREEPER_FACE).apply {
            noise(76, 172, 62, 22)
            for (dy in 0 until 3) for (dx in 0 until 3) { px(2 + dx, 5 + dy, rgba(10, 10, 10)); px(11 + dx, 5 + dy, rgba(10, 10, 10)) }
            for (yy in 8..9) for (xx in 6..9) px(xx, yy, rgba(10, 10, 10))
            for (yy in 10..13) { px(5, yy, rgba(10, 10, 10)); px(6, yy, rgba(10, 10, 10)); px(9, yy, rgba(10, 10, 10)); px(10, yy, rgba(10, 10, 10)) }
        }
        tile(T.PLAYER_SKIN).noise(214, 160, 126, 6)
        tile(T.PLAYER_FACE).apply {
            noise(214, 160, 126, 6)
            for (dy in 0 until 2) for (dx in 0 until 3) { px(2 + dx, 7 + dy, rgba(250, 250, 250)); px(11 + dx, 7 + dy, rgba(250, 250, 250)) }
            for (dy in 0 until 2) { px(4, 7 + dy, rgba(60, 60, 170)); px(11, 7 + dy, rgba(60, 60, 170)) }
            for (xx in 6..9) px(xx, 12, rgba(150, 80, 70))
            for (xx in 0 until TS) for (yy in 0..2) px(xx, yy, rgba(70, 48, 28))
        }

        return pm
    }
}
