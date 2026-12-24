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

        is ItemDiscount.ThirdUnitPercentage ->
            "-${discount.percent.stripTrailingZeros().toPlainString()}% 3ra u."

        is ItemDiscount.BuyNPayM -> "${discount.buy}x${discount.pay}"
    }
}
