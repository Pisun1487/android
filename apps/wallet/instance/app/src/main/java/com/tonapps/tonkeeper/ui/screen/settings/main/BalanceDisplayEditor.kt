package com.tonapps.tonkeeper.ui.screen.settings.main

import android.content.Context
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import androidx.appcompat.widget.AppCompatTextView
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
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

        val currencyToggle = content.findViewById<MaterialButtonToggleGroup>(R.id.balance_currency_toggle)
        val amountInput = content.findViewById<TextInputEditText>(R.id.balance_amount_input)
        val preview = content.findViewById<AppCompatTextView>(R.id.balance_conversion_preview)
        val saveButton = content.findViewById<MaterialButton>(R.id.balance_save_button)
        val cancelButton = content.findViewById<MaterialButton>(R.id.balance_cancel_button)

        var selectedCurrency = BalanceDisplayStore.inputCurrency(context)
        currencyToggle.check(
            if (selectedCurrency == BalanceDisplayStore.CURRENCY_GRAM) R.id.balance_currency_gram
            else R.id.balance_currency_usdt
        )

        fun selectedRate(): BigDecimal? = BalanceDisplayStore.rateUsd(context, selectedCurrency)

        selectedRate()?.let { rate ->
            val currentAmount = BalanceDisplayStore.balanceUsd(context)
                .divide(rate, 8, RoundingMode.HALF_UP)
                .stripTrailingZeros()
                .toPlainString()
            if (currentAmount != "0") amountInput.setText(currentAmount)
        }

        fun updatePreview() {
            val amount = amountInput.text?.toString()?.trim()?.replace(',', '.')?.toBigDecimalOrNull()
            val rate = selectedRate()
            if (amount == null || amount.signum() <= 0 || rate == null || rate.signum() <= 0) {
                preview.text = if (rate == null || rate.signum() <= 0) {
                    "Курс временно недоступен. Открой главную страницу и дождись загрузки активов."
                } else {
                    "Эквивалент: —"
                }
                saveButton.isEnabled = false
                return
            }
            preview.text = "Итоговый баланс: ${formatBalanceUsd(amount.multiply(rate))}"
            saveButton.isEnabled = true
        }

        currencyToggle.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) {
                val previousUsd = amountInput.text?.toString()?.trim()?.replace(',', '.')?.toBigDecimalOrNull()
                    ?.let { amount -> selectedRate()?.let { amount.multiply(it) } }
                selectedCurrency = if (checkedId == R.id.balance_currency_gram) {
                    BalanceDisplayStore.CURRENCY_GRAM
                } else {
                    BalanceDisplayStore.CURRENCY_USDT
                }
                val nextRate = selectedRate()
                if (previousUsd != null && nextRate != null && nextRate.signum() > 0) {
                    val converted = previousUsd.divide(nextRate, 8, RoundingMode.HALF_UP)
                        .stripTrailingZeros().toPlainString()
                    amountInput.setText(converted)
                    amountInput.setSelection(amountInput.text?.length ?: 0)
                }
                updatePreview()
            }
        }

        amountInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, before: Int, count: Int, after: Int) = updatePreview()
            override fun afterTextChanged(s: Editable?) = Unit
        })

        saveButton.setOnClickListener {
            val amount = amountInput.text?.toString()?.trim()?.replace(',', '.')?.toBigDecimalOrNull()
            val rate = selectedRate()
            if (amount != null && amount.signum() > 0 && rate != null && rate.signum() > 0) {
                BalanceDisplayStore.setBalanceUsd(context, amount.multiply(rate))
                BalanceDisplayStore.setInputCurrency(context, selectedCurrency)
                dialog.dismiss()
                onSaved()
            }
        }
        cancelButton.setOnClickListener { dialog.dismiss() }
        updatePreview()
        dialog.show()
    }

    private fun formatBalanceUsd(value: BigDecimal): String =
        CurrencyFormatter.formatFiat("USD", Coins.of(value)).toString()
}
