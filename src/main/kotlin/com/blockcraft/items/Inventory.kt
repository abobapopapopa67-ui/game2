package com.blockcraft.items

import com.blockcraft.blocks.Block

class Inventory {
    val block = arrayOfNulls<Block>(9)
    val count = IntArray(9)
    var sel = 0

    fun selected(): Block? = if (count[sel] > 0 || block[sel] != null) block[sel] else null

    fun add(b: Block, n: Int = 1): Boolean {
        var left = n
        for (i in 0 until 9) {
            if (left == 0) break
            if (block[i] == b && count[i] < 64) {
                val t = minOf(left, 64 - count[i])
                count[i] += t; left -= t
            }
        }
        for (i in 0 until 9) {
            if (left == 0) break
            if (block[i] == null) {
                val t = minOf(left, 64)
                block[i] = b; count[i] = t; left -= t
            }
        }
        return left == 0
    }

    fun consumeSel() {
        if (count[sel] > 0) {
            count[sel]--
            if (count[sel] == 0) block[sel] = null
        }
    }

    fun countOf(bs: List<Block>): Int {
        var t = 0
        for (i in 0 until 9) if (block[i] != null && bs.contains(block[i])) t += count[i]
        return t
    }

    fun remove(bs: List<Block>, n: Int): Boolean {
        if (countOf(bs) < n) return false
        var left = n
        for (i in 0 until 9) {
            if (left == 0) break
            val b = block[i]
            if (b != null && bs.contains(b)) {
                val t = minOf(left, count[i])
                count[i] -= t; left -= t
                if (count[i] == 0) block[i] = null
            }
        }
        return true
    }

    fun clear() {
        for (i in 0 until 9) { block[i] = null; count[i] = 0 }
    }
}

class Recipe(val label: String, val inAny: List<Block>, val inCount: Int, val out: Block, val outCount: Int) {
    companion object {
        val all = listOf(
            Recipe("1 Log -> 4 Planks", listOf(Block.OAK_LOG, Block.BIRCH_LOG, Block.SPRUCE_LOG), 1, Block.PLANKS, 4),
            Recipe("1 Cobble -> 1 Stone (smelt)", listOf(Block.COBBLESTONE), 1, Block.STONE, 1),
            Recipe("1 Sand -> 1 Glass (smelt)", listOf(Block.SAND), 1, Block.GLASS, 1),
            Recipe("4 Stone -> 4 Stone Bricks", listOf(Block.STONE), 4, Block.STONE_BRICKS, 4),
            Recipe("4 Sand -> 1 Sandstone", listOf(Block.SAND), 4, Block.SANDSTONE, 1),
            Recipe("4 Cobble -> 4 Bricks", listOf(Block.COBBLESTONE), 4, Block.BRICKS, 4)
        )
    }

    fun canCraft(inv: Inventory) = inv.countOf(inAny) >= inCount

    fun craft(inv: Inventory): Boolean {
        if (!canCraft(inv)) return false
        inv.remove(inAny, inCount)
        inv.add(out, outCount)
        return true
    }
}
