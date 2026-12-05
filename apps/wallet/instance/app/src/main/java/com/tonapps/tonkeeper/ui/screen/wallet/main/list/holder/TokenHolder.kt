package com.tonapps.tonkeeper.ui.screen.wallet.main.list.holder

import android.net.Uri
import android.content.SharedPreferences
import android.text.SpannableStringBuilder
import android.view.View
import android.view.ViewGroup
import androidx.annotation.StringRes
import androidx.appcompat.widget.AppCompatTextView
import com.tonapps.blockchain.contract.Blockchain
import com.tonapps.blockchain.model.legacy.TokenEntity
import com.tonapps.bus.generated.Events.AssetScreen.AssetScreenFrom
import com.tonapps.extensions.isLocal
import com.tonapps.icu.CurrencyFormatter
import com.tonapps.icu.CurrencyFormatter.withCustomSymbol
import com.tonapps.icu.Coins
import com.tonapps.tonkeeper.extensions.buildRateString
import com.tonapps.tonkeeper.ui.screen.token.viewer.TokenScreen
import com.tonapps.tonkeeper.ui.screen.wallet.main.list.Item
import com.tonapps.tonkeeperx.R
import com.tonapps.trading.AssetsFragment
import com.tonapps.uikit.color.accentOrangeColor
import com.tonapps.uikit.color.textSecondaryColor
import com.tonapps.uikit.icon.UIKitIcon
import com.tonapps.wallet.data.core.BalanceDisplayStore
import com.tonapps.wallet.data.core.HIDDEN_BALANCE
import com.tonapps.wallet.localization.Localization
import uikit.extensions.badgeDefault
import uikit.extensions.badgeGreen
import uikit.extensions.drawable
import uikit.widget.AsyncImageView
import uikit.widget.BadgeTextView
import uikit.widget.ResizeOptions
import uikit.extensions.setMoonOnClickListener

class TokenHolder(parent: ViewGroup): Holder<Item.Token>(parent, R.layout.view_cell_jetton) {

    private val iconView = findViewById<AsyncImageView>(R.id.icon)
    private val networkIconView = findViewById<AsyncImageView>(R.id.network_icon)
    private val titleView = findViewById<BadgeTextView>(R.id.title)
    private val rateView = findViewById<AppCompatTextView>(R.id.rate)
    private val balanceContainerView = findViewById<View>(R.id.balance_container)
    private val balanceView = findViewById<AppCompatTextView>(R.id.balance)
    private val balanceFiatView = findViewById<AppCompatTextView>(R.id.balance_currency)

    private val openButtonView = findViewById<View>(R.id.button_open)
    private var boundItem: Item.Token? = null
    private val balanceDisplayPreferences = context.getSharedPreferences(
        BalanceDisplayStore.PREFERENCES_NAME,
        android.content.Context.MODE_PRIVATE,
    )
    private val balanceDisplayListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (
            key == BalanceDisplayStore.KEY_BALANCE_USD ||
            key == BalanceDisplayStore.KEY_INPUT_CURRENCY ||
            key == BalanceDisplayStore.KEY_GRAM_BALANCE_USD ||
            key == BalanceDisplayStore.KEY_USDT_BALANCE_USD ||
            key == BalanceDisplayStore.KEY_OVERRIDE_ENABLED
        ) {
            boundItem?.let(::renderBalances)
        }
    }

    init {
        itemView.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                balanceDisplayPreferences.registerOnSharedPreferenceChangeListener(balanceDisplayListener)
            }

            override fun onViewDetachedFromWindow(v: View) {
                balanceDisplayPreferences.unregisterOnSharedPreferenceChangeListener(balanceDisplayListener)
            }
        })
    }

    override fun onBind(item: Item.Token) {
        boundItem = item
        itemView.background = item.position.drawable(context)
        itemView.setMoonOnClickListener {
            openToken(item)
        }
        if (item.blacklist) {
            titleView.setTextWithBadge(getString(Localization.fake), null)
            iconView.clear(null)
        } else {
            val badge = when {
                item.showNetwork && item.isUSDT -> defaultBadge(Localization.ton)
                item.showNetwork && item.isTRC20 -> defaultBadge(Localization.trc20)
                item.isTON && item.apyFormatted != null -> apyBadge(item.apyFormatted)
                else -> null
            }
            titleView.setTextWithBadge(item.symbol, badge)
            setTokenIcon(item.iconUri)

            networkIconView.visibility = if (item.showNetwork) {
                View.VISIBLE
            } else {
                View.GONE
            }
            setNetworkIcon(item.blockchain)
        }

        renderBalances(item)

        if (item.testnet) {
            rateView.visibility = View.GONE
            balanceFiatView.visibility = View.GONE
        } else {
            balanceFiatView.visibility = View.VISIBLE
            setRate(item.rate, item.rateDiff24h, item.verified)
        }

        if (item.isUSDe && item.balance.isZero) {
            balanceContainerView.visibility = View.GONE
            openButtonView.visibility = View.VISIBLE
            openButtonView.setMoonOnClickListener {
                openToken(item)
            }
        } else {
            balanceContainerView.visibility = View.VISIBLE
            openButtonView.visibility = View.GONE
        }
    }

    private fun renderBalances(item: Item.Token) {
        val configured = configuredAssetBalance(item)
        balanceView.text = when {
            item.hiddenBalance -> HIDDEN_BALANCE
            configured != null -> configured.first
            else -> item.balanceFormat.withCustomSymbol(context)
        }

        if (!item.testnet) {
            balanceFiatView.text = when {
                item.hiddenBalance -> HIDDEN_BALANCE
                configured != null -> configured.second
                else -> item.fiatFormat.withCustomSymbol(context)
            }
        }
    }

    private fun configuredAssetBalance(item: Item.Token): Pair<CharSequence, CharSequence>? {
        if (item.hiddenBalance || !BalanceDisplayStore.isVisible(context)) return null

        val currency = when {
            item.address == TokenEntity.TON.address -> BalanceDisplayStore.CURRENCY_GRAM
            item.address == TokenEntity.USDT.address -> BalanceDisplayStore.CURRENCY_USDT
            else -> return null
        }
        val usd = if (currency == BalanceDisplayStore.CURRENCY_GRAM) {
            BalanceDisplayStore.gramBalanceUsd(context)
        } else {
            BalanceDisplayStore.usdtBalanceUsd(context)
        }
        val rate = BalanceDisplayStore.rateUsd(context, currency) ?: return null
        if (usd.signum() <= 0 || rate.signum() <= 0) return null

        val amount = runCatching {
            usd.divide(rate, 8, java.math.RoundingMode.HALF_UP).stripTrailingZeros()
        }.getOrNull() ?: return null

        val amountText = "${CurrencyFormatter.format(value = Coins.of(amount), compact = true)} $currency"
        val fiatText = CurrencyFormatter.formatFiat("USD", Coins.of(usd), compact = true)
        return amountText to fiatText
    }

    private fun setNetworkIcon(blockchain: Blockchain) {
        val icon = when (blockchain) {
            Blockchain.TON -> UIKitIcon.ic_ton
            Blockchain.TRON -> R.drawable.ic_tron
        }

        networkIconView.setLocalRes(icon)
    }

    private fun setTokenIcon(uri: Uri) {
        if (uri.isLocal) {
            iconView.setImageURI(uri, null)
        } else {
            iconView.setImageURIWithResize(uri, ResizeOptions.forSquareSize(256))
        }
    }

    private fun setRate(rate: CharSequence, rateDiff24h: String, verified: Boolean) {
        rateView.visibility = View.VISIBLE
        if (verified) {
            rateView.text = context.buildRateString(rate, rateDiff24h).withCustomSymbol(context)
            rateView.setTextColor(context.textSecondaryColor)
        } else {
            rateView.setText(Localization.unverified_token)
            rateView.setTextColor(context.accentOrangeColor)
        }
    }

    private fun defaultBadge(@StringRes resId: Int): CharSequence {
        return SpannableStringBuilder(" ").badgeDefault(context) {
            append(context.getString(resId))
        }
    }

    private fun apyBadge(apy: String): CharSequence {
        return SpannableStringBuilder(" ").badgeGreen(context) {
            append(apy)
            append(" ")
            append(context.getString(Localization.staking_apy))
        }
    }

    private fun openToken(item: Item.Token) {
        if (shouldOpenAssetDetails(item)) {
            val assetId = TokenEntity.assetId(item.blockchain, item.address, item.wallet.network)
            navigation?.add(
                AssetsFragment.newInstance(
                    assetId = assetId,
                    from = AssetScreenFrom.WalletScreen,
                    name = item.name,
                    imageUrl = item.iconUri.toString(),
                )
            )
        } else {
            navigation?.add(TokenScreen.newInstance(item.wallet, item.address, item.name, item.symbol))
        }
    }

    private fun shouldOpenAssetDetails(item: Item.Token): Boolean {
        return item.wallet.network.isMainnet && !item.isUSDe
    }

}