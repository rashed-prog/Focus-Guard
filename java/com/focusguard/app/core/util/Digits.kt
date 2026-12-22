package com.focusguard.app.core.util

/** Persian/Arabic-Indic digit handling so numeric fields work with Persian keyboards. */
object Digits {
    fun normalize(input: String): String = buildString(input.length) {
        for (ch in input) {
            append(
                when (ch) {
                    in '\u06F0'..'\u06F9' -> '0' + (ch - '\u06F0')
                    in '\u0660'..'\u0669' -> '0' + (ch - '\u0660')
                    else -> ch
                },
            )
        }
    }

    /** Returns null when blank/invalid/out of 1..[max]. */
    fun parsePositiveInt(text: String, max: Int = Int.MAX_VALUE): Int? =
        normalize(text.trim()).toIntOrNull()?.takeIf { it in 1..max }
}
