package com.personal.musicapp.ui.games

import androidx.compose.runtime.Immutable

/**
 * Snapshot of live Android app state passed into offline WebView experiences via
 * AndroidBridge.getBridgeState() and window.__onAndroidState(...).
 */
@Immutable
data class GameBridgeState(
    val fpsLimit: Int = 60,
    val graphicsQuality: String = "LIGHT",
    val currentMood: String = "RELAXADO",
    val accentColorHex: String = "#7C5CFF",
    val isDarkTheme: Boolean = true,
    val trackTitle: String = "",
    val trackArtist: String = "",
    val isPlaying: Boolean = false,
    val audioVolume: Float = 1.0f,
    val highScore: Int = 0,
    val safeTopDp: Int = 32
) {
    /**
     * Pure Kotlin safe JSON serialization (zero external dependency, safe for evaluateJavascript
     * and JSON.parse even when track titles contain quotes, backslashes, newlines, or Unicode).
     */
    fun toJson(): String {
        val safeFps = if (fpsLimit <= 30) 30 else 60
        val safeQuality = if (graphicsQuality.equals("BALANCED", ignoreCase = true)) "BALANCED" else "LIGHT"
        val safeVol = audioVolume.coerceIn(0f, 1f)
        val safeHighScore = highScore.coerceAtLeast(0)
        val safeTop = safeTopDp.coerceIn(0, 96)
        return buildString(280) {
            append('{')
            append("\"fpsLimit\":").append(safeFps).append(',')
            append("\"graphicsQuality\":\"").append(escapeJson(safeQuality)).append("\",")
            append("\"currentMood\":\"").append(escapeJson(currentMood)).append("\",")
            append("\"accentColorHex\":\"").append(escapeJson(accentColorHex)).append("\",")
            append("\"isDarkTheme\":").append(isDarkTheme).append(',')
            append("\"trackTitle\":\"").append(escapeJson(trackTitle)).append("\",")
            append("\"trackArtist\":\"").append(escapeJson(trackArtist)).append("\",")
            append("\"isPlaying\":").append(isPlaying).append(',')
            append("\"audioVolume\":").append("%.3f".format(java.util.Locale.US, safeVol)).append(',')
            append("\"highScore\":").append(safeHighScore).append(',')
            append("\"safeTopDp\":").append(safeTop)
            append('}')
        }
    }

    companion object {
        fun argbToHex(argb: Long): String {
            val rgb = argb and 0xFFFFFFL
            return String.format(java.util.Locale.US, "#%06X", rgb)
        }

        fun escapeJson(input: String): String {
            if (input.isEmpty()) return ""
            val sb = StringBuilder(input.length + 12)
            for (ch in input) {
                when (ch) {
                    '\\' -> sb.append("\\\\")
                    '"' -> sb.append("\\\"")
                    '\n' -> sb.append("\\n")
                    '\r' -> sb.append("\\r")
                    '\t' -> sb.append("\\t")
                    '\b' -> sb.append("\\b")
                    '\u000C' -> sb.append("\\f")
                    '\u2028' -> sb.append("\\u2028")
                    '\u2029' -> sb.append("\\u2029")
                    '<' -> sb.append("\\u003C")
                    '>' -> sb.append("\\u003E")
                    else -> {
                        if (ch.code < 0x20) {
                            sb.append(String.format(java.util.Locale.US, "\\u%04X", ch.code))
                        } else {
                            sb.append(ch)
                        }
                    }
                }
            }
            return sb.toString()
        }
    }
}
