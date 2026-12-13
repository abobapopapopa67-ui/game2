package com.blockcraft.ui

import com.badlogic.gdx.Application
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.InputAdapter
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

class Btn(val id: Int, val label: String, var cx: Float, var cy: Float, var r: Float)

/** Мультитач-управление. Схема 0: джойстик + свайп + тап/удержание. Схема 1: джойстик + крестик + A/B/X/Y. */
class Controls {
    companion object {
        const val JUMP = 1
        const val SNEAK = 2
        const val INV = 3
        const val PAUSE = 4
        const val FLY = 5
        const val CAM = 6
        const val PLACE = 7
        const val BREAK = 8
        const val LUP = 9
        const val LDOWN = 10
        const val LLEFT = 11
        const val LRIGHT = 12
        private const val STICK = 0
        private const val LOOK = 1
        private const val BTN = 2
        private const val HOT = 3
    }

    val btns = ArrayList<Btn>()
    var moveX = 0f
    var moveY = 0f
    var lookDX = 0f
    var lookDY = 0f
    var tapped = false
    var breakHold = false
    var hotbarTap = -1
    var stickActive = false
    var stickCx = 0f
    var stickCy = 0f
    var stickX = 0f
    var stickY = 0f
    var defaultStickX = 100f
    var defaultStickY = 100f

    /** ПК: WASD + мышь. */
    val desktop = Gdx.app.type == Application.ApplicationType.Desktop
    var hotbarScroll = 0
    var sneakHeld = false
    var sprintKey = false
    /** -1 = авто (по стику), 0/1 = клавиатура (Ctrl = бег) */
    val sprintMode: Int get() = if (desktop) (if (sprintKey) 1 else 0) else -1
    private var scrollAcc = 0f

    init {
        if (desktop) {
            Gdx.input.inputProcessor = object : InputAdapter() {
                override fun scrolled(amountX: Float, amountY: Float): Boolean {
                    scrollAcc += amountY
                    return true
                }
            }
        }
    }

    val down = BooleanArray(32)
    private val prev = BooleanArray(32)

    var hotX0 = 0f
    var hotY0 = 0f
    var hotY1 = 0f
    var hotS = 40f

    private val role = IntArray(10) { -1 }
    private val rid = IntArray(10)
    private val lx = FloatArray(10)
    private val ly = FloatArray(10)
    private val t0 = FloatArray(10)
    private val moved = FloatArray(10)
    private var time = 0f

    fun clicked(id: Int) = down[id] && !prev[id]

    fun reset() {
        for (i in 0 until 10) role[i] = -1
        for (i in 0 until 32) { down[i] = false; prev[i] = false }
        moveX = 0f; moveY = 0f; lookDX = 0f; lookDY = 0f
        tapped = false; breakHold = false; hotbarTap = -1; stickActive = false
    }

    fun layout(w: Float, h: Float, u: Float, scheme: Int, creative: Boolean) {
        btns.clear()
        hotS = 44f * u
        hotX0 = (w - 9 * hotS) / 2
        hotY0 = 8f * u
        hotY1 = hotY0 + hotS
        defaultStickX = 120f * u
        defaultStickY = 120f * u
        if (desktop) return
        btns.add(Btn(PAUSE, "II", w - 34 * u, h - 34 * u, 24 * u))
        btns.add(Btn(INV, "INV", w - 92 * u, h - 34 * u, 24 * u))
        btns.add(Btn(CAM, "CAM", w - 150 * u, h - 34 * u, 24 * u))
        if (creative) btns.add(Btn(FLY, "FLY", w - 208 * u, h - 34 * u, 24 * u))
        if (scheme == 0) {
            btns.add(Btn(JUMP, "JUMP", w - 90 * u, 95 * u, 48 * u))
            btns.add(Btn(SNEAK, "SNK", w - 205 * u, 62 * u, 32 * u))
        } else {
            val cx = w - 340 * u
            val cy = 125 * u
            val d = 62 * u
            btns.add(Btn(LUP, "^", cx, cy + d, 30 * u))
            btns.add(Btn(LDOWN, "v", cx, cy - d, 30 * u))
            btns.add(Btn(LLEFT, "<", cx - d, cy, 30 * u))
            btns.add(Btn(LRIGHT, ">", cx + d, cy, 30 * u))
            val ax = w - 105 * u
            val ay = 130 * u
            btns.add(Btn(JUMP, "A", ax, ay - d, 30 * u))
            btns.add(Btn(PLACE, "B", ax + d, ay, 30 * u))
            btns.add(Btn(BREAK, "X", ax - d, ay, 30 * u))
            btns.add(Btn(SNEAK, "Y", ax, ay + d, 30 * u))
        }
    }

    private fun updateDesktop() {
        val inp = Gdx.input
        var dx = inp.deltaX.toFloat()
        var dy = inp.deltaY.toFloat()
        if (abs(dx) > 300f) dx = 0f
        if (abs(dy) > 300f) dy = 0f
        val caught = inp.isCursorCatched
        if (caught) { lookDX = dx; lookDY = -dy }
        var f = 0f
        var s = 0f
        if (inp.isKeyPressed(Input.Keys.W)) f += 1f
        if (inp.isKeyPressed(Input.Keys.S)) f -= 1f
        if (inp.isKeyPressed(Input.Keys.D)) s += 1f
        if (inp.isKeyPressed(Input.Keys.A)) s -= 1f
        val l = sqrt(f * f + s * s)
        if (l > 0f) { moveX = s / l; moveY = f / l }
        sprintKey = inp.isKeyPressed(Input.Keys.CONTROL_LEFT)
        sneakHeld = inp.isKeyPressed(Input.Keys.SHIFT_LEFT)
        breakHold = caught && inp.isButtonPressed(Input.Buttons.LEFT)
        tapped = caught && inp.isButtonJustPressed(Input.Buttons.RIGHT)
        down[JUMP] = inp.isKeyPressed(Input.Keys.SPACE)
        down[PAUSE] = inp.isKeyPressed(Input.Keys.ESCAPE)
        down[INV] = inp.isKeyPressed(Input.Keys.E)
        down[CAM] = inp.isKeyPressed(Input.Keys.F5)
        down[FLY] = inp.isKeyPressed(Input.Keys.F)
        for (i in 0 until 9) if (inp.isKeyJustPressed(Input.Keys.NUM_1 + i)) hotbarTap = i
        hotbarScroll = if (scrollAcc > 0.5f) 1 else if (scrollAcc < -0.5f) -1 else 0
        scrollAcc = 0f
    }

    fun update(dt: Float, w: Float, h: Float, u: Float) {
        for (i in 0 until 32) { prev[i] = down[i]; down[i] = false }
        moveX = 0f; moveY = 0f; lookDX = 0f; lookDY = 0f
        tapped = false; breakHold = false; hotbarTap = -1; stickActive = false
        time += dt
        hotbarScroll = 0
        if (desktop) { updateDesktop(); return }

        for (i in 0 until 10) {
            if (!Gdx.input.isTouched(i)) {
                if (role[i] == LOOK && time - t0[i] < 0.25f && moved[i] < 18f * u) tapped = true
                role[i] = -1
                continue
            }
            val tx = Gdx.input.getX(i).toFloat()
            val ty = h - Gdx.input.getY(i)
            if (role[i] == -1) {
                var r = -1
                for (b in btns) {
                    if (hypot(tx - b.cx, ty - b.cy) <= b.r * 1.15f) { r = BTN; rid[i] = b.id; break }
                }
                if (r == -1 && ty >= hotY0 && ty <= hotY1 && tx >= hotX0 && tx < hotX0 + 9 * hotS) {
                    r = HOT
                    rid[i] = ((tx - hotX0) / hotS).toInt()
                    hotbarTap = rid[i]
                }
                if (r == -1) r = if (tx < w * 0.42f && ty < h * 0.75f) STICK else LOOK
                role[i] = r
                lx[i] = tx; ly[i] = ty
                t0[i] = time
                moved[i] = 0f
                if (r == STICK) { stickCx = tx; stickCy = ty }
            }
            when (role[i]) {
                STICK -> {
                    var dx = (tx - stickCx) / (70f * u)
                    var dy = (ty - stickCy) / (70f * u)
                    val l = sqrt(dx * dx + dy * dy)
                    if (l > 1f) { dx /= l; dy /= l }
                    if (l < 0.12f) { dx = 0f; dy = 0f }
                    moveX = dx; moveY = dy
                    stickX = dx; stickY = dy
                    stickActive = true
                }
                LOOK -> {
                    lookDX += tx - lx[i]
                    lookDY += ty - ly[i]
                    moved[i] += abs(tx - lx[i]) + abs(ty - ly[i])
                    lx[i] = tx; ly[i] = ty
                    if (time - t0[i] > 0.35f && moved[i] < 30f * u) breakHold = true
                }
                BTN -> down[rid[i]] = true
            }
        }
    }
}
