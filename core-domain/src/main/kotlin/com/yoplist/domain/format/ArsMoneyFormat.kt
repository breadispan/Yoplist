package com.yoplist.domain.format

import com.yoplist.domain.model.Money
import java.math.BigDecimal
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols

/**
 * Formatea importes en pesos argentinos (`$ 1.250` o `$ 1.250,50`) de manera determinística
 * sin depender del Locale del dispositivo.
 */
object ArsMoneyFormatter {

    private val symbols = DecimalFormatSymbols().apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    }

    fun format(money: Money, alwaysShowDecimals: Boolean = false): String {
        val negative = money.cents < 0L
        val absMoney = if (negative) Money(Math.negateExact(money.cents)) else money
        val hasDecimals = absMoney.cents % 100L != 0L
        val pattern = if (alwaysShowDecimals || hasDecimals) "#,##0.00" else "#,##0"
        val formatter = DecimalFormat(pattern, symbols)
        val formattedNumber = formatter.format(absMoney.toBigDecimal())
        return if (negative) "-$ $formattedNumber" else "$ $formattedNumber"
    }
}

/**
 * Parsea texto ingresado manualmente en formato argentino (`1250`, `1.250,50`, `$ 1.250`, `1299.90`).
 * Devuelve `null` si el texto no representa un importe positivo válido.
 */
object ArsAmountParser {

    private val THOUSANDS_PATTERN = Regex("""^\d{1,3}(\.\d{3})+$""")
    private val DECIMAL_DOT_PATTERN = Regex("""^\d+\.\d{1,2}$""")

    fun parsePositiveOrNull(rawInput: String): Money? {
        val cleaned = rawInput
            .trim()
            .replace("$", "")
            .replace("ARS", "", ignoreCase = true)
            .replace(" ", "")

        if (cleaned.isEmpty()) return null

        val normalized = normalizeDecimalSeparators(cleaned) ?: return null
        val decimal = normalized.toBigDecimalOrNull() ?: return null
        if (decimal <= BigDecimal.ZERO) return null

        return runCatching { Money.fromBigDecimal(decimal) }.getOrNull()
            ?.takeIf { it > Money.ZERO }
    }

    private fun normalizeDecimalSeparators(input: String): String? {
        val hasComma = input.contains(',')
        val hasDot = input.contains('.')

        return when {
            hasComma -> {
                // En formato es-AR, la coma es decimal y los puntos son separadores de miles.
                val parts = input.split(',')
                if (parts.size != 2) return null
                val integerPart = parts[0].replace(".", "")
                val fractionalPart = parts[1]
                if (integerPart.isEmpty() && fractionalPart.isEmpty()) return null
                if (!integerPart.all(Char::isDigit) || !fractionalPart.all(Char::isDigit)) return null
                val safeInt = integerPart.ifEmpty { "0" }
                "$safeInt.$fractionalPart"
            }

            hasDot -> {
                when {
                    THOUSANDS_PATTERN.matches(input) -> input.replace(".", "")
                    DECIMAL_DOT_PATTERN.matches(input) -> input
                    else -> null
                }
            }

            else -> input.takeIf { it.all(Char::isDigit) }
        }
    }
}
