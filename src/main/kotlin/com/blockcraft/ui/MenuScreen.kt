package com.blockcraft.ui

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Screen
import com.badlogic.gdx.ScreenAdapter
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.blockcraft.BlockCraftGame
import com.blockcraft.Settings
import com.blockcraft.save.Saves

class MenuScreen(private val game: BlockCraftGame) : ScreenAdapter() {
    private val ui = Ui(game)
    private val buttons = ArrayList<Ui.Btn>()

    override fun show() {
        ui.resize()
        layout()
    }

    override fun resize(width: Int, height: Int) {
        ui.resize()
        layout()
    }

    private fun layout() {
        buttons.clear()
        val u = ui.u
        val bw = 380f * u
        val bh = 44f * u
        val x = (ui.w - bw) / 2
        var y = ui.h - 150f * u
        val worlds = Saves.list().take(5)
        for (name in worlds) {
            buttons.add(Ui.Btn("Play: $name", x, y, bw - 56f * u, bh) {
                val ld = Saves.load(name)
                game.setScreen(PlayScreen(game, name, ld?.seed ?: System.nanoTime(), ld?.creative ?: true, ld))
            })
            buttons.add(Ui.Btn("X", x + bw - 50f * u, y, 50f * u, bh) {
                Saves.delete(name)
                layout()
            })
            y -= bh + 10f * u
        }
        buttons.add(Ui.Btn("New world - Creative", x, y, bw, bh) {
            game.setScreen(PlayScreen(game, Saves.newName(), System.nanoTime() xor 0x5DEECE66DL, true, null))
        })
        y -= bh + 10f * u
        buttons.add(Ui.Btn("New world - Survival", x, y, bw, bh) {
            game.setScreen(PlayScreen(game, Saves.newName(), System.nanoTime() xor 0x5DEECE66DL, false, null))
        })
        y -= bh + 10f * u
        buttons.add(Ui.Btn("Settings", x, y, bw, bh) { game.setScreen(SettingsScreen(game, this)) })
    }

    override fun render(delta: Float) {
        Gdx.gl.glClearColor(0.12f, 0.16f, 0.22f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)
        ui.sb.begin()
        ui.text("BLOCKCRAFT", ui.w / 2, ui.h - 70f * ui.u, 3.2f * ui.u / 2f, Color(0.95f, 0.85f, 0.4f, 1f))
        ui.text("Worlds are saved on this device", ui.w / 2, ui.h - 110f * ui.u, 0.8f * ui.u, Color.LIGHT_GRAY)
        ui.sb.end()
        ui.drawButtons(buttons)
        val b = ui.tapped(buttons)
        if (b != null) b.onClick()
    }

    override fun hide() {
    }
}

class SettingsScreen(private val game: BlockCraftGame, private val back: Screen) : ScreenAdapter() {
    private val ui = Ui(game)
    private val buttons = ArrayList<Ui.Btn>()
    private lateinit var rd: Ui.Btn
    private lateinit var sc: Ui.Btn
    private var sensX = 0f
    private var sensY = 0f

    override fun show() {
        ui.resize()
        layout()
    }

    override fun resize(width: Int, height: Int) {
        ui.resize()
        layout()
    }

    private fun layout() {
        buttons.clear()
        val u = ui.u
        val bw = 420f * u
        val bh = 48f * u
        val x = (ui.w - bw) / 2
        var y = ui.h - 150f * u
        sensX = ui.w / 2
        sensY = y + bh / 2
        buttons.add(Ui.Btn("-", x, y, 80f * u, bh) { Settings.sensitivity = maxOf(0.05f, Settings.sensitivity - 0.03f) })
        buttons.add(Ui.Btn("+", x + bw - 80f * u, y, 80f * u, bh) { Settings.sensitivity = minOf(0.6f, Settings.sensitivity + 0.03f) })
        y -= bh + 14f * u
        rd = Ui.Btn("", x, y, bw, bh) { Settings.renderDist = if (Settings.renderDist >= 8) 4 else Settings.renderDist + 2 }
        buttons.add(rd)
        y -= bh + 14f * u
        sc = Ui.Btn("", x, y, bw, bh) { Settings.scheme = 1 - Settings.scheme }
        buttons.add(sc)
        y -= bh + 30f * u
        buttons.add(Ui.Btn("Back", x, y, bw, bh) {
            Settings.save()
            game.setScreen(back)
        })
    }

    override fun render(delta: Float) {
        Gdx.gl.glClearColor(0.12f, 0.16f, 0.22f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)
        rd.text = "Render distance: ${Settings.renderDist} chunks"
        sc.text = if (Settings.scheme == 0) "Controls: Touch gestures" else "Controls: Buttons + D-pad"
        ui.drawButtons(buttons)
        ui.sb.begin()
        ui.text("Look sensitivity: " + String.format("%.2f", Settings.sensitivity), sensX, sensY, 0.9f * ui.u)
        ui.text("SETTINGS", ui.w / 2, ui.h - 60f * ui.u, 1.6f * ui.u, Color.WHITE)
        ui.sb.end()
        val b = ui.tapped(buttons)
        if (b != null) b.onClick()
    }

    override fun hide() {
        ui.dispose()
    }
}
