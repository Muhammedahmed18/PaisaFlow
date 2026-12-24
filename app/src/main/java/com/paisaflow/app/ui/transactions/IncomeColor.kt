package com.paisaflow.app.ui.transactions

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.paisaflow.app.domain.model.TransactionType

/** Green for income, plain for expense. The sign and the word say the same, so colour is extra. */
@Composable
fun amountColor(type: TransactionType): Color = when {
    type == TransactionType.EXPENSE -> MaterialTheme.colorScheme.onSurface
    MaterialTheme.colorScheme.surface.luminance() < 0.5f -> Color(0xFF7EDB9E)
    else -> Color(0xFF006B3C)
}
