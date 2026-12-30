package dev.hub.app.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/**
 * A theme pack: colors and shapes only, never code. Packs are data files the Store links to, so
 * everything here is validated before it can reach the color scheme.
 */
@Serializable
data class ThemeColors(
    val background: String = "",
    val surface: String = "",
    val card: String = "",
    val text: String = "",
    val textSecondary: String = "",
    val accent: String = "",
    val onAccent: String = "",
)

/** Corner radii in density-independent pixels, clamped to 0..32. */
@Serializable
data class ThemeShape(
    val cardRadius: Int = ThemePacks.DEFAULT_CARD_RADIUS,
    val buttonRadius: Int = ThemePacks.DEFAULT_BUTTON_RADIUS,
)

/** Card outline width in density-independent pixels, clamped to 0..4. */
@Serializable
data class ThemeBorder(val width: Int = 0)

@Serializable
data class ThemePack(
    val name: String = "",
    val author: String = "",
    val version: String = "",
    val dark: Boolean = true,
    /** 1 for the original pack (colors + shape + border), 2 when [tokens] are supplied. */
    val format: Int = 1,
    val colors: ThemeColors = ThemeColors(),
    val shape: ThemeShape = ThemeShape(),
    val border: ThemeBorder = ThemeBorder(),
    /** Format v2 tokens for every UI element. v1 packs get normalized defaults derived from [colors]. */
    val tokens: ThemeTokens = ThemeTokens(),
    /** Built-in background effect layers (at most 3). Packs pick and tune them; code stays in Hub. */
    val effects: List<EffectSpec> = emptyList(),
)

/** A rejected pack, with a message that can be shown to the user as-is. */
class ThemePackInvalid(message: String) : Exception(message)

/**
 * Parsing and validation for format v1 packs (see `docs/THEMES.md`). Unknown JSON fields are
 * ignored; every value Hub understands is checked, clamped or refused here.
 */
object ThemePacks {

    const val MAX_BYTES = 64 * 1024
    const val MAX_RADIUS = 32
    const val MAX_BORDER = 4
    /** Id of the theme saved by the in-app customizer. */
    const val CUSTOM_ID = "custom"
    const val DEFAULT_CARD_RADIUS = 16
    const val DEFAULT_BUTTON_RADIUS = 12
    const val MIN_CONTRAST = 4.5
    const val MIN_UI_CONTRAST = 3.0

    private const val MAX_NAME_CHARS = 60
    private const val MAX_AUTHOR_CHARS = 60
    private const val MAX_VERSION_CHARS = 24

    internal val json = Json { ignoreUnknownKeys = true }

    /** Parses and validates [text] (at most [MAX_BYTES] bytes). Throws [ThemePackInvalid]. */
    fun parse(text: String): ThemePack {
        if (text.toByteArray(Charsets.UTF_8).size > MAX_BYTES) {
            throw ThemePackInvalid("The theme is larger than 64 KB.")
        }
        val raw = try {
            json.decodeFromString(ThemePack.serializer(), text)
        } catch (_: Exception) {
            throw ThemePackInvalid("That file is not a theme. Check that it is a theme JSON file.")
        }
        return validate(raw)
    }

    /** Checks one pack and returns the normalized copy (trimmed strings, clamped numbers). */
    private fun validate(raw: ThemePack): ThemePack {
        val name = requireText("name", raw.name, MAX_NAME_CHARS)
        val author = raw.author.trim().let { text ->
            if (text.length > MAX_AUTHOR_CHARS) throw ThemePackInvalid("The author name is too long.")
            if (looksLikeCode(text)) throw ThemePackInvalid("The author may not contain a link, a script or a file path.")
            text
        }
        val version = requireText("version", raw.version, MAX_VERSION_CHARS)
        val colors = ThemeColors(
            background = requireColor("background", raw.colors.background),
            surface = requireColor("surface", raw.colors.surface),
            card = requireColor("card", raw.colors.card),
            text = requireColor("text", raw.colors.text),
            textSecondary = requireColor("textSecondary", raw.colors.textSecondary),
            accent = requireColor("accent", raw.colors.accent),
            onAccent = requireColor("onAccent", raw.colors.onAccent),
        )
        val ratio = contrastRatio(colors.text, colors.background)
        if (ratio < MIN_CONTRAST) {
            throw ThemePackInvalid(
                "The text color is too hard to read on the background " +
                    "(${"%.1f".format(ratio)}:1, needs ${MIN_CONTRAST}:1). Darken or lighten one of them.",
            )
        }
        val shape = ThemeShape(
            cardRadius = raw.shape.cardRadius.coerceIn(0, MAX_RADIUS),
            buttonRadius = raw.shape.buttonRadius.coerceIn(0, MAX_RADIUS),
        )
        val border = ThemeBorder(raw.border.width.coerceIn(0, MAX_BORDER))
        // A v1 pack has no tokens block; a v2 pack (format 2 or any token supplied) uses them.
        // Unknown future formats are treated as v2 so newer packs keep loading.
        val tokensSupplied = raw.format >= 2 || !raw.tokens.looksAbsent()
        val tokens = normalizeTokens(
            raw = raw.tokens,
            base = colors,
            shape = shape,
            border = border,
            dark = raw.dark,
            tokensSupplied = tokensSupplied,
        )
        val effects = normalizeEffects(raw.effects, colors.accent)
        return raw.copy(
            name = name,
            author = author,
            version = version,
            format = if (tokensSupplied || effects.isNotEmpty()) 2 else 1,
            colors = colors,
            shape = shape,
            border = border,
            tokens = tokens,
            effects = effects,
        )
    }

    /** Validates and normalizes an in-memory pack, such as one built by the theme customizer. */
    fun validatePack(pack: ThemePack): ThemePack = validate(pack)
    fun id(name: String, suppliedId: String? = null): String {
        val supplied = suppliedId?.trim()?.lowercase().orEmpty()
        if (supplied.matches(ID_PATTERN)) return supplied
        val derived = name.lowercase()
            .map { if (it.isLetterOrDigit()) it else '-' }
            .joinToString("")
            .trim('-')
            .replace(Regex("-{2,}"), "-")
            .take(64)
            .trim('-')
        return derived.ifEmpty { "theme" }
    }

    /** WCAG contrast between two `#RRGGBB` colors. */
    fun contrastRatio(foreground: String, background: String): Double {
        val a = luminance(foreground)
        val b = luminance(background)
        return (max(a, b) + 0.05) / (min(a, b) + 0.05)
    }

    private fun luminance(hex: String): Double {
        val rgb = rgb(hex) ?: return 0.0
        fun channel(value: Int): Double {
            val c = value / 255.0
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(rgb[0]) + 0.7152 * channel(rgb[1]) + 0.0722 * channel(rgb[2])
    }

    private fun requireText(label: String, value: String, maxChars: Int): String {
        val text = value.trim()
        if (text.isEmpty()) throw ThemePackInvalid("The theme is missing its $label.")
        if (text.length > maxChars) throw ThemePackInvalid("The $label is too long.")
        if (looksLikeCode(text)) throw ThemePackInvalid("The $label may not contain a link, a script or a file path.")
        return text
    }

    private fun requireColor(label: String, value: String): String {
        val text = value.trim()
        if (rgb(text) == null) {
            throw ThemePackInvalid(
                "The $label color must be a hex color like #1A2B3C (it is \"$text\").",
            )
        }
        return "#" + text.substring(1).uppercase()
    }

    // theme packs are data: colors, names and versions only, never markup or locations
    private fun looksLikeCode(text: String): Boolean =
        text.contains("://") || text.contains('<') || text.contains('>') ||
            text.contains('/') || text.contains('\\') || text.contains('{') || text.contains('}')

    private val HEX = Regex("#[0-9a-fA-F]{6}")
    private val ID_PATTERN = Regex("[a-z0-9][a-z0-9._-]{0,63}")

    /** `#RRGGBB` as three 0..255 channels, or null when the text is not a hex color. */
    internal fun rgb(hex: String): IntArray? {
        if (!HEX.matches(hex)) return null
        val value = hex.substring(1).toInt(16)
        return intArrayOf((value shr 16) and 0xFF, (value shr 8) and 0xFF, value and 0xFF)
    }
}

/** A validated `#RRGGBB` as a Compose color. */
fun themeColor(hex: String): Color {
    val rgb = ThemePacks.rgb(hex.trim()) ?: return Color.Transparent
    return Color(0xFF000000L or ((rgb[0].toLong() shl 16) or (rgb[1].toLong() shl 8) or rgb[2].toLong()))
}

/** Maps a pack onto Material's color scheme, so Hub keeps one styling system. */
fun themeColorScheme(pack: ThemePack): ColorScheme {
    val c = pack.colors
    val background = themeColor(c.background)
    val surface = themeColor(c.surface)
    val card = themeColor(c.card)
    val text = themeColor(c.text)
    val secondaryText = themeColor(c.textSecondary)
    val accent = themeColor(c.accent)
    val onAccent = themeColor(c.onAccent)
    val base = if (pack.dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = card,
        onPrimaryContainer = text,
        secondary = secondaryText,
        onSecondary = background,
        secondaryContainer = surface,
        onSecondaryContainer = text,
        tertiary = accent,
        onTertiary = onAccent,
        background = background,
        onBackground = text,
        surface = surface,
        onSurface = text,
        surfaceVariant = card,
        onSurfaceVariant = secondaryText,
        outline = themeColor(pack.tokens.border.color),
        outlineVariant = themeColor(pack.tokens.divider.color),
        error = themeColor(pack.tokens.error.color),
        onError = themeColor(pack.tokens.error.onColor),
        errorContainer = themeColor(pack.tokens.error.containerColor),
        onErrorContainer = themeColor(pack.tokens.error.onContainerColor),
    )
}

// ---------------------------------------------------------------------------------------------
// Saved packs
// ---------------------------------------------------------------------------------------------

/**
 * Reads the installed packs. A pack that no longer parses (hand-edited storage, a format change)
 * is dropped instead of crashing Hub, and the rest keep working.
 */
internal fun decodeThemePacks(raw: String?, json: Json = ThemePacks.json): Map<String, ThemePack> {
    if (raw.isNullOrBlank()) return emptyMap()
    val stored = try {
        json.decodeFromString(MapSerializer(String.serializer(), String.serializer()), raw)
    } catch (_: Exception) {
        return emptyMap()
    }
    return stored.mapNotNull { (id, text) ->
        runCatching { ThemePacks.parse(text) }.getOrNull()?.let { id to it }
    }.toMap()
}

internal fun encodeThemePacks(packs: Map<String, ThemePack>, json: Json = ThemePacks.json): String =
    json.encodeToString(
        MapSerializer(String.serializer(), String.serializer()),
        packs.mapValues { (_, pack) -> json.encodeToString(ThemePack.serializer(), pack) },
    )

/** The active id, or blank when it points at nothing that is installed. */
internal fun activeThemePackId(activeId: String?, packs: Map<String, ThemePack>): String =
    activeId?.trim()?.takeIf { it.isNotEmpty() && packs.containsKey(it) }.orEmpty()
