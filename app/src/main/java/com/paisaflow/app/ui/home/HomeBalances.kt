package com.paisaflow.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paisaflow.app.R
import com.paisaflow.app.domain.money.formatBalance
import com.paisaflow.app.ui.accounts.AccountBalance
import com.paisaflow.app.ui.accounts.AccountTile
import com.paisaflow.app.ui.accounts.BalanceText
import com.paisaflow.app.ui.accounts.accountName
import com.paisaflow.app.ui.components.LocalCurrency
import com.paisaflow.app.ui.components.isLargeText
import com.paisaflow.app.ui.components.rowColors
import kotlinx.coroutines.launch

/** How many account icons a card shows before it counts the rest. */
private const val ICONS_SHOWN = 6

private enum class AccountGroup(val title: Int) {
    AVAILABLE(R.string.home_available),
    SAVINGS(R.string.home_savings),
}

/**
 * The money that is available, and the savings kept apart from it. A tap on either lists its
 * accounts in a bottom sheet, and a tap on one of those shows its history.
 */
@Composable
internal fun Balances(state: HomeUiState, onOpenAccount: (Long) -> Unit) {
    val (savings, available) = state.accountCards.partition { it.account.excludeFromTotals }
    var shown by rememberSaveable { mutableStateOf<AccountGroup?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GroupCard(
            title = stringResource(R.string.home_available),
            paisa = state.balancePaisa,
            accounts = available,
            largest = 52.sp,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            onOpen = { shown = AccountGroup.AVAILABLE },
        )
        if (savings.isNotEmpty()) {
            GroupCard(
                title = stringResource(R.string.home_savings),
                paisa = state.savingsPaisa,
                accounts = savings,
                largest = 28.sp,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
                note = stringResource(R.string.home_savings_note),
                onOpen = { shown = AccountGroup.SAVINGS },
            )
        }
    }

    shown?.let { group ->
        val isSavings = group == AccountGroup.SAVINGS
        AccountsSheet(
            title = stringResource(group.title),
            paisa = if (isSavings) state.savingsPaisa else state.balancePaisa,
            accounts = if (isSavings) savings else available,
            note = if (isSavings) stringResource(R.string.home_savings_note) else null,
            onOpenAccount = onOpenAccount,
            onDismiss = { shown = null },
        )
    }
}

@Composable
private fun GroupCard(
    title: String,
    paisa: Long,
    accounts: List<AccountBalance>,
    largest: TextUnit,
    color: Color,
    contentColor: Color,
    onOpen: () -> Unit,
    note: String? = null,
) {
    val showAccounts = stringResource(R.string.home_show_accounts)
    Surface(
        onClick = onOpen,
        enabled = accounts.isNotEmpty(),
        color = color,
        contentColor = contentColor,
        shape = MaterialTheme.shapes.extraLargeIncreased,
        modifier = Modifier.fillMaxWidth().semantics {
            if (accounts.isNotEmpty()) onClick(label = showAccounts, action = null)
        },
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMediumEmphasized)
            LargeAmount(paisa, largest)
            if (note != null) Text(note, style = MaterialTheme.typography.bodySmall)
            if (accounts.isNotEmpty()) AccountIcons(accounts)
        }
    }
}

/** The icons of the accounts behind a figure, read out as their names. */
@Composable
private fun AccountIcons(accounts: List<AccountBalance>) {
    val names = accounts.map { accountName(it.account) }.joinToString()
    FlowRow(
        modifier = Modifier.padding(top = 8.dp).semantics { contentDescription = names },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        accounts.take(ICONS_SHOWN).forEach { AccountTile(it.account, Modifier.size(40.dp).clip(CircleShape)) }
        if (accounts.size > ICONS_SHOWN) {
            Text("+${accounts.size - ICONS_SHOWN}", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountsSheet(
    title: String,
    paisa: Long,
    accounts: List<AccountBalance>,
    note: String?,
    onOpenAccount: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    modifier = Modifier.semantics { heading() },
                )
                BalanceText(paisa, MaterialTheme.typography.displaySmallEmphasized.copy(fontWeight = FontWeight.Bold))
                if (note != null) {
                    Text(
                        note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            accounts.forEachIndexed { index, item ->
                SheetRow(item, ListItemDefaults.segmentedShapes(index, accounts.size)) {
                    // Slides the sheet away before the screen changes under it.
                    scope.launch { sheetState.hide() }.invokeOnCompletion {
                        onDismiss()
                        onOpenAccount(item.account.id)
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetRow(item: AccountBalance, shapes: ListItemShapes, onClick: () -> Unit) {
    val large = isLargeText()
    val balance = @Composable {
        BalanceText(item.balancePaisa, MaterialTheme.typography.titleMedium)
    }
    SegmentedListItem(
        onClick = onClick,
        shapes = shapes,
        modifier = Modifier.padding(bottom = ListItemDefaults.SegmentedGap).heightIn(min = 64.dp),
        colors = rowColors(),
        verticalAlignment = Alignment.CenterVertically,
        leadingContent = { AccountTile(item.account) },
        trailingContent = if (large) null else balance,
        // With large text the balance goes under the name, which it would otherwise crush.
        supportingContent = if (large) balance else null,
    ) {
        Text(accountName(item.account), style = MaterialTheme.typography.titleMedium)
    }
}

/** A balance on one line, made smaller when it would not fit. Below zero it is in the warning colour. */
@Composable
private fun LargeAmount(paisa: Long, largest: TextUnit) {
    val text = formatBalance(paisa, LocalCurrency.current)
    val spoken = stringResource(R.string.balance_overdrawn, text)
    Text(
        text,
        color = if (paisa < 0) MaterialTheme.colorScheme.error else Color.Unspecified,
        style = MaterialTheme.typography.displayMediumEmphasized,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = largest),
        modifier = if (paisa < 0) Modifier.semantics { contentDescription = spoken } else Modifier,
    )
}
