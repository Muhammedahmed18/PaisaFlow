package com.paisaflow.app.data.db

import androidx.room3.RoomDatabase
import androidx.sqlite.SQLiteConnection
import com.paisaflow.app.domain.model.CategoryColor
import com.paisaflow.app.domain.model.CategoryColor.BLUE
import com.paisaflow.app.domain.model.CategoryColor.BROWN
import com.paisaflow.app.domain.model.CategoryColor.GREEN
import com.paisaflow.app.domain.model.CategoryColor.MUSTARD
import com.paisaflow.app.domain.model.CategoryColor.ORANGE
import com.paisaflow.app.domain.model.CategoryColor.PINK
import com.paisaflow.app.domain.model.CategoryColor.PURPLE
import com.paisaflow.app.domain.model.CategoryColor.RED
import com.paisaflow.app.domain.model.CategoryColor.SLATE
import com.paisaflow.app.domain.model.CategoryColor.TEAL
import com.paisaflow.app.domain.model.CategoryIcon
import com.paisaflow.app.domain.model.TransactionType
import com.paisaflow.app.domain.model.TransactionType.EXPENSE
import com.paisaflow.app.domain.model.TransactionType.INCOME
import java.time.Clock

private data class DefaultCategory(
    val name: String,
    val type: TransactionType,
    val icon: CategoryIcon,
    val color: CategoryColor,
)

private val DEFAULTS = listOf(
    DefaultCategory("Food", EXPENSE, CategoryIcon.FOOD, ORANGE),
    DefaultCategory("Groceries", EXPENSE, CategoryIcon.GROCERIES, GREEN),
    DefaultCategory("Transport", EXPENSE, CategoryIcon.TRANSPORT, BLUE),
    DefaultCategory("Bills", EXPENSE, CategoryIcon.BILLS, MUSTARD),
    DefaultCategory("Rent", EXPENSE, CategoryIcon.RENT, BROWN),
    DefaultCategory("Shopping", EXPENSE, CategoryIcon.SHOPPING, PINK),
    DefaultCategory("Health", EXPENSE, CategoryIcon.HEALTH, RED),
    DefaultCategory("Education", EXPENSE, CategoryIcon.EDUCATION, PURPLE),
    DefaultCategory("Family", EXPENSE, CategoryIcon.FAMILY, TEAL),
    DefaultCategory("Other", EXPENSE, CategoryIcon.OTHER, SLATE),
    DefaultCategory("Salary", INCOME, CategoryIcon.SALARY, GREEN),
    DefaultCategory("Business", INCOME, CategoryIcon.BUSINESS, BLUE),
    DefaultCategory("Freelance", INCOME, CategoryIcon.FREELANCE, PURPLE),
    DefaultCategory("Gift", INCOME, CategoryIcon.GIFT, PINK),
    DefaultCategory("Other", INCOME, CategoryIcon.OTHER, SLATE),
)

/**
 * Adds the default categories when the database file is first created, in the same transaction.
 * It never runs again, so a default the user removes or renames stays that way.
 */
internal class SeedDefaultCategories(private val clock: Clock) : RoomDatabase.Callback() {
    override suspend fun onCreate(connection: SQLiteConnection) {
        val now = clock.millis()
        val statement = connection.prepare(
            "INSERT INTO categories " +
                "(name, type, icon, color, sortOrder, isDefault, isArchived, createdAt, updatedAt) " +
                "VALUES (?, ?, ?, ?, ?, 1, 0, ?, ?)",
        )
        try {
            DEFAULTS.groupBy { it.type }.values.forEach { group ->
                group.forEachIndexed { sortOrder, category ->
                    statement.bindText(1, category.name)
                    statement.bindText(2, category.type.name)
                    statement.bindText(3, category.icon.key)
                    statement.bindLong(4, category.color.argb.toLong())
                    statement.bindLong(5, sortOrder.toLong())
                    statement.bindLong(6, now)
                    statement.bindLong(7, now)
                    statement.step()
                    statement.reset()
                }
            }
        } finally {
            statement.close()
        }
    }
}
