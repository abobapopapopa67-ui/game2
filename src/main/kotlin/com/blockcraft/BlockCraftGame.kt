package com.blockcraft

import com.badlogic.gdx.Game
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.graphics.glutils.PixmapTextureData
import com.blockcraft.render.AtlasGen
import com.blockcraft.ui.MenuScreen

class BlockCraftGame : Game() {
    lateinit var atlas: Texture
    lateinit var tiles: Array<TextureRegion>
    lateinit var font: BitmapFont

    override fun create() {
        Gdx.input.setCatchKey(Input.Keys.BACK, true)
        Settings.load()
        val pm = AtlasGen.build()
        // managed=true: текстура переживёт потерю GL-контекста (сворачивание приложения)
        atlas = Texture(PixmapTextureData(pm, null, false, false, true))
        atlas.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest)
        tiles = Array(64) { TextureRegion(atlas, (it % 8) * 16, (it / 8) * 16, 16, 16) }
        font = BitmapFont()
        setScreen(MenuScreen(this))
    }

    override fun dispose() {
        super.dispose()
        atlas.dispose()
        font.dispose()
    }
}
