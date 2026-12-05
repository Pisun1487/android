package com.tonapps.wallet.data.core

import android.content.Context
import android.content.SharedPreferences
import java.math.BigDecimal

/** Presentation-only visual balances; never used by transaction or signing code. */
object BalanceDisplayStore {
    private const val LEGACY_PREFERENCES_NAME = "wallet_demo_balance"
    private const val LEGACY_KEY_VISIBLE = "show_demo_balance"
    private const val KEY_MIGRATED = "legacy_balance_migrated"
    private const val KEY_SPLIT_MIGRATED = "split_balance_migrated"

    const val PREFERENCES_NAME = "wallet_balance_display"
    const val KEY_BALANCE_USD = "balance_usd"
    const val KEY_GRAM_BALANCE_USD = "gram_balance_usd"
    const val KEY_USDT_BALANCE_USD = "usdt_balance_usd"
    const val KEY_INPUT_CURRENCY = "input_currency"
    const val KEY_OVERRIDE_ENABLED = "override_enabled"
    private const val KEY_GRAM_RATE_USD = "gram_rate_usd"
    private const val KEY_USDT_RATE_USD = "usdt_rate_usd"

    const val CURRENCY_USDT = "USDT"
    const val CURRENCY_GRAM = "GRAM"

    private fun preferences(context: Context): SharedPreferences {
        val app = context.applicationContext
        val current = app.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
        if (!current.getBoolean(KEY_MIGRATED, false)) {
            val legacy = app.getSharedPreferences(LEGACY_PREFERENCES_NAME, Context.MODE_PRIVATE)
            val edit = current.edit()
            legacy.getString(KEY_BALANCE_USD, null)?.let { edit.putString(KEY_BALANCE_USD, it) }
            legacy.getString(KEY_INPUT_CURRENCY, null)?.let { edit.putString(KEY_INPUT_CURRENCY, it) }
            if (legacy.getBoolean(LEGACY_KEY_VISIBLE, false)) edit.putBoolean(KEY_OVERRIDE_ENABLED, true)
            edit.putBoolean(KEY_MIGRATED, true).apply()
        }
        if (!current.getBoolean(KEY_SPLIT_MIGRATED, false)) {
            val legacyUsd = runCatching { BigDecimal(current.getString(KEY_BALANCE_USD, "0") ?: "0") }
                .getOrDefault(BigDecimal.ZERO)
            val currency = current.getString(KEY_INPUT_CURRENCY, CURRENCY_USDT)
            val edit = current.edit()
            if (currency == CURRENCY_GRAM && current.getString(KEY_GRAM_BALANCE_USD, null) == null) {
                edit.putString(KEY_GRAM_BALANCE_USD, legacyUsd.toPlainString())
            } else if (current.getString(KEY_USDT_BALANCE_USD, null) == null) {
                edit.putString(KEY_USDT_BALANCE_USD, legacyUsd.toPlainString())
            }
            edit.putBoolean(KEY_SPLIT_MIGRATED, true).apply()
        }
        return current
    }

    private fun read(prefs: SharedPreferences, key: String) =
        runCatching { BigDecimal(prefs.getString(key, "0") ?: "0") }.getOrDefault(BigDecimal.ZERO)

    fun gramBalanceUsd(context: Context) = read(preferences(context), KEY_GRAM_BALANCE_USD)
    fun usdtBalanceUsd(context: Context) = read(preferences(context), KEY_USDT_BALANCE_USD)
    fun balanceUsd(context: Context) = gramBalanceUsd(context).add(usdtBalanceUsd(context))

    fun setGramBalanceUsd(context: Context, value: BigDecimal) = setAmount(context, KEY_GRAM_BALANCE_USD, value)
    fun setUsdtBalanceUsd(context: Context, value: BigDecimal) = setAmount(context, KEY_USDT_BALANCE_USD, value)
    fun setBalanceUsd(context: Context, value: BigDecimal) = setUsdtBalanceUsd(context, value)

    private fun setAmount(context: Context, key: String, value: BigDecimal) {
        preferences(context).edit()
            .putString(key, value.max(BigDecimal.ZERO).stripTrailingZeros().toPlainString())
            .putBoolean(KEY_OVERRIDE_ENABLED, true).apply()
    }

    fun inputCurrency(context: Context): String =
        if (preferences(context).getString(KEY_INPUT_CURRENCY, CURRENCY_USDT) == CURRENCY_GRAM) CURRENCY_GRAM else CURRENCY_USDT

    fun setInputCurrency(context: Context, currency: String) {
        preferences(context).edit().putString(KEY_INPUT_CURRENCY, if (currency == CURRENCY_GRAM) CURRENCY_GRAM else CURRENCY_USDT).apply()
    }

    fun updateRates(context: Context, gramRateUsd: BigDecimal?, usdtRateUsd: BigDecimal?) {
        val edit = preferences(context).edit()
        gramRateUsd?.takeIf { it.signum() > 0 }?.let { edit.putString(KEY_GRAM_RATE_USD, it.stripTrailingZeros().toPlainString()) }
        usdtRateUsd?.takeIf { it.signum() > 0 }?.let { edit.putString(KEY_USDT_RATE_USD, it.stripTrailingZeros().toPlainString()) }
        edit.apply()
    }

    fun rateUsd(context: Context, currency: String): BigDecimal? {
        val key = if (currency == CURRENCY_GRAM) KEY_GRAM_RATE_USD else KEY_USDT_RATE_USD
        return runCatching { preferences(context).getString(key, null)?.let(::BigDecimal)?.takeIf { it.signum() > 0 } }.getOrNull()
    }

    fun restoreRealBalance(context: Context) {
        preferences(context).edit().putBoolean(KEY_OVERRIDE_ENABLED, false).apply()
    }

    fun isVisible(context: Context) = preferences(context).getBoolean(KEY_OVERRIDE_ENABLED, false)
}
