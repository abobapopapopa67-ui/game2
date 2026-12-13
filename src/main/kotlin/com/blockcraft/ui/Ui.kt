package com.blockcraft.ui

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.blockcraft.BlockCraftGame

/** Мини-набор UI: кнопки и текст в пикселях экрана. u = масштаб (высота / 540). */
class Ui(val game: BlockCraftGame) {
    val sr = ShapeRenderer()
    val sb = SpriteBatch()
    private val cam = OrthographicCamera()
    private val gl = GlyphLayout()
    var w = 1f
    var h = 1f
    var u = 1f

    class Btn(
        var text: String, var x: Float, var y: Float, var w: Float, var h: Float,
        var enabled: Boolean = true, val onClick: () -> Unit = {}
    )

    fun resize() {
        w = Gdx.graphics.width.toFloat()
        h = Gdx.graphics.height.toFloat()
        u = h / 540f
        cam.setToOrtho(false, w, h)
        sr.projectionMatrix = cam.combined
        sb.projectionMatrix = cam.combined
    }

    private fun gl2d() {
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST)
        Gdx.gl.glDisable(GL20.GL_CULL_FACE)
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
    }

    fun dim(r: Float, g: Float, b: Float, a: Float) {
        gl2d()
        sr.begin(ShapeRenderer.ShapeType.Filled)
        sr.setColor(r, g, b, a)
        sr.rect(0f, 0f, w, h)
        sr.end()
    }

    fun drawButtons(list: List<Btn>) {
        gl2d()
        sr.begin(ShapeRenderer.ShapeType.Filled)
        for (b in list) {
            sr.setColor(0.08f, 0.08f, 0.08f, 0.9f)
            sr.rect(b.x - 2 * u, b.y - 2 * u, b.w + 4 * u, b.h + 4 * u)
            if (b.enabled) sr.setColor(0.42f, 0.42f, 0.45f, 1f) else sr.setColor(0.25f, 0.25f, 0.27f, 1f)
            sr.rect(b.x, b.y, b.w, b.h)
            sr.setColor(0.6f, 0.6f, 0.65f, if (b.enabled) 1f else 0.4f)
            sr.rect(b.x, b.y + b.h - 3 * u, b.w, 3 * u)
        }
        sr.end()
        sb.begin()
        for (b in list) text(b.text, b.x + b.w / 2, b.y + b.h / 2, 0.95f * u, if (b.enabled) Color.WHITE else Color.GRAY)
        sb.end()
    }

    /** Нужно вызывать между sb.begin()/sb.end(). */
    fun text(s: String, cx: Float, cy: Float, scale: Float, c: Color = Color.WHITE) {
        val f = game.font
        f.data.setScale(scale)
        f.color = c
        gl.setText(f, s)
        f.draw(sb, gl, cx - gl.width / 2, cy + gl.height / 2)
    }

    fun textLeft(s: String, x: Float, y: Float, scale: Float, c: Color = Color.WHITE) {
        val f = game.font
        f.data.setScale(scale)
        f.color = c
        gl.setText(f, s)
        f.draw(sb, gl, x, y + gl.height / 2)
    }

    fun tapped(list: List<Btn>): Btn? {
        if (!Gdx.input.justTouched()) return null
        val tx = Gdx.input.x.toFloat()
        val ty = h - Gdx.input.y
        for (b in list) if (b.enabled && tx >= b.x && tx <= b.x + b.w && ty >= b.y && ty <= b.y + b.h) return b
        return null
    }

    fun dispose() {
        sr.dispose()
        sb.dispose()
    }
}
