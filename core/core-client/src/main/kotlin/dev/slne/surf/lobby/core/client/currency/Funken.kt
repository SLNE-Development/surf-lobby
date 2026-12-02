package dev.slne.surf.lobby.core.client.currency

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.*

/**
 * The lobby currency "Funken": the surf-core transaction currency [CURRENCY_NAME] without decimals,
 * sold at [PER_EURO] Funken per euro. Prices in the cosmetic catalog are whole Funken.
 */
object Funken {
    /** Name of the surf-core transaction currency (`SurfTransactionApi.findCurrency(CURRENCY_NAME)`). */
    const val CURRENCY_NAME = "funken"

    /** How many Funken one euro buys. */
    const val PER_EURO = 100L

    private val germanSymbols = DecimalFormatSymbols(Locale.GERMANY)
    private val englishSymbols = DecimalFormatSymbols(Locale.UK)

    private fun symbols(language: String) = if (language == "en") englishSymbols else germanSymbols

    /** [funken] as euros (two decimals), e.g. `150` -> `1.50`. */
    fun toEuro(funken: Long): BigDecimal = BigDecimal.valueOf(funken).divide(BigDecimal.valueOf(PER_EURO), 2, RoundingMode.UNNECESSARY)

    /** The Funken [euro] buys, rounded down to whole Funken, e.g. `4.99` -> `499`. */
    fun fromEuro(euro: BigDecimal): Long = euro.multiply(BigDecimal.valueOf(PER_EURO)).setScale(0, RoundingMode.DOWN).longValueExact()

    /** [funken] as the amount sent to surf-core transactions (scale 0). */
    fun toAmount(funken: Long): BigDecimal = BigDecimal.valueOf(funken)

    /**
     * `1.500 Funken`, `1 Funke` (German grouping). Player texts use the plural of the translation
     * (`{price, plural, one {# Funke} other {# Funken}}`) instead.
     */
    fun format(funken: Long): String = "${formatNumber(funken)} ${if (funken == 1L) "Funke" else "Funken"}"

    /** `1.500` (German grouping, no unit). */
    fun formatNumber(funken: Long): String = formatNumber(funken, "de")

    /** [funken] grouped for [language]: `1.500` (de), `1,500` (en). */
    fun formatNumber(funken: Long, language: String): String = DecimalFormat("#,##0", symbols(language)).format(funken)

    /** `4,99 €` */
    fun formatEuro(funken: Long): String = formatEuro(funken, "de")

    /** `4,99 €` (de), `€4.99` (en). */
    fun formatEuro(funken: Long, language: String): String {
        val amount = DecimalFormat("#,##0.00", symbols(language)).format(toEuro(funken))
        return if (language == "en") "€$amount" else "$amount €"
    }
}
