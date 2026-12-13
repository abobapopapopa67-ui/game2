package com.blockcraft.ui

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.blockcraft.BlockCraftGame
import com.blockcraft.entities.Player
import com.blockcraft.items.Inventory
import kotlin.math.ceil

class Hud(private val game: BlockCraftGame) {
    private val sr = ShapeRenderer()
    private val sb = SpriteBatch()
    private val cam = OrthographicCamera()
    private val gl = GlyphLayout()

    private fun label(s: String, cx: Float, cy: Float, scale: Float, c: Color) {
        val f = game.font
        f.data.setScale(scale)
        f.color = c
        gl.setText(f, s)
        f.draw(sb, gl, cx - gl.width / 2, cy + gl.height / 2)
    }

    fun draw(
        ctl: Controls, inv: Inventory, p: Player, creative: Boolean,
        w: Float, h: Float, u: Float, info: String, underwater: Boolean
    ) {
        cam.setToOrtho(false, w, h)
        sr.projectionMatrix = cam.combined
        sb.projectionMatrix = cam.combined
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST)
        Gdx.gl.glDisable(GL20.GL_CULL_FACE)
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)

        val s = ctl.hotS
        sr.begin(ShapeRenderer.ShapeType.Filled)
        if (underwater) { sr.setColor(0.1f, 0.3f, 0.7f, 0.35f); sr.rect(0f, 0f, w, h) }
        if (p.hurtFlash > 0f) { sr.setColor(1f, 0f, 0f, 0.4f * p.hurtFlash / 0.35f); sr.rect(0f, 0f, w, h) }

        // прицел
        sr.setColor(1f, 1f, 1f, 0.85f)
        sr.rect(w / 2 - 1 * u, h / 2 - 10 * u, 2 * u, 20 * u)
        sr.rect(w / 2 - 10 * u, h / 2 - 1 * u, 20 * u, 2 * u)

        // хотбар
        for (i in 0 until 9) {
            val x = ctl.hotX0 + i * s
            if (i == inv.sel) { sr.setColor(1f, 1f, 1f, 0.95f); sr.rect(x - 2 * u, ctl.hotY0 - 2 * u, s, s + 4 * u) }
            sr.setColor(0f, 0f, 0f, 0.55f)
            sr.rect(x + 1 * u, ctl.hotY0, s - 4 * u, s)
        }

        // сердца и воздух (выживание)
        if (!creative) {
            val hs = 11f * u
            for (i in 0 until 10) {
                val x = ctl.hotX0 + i * (hs + 2 * u)
                val y = ctl.hotY1 + 8 * u
                sr.setColor(0.2f, 0.05f, 0.05f, 0.8f)
                sr.rect(x, y, hs, hs)
                if (p.health >= 2 * (i + 1)) { sr.setColor(0.9f, 0.1f, 0.15f, 1f); sr.rect(x, y, hs, hs) }
                else if (p.health == 2 * i + 1) { sr.setColor(0.9f, 0.1f, 0.15f, 1f); sr.rect(x, y, hs / 2, hs) }
            }
            if (p.air < 10f) {
                val n = ceil(p.air).toInt()
                for (i in 0 until n) {
                    sr.setColor(0.6f, 0.85f, 1f, 0.9f)
                    sr.circle(ctl.hotX0 + 9 * s - 8 * u - i * 12 * u, ctl.hotY1 + 14 * u, 4.5f * u, 12)
                }
            }
        }

        // джойстик
        if (!ctl.desktop) {
        val bx = if (ctl.stickActive) ctl.stickCx else ctl.defaultStickX
        val by = if (ctl.stickActive) ctl.stickCy else ctl.defaultStickY
        sr.setColor(1f, 1f, 1f, 0.10f)
        sr.circle(bx, by, 70 * u, 32)
        sr.setColor(1f, 1f, 1f, if (ctl.stickActive) 0.35f else 0.18f)
        sr.circle(bx + ctl.stickX * 70 * u, by + ctl.stickY * 70 * u, 28 * u, 24)
        }

        // кнопки
        for (b in ctl.btns) {
            val active = ctl.down[b.id] || (b.id == Controls.SNEAK && p.sneaking) || (b.id == Controls.FLY && p.flying)
            sr.setColor(1f, 1f, 1f, if (active) 0.5f else 0.2f)
            sr.circle(b.cx, b.cy, b.r, 24)
        }
        sr.end()

        sb.begin()
        for (i in 0 until 9) {
            val b = inv.block[i] ?: continue
            val x = ctl.hotX0 + i * s
            sb.setColor(1f, 1f, 1f, 1f)
            sb.draw(game.tiles[b.side], x + 6 * u, ctl.hotY0 + 6 * u, s - 16 * u, s - 12 * u)
            if (!creative && inv.count[i] > 1) {
                label(inv.count[i].toString(), x + s - 12 * u, ctl.hotY0 + 10 * u, 0.7f * u, Color.WHITE)
            }
        }
        for (b in ctl.btns) label(b.label, b.cx, b.cy, 0.7f * u, Color.WHITE)
        val f = game.font
        f.data.setScale(0.7f * u)
        f.color = Color.WHITE
        f.draw(sb, info, 8 * u, h - 8 * u)
        val sel = inv.selected()
        if (sel != null) label(sel.title, w / 2, ctl.hotY1 + 32 * u, 0.8f * u, Color.WHITE)
        sb.end()
    }

    fun dispose() {
        sr.dispose()
        sb.dispose()
    }
}
