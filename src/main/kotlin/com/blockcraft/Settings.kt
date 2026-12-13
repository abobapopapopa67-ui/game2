package com.blockcraft

import com.badlogic.gdx.Gdx

object Settings {
    /** градусов поворота на пиксель свайпа */
    var sensitivity = 0.18f
    /** дальность прорисовки в чанках: 4 / 6 / 8 */
    var renderDist = 6
    /** 0 = жесты (свайп/тап/удержание), 1 = кнопки + крестик */
    var scheme = 0

    fun load() {
        val p = Gdx.app.getPreferences("blockcraft")
        sensitivity = p.getFloat("sens", 0.18f)
        renderDist = p.getInteger("rd", 6)
        scheme = p.getInteger("scheme", 0)
    }

    fun save() {
        val p = Gdx.app.getPreferences("blockcraft")
        p.putFloat("sens", sensitivity)
        p.putInteger("rd", renderDist)
        p.putInteger("scheme", scheme)
        p.flush()
    }
}
