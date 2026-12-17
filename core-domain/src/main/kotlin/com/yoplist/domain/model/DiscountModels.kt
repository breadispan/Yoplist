package com.yoplist.domain.model

import java.math.BigDecimal

private val ONE_HUNDRED = BigDecimal(100)

/**
 * Modalidades de descuento aplicables a un producto individual.
 */
sealed interface ItemDiscount {
    data class Percentage(val percent: BigDecimal) : ItemDiscount {
        init {
            require(percent >= BigDecimal.ZERO && percent <= ONE_HUNDRED) {
                "El porcentaje debe estar entre 0 y 100: $percent"
            }
        }
    }

    data class FixedAmount(
        val amount: Money,
        val perUnit: Boolean = false
    ) : ItemDiscount {
        init {
            require(amount >= Money.ZERO) {
                "El descuento fijo no puede ser negativo: $amount"
            }
        }
    }

    data class SecondUnitPercentage(val percent: BigDecimal) : ItemDiscount {
        init {
            require(percent >= BigDecimal.ZERO && percent <= ONE_HUNDRED) {
                "El porcentaje en 2da unidad debe estar entre 0 y 100: $percent"
            }
        }
    }

    data object TwoForOne : ItemDiscount
}

/**
 * Distingue si una promoción reduce el importe a pagar en caja o devuelve dinero luego.
 */
enum class PromotionType {
    DIRECT_DISCOUNT,
    CASHBACK_REBATE
}

/**
 * Promoción general asociada a un medio de pago o descuento de sucursal.
 */
data class PaymentPromotion(
    val id: String,
    val name: String,
    val percent: BigDecimal,
    val maxCap: Money? = null,
    val type: PromotionType,
    val conditions: String? = null
) {
    init {
        require(percent >= BigDecimal.ZERO && percent <= ONE_HUNDRED) {
            "El porcentaje de promoción debe estar entre 0 y 100: $percent"
        }
        require(maxCap == null || maxCap >= Money.ZERO) {
            "El tope máximo no puede ser negativo: $maxCap"
        }
    }
}
