package com.blockcraft.desktop

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration
import com.blockcraft.BlockCraftGame

fun main() {
    val cfg = Lwjgl3ApplicationConfiguration()
    cfg.setTitle("BlockCraft")
    cfg.setWindowedMode(1280, 720)
    cfg.setResizable(true)
    cfg.useVsync(true)
    cfg.setForegroundFPS(120)
    Lwjgl3Application(BlockCraftGame(), cfg)
}
