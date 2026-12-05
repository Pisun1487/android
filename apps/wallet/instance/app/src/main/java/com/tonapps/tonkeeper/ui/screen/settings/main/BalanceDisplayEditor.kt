package com.tonapps.tonkeeper.ui.screen.settings.main

import android.content.Context
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import androidx.appcompat.widget.AppCompatTextView
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.tonapps.icu.Coins
import com.tonapps.icu.CurrencyFormatter
import com.tonapps.tonkeeperx.R
import com.tonapps.wallet.data.core.BalanceDisplayStore
import java.math.BigDecimal
import java.math.RoundingMode

object BalanceDisplayEditor {
    fun show(context: Context, onSaved: () -> Unit = {}) {
        val dialog = BottomSheetDialog(context)
        val content = LayoutInflater.from(context).inflate(R.layout.dialog_balance_editor, null, false)
        dialog.setContentView(content)
        val gram = content.findViewById<TextInputEditText>(R.id.balance_gram_input)
        val usdt = content.findViewById<TextInputEditText>(R.id.balance_usdt_input)
        val preview = content.findViewById<AppCompatTextView>(R.id.balance_conversion_preview)
        val save = content.findViewById<MaterialButton>(R.id.balance_save_button)
        val restore = content.findViewById<MaterialButton>(R.id.balance_restore_button)
        val cancel = content.findViewById<MaterialButton>(R.id.balance_cancel_button)

        fun asAmount(input: TextInputEditText): BigDecimal? =
            input.text?.toString()?.trim()?.replace(',', '.')?.toBigDecimalOrNull()?.takeIf { it.signum() >= 0 }

        fun fromUsd(usd: BigDecimal, currency: String): String {
            val rate = BalanceDisplayStore.rateUsd(context, currency) ?: return ""
            return usd.divide(rate, 8, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
        }
        gram.setText(fromUsd(BalanceDisplayStore.gramBalanceUsd(context), BalanceDisplayStore.CURRENCY_GRAM))
        usdt.setText(fromUsd(BalanceDisplayStore.usdtBalanceUsd(context), BalanceDisplayStore.CURRENCY_USDT))

        fun toUsd(input: TextInputEditText, currency: String): BigDecimal? {
            val amount = asAmount(input) ?: return null
            val rate = BalanceDisplayStore.rateUsd(context, currency) ?: return null
            return amount.multiply(rate)
        }
        fun updatePreview() {
            val g = toUsd(gram, BalanceDisplayStore.CURRENCY_GRAM)
            val u = toUsd(usdt, BalanceDisplayStore.CURRENCY_USDT)
            if (g == null || u == null) {
                preview.text = "Курс временно недоступен. Открой главную и дождись загрузки активов."
                save.isEnabled = false
            } else {
                preview.text = "Итого на главной: " + CurrencyFormatter.formatFiat("USD", Coins.of(g.add(u))).toString()
                save.isEnabled = true
            }
        }
        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = updatePreview()
            override fun afterTextChanged(s: Editable?) = Unit
        }
        gram.addTextChangedListener(watcher)
        usdt.addTextChangedListener(watcher)
        save.setOnClickListener {
            val g = toUsd(gram, BalanceDisplayStore.CURRENCY_GRAM)
            val u = toUsd(usdt, BalanceDisplayStore.CURRENCY_USDT)
            if (g != null && u != null) {
                BalanceDisplayStore.setGramBalanceUsd(context, g)
                BalanceDisplayStore.setUsdtBalanceUsd(context, u)
                dialog.dismiss()
                onSaved()
            }
        }
        restore.setOnClickListener {
            BalanceDisplayStore.restoreRealBalance(context)
            dialog.dismiss()
            onSaved()
        }
        cancel.setOnClickListener { dialog.dismiss() }
        updatePreview()
        dialog.show()
    }
}
