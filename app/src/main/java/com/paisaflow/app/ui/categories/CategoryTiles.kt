package com.paisaflow.app.ui.categories

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.paisaflow.app.R
import com.paisaflow.app.domain.calculation.percentOf
import com.paisaflow.app.domain.model.Category
import com.paisaflow.app.domain.model.TransactionType
import com.paisaflow.app.domain.money.formatMoney
import com.paisaflow.app.ui.components.LocalCurrency
import com.paisaflow.app.ui.components.isLargeText

/** How much of a tile the largest category fills, which keeps the fill below the figures. */
private const val FULLEST = 0.22f

/**
 * The categories as tiles, each filled by what was recorded in it this month. A tap shows those
 * entries and a long press edits the category.
 */
@Composable
internal fun CategoryTiles(
    state: CategoriesUiState,
    onShow: (Category) -> Unit,
    onEdit: (Category) -> Unit,
    onNew: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val large = isLargeText()
    val total = if (state.type == TransactionType.EXPENSE) state.expensePaisa else state.incomePaisa
    val largest = state.active.maxOfOrNull { state.amounts[it.id] ?: 0L } ?: 0L
    LazyVerticalGrid(
        columns = GridCells.Fixed(if (large) 1 else 2),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier,
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text(
                stringResource(R.string.categories_tiles_help),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(state.active, key = { it.id }) { category ->
            val amount = state.amounts[category.id] ?: 0L
            CategoryAmountTile(
                category = category,
                amountPaisa = amount,
                percent = if (total > 0) percentOf(amount, total) else 0,
                fill = if (largest > 0) FULLEST * amount / largest else 0f,
                onShow = { onShow(category) },
                onEdit = { onEdit(category) },
            )
        }
        item {
            OutlinedCard(
                onClick = onNew,
                shape = MaterialTheme.shapes.extraLargeIncreased,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().height(if (large) 72.dp else 144.dp),
            ) {
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    Text(
                        stringResource(R.string.category_new),
                        style = MaterialTheme.typography.titleSmallEmphasized,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryAmountTile(
    category: Category,
    amountPaisa: Long,
    percent: Int,
    fill: Float,
    onShow: () -> Unit,
    onEdit: () -> Unit,
) {
    val color = Color(category.color)
    val level by animateFloatAsState(fill, label = "fill")
    val shape = MaterialTheme.shapes.extraLargeIncreased
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = shape) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 144.dp)
                .clip(shape)
                .drawBehind {
                    if (level <= 0f) return@drawBehind
                    val top = size.height * (1f - level)
                    drawRect(color.copy(alpha = 0.22f), Offset(0f, top), Size(size.width, size.height - top))
                    drawRect(color, Offset(0f, top), Size(size.width, 3.dp.toPx()))
                }
                .combinedClickable(
                    onClickLabel = stringResource(R.string.categories_show, category.name),
                    onLongClickLabel = stringResource(R.string.category_edit, category.name),
                    role = Role.Button,
                    onLongClick = onEdit,
                    onClick = onShow,
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CategoryTile(category.icon, category.color)
                Text(
                    stringResource(R.string.categories_percent, percent),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(category.name, style = MaterialTheme.typography.titleSmall, maxLines = 2)
            Text(
                formatMoney(amountPaisa, LocalCurrency.current),
                style = MaterialTheme.typography.titleLargeEmphasized,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
