package com.yoplist.domain.model

import java.math.BigDecimal

private val ONE_HUNDRED = BigDecimal(100)

/**
 * Modalidades de descuento aplicables a un producto individual.
 *
 * Las promociones de catálogo (medios de pago) asignadas individualmente se
 * modelan aparte ([ItemPromotionRef]) porque son excluyentes con estos
 * descuentos y con la promoción de lista.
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

    data class ThirdUnitPercentage(val percent: BigDecimal) : ItemDiscount {
        init {
            require(percent >= BigDecimal.ZERO && percent <= ONE_HUNDRED) {
                "El porcentaje en 3ra unidad debe estar entre 0 y 100: $percent"
            }
        }
    }

    /**
     * Promoción NxM: llevás [buy] unidades y pagás [pay] (2x1, 3x2, ...).
     * El descuento se aplica por cada bloque completo de [buy] unidades.
     */
    data class BuyNPayM(val buy: Int, val pay: Int) : ItemDiscount {
        init {
            require(buy >= 2) { "La promoción NxM requiere llevar al menos 2 unidades: $buy" }
            require(pay >= 1 && pay < buy) { "Las unidades a pagar deben ser menores a las que se llevan: $pay >= $buy" }
        }

        companion object {
            val TWO_FOR_ONE = BuyNPayM(buy = 2, pay = 1)
        }
    }
}

/**
 * Referencia a una promoción del catálogo (medio de pago) aplicada
 * individualmente a un producto. Excluye tanto a [ItemDiscount] como a la
 * promoción de la lista completa.
 */
data class ItemPromotionRef(
    val promotionId: String
)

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
