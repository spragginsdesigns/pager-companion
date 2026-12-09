package dev.pager.companion

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import java.io.InputStream
import java.security.MessageDigest

internal data class PagerTheme(
    val id: String,
    val name: String,
    val author: String,
    val dark: Boolean,
    val hexColors: List<String>,
) {
    fun color(index: Int): Color = Color(hexColors[index].toInt(16) or 0xff000000.toInt())

    fun record(): String = listOf(
        id, name, author, if (dark) "dark" else "light", hexColors.joinToString(","),
    ).joinToString("\t")

    companion object {
        fun fromRecord(record: String): PagerTheme? {
            val fields = record.split('\t')
            if (fields.size != 5 || fields[0].isBlank() || fields[1].isBlank()) return null
            val dark = when (fields[3]) {
                "dark" -> true
                "light" -> false
                else -> return null
            }
            val colors = fields[4].split(',')
            if (colors.size != 16 || colors.any { !hexColor.matches(it) }) return null
            return PagerTheme(fields[0], fields[1], fields[2], dark, colors)
        }
    }
}

internal val fieldKit = PagerTheme(
    id = "field-kit",
    name = "Field Kit",
    author = "Pager Companion",
    dark = true,
    hexColors = listOf(
        "10151b", "19242f", "22303c", "527085", "a3b2c1", "f1f5f7", "e1ebf0", "ffffff",
        "ffb4aa", "f0a066", "fac079", "a4d9b7", "96c9e8", "81b5df", "bbb6ec", "dd9a94",
    ),
)

private val favorites = listOf(
    "catppuccin-mocha", "nord", "dracula", "solarized-dark", "catppuccin-latte", "rose-pine-dawn",
)

internal fun readBundledThemes(context: Context): List<PagerTheme> {
    val bundled = context.assets.open("base16-themes.tsv").bufferedReader().useLines { lines ->
        lines.mapNotNull(PagerTheme::fromRecord).toList()
    }
    val highlights = favorites.mapNotNull { id -> bundled.firstOrNull { it.id == id } }
    return highlights + bundled.filter { it.id !in favorites }
}

private const val MaxImportBytes = 64 * 1024
private val hexColor = Regex("[0-9a-fA-F]{6}")
private val yamlField = Regex("""^ *((?:base[0-9a-fA-F]{2})|name|scheme|author|variant|system) *: *(.*)$""")
private val controlCharacter = Regex("[\\x00-\\x1f\\x7f]")

internal fun readBase16Theme(stream: InputStream): PagerTheme? {
    val bytes = ByteArray(MaxImportBytes + 1)
    var count = 0
    while (count < bytes.size) {
        val read = stream.read(bytes, count, bytes.size - count)
        if (read == -1) break
        count += read
    }
    if (count > MaxImportBytes) return null
    return parseBase16Theme(bytes.decodeToString(endIndex = count, throwOnInvalidSequence = true))
}

// Base16 0.11 uses an indented palette; older files put the same scalar fields at the root.
internal fun parseBase16Theme(content: String): PagerTheme? {
    val fields = mutableMapOf<String, String>()
    for (line in content.removePrefix("\uFEFF").lineSequence()) {
        val match = yamlField.matchEntire(line) ?: continue
        val (key, scalar) = match.destructured
        val value = simpleYamlScalar(scalar) ?: return null
        if (fields.put(key.lowercase(), value) != null) return null
    }
    val system = fields["system"]?.lowercase()
    if (system != null && system != "base16") return null
    val name = (fields["name"] ?: fields["scheme"]).orEmpty().cleanLabel(100)
    if (name.isBlank()) return null

    val colors = (0..15).map { index ->
        val key = "base" + index.toString(16).padStart(2, '0')
        val value = fields[key]?.removePrefix("#") ?: return null
        if (!hexColor.matches(value)) return null
        value.lowercase()
    }
    val dark = when (fields["variant"]?.lowercase()) {
        "light" -> false
        "dark" -> true
        null -> Color(colors.first().toInt(16) or 0xff000000.toInt()).luminance() < 0.4f
        else -> return null
    }
    val author = fields["author"].orEmpty().cleanLabel(160)
    val digest = MessageDigest.getInstance("SHA-256")
        .digest(listOf(name, author, dark.toString(), colors.joinToString()).joinToString("\n").encodeToByteArray())
        .joinToString("") { "%02x".format(it) }
    return PagerTheme("import-$digest", name, author, dark, colors)
}

private fun simpleYamlScalar(source: String): String? {
    val value = source.trim()
    val quote = value.firstOrNull()
    return when (quote) {
        '"' -> Regex("""^"((?:[^"\\]|\\["\\])*)"\s*(?:#.*)?$""")
            .matchEntire(value)?.groupValues?.get(1)?.replace("\\\"", "\"")?.replace("\\\\", "\\")
        '\'' -> Regex("""^'((?:[^']|'')*)'\s*(?:#.*)?$""")
            .matchEntire(value)?.groupValues?.get(1)?.replace("''", "'")
        else -> value.substringBefore(" #").trim()
    }
}

private fun String.cleanLabel(limit: Int): String = replace(controlCharacter, " ").trim().take(limit)

private fun contrast(first: Color, second: Color): Float {
    val lighter = maxOf(first.luminance(), second.luminance())
    val darker = minOf(first.luminance(), second.luminance())
    return (lighter + 0.05f) / (darker + 0.05f)
}

private fun Color.contrastingText(): Color =
    if (contrast(this, Color.White) >= contrast(this, Color.Black)) Color.White else Color.Black

private fun Color.readableOn(background: Color, ratio: Float = 4.5f): Color {
    if (contrast(this, background) >= ratio) return this
    val target = background.contrastingText()
    val adjusted = (1..10).asSequence().map { step -> lerp(this, target, step / 10f) }
    return adjusted.firstOrNull { contrast(it, background) >= ratio } ?: target
}

private fun PagerTheme.colorScheme(): ColorScheme {
    val background = color(0)
    val panel = color(1).let { if (contrast(background, it) < 1.08f) lerp(background, color(5), 0.12f) else it }
    val text = color(5).readableOn(background)
    val panelText = color(5).readableOn(panel)
    val muted = color(4).readableOn(panel)
    val accent = color(10).readableOn(panel)
    val accentPanel = lerp(panel, accent, 0.16f)
    val outline = color(3).readableOn(panel, 3f)
    val selection = color(13).readableOn(panel)
    val error = color(8).readableOn(panel)
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        background = background,
        onBackground = text,
        surface = panel,
        onSurface = panelText,
        surfaceVariant = panel,
        onSurfaceVariant = muted,
        surfaceContainer = panel,
        surfaceContainerHigh = panel,
        surfaceContainerHighest = panel,
        primary = accent,
        onPrimary = accent.contrastingText(),
        primaryContainer = accentPanel,
        onPrimaryContainer = accent.readableOn(accentPanel),
        secondary = selection,
        onSecondary = selection.contrastingText(),
        outline = outline,
        outlineVariant = lerp(panel, outline, 0.55f),
        error = error,
        onError = error.contrastingText(),
    )
}

@Composable
internal fun PagerMaterialTheme(theme: PagerTheme, content: @Composable () -> Unit) {
    val scheme = remember(theme) { theme.colorScheme() }
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
internal fun ThemeSwatches(theme: PagerTheme, modifier: Modifier = Modifier) {
    val outline = MaterialTheme.colorScheme.outline
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (index in listOf(0, 10, 13)) {
            Box(
                Modifier
                    .size(14.dp)
                    .background(theme.color(index), CircleShape)
                    .border(1.dp, outline, CircleShape),
            )
        }
    }
}
