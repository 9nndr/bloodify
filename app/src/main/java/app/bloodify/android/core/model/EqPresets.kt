package app.bloodify.android.core.model

/**
 * Exact parity with Bloodify's 10-band equalizer frequencies and all 12 built-in presets
 * from `sound/eq/presets.blood`.
 */
object EqPresets {
    val bandLabels = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

    val all: List<Pair<String, EqCurve>> = listOf(
        "flat" to EqCurve(true, 0.0f, listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f), "flat"),
        "bass" to EqCurve(true, -3.0f, listOf(5.0f, 5.0f, 4.0f, 2.5f, 0.5f, 0f, 0f, 0f, 0f, 0f), "bass"),
        "less-bass" to EqCurve(true, 0.0f, listOf(-6.0f, -5.0f, -4.0f, -2.0f, -0.5f, 0f, 0f, 0f, 0f, 0f), "less-bass"),
        "vocal" to EqCurve(true, -2.0f, listOf(-3.0f, -3.0f, -2.0f, 0f, 2.0f, 3.5f, 4.0f, 3.0f, 1.0f, 0f), "vocal"),
        "treble" to EqCurve(true, -3.0f, listOf(0f, 0f, 0f, 0f, 0f, 0.5f, 2.0f, 3.5f, 5.0f, 5.0f), "treble"),
        "loud" to EqCurve(true, -3.0f, listOf(5.0f, 4.0f, 2.0f, 0f, -1.0f, -1.0f, 0f, 2.0f, 4.0f, 5.0f), "loud"),
        "rock" to EqCurve(true, -2.5f, listOf(4.0f, 3.5f, 2.0f, 0f, -1.0f, -0.5f, 1.0f, 2.5f, 3.5f, 3.5f), "rock"),
        "electronic" to EqCurve(true, -2.5f, listOf(4.5f, 4.0f, 1.5f, 0f, -1.5f, 1.0f, 0.5f, 1.5f, 3.5f, 4.0f), "electronic"),
        "acoustic" to EqCurve(true, -2.0f, listOf(2.5f, 2.5f, 2.0f, 0.5f, 1.0f, 1.0f, 2.0f, 2.5f, 2.0f, 1.0f), "acoustic"),
        "classical" to EqCurve(true, -1.5f, listOf(2.5f, 2.0f, 1.5f, 1.0f, -0.5f, -0.5f, 0f, 1.5f, 2.0f, 2.5f), "classical"),
        "podcast" to EqCurve(true, -2.0f, listOf(-8.0f, -5.0f, -1.0f, 0f, 1.0f, 3.0f, 4.0f, 2.5f, 0f, -2.0f), "podcast"),
        "night" to EqCurve(true, -3.0f, listOf(-8.0f, -6.0f, -3.0f, 0f, 1.0f, 1.5f, 1.5f, 0f, -2.0f, -3.0f), "night")
    )

    fun displayName(key: String): String = when (key) {
        "less-bass" -> "Less Bass"
        "custom" -> "Custom"
        else -> key.replaceFirstChar { it.uppercase() }
    }

    fun byName(name: String): EqCurve? = all.firstOrNull { it.first == name }?.second
}
