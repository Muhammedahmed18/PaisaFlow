package com.paisaflow.app.data.repository

import androidx.room3.withWriteTransaction
import com.paisaflow.app.data.db.AccountEntity
import com.paisaflow.app.data.db.CategoryEntity
import com.paisaflow.app.data.db.PaisaFlowDatabase
import com.paisaflow.app.data.db.TransactionEntity
import com.paisaflow.app.data.db.TransferEntity
import com.paisaflow.app.domain.csv.CsvBadRow
import com.paisaflow.app.domain.csv.CsvFileError
import com.paisaflow.app.domain.csv.CsvReadResult
import com.paisaflow.app.domain.csv.CsvRow
import com.paisaflow.app.domain.csv.CsvRowType
import com.paisaflow.app.domain.csv.CsvTable
import com.paisaflow.app.domain.csv.ImportMapping
import com.paisaflow.app.domain.csv.nameKey
import com.paisaflow.app.domain.csv.readCsv
import com.paisaflow.app.domain.csv.writeLedgerCsv
import com.paisaflow.app.domain.model.AccountIcon
import com.paisaflow.app.domain.model.CategoryColor
import com.paisaflow.app.domain.model.CategoryIcon
import com.paisaflow.app.domain.model.Currency
import com.paisaflow.app.domain.model.TransactionType
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A category an import would create. */
data class NewCategory(
    val name: String,
    val type: TransactionType,
    /** The main category it is created under, if any. */
    val parent: String? = null,
)

/** What an account holds once the import is done. */
data class ImportedBalance(val account: String, val balancePaisa: Long, val isNew: Boolean)

/** What importing a file would do. Unless the user skips [badRows], nothing is saved while there are any. */
data class ImportSummary(
    val badRows: List<CsvBadRow> = emptyList(),
    /** The file is a TrackWallet export, which has no opening balances. */
    val fromTrackWallet: Boolean = false,
    /** Rows whose note or a name was cut to the app's limit. */
    val shortened: Int = 0,
    val income: Int = 0,
    val expenses: Int = 0,
    val transfers: Int = 0,
    /** Entries the app already has, counted whether or not they are added again. */
    val duplicates: Int = 0,
    val newAccounts: List<String> = emptyList(),
    val newCategories: List<NewCategory> = emptyList(),
    /** Archived accounts that come back because they receive money. */
    val restoredAccounts: List<String> = emptyList(),
    /** Accounts whose own opening balance setting stays, although the file has another. */
    val keptOpenings: List<String> = emptyList(),
    /** Accounts that start with the file's opening balance setting instead of their empty one. */
    val changedOpenings: List<String> = emptyList(),
    val balances: List<ImportedBalance> = emptyList(),
) {
    val entries: Int get() = income + expenses + transfers

    val hasChanges: Boolean
        get() = entries > 0 || newAccounts.isNotEmpty() || changedOpenings.isNotEmpty()
}

sealed interface ImportCheck {
    data class Failed(val error: CsvFileError) : ImportCheck
    data class Ready(val summary: ImportSummary) : ImportCheck

    /** Another app's file: the user says what its columns hold. */
    data class Columns(
        val table: CsvTable,
        val suggested: ImportMapping,
        /** The accounts an entry without one can go to. */
        val accounts: List<String>,
    ) : ImportCheck
}

/** Writes the records to CSV and reads such a file back. */
class CsvRepository(
    private val database: PaisaFlowDatabase,
    private val clock: Clock,
    /** The latest date an entry may have: today where the user is. */
    private val latestDate: () -> LocalDate,
) {
    /** Every account's opening balance, then the entries, oldest first. */
    suspend fun export(currency: Currency): String = withContext(Dispatchers.Default) {
        // One transaction, so the file is a single moment of the records.
        writeLedgerCsv(database.withWriteTransaction { ledgerRows() }, currency)
    }

    /** Says what [import] would do, and saves nothing. */
    suspend fun preview(
        text: String,
        currency: Currency,
        addDuplicates: Boolean,
        mapping: ImportMapping? = null,
        skipBadRows: Boolean = false,
    ): ImportCheck = withContext(Dispatchers.Default) {
        checked(text, currency, mapping) { plan(it, addDuplicates, skipBadRows).summary }
    }

    /**
     * Adds the file's records in one transaction: all of them or, if anything goes wrong, none.
     * The result has bad rows, and nothing is saved, if there are any and [skipBadRows] is off.
     */
    suspend fun import(
        text: String,
        currency: Currency,
        addDuplicates: Boolean,
        mapping: ImportMapping? = null,
        skipBadRows: Boolean = false,
    ): ImportCheck = withContext(Dispatchers.Default) {
        checked(text, currency, mapping) {
            val plan = plan(it, addDuplicates, skipBadRows)
            if (plan.summary.badRows.isEmpty() || skipBadRows) save(plan)
            plan.summary
        }
    }

    private suspend fun checked(
        text: String,
        currency: Currency,
        mapping: ImportMapping?,
        then: suspend (CsvReadResult.Read) -> ImportSummary,
    ): ImportCheck {
        val accounts = database.accountDao().getAll().filterNot { it.isArchived }.map { it.name }
        return when (val read = readCsv(text, currency, latestDate(), mapping, accounts)) {
            is CsvReadResult.Failed -> ImportCheck.Failed(read.error)
            is CsvReadResult.NeedsColumns -> ImportCheck.Columns(read.table, read.suggested, accounts)
            is CsvReadResult.Read -> ImportCheck.Ready(database.withWriteTransaction { then(read) })
        }
    }

    private suspend fun ledgerRows(): List<CsvRow> {
        val accounts = database.accountDao().getAll()
        val accountNames = accounts.associate { it.id to it.name }
        val allCategories = database.categoryDao().getAll().associateBy { it.id }

        val openings = accounts.map {
            CsvRow(
                type = CsvRowType.OPENING,
                amountPaisa = it.openingBalancePaisa,
                account = it.name,
                leftOut = it.excludeFromTotals,
            )
        }
        val entries = database.transactionDao().getAll().map {
            it.createdAt to CsvRow(
                type = if (it.type == TransactionType.INCOME) CsvRowType.INCOME else CsvRowType.EXPENSE,
                amountPaisa = it.amountPaisa,
                account = accountNames.getValue(it.accountId),
                date = LocalDate.ofEpochDay(it.dateEpochDay),
                time = it.minuteOfDay?.toTime(),
                category = allCategories.getValue(it.categoryId)
                    .let { own -> own.parentId?.let(allCategories::getValue) ?: own }.name,
                subcategory = allCategories.getValue(it.categoryId).takeIf { own -> own.parentId != null }?.name,
                note = it.note,
            )
        } + database.transferDao().getAll().map {
            it.createdAt to CsvRow(
                type = CsvRowType.TRANSFER,
                amountPaisa = it.amountPaisa,
                account = accountNames.getValue(it.fromAccountId),
                date = LocalDate.ofEpochDay(it.dateEpochDay),
                time = it.minuteOfDay?.toTime(),
                toAccount = accountNames.getValue(it.toAccountId),
                note = it.note,
            )
        }
        val oldestFirst = entries.sortedWith(
            compareBy<Pair<Long, CsvRow>> { it.second.date }
                // An entry without a time sorts before the timed ones of its day, as in History.
                .thenBy { it.second.time?.toSecondOfDay() ?: -1 }
                .thenBy { it.first },
        )
        return openings + oldestFirst.map { it.second }
    }

    private class AccountPlan(
        /** Null if the import creates it. */
        val current: AccountEntity?,
        val name: String,
        var openingPaisa: Long = current?.openingBalancePaisa ?: 0,
        var leftOut: Boolean = current?.excludeFromTotals ?: false,
        var balancePaisa: Long = 0,
        var restore: Boolean = false,
    )

    private class Plan(
        val summary: ImportSummary,
        val accounts: Map<String, AccountPlan>,
        val categories: Map<Pair<TransactionType, String>, Long?>,
        val entries: List<CsvRow>,
    )

    private suspend fun plan(read: CsvReadResult.Read, addDuplicates: Boolean, skipBadRows: Boolean): Plan {
        if (read.badRows.isNotEmpty() && !skipBadRows) {
            return Plan(ImportSummary(badRows = read.badRows), emptyMap(), emptyMap(), emptyList())
        }
        val accountDao = database.accountDao()

        val accounts = LinkedHashMap<String, AccountPlan>()
        for (account in accountDao.getAll()) {
            accounts[nameKey(account.name)] = AccountPlan(account, account.name).also {
                it.balancePaisa =
                    Math.addExact(account.openingBalancePaisa, accountDao.netEntries(account.id))
            }
        }
        fun account(name: String) = accounts.getOrPut(nameKey(name)) { AccountPlan(null, name) }

        val keptOpenings = mutableListOf<String>()
        val changedOpenings = mutableListOf<String>()
        for (row in read.rows.filter { it.type == CsvRowType.OPENING }) {
            val account = account(row.account)
            val current = account.current
            val differs = current != null && (
                current.openingBalancePaisa != row.amountPaisa || current.excludeFromTotals != row.leftOut
                )
            // Only an account that was never used takes the file's figure.
            val unused = current == null ||
                (current.openingBalancePaisa == 0L && accountDao.countEntries(current.id) == 0)
            if (unused) {
                account.balancePaisa =
                    Math.addExact(account.balancePaisa, row.amountPaisa - account.openingPaisa)
                account.openingPaisa = row.amountPaisa
                account.leftOut = row.leftOut
                if (differs) {
                    changedOpenings.add(account.name)
                    if (current.isArchived && row.amountPaisa != 0L) account.restore = true
                }
            } else if (differs) {
                keptOpenings.add(account.name)
            }
        }

        val categories = LinkedHashMap<Pair<TransactionType, String>, Long?>()
        val categoryNames = mutableMapOf<Long, String>()
        // Where each name stands, to know whether a new subcategory can go under it.
        val mains = mutableSetOf<Pair<TransactionType, String>>()
        for (category in database.categoryDao().getAll()) {
            if (category.parentId == null && !category.isArchived) {
                mains.add(category.type to nameKey(category.name))
            }
            categories[category.type to nameKey(category.name)] = category.id
            categoryNames[category.id] = category.name
        }

        // How many of each entry the app already has, so two real identical ones both survive.
        val existing = existingEntries(accounts.values, categoryNames)
        val newCategories = LinkedHashMap<Pair<TransactionType, String>, NewCategory>()
        val entries = mutableListOf<CsvRow>()
        var income = 0
        var expenses = 0
        var transfers = 0
        var duplicates = 0

        for (row in read.rows.filter { it.type != CsvRowType.OPENING }) {
            val key = entryKey(row)
            val have = existing[key] ?: 0
            if (have > 0) {
                existing[key] = have - 1
                duplicates++
                if (!addDuplicates) continue
            }
            entries.add(row)

            val from = account(row.account)
            if (from.current?.isArchived == true) from.restore = true
            val signed = if (row.type == CsvRowType.INCOME) row.amountPaisa else -row.amountPaisa
            from.balancePaisa = Math.addExact(from.balancePaisa, signed)

            if (row.type == CsvRowType.TRANSFER) {
                val to = account(row.toAccount!!)
                if (to.current?.isArchived == true) to.restore = true
                to.balancePaisa = Math.addExact(to.balancePaisa, row.amountPaisa)
                transfers++
            } else {
                val type = row.transactionType()
                val categoryKey = type to nameKey(row.leafCategory!!)
                // The first spelling in the file names the category. One already there stays where
                // it is.
                if (categoryKey !in categories && categoryKey !in newCategories) {
                    val parent = row.category!!.takeIf { row.subcategory != null }?.let { name ->
                        val parentKey = type to nameKey(name)
                        if (parentKey !in categories && parentKey !in newCategories) {
                            newCategories[parentKey] = NewCategory(name, type)
                            mains.add(parentKey)
                        }
                        name.takeIf { parentKey in mains }
                    }
                    newCategories[categoryKey] = NewCategory(row.leafCategory!!, type, parent)
                    if (parent == null) mains.add(categoryKey)
                }
                if (type == TransactionType.INCOME) income++ else expenses++
            }
        }
        newCategories.keys.forEach { categories[it] = null }

        val summary = ImportSummary(
            badRows = read.badRows,
            fromTrackWallet = read.fromTrackWallet,
            shortened = read.shortened,
            income = income,
            expenses = expenses,
            transfers = transfers,
            duplicates = duplicates,
            newAccounts = accounts.values.filter { it.current == null }.map { it.name },
            newCategories = newCategories.values.toList(),
            restoredAccounts = accounts.values.filter { it.restore }.map { it.name },
            keptOpenings = keptOpenings,
            changedOpenings = changedOpenings,
            balances = accounts.values
                .filter { it.current == null || !it.current.isArchived || it.restore }
                .map { ImportedBalance(it.name, it.balancePaisa, it.current == null) },
        )
        return Plan(summary, accounts, categories, entries)
    }

    private suspend fun existingEntries(
        accounts: Collection<AccountPlan>,
        categoryNames: Map<Long, String>,
    ): MutableMap<List<Any?>, Int> {
        val accountNames = accounts.mapNotNull { plan -> plan.current?.let { it.id to it.name } }.toMap()
        val rows = database.transactionDao().getAll().map {
            CsvRow(
                type = if (it.type == TransactionType.INCOME) CsvRowType.INCOME else CsvRowType.EXPENSE,
                amountPaisa = it.amountPaisa,
                account = accountNames.getValue(it.accountId),
                date = LocalDate.ofEpochDay(it.dateEpochDay),
                time = it.minuteOfDay?.toTime(),
                category = categoryNames.getValue(it.categoryId),
                note = it.note,
            )
        } + database.transferDao().getAll().map {
            CsvRow(
                type = CsvRowType.TRANSFER,
                amountPaisa = it.amountPaisa,
                account = accountNames.getValue(it.fromAccountId),
                date = LocalDate.ofEpochDay(it.dateEpochDay),
                time = it.minuteOfDay?.toTime(),
                toAccount = accountNames.getValue(it.toAccountId),
                note = it.note,
            )
        }
        return rows.groupingBy { entryKey(it) }.eachCount().toMutableMap()
    }

    /** What makes two entries the same one. */
    private fun entryKey(row: CsvRow): List<Any?> = listOf(
        row.type,
        row.date,
        row.time,
        row.amountPaisa,
        nameKey(row.account),
        row.toAccount?.let(::nameKey),
        row.leafCategory?.let(::nameKey),
        row.note,
    )

    private suspend fun save(plan: Plan) {
        val now = clock.millis()
        val accountDao = database.accountDao()
        val categoryDao = database.categoryDao()

        val accountIds = plan.accounts.mapValues { (_, account) ->
            val current = account.current
            if (current == null) {
                accountDao.insert(
                    AccountEntity(
                        name = account.name,
                        icon = AccountIcon.WALLET.key,
                        color = CategoryColor.TEAL.argb,
                        openingBalancePaisa = account.openingPaisa,
                        sortOrder = accountDao.nextSortOrder(),
                        isArchived = false,
                        createdAt = now,
                        updatedAt = now,
                        excludeFromTotals = account.leftOut,
                    ),
                )
            } else {
                val changed = current.copy(
                    openingBalancePaisa = account.openingPaisa,
                    excludeFromTotals = account.leftOut,
                    isArchived = current.isArchived && !account.restore,
                )
                if (changed != current) accountDao.update(changed.copy(updatedAt = now))
                current.id
            }
        }

        val categoryIds = HashMap(plan.categories)
        // Parents come before their subcategories in this list.
        for (category in plan.summary.newCategories) {
            val type = category.type
            val parent = category.parent
                ?.let { categoryDao.findById(categoryIds.getValue(type to nameKey(it))!!) }
            categoryIds[type to nameKey(category.name)] = categoryDao.insert(
                CategoryEntity(
                    name = category.name,
                    type = type,
                    icon = CategoryIcon.OTHER.key,
                    color = parent?.color ?: CategoryColor.SLATE.argb,
                    sortOrder = categoryDao.nextSortOrder(type),
                    isDefault = false,
                    isArchived = false,
                    createdAt = now,
                    updatedAt = now,
                    parentId = parent?.id,
                ),
            )
        }

        plan.entries.forEachIndexed { index, row ->
            // A millisecond apart, so entries of the same date and time keep the file's order.
            val createdAt = now + index
            val day = row.date!!.toEpochDay()
            val minute = row.time?.let { it.hour * 60 + it.minute }
            val accountId = accountIds.getValue(nameKey(row.account))
            if (row.type == CsvRowType.TRANSFER) {
                database.transferDao().insert(
                    TransferEntity(
                        fromAccountId = accountId,
                        toAccountId = accountIds.getValue(nameKey(row.toAccount!!)),
                        amountPaisa = row.amountPaisa,
                        dateEpochDay = day,
                        minuteOfDay = minute,
                        note = row.note,
                        createdAt = createdAt,
                        updatedAt = createdAt,
                    ),
                )
            } else {
                val type = row.transactionType()
                database.transactionDao().insert(
                    TransactionEntity(
                        amountPaisa = row.amountPaisa,
                        type = type,
                        categoryId = categoryIds.getValue(type to nameKey(row.leafCategory!!))!!,
                        accountId = accountId,
                        dateEpochDay = day,
                        minuteOfDay = minute,
                        note = row.note,
                        createdAt = createdAt,
                        updatedAt = createdAt,
                    ),
                )
            }
        }
    }
}

private fun CsvRow.transactionType() =
    if (type == CsvRowType.INCOME) TransactionType.INCOME else TransactionType.EXPENSE

private fun Int.toTime(): LocalTime = LocalTime.of(this / 60, this % 60)
