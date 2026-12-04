package com.tonapps.wallet.data.core

import android.content.Context
import java.math.BigDecimal

/**
 * Stores a clearly labelled, local-only demonstration balance.
 * This value is never used by wallet, transaction, signing or blockchain code.
 */
object DemoBalanceStore {
    const val PREFERENCES_NAME = "wallet_demo_balance"
    const val KEY_BALANCE_USD = "balance_usd"
    const val KEY_INPUT_CURRENCY = "input_currency"
    const val KEY_VISIBLE = "show_demo_balance"

    const val CURRENCY_USDT = "USDT"
    const val CURRENCY_GRAM = "GRAM"

    private fun preferences(context: Context) =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun balanceUsd(context: Context): BigDecimal =
        runCatching {
            BigDecimal(preferences(context).getString(KEY_BALANCE_USD, "0") ?: "0")
        }.getOrDefault(BigDecimal.ZERO)

    fun setBalanceUsd(context: Context, value: BigDecimal) {
        preferences(context).edit()
            .putString(KEY_BALANCE_USD, value.max(BigDecimal.ZERO).stripTrailingZeros().toPlainString())
            .putBoolean(KEY_VISIBLE, value.signum() > 0)
            .apply()
    }

    fun addBalanceUsd(context: Context, value: BigDecimal) {
        if (value.signum() <= 0) return
        setBalanceUsd(context, balanceUsd(context).add(value))
    }

    fun inputCurrency(context: Context): String {
        val value = preferences(context).getString(KEY_INPUT_CURRENCY, CURRENCY_USDT)
        return if (value == CURRENCY_GRAM) CURRENCY_GRAM else CURRENCY_USDT
    }

    fun setInputCurrency(context: Context, currency: String) {
        val safeValue = if (currency == CURRENCY_GRAM) CURRENCY_GRAM else CURRENCY_USDT
        preferences(context).edit().putString(KEY_INPUT_CURRENCY, safeValue).apply()
    }

    fun isVisible(context: Context): Boolean =
        preferences(context).getBoolean(KEY_VISIBLE, false)

    fun setVisible(context: Context, visible: Boolean) {
        preferences(context).edit().putBoolean(KEY_VISIBLE, visible).apply()
    }
}
