package com.example.multiplatformapplication.model

/** Same ceiling as a listing price: $10,000. */
const val MAX_OFFER_CENTS = 1_000_000L

private val OFFER_DOLLARS = Regex("""\d{0,5}(\.\d{0,2})?""")

/** Steps the offer by [deltaCents], staying inside $0 to $10,000. */
fun adjustOfferCents(
    cents: Long,
    deltaCents: Long,
): Long = (cents + deltaCents).coerceIn(0L, MAX_OFFER_CENTS)

/**
 * Dollars typed in the price field, such as "0", "12", "12.5", or "12.".
 * Returns null when the text is empty, has more than two decimal places, or is over $10,000.
 * A trailing dot is treated as whole dollars so the field can be mid-edit.
 */
fun parseOfferDollars(text: String): Long? {
    val trimmed = text.trim().removePrefix("$").trim()
    if (trimmed.isEmpty() || !OFFER_DOLLARS.matches(trimmed) || trimmed == ".") return null
    val parts = trimmed.split('.')
    val dollars = parts[0].ifEmpty { "0" }.toLongOrNull() ?: return null
    val fraction = parts.getOrNull(1).orEmpty()
    val cents =
        when (fraction.length) {
            0 -> 0L
            1 -> fraction.toLong() * 10
            2 -> fraction.toLong()
            else -> return null
        }
    val total = dollars * 100 + cents
    if (total > MAX_OFFER_CENTS) return null
    return total
}

/** Null when [text] should be rejected by the price field. Empty is allowed while editing. */
fun offerPriceInput(text: String): String? {
    val trimmed = text.trim().removePrefix("$")
    if (!OFFER_DOLLARS.matches(trimmed)) return null
    return trimmed
}

/** What the stepper writes back after plus or minus. Whole dollars stay without a decimal. */
fun offerPriceField(cents: Long): String {
    val bounded = cents.coerceIn(0L, MAX_OFFER_CENTS)
    val dollars = bounded / 100
    val rest = bounded % 100
    return if (rest == 0L) dollars.toString() else "$dollars.${rest.toString().padStart(2, '0')}"
}
