package com.tonapps.tonkeeper.ui.screen.token.viewer.list.holder

import android.view.View
import android.app.AlertDialog
import android.content.Context
import android.text.InputType
import android.widget.EditText
import android.view.ViewGroup
import androidx.appcompat.widget.AppCompatTextView
import androidx.appcompat.widget.AppCompatButton
import com.tonapps.bus.generated.Events.DepositFlow.DepositFlowFrom
import com.tonapps.icu.CurrencyFormatter.withCustomSymbol
import com.tonapps.tonkeeper.ui.screen.token.viewer.list.Item
import com.tonapps.tonkeeper.ui.screen.tronfees.TronFeesScreen
import com.tonapps.tonkeeperx.R
import com.tonapps.wallet.data.core.HIDDEN_BALANCE
import com.tonapps.wallet.localization.Plurals
import uikit.navigation.Navigation.Companion.navigation
import uikit.widget.AsyncImageView
import uikit.extensions.setMoonOnClickListener
import java.math.BigDecimal

class BalanceHolder(parent: ViewGroup): Holder<Item.Balance>(parent, R.layout.view_token_balance) {

    private val balanceView = findViewById<AppCompatTextView>(R.id.balance)
    private val fiatBalanceView = findViewById<AppCompatTextView>(R.id.fiat_balance)
    private val iconView = findViewById<AsyncImageView>(R.id.icon)
    private val networkIconView = findViewById<AsyncImageView>(R.id.network_icon)
    private val availableTransfersContainerView = findViewById<View>(R.id.available_transfers_container)
    private val availableTransfersView = findViewById<AppCompatTextView>(R.id.available_transfers)
    private val demoBalanceView = findViewById<AppCompatTextView>(R.id.demo_balance_value)
    private val demoBalanceButton = findViewById<AppCompatButton>(R.id.demo_balance_button)

    override fun onBind(item: Item.Balance) {
        balanceView.text = if (item.hiddenBalance) {
            HIDDEN_BALANCE
        } else {
            item.balance.withCustomSymbol(context)
        }
        fiatBalanceView.text = if (item.hiddenBalance) {
            HIDDEN_BALANCE
        } else {
            item.fiat.withCustomSymbol(context)
        }
        val demoPrefs = context.getSharedPreferences("token_demo_balances", Context.MODE_PRIVATE)
        val demoKey = "${item.wallet.id}_${item.tokenAddress}"
        fun refreshDemoBalance() {
            val value = demoPrefs.getString(demoKey, "0") ?: "0"
            demoBalanceView.text = "DEMO-баланс: $value ${item.balance.toString().substringAfter(' ', "")}"
        }
        refreshDemoBalance()
        demoBalanceButton.setOnClickListener {
            val input = EditText(context).apply {
                inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
                hint = "Сумма"
            }
            AlertDialog.Builder(context)
                .setTitle("Добавить DEMO-баланс")
                .setMessage("Сумма будет показана отдельно и не изменит реальные средства, историю или блокчейн.")
                .setView(input)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Добавить") { _, _ ->
                    val entered = input.text.toString().trim().replace(',', '.')
                    try {
                        val addition = BigDecimal(entered)
                        if (addition.signum() > 0) {
                            val current = BigDecimal(demoPrefs.getString(demoKey, "0") ?: "0")
                            val updated = current.add(addition).stripTrailingZeros().toPlainString()
                            demoPrefs.edit().putString(demoKey, updated).apply()
                            refreshDemoBalance()
                        }
                    } catch (_: NumberFormatException) {
                        // Ignore empty or invalid input; the real token balance is untouched.
                    }
                }
                .show()
        }

        iconView.setImageURI(item.iconUri)
        networkIconView.setLocalRes(item.networkIconRes)
        networkIconView.visibility = if (item.showNetwork) {
            View.VISIBLE
        } else {
            View.GONE
        }

        if (item.availableTransfers != null && item.availableTransfers > 0) {
            availableTransfersContainerView.visibility = View.VISIBLE
            availableTransfersView.text = context.resources.getQuantityString(
                Plurals.transfers_available,
                item.availableTransfers,
                item.availableTransfers
            )
            availableTransfersContainerView.setMoonOnClickListener {
                context.navigation?.add(TronFeesScreen.newInstance(item.wallet, DepositFlowFrom.JettonScreen))
            }
        } else {
            availableTransfersContainerView.visibility = View.GONE
        }
    }
}