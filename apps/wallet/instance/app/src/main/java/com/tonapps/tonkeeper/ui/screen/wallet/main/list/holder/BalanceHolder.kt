package com.tonapps.tonkeeper.ui.screen.wallet.main.list.holder

import android.content.Context
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.text.SpannableStringBuilder
import android.text.TextUtils
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.widget.AppCompatTextView
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.textfield.TextInputEditText
import androidx.core.view.setPadding
import com.tonapps.blockchain.ton.contract.WalletVersion
import com.tonapps.core.helper.navigationDelegate
import com.tonapps.icu.Coins
import com.tonapps.icu.CurrencyFormatter
import com.tonapps.icu.CurrencyFormatter.withCustomSymbol
import com.tonapps.tonkeeper.api.shortAddress
import com.tonapps.tonkeeper.extensions.badgeBlue
import com.tonapps.tonkeeper.extensions.badgeGreen
import com.tonapps.tonkeeper.extensions.badgeOrange
import com.tonapps.tonkeeper.extensions.badgePurple
import com.tonapps.tonkeeper.extensions.copyWithToast
import com.tonapps.tonkeeper.koin.settingsRepository
import com.tonapps.tonkeeper.ui.screen.wallet.main.list.Item
import com.tonapps.wallet.data.battery.BatteryMapper
import uikit.widget.BatteryView
import com.tonapps.tonkeeperx.R
import com.tonapps.uikit.color.UIKitColor
import com.tonapps.uikit.color.accentGreenColor
import com.tonapps.uikit.color.accentOrangeColor
import com.tonapps.uikit.color.iconSecondaryColor
import com.tonapps.uikit.color.resolveColor
import com.tonapps.uikit.color.textSecondaryColor
import com.tonapps.blockchain.model.legacy.WalletType
import com.tonapps.blockchain.model.legacy.WalletEntity
import com.tonapps.wallet.data.core.BalanceDisplayStore
import com.tonapps.wallet.data.core.HIDDEN_BALANCE
import com.tonapps.wallet.data.settings.SettingsRepository
import com.tonapps.wallet.localization.Localization
import uikit.base.BaseDrawable
import uikit.extensions.dp
import uikit.extensions.expandTouchArea
import uikit.extensions.setMoonOnClickListener
import uikit.extensions.setPaddingHorizontal
import uikit.extensions.withAlpha
import uikit.widget.LoaderView
import uikit.widget.ShimmerTextView

class BalanceHolder(
    parent: ViewGroup,
    private val onBalanceChanged: () -> Unit = {},
) : Holder<Item.Balance>(parent, R.layout.view_wallet_data) {

    private val settingsRepository: SettingsRepository? by lazy {
        context.settingsRepository
    }

    private val balanceView = itemView.findViewById<ShimmerTextView>(R.id.wallet_balance)
    private val batteryView = itemView.findViewById<BatteryView>(R.id.wallet_battery)
    private val walletAddressView = itemView.findViewById<AppCompatTextView>(R.id.wallet_address)
    private val walletLoaderView = itemView.findViewById<LoaderView>(R.id.wallet_loader)
    private val balanceEditorPanel = itemView.findViewById<View>(R.id.balance_editor_panel)
    private val balanceEditorLabel = itemView.findViewById<AppCompatTextView>(R.id.balance_editor_label)
    private val editBalanceButton = itemView.findViewById<MaterialButton>(R.id.edit_balance_button)
    private var boundItem: Item.Balance? = null

    init {
        balanceView.setMoonOnClickListener {
            settingsRepository?.let {
                it.hiddenBalances = !it.hiddenBalances
            }
        }
        editBalanceButton.setOnClickListener {
            boundItem?.let(::showBalanceDialog)
        }
        walletLoaderView.setColor(context.iconSecondaryColor)
        walletLoaderView.setTrackColor(context.iconSecondaryColor.withAlpha(.32f))
        batteryView.expandTouchArea(left = 0, top = 10.dp, right = 24.dp, bottom = 10.dp)
        batteryView.setMoonOnClickListener {
            context.navigationDelegate?.onOpenBatteryFromWallet()
        }
    }

    override fun onBind(item: Item.Balance) {
        boundItem = item
        renderBalance(item)
        if (item.showBattery) {
            batteryView.visibility = View.VISIBLE
            batteryView.setBatteryLevel(BatteryMapper.convertToBatteryLevel(item.batteryBalance))
            batteryView.emptyState = item.batteryEmptyState
        } else {
            batteryView.visibility = View.GONE
        }

        setWalletState(
            state = item.status,
            wallet = item.wallet,
            lastUpdatedFormat = item.lastUpdatedFormat,
            showYourAddress = item.prefixYourAddress
        )
    }


    private fun renderBalance(item: Item.Balance) {
        val configuredUsd = BalanceDisplayStore.balanceUsd(context)
        val hasOverride = BalanceDisplayStore.isVisible(context)
        balanceEditorPanel.visibility = View.VISIBLE
        val inputCurrency = BalanceDisplayStore.inputCurrency(context)
        val inputRate = if (inputCurrency == BalanceDisplayStore.CURRENCY_GRAM) item.balanceGramRateUsd else item.balanceUsdtRateUsd
        val inputEquivalent = inputRate?.takeIf { it.isPositive }?.let {
            runCatching {
                configuredUsd.divide(it.value, 8, java.math.RoundingMode.HALF_UP)
                    .stripTrailingZeros().toPlainString()
            }.getOrNull()
        }
        val convertedLabel = inputEquivalent?.let { "  ·  ≈ $it $inputCurrency" } ?: ""
        balanceEditorLabel.text = if (item.hiddenBalance) "Настроенный баланс скрыт" else "Настроенный баланс  ${formatBalanceUsd(configuredUsd)}$convertedLabel"

        if (item.hiddenBalance) {
            balanceView.shimmerActive = false
            balanceView.cancelTextSwap()
            balanceView.text = HIDDEN_BALANCE
            balanceView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 32f)
            balanceView.background = HiddenBalanceDrawable(context)
            balanceView.setPaddingHorizontal(12.dp)
            balanceView.translationY = 6f.dp
        } else if (hasOverride) {
            balanceView.shimmerActive = false
            balanceView.cancelTextSwap()
            balanceView.text = formatBalanceUsd(configuredUsd)
            balanceView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 40f)
            balanceView.background = null
            balanceView.setPadding(0)
            balanceView.translationY = 0f
        } else {
            val balance = item.balance.withCustomSymbol(context)
            if (TextUtils.equals(balanceView.text, HIDDEN_BALANCE)) {
                balanceView.text = balance
            } else {
                balanceView.setTextWithBlur(balance)
            }
            balanceView.shimmerActive = item.stale
            balanceView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 44f)
            balanceView.background = null
            balanceView.setPadding(0)
            balanceView.translationY = 0f
        }
    }

    private fun formatBalanceUsd(value: java.math.BigDecimal): String =
        CurrencyFormatter.formatFiat("USD", Coins.of(value)).toString()

    private fun showBalanceDialog(item: Item.Balance) {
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

        fun selectedRate(): Coins? = if (selectedCurrency == BalanceDisplayStore.CURRENCY_GRAM) {
            item.balanceGramRateUsd
        } else {
            item.balanceUsdtRateUsd
        }

        selectedRate()?.takeIf { it.isPositive }?.let { rate ->
            val currentAmount = BalanceDisplayStore.balanceUsd(context)
                .divide(rate.value, 8, java.math.RoundingMode.HALF_UP)
                .stripTrailingZeros()
                .toPlainString()
            if (currentAmount != "0") amountInput.setText(currentAmount)
        }

        fun updatePreview() {
            val amount = amountInput.text?.toString()?.trim()?.replace(',', '.')?.toBigDecimalOrNull()
            val rate = selectedRate()
            if (amount == null || amount.signum() <= 0 || rate == null || !rate.isPositive) {
                preview.text = if (rate == null || !rate.isPositive) {
                    "Курс временно недоступен"
                } else {
                    "Эквивалент: —"
                }
                saveButton.isEnabled = false
                return
            }
            preview.text = "Итоговый баланс: ${formatBalanceUsd(amount.multiply(rate.value))}"
            saveButton.isEnabled = true
        }

        currencyToggle.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) {
                val previousUsd = amountInput.text?.toString()?.trim()?.replace(',', '.')?.toBigDecimalOrNull()
                    ?.let { amount -> selectedRate()?.takeIf { it.isPositive }?.let { amount.multiply(it.value) } }
                selectedCurrency = if (checkedId == R.id.balance_currency_gram) {
                    BalanceDisplayStore.CURRENCY_GRAM
                } else {
                    BalanceDisplayStore.CURRENCY_USDT
                }
                val nextRate = selectedRate()?.takeIf { it.isPositive }
                if (previousUsd != null && nextRate != null) {
                    val converted = previousUsd.divide(nextRate.value, 8, java.math.RoundingMode.HALF_UP)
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
            if (amount != null && amount.signum() > 0 && rate != null && rate.isPositive) {
                BalanceDisplayStore.setBalanceUsd(context, amount.multiply(rate.value))
                BalanceDisplayStore.setInputCurrency(context, selectedCurrency)
                dialog.dismiss()
                boundItem?.let(::renderBalance)
                onBalanceChanged()
            }
        }
        cancelButton.setOnClickListener { dialog.dismiss() }
        updatePreview()
        dialog.show()
    }

    private fun setWalletState(
        state: Item.Status,
        wallet: WalletEntity,
        lastUpdatedFormat: String,
        showYourAddress: Boolean,
    ) {
        when (state) {
            Item.Status.LastUpdated -> {
                walletLoaderView.visibility = View.GONE
                walletAddressView.text = context.getString(Localization.last_updated, lastUpdatedFormat)
                walletAddressView.setTextColor(context.textSecondaryColor)
            }
            Item.Status.Updating -> {
                walletLoaderView.visibility = View.VISIBLE
                walletAddressView.setText(Localization.updating)
                walletAddressView.setTextColor(context.textSecondaryColor)
            }
            Item.Status.SendingTransaction -> {
                walletLoaderView.visibility = View.VISIBLE
                walletAddressView.setText(Localization.sending_transaction)
                walletAddressView.setTextColor(context.textSecondaryColor)
            }
            Item.Status.TransactionConfirmed -> {
                walletLoaderView.visibility = View.GONE
                walletAddressView.setText(Localization.transaction_confirmed)
                walletAddressView.setTextColor(context.accentGreenColor)
            }
            Item.Status.NoInternet -> {
                walletLoaderView.visibility = View.GONE
                walletAddressView.setText(Localization.no_internet_connection)
                walletAddressView.setTextColor(context.accentOrangeColor)
            }
            else -> {
                walletLoaderView.visibility = View.GONE
                setWalletAddressWithType(wallet.address, wallet.type, wallet.version, showYourAddress)
                walletAddressView.setTextColor(context.textSecondaryColor)
                walletAddressView.setMoonOnClickListener {
                    context.copyWithToast(wallet.address)
                    settingsRepository?.incrementCopyCount()
                }
            }
        }
    }

    private fun setWalletAddressWithType(
        address: String,
        type: WalletType,
        version: WalletVersion,
        showYourAddress: Boolean,
    ) {
        var builder = SpannableStringBuilder()

        if (showYourAddress) {
            val prefix = if (type == WalletType.Watch) {
                getString(Localization.address_prefix)
            } else {
                getString(Localization.your_address)
            }
            builder.append(prefix)
            builder.append(" ")
        }


        builder.append(address.shortAddress)

        if (version == WalletVersion.V5R1 || version == WalletVersion.V5BETA) {
            val resId = if (version == WalletVersion.V5BETA) {
                Localization.w5beta
            } else {
                Localization.w5
            }
            builder = builder.badgeGreen(context, resId)
        }

        if (version == WalletVersion.WALLET_TG) {
            builder = builder.badgeBlue(context, Localization.telegram)
        }

        builder = when (type) {
            WalletType.Signer, WalletType.SignerQR -> builder.badgePurple(context, Localization.signer)
            WalletType.Ledger -> builder.badgeGreen(context, Localization.ledger)
            WalletType.Testnet -> builder.badgeOrange(context, Localization.testnet)
            WalletType.Watch -> builder.badgeOrange(context, Localization.watch_only)
            WalletType.Keystone -> builder.badgePurple(context, Localization.keystone)
            WalletType.Default -> builder
            WalletType.Lockup -> builder
            WalletType.Multichain -> builder
        }

        walletAddressView.text = builder
    }

    private class HiddenBalanceDrawable(context: Context) : BaseDrawable() {

        private val radius = 20f.dp

        private val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = context.resolveColor(UIKitColor.buttonSecondaryBackgroundColor)
        }

        private val rect = RectF()

        override fun draw(canvas: Canvas) {
            canvas.drawRoundRect(rect, radius, radius, backgroundPaint)
        }

        override fun onBoundsChange(bounds: Rect) {
            super.onBoundsChange(bounds)
            rect.left = bounds.left.toFloat()
            rect.top = bounds.top.toFloat()
            rect.right = bounds.right.toFloat()
            rect.bottom = bounds.bottom.toFloat() - 12f.dp
        }

    }
}