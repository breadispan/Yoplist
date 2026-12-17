package com.yoplist.domain.format

import com.yoplist.domain.model.ItemDiscount

object DiscountFormatter {

    fun shortLabel(discount: ItemDiscount): String = when (discount) {
        is ItemDiscount.Percentage ->
            "-${discount.percent.stripTrailingZeros().toPlainString()}%"

        is ItemDiscount.FixedAmount -> {
            val amount = ArsMoneyFormatter.format(discount.amount)
            if (discount.perUnit) "-$amount c/u" else "-$amount"
        }

        is ItemDiscount.SecondUnitPercentage ->
            "-${discount.percent.stripTrailingZeros().toPlainString()}% 2da u."

        ItemDiscount.TwoForOne -> "2x1"
    }
}
