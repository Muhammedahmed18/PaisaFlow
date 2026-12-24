package com.paisaflow.app.ui.components

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.insert
import com.paisaflow.app.domain.money.acceptAmountInput
import com.paisaflow.app.domain.money.amountCommaPositions

/*
 * The field side of the rules in domain/money/AmountInput.kt. Every amount field uses both.
 */

/** Refuses anything that is not an amount, keeping what was there. */
val AmountInputTransformation = InputTransformation {
    val typed = asCharSequence().toString()
    val accepted = acceptAmountInput(typed)
    if (accepted == null) {
        revertAllChanges()
    } else if (accepted != typed) {
        replace(0, length, accepted)
    }
}

/** Shows the commas without putting them in the field's text. */
val AmountOutputTransformation = OutputTransformation {
    // From the end, so that earlier positions do not move.
    amountCommaPositions(asCharSequence().toString()).asReversed().forEach { insert(it, ",") }
}
