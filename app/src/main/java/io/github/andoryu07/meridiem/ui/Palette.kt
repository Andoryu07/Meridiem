package io.github.andoryu07.meridiem.ui

import io.github.andoryu07.meridiem.core.TimeBand

/** Colors as ARGB ints, shared by Compose, widgets and notifications. */
data class BandColors(
    val top: Int,
    val bottom: Int,
    /** Text and glyphs drawn on top of the gradient. */
    val ink: Int,
    /** The band's color as text on a plain surface. */
    val onLight: Int,
    val onDark: Int,
)

fun argb(hex: Long): Int = hex.toInt()

val TimeBand.colors: BandColors
    get() = when (this) {
        TimeBand.DAWN -> BandColors(argb(0xFFFFB08F), argb(0xFFFF7F93), argb(0xFF4A1026), argb(0xFFB03A55), argb(0xFFFFA59B))
        TimeBand.MIDDAY -> BandColors(argb(0xFF86D3F7), argb(0xFF3FA6E6), argb(0xFF05273C), argb(0xFF0F6CA6), argb(0xFF7CCBF5))
        TimeBand.GOLDEN -> BandColors(argb(0xFFFFD66E), argb(0xFFF7A233), argb(0xFF3F2300), argb(0xFF935400), argb(0xFFFFC862))
        TimeBand.DUSK -> BandColors(argb(0xFFE2679F), argb(0xFF8A4AC2), argb(0xFFFFFFFF), argb(0xFF9A3A92), argb(0xFFEE9ACB))
        TimeBand.NIGHT -> BandColors(argb(0xFF5262C4), argb(0xFF2A347F), argb(0xFFFFFFFF), argb(0xFF3F4CA8), argb(0xFFA5B0F5))
        TimeBand.ANYTIME -> BandColors(argb(0xFFD3DAE6), argb(0xFFA9B4C8), argb(0xFF232A45), argb(0xFF55607C), argb(0xFFB7C0D6))
    }

/** Sky gradient by minute of day. Tops stay dark enough for white text all day. */
object SkyColors {
    private class Key(val minute: Int, val top: Int, val middle: Int, val bottom: Int)

    private val keys = listOf(
        Key(0, argb(0xFF0A0F2C), argb(0xFF161E4E), argb(0xFF2A3472)),
        Key(270, argb(0xFF141A4A), argb(0xFF2F2F72), argb(0xFF5F4A8E)),
        Key(360, argb(0xFF343A80), argb(0xFF9A5F97), argb(0xFFFF9E85)),
        Key(480, argb(0xFF1F5C9E), argb(0xFF4E95C9), argb(0xFFF7C5A4)),
        Key(600, argb(0xFF13609F), argb(0xFF2F8BCB), argb(0xFF8ED0F2)),
        Key(840, argb(0xFF15609E), argb(0xFF3D8FC6), argb(0xFFAED9EC)),
        Key(1000, argb(0xFF2A4F8F), argb(0xFF8A7FA5), argb(0xFFFFBE69)),
        Key(1110, argb(0xFF33306F), argb(0xFFA84D86), argb(0xFFFF8F62)),
        Key(1230, argb(0xFF211F5A), argb(0xFF533580), argb(0xFFB0528F)),
        Key(1330, argb(0xFF0F1438), argb(0xFF1E2559), argb(0xFF3A3A7E)),
        Key(1440, argb(0xFF0A0F2C), argb(0xFF161E4E), argb(0xFF2A3472)),
    )

    fun at(minute: Float): IntArray {
        val m = minute.coerceIn(0f, 1440f)
        val i = keys.indexOfLast { it.minute <= m }.coerceIn(0, keys.size - 2)
        val a = keys[i]
        val b = keys[i + 1]
        val t = (m - a.minute) / (b.minute - a.minute)
        return intArrayOf(mix(a.top, b.top, t), mix(a.middle, b.middle, t), mix(a.bottom, b.bottom, t))
    }

    fun mix(a: Int, b: Int, t: Float): Int {
        fun part(shift: Int): Int {
            val x = (a ushr shift) and 0xFF
            val y = (b ushr shift) and 0xFF
            return (x + (y - x) * t).toInt().coerceIn(0, 255) shl shift
        }
        return part(24) or part(16) or part(8) or part(0)
    }
}
