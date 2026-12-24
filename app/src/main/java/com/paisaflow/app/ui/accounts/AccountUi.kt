package com.paisaflow.app.ui.accounts

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.paisaflow.app.R
import com.paisaflow.app.domain.model.Account
import com.paisaflow.app.domain.model.AccountIcon
import com.paisaflow.app.domain.money.formatBalance
import com.paisaflow.app.ui.components.LocalCurrency

@get:DrawableRes
val AccountIcon.drawableRes: Int
    get() = when (this) {
        AccountIcon.CASH -> R.drawable.ic_category_money
        AccountIcon.BANK -> R.drawable.ic_account_bank
        AccountIcon.WALLET -> R.drawable.ic_wallet
        AccountIcon.CARD -> R.drawable.ic_account_card
        AccountIcon.SAVINGS -> R.drawable.ic_account_savings
    }

@get:StringRes
val AccountIcon.labelRes: Int
    get() = when (this) {
        AccountIcon.CASH -> R.string.account_icon_cash
        AccountIcon.BANK -> R.string.account_icon_bank
        AccountIcon.WALLET -> R.string.account_icon_wallet
        AccountIcon.CARD -> R.string.account_icon_card
        AccountIcon.SAVINGS -> R.string.account_icon_savings
    }

/** The account's name, saying so when it is archived. */
@Composable
fun accountName(account: Account?): String = when {
    account == null -> ""
    account.isArchived -> stringResource(R.string.category_archived_named, account.name)
    else -> account.name
}

/** The account's icon on a tile of its colour. Decorative: the name is always shown beside it. */
@Composable
fun AccountTile(account: Account, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(40.dp).background(Color(account.color), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(AccountIcon.fromKey(account.icon).drawableRes),
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(20.dp),
        )
    }
}

/**
 * A balance. One below zero has no minus sign: it is in the warning colour, and is called
 * overdrawn to screen readers, which cannot see the colour.
 */
@Composable
fun BalanceText(
    paisa: Long,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
) {
    val text = formatBalance(paisa, LocalCurrency.current)
    val spoken = stringResource(R.string.balance_overdrawn, text)
    Text(
        text,
        style = style,
        color = if (paisa < 0) MaterialTheme.colorScheme.error else color,
        modifier = if (paisa < 0) modifier.semantics { contentDescription = spoken } else modifier,
    )
}
