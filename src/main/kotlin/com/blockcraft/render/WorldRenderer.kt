package com.blockcraft.render

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Camera
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.GdxRuntimeException
import com.blockcraft.blocks.T
import com.blockcraft.entities.Part
import com.blockcraft.world.World
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin

private const val VS = """
attribute vec3 a_position;
attribute vec2 a_texCoord0;
attribute vec2 a_light;
uniform mat4 u_proj;
uniform mat4 u_model;
uniform vec3 u_cam;
varying vec2 v_uv;
varying vec2 v_light;
varying float v_dist;
void main() {
    vec4 wp = u_model * vec4(a_position, 1.0);
    v_uv = a_texCoord0;
    v_light = a_light;
    v_dist = length(wp.xyz - u_cam);
    gl_Position = u_proj * wp;
}
"""

private const val FS = """
#ifdef GL_ES
precision mediump float;
#endif
uniform sampler2D u_tex;
uniform vec3 u_fogColor;
uniform float u_fogStart;
uniform float u_fogEnd;
uniform float u_day;
uniform float u_alpha;
uniform vec3 u_tint;
varying vec2 v_uv;
varying vec2 v_light;
varying float v_dist;
void main() {
    vec4 c = texture2D(u_tex, v_uv);
    if (c.a < 0.5) discard;
    float l = max(v_light.x * u_day, v_light.y);
    vec3 col = c.rgb * l * u_tint;
    float f = clamp((v_dist - u_fogStart) / (u_fogEnd - u_fogStart), 0.0, 1.0);
    col = mix(col, u_fogColor, f);
    gl_FragColor = vec4(col, c.a * u_alpha);
}
"""

class WorldRenderer(private val atlas: Texture) {
    val shader: ShaderProgram
    private val model = Matrix4()
    private val identity = Matrix4()
    private val crack = arrayOfNulls<Mesh>(10)
    private var day = 1f

    init {
        ShaderProgram.pedantic = false
        shader = ShaderProgram(VS, FS)
        if (!shader.isCompiled) throw GdxRuntimeException("Shader error: " + shader.log)
        for (s in 0 until 10) {
            val buf = Mesher.FBuf()
            for (f in 0 until 6) Mesher.quad(buf, f, T.CRACK0 + s, 0f, 0f, 0f, 1f, 1f, 1f, 1f, 1f, 0f)
            val m = Mesh(true, buf.n / 7, 0, World.ATTRS)
            m.setVertices(buf.a, 0, buf.n)
            crack[s] = m
        }
    }

    fun begin(cam: Camera, dayF: Float, fogStart: Float, fogEnd: Float, fr: Float, fg: Float, fb: Float) {
        day = dayF
        shader.bind()
        atlas.bind(0)
        shader.setUniformi("u_tex", 0)
        shader.setUniformMatrix("u_proj", cam.combined)
        shader.setUniformMatrix("u_model", identity)
        shader.setUniformf("u_cam", cam.position)
        shader.setUniformf("u_day", dayF)
        shader.setUniformf("u_fogStart", fogStart)
        shader.setUniformf("u_fogEnd", fogEnd)
        shader.setUniformf("u_fogColor", fr, fg, fb)
        shader.setUniformf("u_alpha", 1f)
        shader.setUniformf("u_tint", 1f, 1f, 1f)
    }

    fun drawChunks(world: World, cam: Camera, water: Boolean, pcx: Int, pcz: Int, radius: Int) {
        if (water) {
            Gdx.gl.glEnable(GL20.GL_BLEND)
            Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
            shader.setUniformf("u_alpha", 0.72f)
        }
        for (c in world.chunks.values) {
            val m = (if (water) c.waterMesh else c.solidMesh) ?: continue
            if (abs(c.cx - pcx) > radius || abs(c.cz - pcz) > radius) continue
            val cx = c.cx * 16 + 8f
            val cz = c.cz * 16 + 8f
            if (!cam.frustum.boundsInFrustum(cx, World.H / 2f, cz, 8f, World.H / 2f, 8f)) continue
            m.render(shader, GL20.GL_TRIANGLES)
        }
        if (water) {
            shader.setUniformf("u_alpha", 1f)
            Gdx.gl.glDisable(GL20.GL_BLEND)
        }
    }

    fun drawCrack(x: Int, y: Int, z: Int, stage: Int) {
        model.idt().translate(x + 0.5f, y + 0.5f, z + 0.5f).scale(1.004f, 1.004f, 1.004f).translate(-0.5f, -0.5f, -0.5f)
        shader.setUniformMatrix("u_model", model)
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        crack[stage.coerceIn(0, 9)]!!.render(shader, GL20.GL_TRIANGLES)
        Gdx.gl.glDisable(GL20.GL_BLEND)
        shader.setUniformMatrix("u_model", identity)
    }

    /** Рисует существо из частей-боксов. */
    fun drawBody(
        parts: List<Part>, x: Float, y: Float, z: Float, yaw: Float,
        phase: Float, amp: Float, scale: Float, light: Float,
        tr: Float, tg: Float, tb: Float
    ) {
        shader.setUniformf("u_day", light)
        shader.setUniformf("u_tint", tr, tg, tb)
        for (p in parts) {
            val ang = p.base + p.swing * sin(phase) * 45f * amp
            model.idt().translate(x, y, z).rotate(Vector3.Y, yaw).scale(scale, scale, scale)
                .translate(p.px, p.py, p.pz).rotate(Vector3.X, ang)
            shader.setUniformMatrix("u_model", model)
            p.mesh.render(shader, GL20.GL_TRIANGLES)
        }
        shader.setUniformMatrix("u_model", identity)
        shader.setUniformf("u_day", day)
        shader.setUniformf("u_tint", 1f, 1f, 1f)
    }

    fun dispose() {
        shader.dispose()
        for (m in crack) m?.dispose()
    }
}
