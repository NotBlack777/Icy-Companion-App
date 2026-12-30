package dev.hub.app.theme

import kotlinx.serialization.Serializable

/**
 * One background effect layer chosen by a theme pack. Packs only pick a built-in effect and tune
 * four numbers; the drawing code lives in Hub, so packs stay data only.
 */
@Serializable
data class EffectSpec(
    /** One of [EffectTypes.ALL]; unknown names are ignored so newer packs still load. */
    val type: String = "",
    /** `#RRGGBB`, or empty to use the pack's accent color. */
    val color: String = "",
    /** Multiplier for the effect's own pace, clamped to 0..3. 0 freezes the motion. */
    val speed: Float = 1f,
    /** Fraction of the effect's particle budget, clamped to 0..1. */
    val density: Float = 0.5f,
    /** Layer opacity, clamped to 0..1. */
    val opacity: Float = 0.4f,
)

/** The built-in effect names and the hard limits every pack is held to. */
object EffectTypes {
    const val GRADIENT = "gradient"
    const val AURORA = "aurora"
    const val PARTICLES = "particles"
    const val SNOW = "snow"
    const val RAIN = "rain"
    const val STARS = "stars"
    const val BUBBLES = "bubbles"
    const val WAVES = "waves"
    const val MATRIX = "matrix"
    const val GRID = "grid"

    /** Max effect layers a pack may ask for. */
    const val MAX_LAYERS = 3

    /** Hard cap for any single effect's particle count. */
    const val MAX_PARTICLES = 80

    const val SPEED_MAX = 3f
    const val DENSITY_MAX = 1f
    const val OPACITY_MAX = 1f

    val ALL: Set<String> = setOf(
        GRADIENT, AURORA, PARTICLES, SNOW, RAIN, STARS, BUBBLES, WAVES, MATRIX, GRID,
    )
}

/**
 * Validates a pack's `effects` list: at most [EffectTypes.MAX_LAYERS] layers, known types only,
 * hex colors only and every number clamped. Unknown effect types are dropped so a newer pack still
 * loads on an older Hub, the same way unknown JSON fields are ignored.
 */
internal fun normalizeEffects(raw: List<EffectSpec>, fallbackColor: String): List<EffectSpec> {
    if (raw.size > EffectTypes.MAX_LAYERS) {
        throw ThemePackInvalid(
            "A theme may use at most ${EffectTypes.MAX_LAYERS} background effects (it asks for ${raw.size}).",
        )
    }
    return raw.mapNotNull { effect ->
        val type = effect.type.trim().lowercase()
        if (type.isEmpty()) return@mapNotNull null
        if (type !in EffectTypes.ALL) return@mapNotNull null
        val color = effect.color.trim().let { text ->
            if (text.isEmpty()) {
                fallbackColor
            } else {
                if (ThemePacks.rgb(text) == null) {
                    throw ThemePackInvalid(
                        "The $type effect color must be a hex color like #1A2B3C (it is \"$text\").",
                    )
                }
                "#" + text.substring(1).uppercase()
            }
        }
        EffectSpec(
            type = type,
            color = color,
            speed = clampFloat(effect.speed, 0f, EffectTypes.SPEED_MAX, 1f),
            density = clampFloat(effect.density, 0f, EffectTypes.DENSITY_MAX, 0.5f),
            opacity = clampFloat(effect.opacity, 0f, EffectTypes.OPACITY_MAX, 0.4f),
        )
    }
}

private fun clampFloat(value: Float, min: Float, max: Float, fallback: Float): Float =
    if (value.isNaN()) fallback else value.coerceIn(min, max)
