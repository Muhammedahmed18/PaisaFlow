package com.paisaflow.app.ui.accounts

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paisaflow.app.data.repository.AccountNotEmptyException
import com.paisaflow.app.data.repository.AccountRemoval
import com.paisaflow.app.data.repository.AccountRepository
import com.paisaflow.app.data.repository.DuplicateAccountNameException
import com.paisaflow.app.data.repository.LastAccountException
import com.paisaflow.app.domain.model.Account
import com.paisaflow.app.domain.model.AccountIcon
import com.paisaflow.app.domain.model.CategoryColor
import com.paisaflow.app.domain.model.MAX_ACCOUNT_NAME_LENGTH
import com.paisaflow.app.domain.money.AmountError
import com.paisaflow.app.domain.money.AmountParseResult
import com.paisaflow.app.domain.money.formatPkrForInput
import com.paisaflow.app.domain.money.parsePkr
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

sealed interface AccountError {
    data object BlankName : AccountError
    data object DuplicateName : AccountError
    data class ArchivedName(val id: Long) : AccountError
    data object LastAccount : AccountError
    data class NotEmpty(val balancePaisa: Long) : AccountError
    data object Failed : AccountError
}

enum class AccountChange { Added, Deleted, Archived }

private const val NAME_KEY = "name"
private const val ICON_KEY = "icon"
private const val COLOR_KEY = "color"
private const val BALANCE_KEY = "balance"
private const val EXCLUDE_KEY = "exclude"
private const val ICON_CHOSEN_KEY = "iconChosen"

/** Edits the account [accountId], or creates one when it is null. */
class AccountEditorViewModel(
    private val accounts: AccountRepository,
    private val savedState: SavedStateHandle,
    val accountId: Long?,
) : ViewModel() {

    var name by mutableStateOf(savedState[NAME_KEY] ?: "")
        private set
    var icon by mutableStateOf(savedState[ICON_KEY] ?: AccountIcon.BANK.key)
        private set
    var color by mutableIntStateOf(savedState[COLOR_KEY] ?: CategoryColor.BLUE.argb)
        private set

    var excludeFromTotals by mutableStateOf(savedState[EXCLUDE_KEY] ?: false)
        private set

    /** What the account holds now, in plain digits; the field adds the commas. */
    val balance = TextFieldState(savedState[BALANCE_KEY] ?: "")

    var balanceError by mutableStateOf<AmountError?>(null)
        private set
    var error by mutableStateOf<AccountError?>(null)
        private set
    var isInUse by mutableStateOf(false)
        private set
    var isReady by mutableStateOf(false)
        private set
    var isBusy by mutableStateOf(false)
        private set
    var isFinished by mutableStateOf(false)
        private set
    var change by mutableStateOf<AccountChange?>(null)
        private set

    /** Set when saving would change the balance, so that the user is asked first. */
    var confirmBalance by mutableStateOf(false)
        private set

    private var original by mutableStateOf<Account?>(null)

    /** The balance when the editor opened. Zero for a new account. */
    var savedBalancePaisa by mutableLongStateOf(0L)
        private set

    /**
     * The field as it opens. A balance below zero is left out, because the field takes no sign and
     * the number alone would read as money in the account.
     */
    private var savedBalanceText = ""

    val savedName: String get() = original?.name.orEmpty()

    val openingBalancePaisa: Long get() = original?.openingBalancePaisa ?: 0

    val hasUnsavedInput: Boolean
        get() {
            val typed = balance.text.toString()
            if (accountId == null) return name.isNotBlank() || typed.isNotEmpty() || excludeFromTotals
            val saved = original ?: return false
            return name != saved.name || icon != saved.icon || color != saved.color ||
                typed != savedBalanceText ||
                excludeFromTotals != saved.excludeFromTotals
        }

    init {
        val restored = savedState.contains(BALANCE_KEY)
        viewModelScope.launch {
            try {
                if (accountId != null) {
                    val current = accounts.find(accountId)
                    if (current == null) {
                        isFinished = true
                        return@launch
                    }
                    original = current
                    isInUse = accounts.isInUse(accountId)
                    savedBalancePaisa = accounts.balanceOf(accountId) ?: 0
                    if (savedBalancePaisa >= 0) savedBalanceText = formatPkrForInput(savedBalancePaisa)
                    if (!restored) {
                        changeName(current.name)
                        changeIcon(current.icon)
                        changeColor(current.color)
                        changeExclude(current.excludeFromTotals)
                        balance.edit { replace(0, length, savedBalanceText) }
                    }
                }
                savedState[BALANCE_KEY] = balance.text.toString()
                isReady = true
                snapshotFlow { balance.text.toString() }.drop(1).collect {
                    savedState[BALANCE_KEY] = it
                    balanceError = null
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = AccountError.Failed
            }
        }
    }

    fun changeName(value: String) {
        name = value.take(MAX_ACCOUNT_NAME_LENGTH)
        savedState[NAME_KEY] = name
        // A new account takes the icon its name suggests, until the user picks one.
        if (accountId == null && savedState.get<Boolean>(ICON_CHOSEN_KEY) != true) {
            setIcon(AccountIcon.guess(name) ?: AccountIcon.BANK)
        }
        error = null
    }

    fun changeIcon(value: String) {
        savedState[ICON_CHOSEN_KEY] = true
        icon = value
        savedState[ICON_KEY] = value
    }

    private fun setIcon(value: AccountIcon) {
        icon = value.key
        savedState[ICON_KEY] = value.key
    }

    fun changeColor(value: Int) {
        color = value
        savedState[COLOR_KEY] = value
    }

    fun changeExclude(value: Boolean) {
        excludeFromTotals = value
        savedState[EXCLUDE_KEY] = value
    }

    fun dismissConfirm() {
        confirmBalance = false
    }

    fun save(balanceConfirmed: Boolean = false) {
        if (!isReady || isBusy || isFinished) return
        confirmBalance = false
        val typed = balance.text.toString()
        val parsed = parsePkr(typed.ifEmpty { "0" }, allowZero = true)
        balanceError = (parsed as? AmountParseResult.Invalid)?.error
        if (name.isBlank()) error = AccountError.BlankName
        if (parsed !is AmountParseResult.Valid || name.isBlank()) return
        // Null while the field is as it opened, so that saving a new name leaves the money alone.
        val newBalance = parsed.paisa.takeIf { typed != savedBalanceText && it != savedBalancePaisa }
        if (accountId != null && newBalance != null && !balanceConfirmed) {
            confirmBalance = true
            return
        }
        write {
            if (accountId == null) {
                accounts.add(name, icon, color, parsed.paisa, excludeFromTotals)
                change = AccountChange.Added
            } else {
                accounts.edit(accountId, name, icon, color, newBalance, excludeFromTotals)
            }
        }
    }

    /** Deletes the account, or archives it when it has entries. */
    fun remove() {
        val id = accountId ?: return
        if (!isReady || isBusy || isFinished) return
        write {
            change = when (accounts.remove(id)) {
                AccountRemoval.DELETED -> AccountChange.Deleted
                AccountRemoval.ARCHIVED -> AccountChange.Archived
                null -> null
            }
        }
    }

    fun restoreArchived(id: Long) = write { accounts.restore(id) }

    private fun write(block: suspend () -> Unit) {
        isBusy = true
        error = null
        viewModelScope.launch {
            try {
                block()
                isFinished = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: DuplicateAccountNameException) {
                error = e.archivedId?.let { AccountError.ArchivedName(it) } ?: AccountError.DuplicateName
            } catch (e: LastAccountException) {
                error = AccountError.LastAccount
            } catch (e: AccountNotEmptyException) {
                error = AccountError.NotEmpty(e.balancePaisa)
            } catch (e: Exception) {
                error = AccountError.Failed
            } finally {
                isBusy = false
            }
        }
    }
}
