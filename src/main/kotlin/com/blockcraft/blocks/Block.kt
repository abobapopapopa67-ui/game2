package com.blockcraft.blocks

/** Индексы тайлов в атласе 8x8 (каждый 16x16). */
object T {
    const val STONE = 0
    const val COBBLE = 1
    const val DIRT = 2
    const val GRASS_TOP = 3
    const val GRASS_SIDE = 4
    const val SAND = 5
    const val GRAVEL = 6
    const val LOG_SIDE = 7
    const val LOG_TOP = 8
    const val LEAVES = 9
    const val PLANKS = 10
    const val COAL = 11
    const val IRON = 12
    const val GOLD = 13
    const val DIAMOND = 14
    const val REDSTONE = 15
    const val GLASS = 16
    const val SANDSTONE = 17
    const val BRICK = 18
    const val STONEBRICK = 19
    const val OBSIDIAN = 20
    const val BEDROCK = 21
    const val WATER = 22
    const val SNOW = 23
    const val ICE = 24
    const val CACTUS_SIDE = 25
    const val CACTUS_TOP = 26
    const val BIRCH_SIDE = 27
    const val SPRUCE_SIDE = 28
    const val GLOWSTONE = 29
    const val SNOW_SIDE = 30
    const val LAVA = 31
    const val SPRUCE_LEAVES = 32
    const val CRACK0 = 33 // 33..42
    const val PIG = 43
    const val PIG_FACE = 44
    const val ZOMBIE_SKIN = 45
    const val ZOMBIE_FACE = 46
    const val SHIRT = 47
    const val PANTS = 48
    const val CREEPER = 49
    const val CREEPER_FACE = 50
    const val PLAYER_SKIN = 51
    const val PLAYER_FACE = 52
}

enum class Block(
    val title: String,
    val top: Int, val side: Int, val bottom: Int,
    val hardness: Float = 1f,
    val solid: Boolean = true,
    val opaque: Boolean = true,
    val translucent: Boolean = false,
    val emit: Int = 0,
    val cullSame: Boolean = false
) {
    AIR("Air", 0, 0, 0, 0f, solid = false, opaque = false),
    STONE("Stone", T.STONE, T.STONE, T.STONE, 1.5f),
    COBBLESTONE("Cobblestone", T.COBBLE, T.COBBLE, T.COBBLE, 2f),
    DIRT("Dirt", T.DIRT, T.DIRT, T.DIRT, 0.5f),
    GRASS("Grass", T.GRASS_TOP, T.GRASS_SIDE, T.DIRT, 0.6f),
    SAND("Sand", T.SAND, T.SAND, T.SAND, 0.5f),
    GRAVEL("Gravel", T.GRAVEL, T.GRAVEL, T.GRAVEL, 0.6f),
    OAK_LOG("Oak Log", T.LOG_TOP, T.LOG_SIDE, T.LOG_TOP, 2f),
    BIRCH_LOG("Birch Log", T.LOG_TOP, T.BIRCH_SIDE, T.LOG_TOP, 2f),
    SPRUCE_LOG("Spruce Log", T.LOG_TOP, T.SPRUCE_SIDE, T.LOG_TOP, 2f),
    OAK_LEAVES("Leaves", T.LEAVES, T.LEAVES, T.LEAVES, 0.2f, opaque = false),
    SPRUCE_LEAVES("Spruce Leaves", T.SPRUCE_LEAVES, T.SPRUCE_LEAVES, T.SPRUCE_LEAVES, 0.2f, opaque = false),
    PLANKS("Planks", T.PLANKS, T.PLANKS, T.PLANKS, 2f),
    COAL_ORE("Coal Ore", T.COAL, T.COAL, T.COAL, 3f),
    IRON_ORE("Iron Ore", T.IRON, T.IRON, T.IRON, 3f),
    GOLD_ORE("Gold Ore", T.GOLD, T.GOLD, T.GOLD, 3f),
    DIAMOND_ORE("Diamond Ore", T.DIAMOND, T.DIAMOND, T.DIAMOND, 3f),
    REDSTONE_ORE("Redstone Ore", T.REDSTONE, T.REDSTONE, T.REDSTONE, 3f),
    GLASS("Glass", T.GLASS, T.GLASS, T.GLASS, 0.3f, opaque = false, cullSame = true),
    SANDSTONE("Sandstone", T.SANDSTONE, T.SANDSTONE, T.SANDSTONE, 0.8f),
    BRICKS("Bricks", T.BRICK, T.BRICK, T.BRICK, 2f),
    STONE_BRICKS("Stone Bricks", T.STONEBRICK, T.STONEBRICK, T.STONEBRICK, 1.5f),
    OBSIDIAN("Obsidian", T.OBSIDIAN, T.OBSIDIAN, T.OBSIDIAN, 10f),
    BEDROCK("Bedrock", T.BEDROCK, T.BEDROCK, T.BEDROCK, -1f),
    WATER("Water", T.WATER, T.WATER, T.WATER, 0f, solid = false, opaque = false, translucent = true, cullSame = true),
    LAVA("Lava", T.LAVA, T.LAVA, T.LAVA, 0f, solid = false, opaque = false, emit = 15, cullSame = true),
    SNOW_BLOCK("Snow", T.SNOW, T.SNOW, T.SNOW, 0.3f),
    ICE("Ice", T.ICE, T.ICE, T.ICE, 0.5f, opaque = false, translucent = true, cullSame = true),
    CACTUS("Cactus", T.CACTUS_TOP, T.CACTUS_SIDE, T.CACTUS_TOP, 0.4f),
    GLOWSTONE("Glowstone", T.GLOWSTONE, T.GLOWSTONE, T.GLOWSTONE, 0.3f, emit = 14),
    SNOWY_GRASS("Snowy Grass", T.SNOW, T.SNOW_SIDE, T.DIRT, 0.6f);

    val targetable: Boolean get() = this != AIR && this != WATER && this != LAVA
    val leaves: Boolean get() = this == OAK_LEAVES || this == SPRUCE_LEAVES

    fun dropped(): Block = when (this) {
        STONE -> COBBLESTONE
        GRASS, SNOWY_GRASS -> DIRT
        else -> this
    }

    companion object {
        val all: Array<Block> = values()
        fun of(id: Int): Block = if (id >= 0 && id < all.size) all[id] else AIR
    }
}

/** Быстрые таблицы по id блока. */
object BT {
    val opaque = BooleanArray(256)
    val emit = IntArray(256)

    init {
        for (b in Block.all) {
            opaque[b.ordinal] = b.opaque
            emit[b.ordinal] = b.emit
        }
    }
}
