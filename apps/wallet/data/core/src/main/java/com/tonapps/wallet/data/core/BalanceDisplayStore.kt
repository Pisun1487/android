package com.tonapps.wallet.data.core

import android.content.Context
import android.content.SharedPreferences
import java.math.BigDecimal

/**
 * Stores a user-configured portfolio display amount.
 * This preference is presentation-only and is never read by transaction or signing code.
 */
object BalanceDisplayStore {
    private const val LEGACY_PREFERENCES_NAME = "wallet_demo_balance"
    private const val LEGACY_KEY_VISIBLE = "show_demo_balance"
    private const val KEY_MIGRATED = "legacy_balance_migrated"

    const val PREFERENCES_NAME = "wallet_balance_display"
    const val KEY_BALANCE_USD = "balance_usd"
    const val KEY_INPUT_CURRENCY = "input_currency"
    const val KEY_OVERRIDE_ENABLED = "override_enabled"
    private const val KEY_GRAM_RATE_USD = "gram_rate_usd"
    private const val KEY_USDT_RATE_USD = "usdt_rate_usd"

    const val CURRENCY_USDT = "USDT"
    const val CURRENCY_GRAM = "GRAM"

    private fun preferences(context: Context): SharedPreferences {
        val appContext = context.applicationContext
        val current = appContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
        if (!current.getBoolean(KEY_MIGRATED, false)) {
            val legacy = appContext.getSharedPreferences(LEGACY_PREFERENCES_NAME, Context.MODE_PRIVATE)
            val edit = current.edit()
            legacy.getString(KEY_BALANCE_USD, null)?.let { edit.putString(KEY_BALANCE_USD, it) }
            legacy.getString(KEY_INPUT_CURRENCY, null)?.let { edit.putString(KEY_INPUT_CURRENCY, it) }
            if (legacy.getBoolean(LEGACY_KEY_VISIBLE, false)) {
                edit.putBoolean(KEY_OVERRIDE_ENABLED, true)
            }
            edit.putBoolean(KEY_MIGRATED, true).apply()
        }
        return current
    }

    fun balanceUsd(context: Context): BigDecimal =
        runCatching {
            BigDecimal(preferences(context).getString(KEY_BALANCE_USD, "0") ?: "0")
        }.getOrDefault(BigDecimal.ZERO)

    fun setBalanceUsd(context: Context, value: BigDecimal) {
        preferences(context).edit()
            .putString(KEY_BALANCE_USD, value.max(BigDecimal.ZERO).stripTrailingZeros().toPlainString())
            .putBoolean(KEY_OVERRIDE_ENABLED, true)
            .apply()
    }

    fun inputCurrency(context: Context): String {
        val value = preferences(context).getString(KEY_INPUT_CURRENCY, CURRENCY_USDT)
        return if (value == CURRENCY_GRAM) CURRENCY_GRAM else CURRENCY_USDT
    }

    fun setInputCurrency(context: Context, currency: String) {
        val safeValue = if (currency == CURRENCY_GRAM) CURRENCY_GRAM else CURRENCY_USDT
        preferences(context).edit().putString(KEY_INPUT_CURRENCY, safeValue).apply()
    }


    fun updateRates(context: Context, gramRateUsd: BigDecimal?, usdtRateUsd: BigDecimal?) {
        val edit = preferences(context).edit()
        gramRateUsd?.takeIf { it.signum() > 0 }?.let {
            edit.putString(KEY_GRAM_RATE_USD, it.stripTrailingZeros().toPlainString())
        }
        usdtRateUsd?.takeIf { it.signum() > 0 }?.let {
            edit.putString(KEY_USDT_RATE_USD, it.stripTrailingZeros().toPlainString())
        }
        edit.apply()
    }

    fun rateUsd(context: Context, currency: String): BigDecimal? {
        val key = if (currency == CURRENCY_GRAM) KEY_GRAM_RATE_USD else KEY_USDT_RATE_USD
        return runCatching {
            preferences(context).getString(key, null)?.let { BigDecimal(it) }?.takeIf { it.signum() > 0 }
        }.getOrNull()
    }

    fun isVisible(context: Context): Boolean =
        preferences(context).getBoolean(KEY_OVERRIDE_ENABLED, false)
}
