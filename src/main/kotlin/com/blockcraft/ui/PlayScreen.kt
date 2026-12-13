package com.blockcraft.ui

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.ScreenAdapter
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.PerspectiveCamera
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.blockcraft.BlockCraftGame
import com.blockcraft.Settings
import com.blockcraft.blocks.Block
import com.blockcraft.entities.MobManager
import com.blockcraft.entities.MobModels
import com.blockcraft.entities.MobType
import com.blockcraft.entities.Player
import com.blockcraft.items.Inventory
import com.blockcraft.items.Recipe
import com.blockcraft.render.WorldRenderer
import com.blockcraft.save.Saves
import com.blockcraft.world.Hit
import com.blockcraft.world.World
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

class PlayScreen(
    private val game: BlockCraftGame,
    private val name: String,
    seed: Long,
    creativeStart: Boolean,
    loaded: Saves.Loaded?
) : ScreenAdapter() {

    private enum class St { LOADING, PLAY, PAUSE, INV, DEAD }

    private val world = World(seed)
    private val player = Player(world)
    private val mobs = MobManager(world)
    private val inv = Inventory()
    private val ui = Ui(game)
    private val hud = Hud(game)
    private val ctl = Controls()
    private val cam = PerspectiveCamera(70f, 16f, 9f)
    private val renderer = WorldRenderer(game.atlas)
    private val outline = ShapeRenderer()

    private var creative = creativeStart
    private var thirdPerson = false
    private var time = 0f
    private var st = St.LOADING
    private var saveT = 0f
    private var spawnX = 0.0
    private var spawnZ = 0.0
    private var fromSave = loaded != null
    private var bx = 0
    private var by = 0
    private var bz = 0
    private var breakProg = 0f
    private var atkT = 0f
    private var lookX = 0f
    private var lookY = 0f
    private var lookZ = -1f
    private var target: Hit? = null
    private var quit = false

    private val pauseBtns = ArrayList<Ui.Btn>()
    private val deadBtns = ArrayList<Ui.Btn>()
    private val invBtns = ArrayList<Ui.Btn>()
    private val recipeBtns = ArrayList<Pair<Ui.Btn, Recipe>>()
    private val palette = Block.all.filter { it != Block.AIR }

    init {
        val s = world.gen.findSpawn()
        spawnX = s[0] + 0.5
        spawnZ = s[1] + 0.5
        if (loaded != null) {
            time = loaded.time
            player.x = loaded.x; player.y = loaded.y; player.z = loaded.z
            player.yaw = loaded.yaw; player.pitch = loaded.pitch
            player.health = loaded.health.coerceIn(1, 20)
            for (i in 0 until 9) {
                inv.block[i] = Saves.blockOf(loaded.blocks[i])
                inv.count[i] = loaded.counts[i]
            }
            world.edits.putAll(loaded.edits)
        } else {
            player.x = spawnX; player.y = 80.0; player.z = spawnZ
            if (creative) defaultHotbar()
        }
        player.creative = creative
        cam.near = 0.1f
    }

    private fun defaultHotbar() {
        val d = listOf(
            Block.STONE, Block.COBBLESTONE, Block.DIRT, Block.PLANKS, Block.GLASS,
            Block.OAK_LOG, Block.GLOWSTONE, Block.BRICKS, Block.WATER
        )
        for (i in 0 until 9) if (inv.block[i] == null) { inv.block[i] = d[i]; inv.count[i] = 64 }
    }

    // ------------------------------------------------------------ жизненный цикл

    override fun show() {
        relayout()
    }

    override fun resize(width: Int, height: Int) {
        relayout()
    }

    private fun relayout() {
        ui.resize()
        ctl.layout(ui.w, ui.h, ui.u, Settings.scheme, creative)
        ctl.reset()
        cam.viewportWidth = ui.w
        cam.viewportHeight = ui.h
        buildMenus()
    }

    private fun buildMenus() {
        val u = ui.u
        val bw = 340f * u
        val bh = 44f * u
        val x = (ui.w - bw) / 2
        var y = ui.h * 0.68f
        pauseBtns.clear()
        pauseBtns.add(Ui.Btn("Resume", x, y, bw, bh) { st = St.PLAY; ctl.reset() })
        y -= bh + 12f * u
        pauseBtns.add(Ui.Btn("Mode: " + (if (creative) "Creative" else "Survival"), x, y, bw, bh) { toggleMode() })
        y -= bh + 12f * u
        pauseBtns.add(Ui.Btn("Settings", x, y, bw, bh) { game.setScreen(SettingsScreen(game, this)) })
        y -= bh + 12f * u
        pauseBtns.add(Ui.Btn("Save & Quit", x, y, bw, bh) { quitToMenu() })

        deadBtns.clear()
        deadBtns.add(Ui.Btn("Respawn", x, ui.h * 0.45f, bw, bh) { respawn() })

        invBtns.clear()
        invBtns.add(Ui.Btn("Close", ui.w - 130f * u, ui.h - 56f * u, 110f * u, 40f * u) { st = St.PLAY; ctl.reset() })
        recipeBtns.clear()
        if (!creative) {
            var ry = ui.h * 0.74f
            val rx = (ui.w - 420f * u) / 2
            for (r in Recipe.all) {
                recipeBtns.add(Pair(Ui.Btn(r.label, rx, ry, 420f * u, 40f * u) { r.craft(inv) }, r))
                ry -= 48f * u
            }
        }
    }

    private fun toggleMode() {
        creative = !creative
        player.creative = creative
        player.flying = false
        if (creative) defaultHotbar()
        relayout()
    }

    private fun respawn() {
        player.health = 20
        player.dead = false
        player.air = 10f
        player.vx = 0f; player.vy = 0f; player.vz = 0f
        player.x = spawnX; player.z = spawnZ; player.y = 80.0
        if (!creative) inv.clear()
        fromSave = false
        st = St.LOADING
        ctl.reset()
    }

    private fun saveGame() {
        Saves.save(name, world, player, inv, creative, time)
    }

    private fun quitToMenu() {
        saveGame()
        quit = true
        game.setScreen(MenuScreen(game))
        releaseAll()
    }

    override fun pause() {
        if (!quit && st != St.LOADING) saveGame()
    }

    private fun releaseAll() {
        world.dispose()
        renderer.dispose()
        MobModels.dispose()
        ui.dispose()
        hud.dispose()
        outline.dispose()
    }

    private fun backPressed(): Boolean =
        Gdx.input.isKeyJustPressed(Input.Keys.BACK) || Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)

    override fun hide() {
        if (ctl.desktop) Gdx.input.setCursorCatched(false)
    }

    // ------------------------------------------------------------ логика

    private fun dayFactor(): Float {
        val t = (time % 1200f) / 1200f
        val d = cos(t * 2f * Math.PI.toFloat())
        return ((d + 0.25f) * 2f).coerceIn(0.15f, 1f)
    }

    private fun computeLook() {
        val yr = Math.toRadians(player.yaw.toDouble())
        val pr = Math.toRadians(player.pitch.toDouble())
        lookX = (-sin(yr) * cos(pr)).toFloat()
        lookY = sin(pr).toFloat()
        lookZ = (-cos(yr) * cos(pr)).toFloat()
    }

    private fun loadReady(): Boolean {
        val pcx = floor(player.x / 16.0).toInt()
        val pcz = floor(player.z / 16.0).toInt()
        for (dx in -2..2) for (dz in -2..2) {
            val c = world.chunks[World.key(pcx + dx, pcz + dz)] ?: return false
            if (!c.generated || c.dirty || c.meshing) return false
        }
        return true
    }

    private fun updatePlay(dt: Float, w: Float, h: Float, u: Float) {
        time += dt
        ctl.update(dt, w, h, u)
        if (backPressed() || ctl.clicked(Controls.PAUSE)) {
            st = St.PAUSE; ctl.reset(); saveGame(); return
        }
        if (ctl.clicked(Controls.INV)) { st = St.INV; ctl.reset(); return }
        if (ctl.clicked(Controls.CAM)) thirdPerson = !thirdPerson
        if (creative && ctl.clicked(Controls.FLY)) player.flying = !player.flying
        if (ctl.desktop) player.setSneak(ctl.sneakHeld)
        else if (ctl.clicked(Controls.SNEAK)) player.setSneak(!player.sneaking)
        if (ctl.hotbarTap >= 0) inv.sel = ctl.hotbarTap
        if (ctl.hotbarScroll != 0) inv.sel = ((inv.sel + ctl.hotbarScroll) % 9 + 9) % 9

        // обзор
        val sens = Settings.sensitivity
        player.yaw -= ctl.lookDX * sens
        player.pitch += ctl.lookDY * sens
        if (ctl.down[Controls.LUP]) player.pitch += 90f * dt
        if (ctl.down[Controls.LDOWN]) player.pitch -= 90f * dt
        if (ctl.down[Controls.LLEFT]) player.yaw += 90f * dt
        if (ctl.down[Controls.LRIGHT]) player.yaw -= 90f * dt
        player.pitch = player.pitch.coerceIn(-89f, 89f)
        player.creative = creative

        player.update(dt, ctl.moveY, ctl.moveX, ctl.down[Controls.JUMP], ctl.sprintMode)
        if (player.dead) { st = St.DEAD; ctl.reset(); return }

        // взаимодействие
        computeLook()
        val ex = player.x.toFloat()
        val ey = (player.y + player.eye).toFloat()
        val ez = player.z.toFloat()
        val hit = world.raycast(ex, ey, ez, lookX, lookY, lookZ, 5f)
        val mobHit = mobs.raycast(ex, ey, ez, lookX, lookY, lookZ, 3.6f)
        target = hit
        val gesture = ctl.desktop || Settings.scheme == 0
        val attack = if (gesture) ctl.breakHold else ctl.down[Controls.BREAK]
        val place = if (gesture) ctl.tapped else ctl.clicked(Controls.PLACE)
        val mobFirst = mobHit != null && (hit == null || mobHit.dist < hit.dist)

        if (attack) {
            if (mobFirst && mobHit != null) {
                breakProg = 0f
                atkT -= dt
                if (atkT <= 0f) {
                    atkT = 0.45f
                    mobHit.mob.hurtBy(if (creative) 20 else 3, player.x, player.z)
                }
            } else if (hit != null) {
                val b = world.getBlock(hit.x, hit.y, hit.z)
                if (b.hardness >= 0f) {
                    if (hit.x != bx || hit.y != by || hit.z != bz) { bx = hit.x; by = hit.y; bz = hit.z; breakProg = 0f }
                    val t = if (creative) 0.2f else max(0.05f, b.hardness * 1.5f)
                    breakProg += dt / t
                    if (breakProg >= 1f) {
                        world.setBlock(hit.x, hit.y, hit.z, Block.AIR)
                        if (!creative) inv.add(b.dropped())
                        breakProg = 0f
                    }
                } else breakProg = 0f
            } else breakProg = 0f
        } else {
            breakProg = 0f
            atkT = 0f
        }

        if (place && hit != null && !(mobFirst)) {
            val sel = inv.selected()
            if (sel != null) {
                val px = hit.x + hit.nx
                val py = hit.y + hit.ny
                val pz = hit.z + hit.nz
                val cur = world.getBlock(px, py, pz)
                if (!cur.solid && !intersectsPlayer(px, py, pz, sel)) {
                    world.setBlock(px, py, pz, sel)
                    if (!creative) inv.consumeSel()
                }
            }
        }

        mobs.update(dt, player, dayFactor())
        saveT += dt
        if (saveT > 45f) { saveT = 0f; saveGame() }
    }

    private fun intersectsPlayer(px: Int, py: Int, pz: Int, b: Block): Boolean {
        if (!b.solid) return false
        val hw = 0.3
        return player.x + hw > px && player.x - hw < px + 1 &&
            player.z + hw > pz && player.z - hw < pz + 1 &&
            player.y + player.h > py && player.y < py + 1
    }

    // ------------------------------------------------------------ рендер

    override fun render(delta: Float) {
        if (quit) return
        if (ctl.desktop) Gdx.input.setCursorCatched(st == St.PLAY)
        val dt = min(delta, 0.05f)
        val w = ui.w
        val h = ui.h
        val u = ui.u

        world.update(player.x, player.z, Settings.renderDist)
        world.uploadMeshes(if (st == St.LOADING) 4 else 2)

        when (st) {
            St.LOADING -> {
                if (loadReady()) {
                    if (!fromSave) player.y = world.surfaceY(floor(player.x).toInt(), floor(player.z).toInt()) + 1.0
                    player.vy = 0f
                    st = St.PLAY
                    ctl.reset()
                }
            }
            St.PLAY -> updatePlay(dt, w, h, u)
            St.INV -> if (backPressed() || (ctl.desktop && Gdx.input.isKeyJustPressed(Input.Keys.E))) { st = St.PLAY; ctl.reset() }
            St.PAUSE -> if (backPressed()) { st = St.PLAY; ctl.reset() }
            else -> {}
        }
        if (quit) return

        drawScene()

        val eyeWater = world.getBlock(floor(cam.position.x).toInt(), floor(cam.position.y).toInt(), floor(cam.position.z).toInt()) == Block.WATER
        when (st) {
            St.LOADING -> {
                ui.dim(0.05f, 0.06f, 0.09f, 1f)
                ui.sb.begin()
                ui.text("Generating world...", w / 2, h / 2, 1.3f * u)
                ui.sb.end()
            }
            St.PLAY -> hud.draw(ctl, inv, player, creative, w, h, u, infoText(), eyeWater)
            St.PAUSE -> {
                hud.draw(ctl, inv, player, creative, w, h, u, infoText(), eyeWater)
                ui.dim(0f, 0f, 0f, 0.55f)
                ui.drawButtons(pauseBtns)
                ui.sb.begin(); ui.text("PAUSED", w / 2, h * 0.82f, 1.6f * u); ui.sb.end()
                ui.tapped(pauseBtns)?.onClick?.invoke()
            }
            St.INV -> {
                hud.draw(ctl, inv, player, creative, w, h, u, "", false)
                drawInventory(w, h, u)
            }
            St.DEAD -> {
                hud.draw(ctl, inv, player, creative, w, h, u, "", false)
                ui.dim(0.5f, 0f, 0f, 0.6f)
                ui.drawButtons(deadBtns)
                ui.sb.begin(); ui.text("You died!", w / 2, h * 0.65f, 2f * u); ui.sb.end()
                ui.tapped(deadBtns)?.onClick?.invoke()
            }
        }
    }

    private fun infoText(): String {
        val bio = world.gen.biomeAt(floor(player.x).toInt(), floor(player.z).toInt()).title
        return "FPS " + Gdx.graphics.framesPerSecond +
            "  XYZ " + player.x.toInt() + " " + player.y.toInt() + " " + player.z.toInt() +
            "  " + bio + (if (creative) "  [Creative]" else "  [Survival]")
    }

    private fun drawInventory(w: Float, h: Float, u: Float) {
        ui.dim(0f, 0f, 0f, 0.6f)
        val cell = 56f * u
        if (creative) {
            val cols = 8
            val x0 = (w - cols * cell) / 2
            val top = h * 0.86f
            ui.sr.begin(ShapeRenderer.ShapeType.Filled)
            for (i in palette.indices) {
                val x = x0 + (i % cols) * cell
                val y = top - (i / cols + 1) * cell
                ui.sr.setColor(0.35f, 0.35f, 0.38f, 0.95f)
                ui.sr.rect(x + 2 * u, y + 2 * u, cell - 4 * u, cell - 4 * u)
            }
            ui.sr.end()
            ui.sb.begin()
            ui.sb.setColor(1f, 1f, 1f, 1f)
            for (i in palette.indices) {
                val x = x0 + (i % cols) * cell
                val y = top - (i / cols + 1) * cell
                ui.sb.draw(game.tiles[palette[i].side], x + 8 * u, y + 8 * u, cell - 16 * u, cell - 16 * u)
            }
            ui.text("Creative palette - tap a block to put it in the selected slot", w / 2, h * 0.93f, 0.85f * u)
            ui.sb.end()
            if (Gdx.input.justTouched()) {
                val tx = Gdx.input.x.toFloat()
                val ty = h - Gdx.input.y
                val col = floor((tx - x0) / cell).toInt()
                val row = floor((top - ty) / cell).toInt()
                if (col in 0 until cols && row >= 0) {
                    val i = row * cols + col
                    if (i < palette.size) { inv.block[inv.sel] = palette[i]; inv.count[inv.sel] = 64 }
                } else if (ty >= ctl.hotY0 && ty <= ctl.hotY1 && tx >= ctl.hotX0 && tx < ctl.hotX0 + 9 * ctl.hotS) {
                    inv.sel = ((tx - ctl.hotX0) / ctl.hotS).toInt()
                }
            }
        } else {
            for ((b, r) in recipeBtns) b.enabled = r.canCraft(inv)
            ui.drawButtons(recipeBtns.map { it.first })
            ui.sb.begin(); ui.text("Crafting", w / 2, h * 0.86f, 1.4f * u); ui.sb.end()
            ui.tapped(recipeBtns.map { it.first })?.onClick?.invoke()
            if (Gdx.input.justTouched()) {
                val tx = Gdx.input.x.toFloat()
                val ty = h - Gdx.input.y
                if (ty >= ctl.hotY0 && ty <= ctl.hotY1 && tx >= ctl.hotX0 && tx < ctl.hotX0 + 9 * ctl.hotS) {
                    inv.sel = ((tx - ctl.hotX0) / ctl.hotS).toInt()
                }
            }
        }
        ui.drawButtons(invBtns)
        ui.tapped(invBtns)?.onClick?.invoke()
    }

    private fun drawScene() {
        val dayf = dayFactor()
        val k = ((dayf - 0.15f) / 0.85f).coerceIn(0f, 1f)
        var fr = 0.02f + 0.53f * k
        var fg = 0.03f + 0.72f * k
        var fb = 0.08f + 0.92f * k
        val dusk = (1f - abs(k - 0.35f) / 0.35f).coerceIn(0f, 1f)
        fr += 0.15f * dusk
        fg += 0.05f * dusk

        computeLook()
        val ex = player.x.toFloat()
        val ey = (player.y + player.eye).toFloat()
        val ez = player.z.toFloat()
        var cx = ex
        var cy = ey
        var cz = ez
        if (thirdPerson) {
            val bh = world.raycast(ex, ey, ez, -lookX, -lookY, -lookZ, 4f)
            val dd = if (bh != null) max(0.3f, bh.dist - 0.25f) else 4f
            cx = ex - lookX * dd; cy = ey - lookY * dd; cz = ez - lookZ * dd
        }
        val eyeWater = world.getBlock(floor(cx).toInt(), floor(cy).toInt(), floor(cz).toInt()) == Block.WATER
        val rd = Settings.renderDist
        var fogEnd = rd * 16f - 10f
        var fogStart = fogEnd * 0.55f
        if (eyeWater) {
            fr = 0.05f + 0.05f * k; fg = 0.15f * k + 0.03f; fb = 0.4f * k + 0.08f
            fogStart = 0f; fogEnd = 18f
        }
        Gdx.gl.glClearColor(fr, fg, fb, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT or GL20.GL_DEPTH_BUFFER_BIT)
        if (st == St.LOADING) return

        cam.far = rd * 16f + 48f
        cam.position.set(cx, cy, cz)
        cam.direction.set(lookX, lookY, lookZ)
        cam.up.set(0f, 1f, 0f)
        cam.update()

        Gdx.gl.glDisable(GL20.GL_BLEND)
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST)
        Gdx.gl.glDepthFunc(GL20.GL_LEQUAL)
        Gdx.gl.glEnable(GL20.GL_CULL_FACE)
        Gdx.gl.glCullFace(GL20.GL_BACK)
        renderer.begin(cam, dayf, fogStart, fogEnd, fr, fg, fb)
        val pcx = floor(cam.position.x / 16f).toInt()
        val pcz = floor(cam.position.z / 16f).toInt()
        renderer.drawChunks(world, cam, false, pcx, pcz, rd)

        for (m in mobs.mobs) {
            val exposed = world.isSkyExposed(floor(m.x).toInt(), floor(m.y + 1).toInt(), floor(m.z).toInt())
            val light = if (exposed) dayf else 0.45f
            var tr = 1f; var tg = 1f; var tb = 1f
            if (m.hurt > 0f) { tg = 0.4f; tb = 0.4f }
            var scale = 1f
            if (m.type == MobType.CREEPER && m.fuse > 0f) {
                scale = 1f + m.fuse * 0.15f
                if (((m.fuse * 8f).toInt() % 2) == 1) { tr = 2f; tg = 2f; tb = 2f }
            }
            renderer.drawBody(
                m.parts, m.x.toFloat(), m.y.toFloat(), m.z.toFloat(), m.yaw,
                m.phase, 1f, scale, light, tr, tg, tb
            )
        }
        if (thirdPerson) {
            renderer.drawBody(
                MobModels.get(MobType.PLAYER), player.x.toFloat(), player.y.toFloat(), player.z.toFloat(),
                player.yaw, player.walkPhase, min(1f, player.hSpeed / 4f), 1f, max(dayf, 0.5f), 1f, 1f, 1f
            )
        }
        val t = target
        if (breakProg > 0f && t != null) renderer.drawCrack(bx, by, bz, (breakProg * 10f).toInt())
        renderer.drawChunks(world, cam, true, pcx, pcz, rd)

        if (t != null && st == St.PLAY) {
            val e = 0.004f
            outline.projectionMatrix = cam.combined
            Gdx.gl.glLineWidth(2f)
            outline.begin(ShapeRenderer.ShapeType.Line)
            outline.setColor(0f, 0f, 0f, 1f)
            outline.box(t.x - e, t.y - e, t.z + 1 + e, 1 + 2 * e, 1 + 2 * e, 1 + 2 * e)
            outline.end()
        }
    }
}
