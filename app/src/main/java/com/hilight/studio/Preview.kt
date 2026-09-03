package com.hilight.studio

import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin

/**
 * On-screen mirror of the helper's renderer, so the UI can show what the LEDs will do without
 * touching the hardware. Kept deliberately in step with HiLightHelper.render().
 */
object Renderer {

    fun frame(pattern: Pattern, tMs: Long, cfg: Ambient, colorOverride: Int? = null): IntArray {
        val n = LED_COUNT
        val out = IntArray(n)
        val base = colorOverride ?: cfg.color
        val speed = max(60, cfg.speedMs).toLong()
        val t = tMs

        when (pattern) {
            Pattern.OFF -> Unit
            Pattern.SOLID -> for (i in 0 until n) out[i] = base
            Pattern.CUSTOM -> for (i in 0 until n) out[i] = cfg.perLed[i % cfg.perLed.size]
            Pattern.GRADIENT -> for (i in 0 until n)
                out[i] = mix(base, cfg.secondColor, i.toDouble() / (n - 1))

            Pattern.BREATHE -> {
                val phase = (t % speed) / speed.toDouble()
                val k = (1 - cos(phase * 2 * PI)) / 2
                for (i in 0 until n) out[i] = scale(base, 0.05 + 0.95 * k)
            }

            Pattern.BLINK -> {
                if ((t % speed) < speed / 2) for (i in 0 until n) out[i] = base
            }

            Pattern.PULSE -> {
                val phase = (t % speed) / speed.toDouble()
                val k = if (phase < 0.12) phase / 0.12 else exp(-(phase - 0.12) * 5)
                for (i in 0 until n) out[i] = scale(base, k)
            }

            Pattern.CHASE -> {
                val head = ((t / max(1, speed / n)) % n).toInt()
                for (i in 0 until n) out[i] = if (i == head) base else 0xFF000000.toInt()
            }

            Pattern.CHARGE_FILL -> {
                // Fills upward from bottom LED 4 to top LED 0 across 5 layers (single fill, holds full)
                val phase = (t / speed.toDouble()).coerceIn(0.0, 1.0)
                val fillPos = phase * 5.0
                for (i in 0 until n) {
                    val layer = when (i) {
                        4 -> 0
                        3, 5 -> 1
                        2, 6 -> 2
                        1, 7 -> 3
                        else -> 4
                    }
                    val diff = fillPos - layer
                    out[i] = when {
                        diff >= 1.0 -> base
                        diff > 0.0 -> scale(base, diff)
                        else -> 0xFF000000.toInt()
                    }
                }
            }

            Pattern.CHARGE_DRAIN -> {
                // Reverse of CHARGE_FILL: drains downward from top LED 0 to bottom LED 4 across 5 layers
                val phase = (t / speed.toDouble()).coerceIn(0.0, 1.0)
                val drainPos = phase * 5.0
                for (i in 0 until n) {
                    val drainLayer = when (i) {
                        0 -> 0
                        1, 7 -> 1
                        2, 6 -> 2
                        3, 5 -> 3
                        else -> 4
                    }
                    val diff = drainPos - drainLayer
                    out[i] = when {
                        diff >= 1.0 -> 0xFF000000.toInt()
                        diff > 0.0 -> scale(base, 1.0 - diff)
                        else -> base
                    }
                }
            }

            Pattern.COMET -> {
                val pos = (t % speed) / speed.toDouble() * n
                for (i in 0 until n) {
                    var d = pos - i
                    if (d < 0) d += n
                    out[i] = scale(base, max(0.0, 1 - d / 3.0))
                }
            }

            Pattern.WAVE -> {
                val phase = (t % speed) / speed.toDouble()
                for (i in 0 until n) {
                    val k = (1 + sin(2 * PI * (phase + i.toDouble() / n))) / 2
                    out[i] = scale(base, 0.08 + 0.92 * k)
                }
            }

            Pattern.RAINBOW -> {
                val phase = (t % speed) / speed.toDouble()
                for (i in 0 until n) {
                    val h = (phase + if (cfg.rainbowSpread) i.toDouble() / n else 0.0) * 360.0
                    out[i] = hsv((h % 360).toFloat())
                }
            }

            Pattern.STROBE -> {
                val phase = (t % speed) / speed.toDouble()
                var k = 0.0
                if (phase in 0.0..<0.28) {
                    val p = phase / 0.28
                    k = sin(PI * p)
                } else if (phase in 0.28..<0.56) {
                    val p = (phase - 0.28) / 0.28
                    k = sin(PI * p) * 0.85
                }
                for (i in 0 until n) {
                    out[i] = scale(base, 0.05 + 0.70 * (k * k))
                }
            }

            Pattern.RANDOM -> {
                // deterministic stand-in so the preview animates without flickering randomly
                val step = t / max(120, cfg.randomIntervalMs).toLong()
                for (i in 0 until n) {
                    val seed = if (cfg.randomPerLed) step * 31 + i else step
                    out[i] = hsv(((seed * 47) % 360).toFloat(), cfg.randomSaturation)
                }
            }
        }

        val b = cfg.brightness.toDouble()
        if (b < 1.0) for (i in 0 until n) out[i] = scale(out[i], b)
        return out
    }

    fun scale(color: Int, k: Double): Int {
        val kk = k.coerceIn(0.0, 1.0)
        val r = (((color shr 16) and 0xFF) * kk).toInt()
        val g = (((color shr 8) and 0xFF) * kk).toInt()
        val b = ((color and 0xFF) * kk).toInt()
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun mix(a: Int, b: Int, k: Double): Int {
        val kk = k.coerceIn(0.0, 1.0)
        val r = (((a shr 16) and 0xFF) * (1 - kk) + ((b shr 16) and 0xFF) * kk).toInt()
        val g = (((a shr 8) and 0xFF) * (1 - kk) + ((b shr 8) and 0xFF) * kk).toInt()
        val bl = ((a and 0xFF) * (1 - kk) + (b and 0xFF) * kk).toInt()
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
    }

    fun hsv(h: Float, s: Float = 1f, v: Float = 1f): Int {
        val c = v * s
        val x = c * (1 - abs((h / 60f) % 2 - 1))
        val m = v - c
        val (r, g, b) = when (((h / 60).toInt()) % 6) {
            0 -> Triple(c, x, 0f)
            1 -> Triple(x, c, 0f)
            2 -> Triple(0f, c, x)
            3 -> Triple(0f, x, c)
            4 -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return (0xFF shl 24) or
            (((r + m) * 255).toInt() shl 16) or
            (((g + m) * 255).toInt() shl 8) or
            ((b + m) * 255).toInt()
    }
}
