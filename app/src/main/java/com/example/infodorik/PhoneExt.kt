package com.example.infodorik

/**
 * Formats a raw phone number for display.
 * Returns the original string unchanged if it doesn't look like a phone number
 * (e.g. alphanumeric SMS sender IDs such as "MarksandSpencer").
 *
 *  "00420601234567" → "+420 601 234 567"
 *  "+420601234567"  → "+420 601 234 567"
 *  "601234567"      → "601 234 567"       (local, no country code)
 *  "MarksandSpencer"→ "MarksandSpencer"   (not a number — returned as-is)
 *  ""               → ""
 */
fun String.formatPhoneNumber(): String {
    val s = trim().ifEmpty { return this }

    // Only process strings that look like phone numbers:
    // optional leading "+" or "00", then digits only, min 7 digits
    val looksLikeNumber = when {
        s.startsWith("+")  -> s.drop(1).all { it.isDigit() } && s.length >= 8
        s.startsWith("00") -> s.drop(2).all { it.isDigit() } && s.length >= 9
        else               -> s.all { it.isDigit() } && s.length >= 7
    }
    if (!looksLikeNumber) return s

    // Normalise leading zeros to +
    val e164 = if (s.startsWith("00")) "+" + s.drop(2) else s

    // +420 XXX XXX XXX  (13 chars total)
    if (e164.startsWith("+420") && e164.length == 13) {
        return "+420\u00A0${e164.substring(4, 7)}\u00A0${e164.substring(7, 10)}\u00A0${e164.substring(10)}"
    }

    // Generic +CC number — group 9 local digits as 3-3-3, keep rest as-is
    if (e164.startsWith("+")) {
        val digits = e164.drop(1)           // strip +
        val ccEnd = when {                  // country-code length heuristic
            digits.startsWith("1")  -> 1   // NANP
            digits.startsWith("44") ||
            digits.startsWith("49") -> 2   // UK, DE …
            else                    -> 3   // most European codes (420, 421, …)
        }
        val cc = digits.take(ccEnd)
        val local = digits.drop(ccEnd)
        val grouped = local.chunked(3).joinToString("\u00A0")
        return "+$cc\u00A0$grouped"
    }

    // Local number (no country code) — group as 3-3-3
    return e164.chunked(3).joinToString("\u00A0")
}
