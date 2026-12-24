package com.paisaflow.app.ui.categories

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.paisaflow.app.R
import com.paisaflow.app.domain.model.CategoryColor
import com.paisaflow.app.domain.model.CategoryIcon

@get:DrawableRes
val CategoryIcon.drawableRes: Int
    get() = when (this) {
        CategoryIcon.FOOD -> R.drawable.ic_category_food
        CategoryIcon.GROCERIES -> R.drawable.ic_category_groceries
        CategoryIcon.TRANSPORT -> R.drawable.ic_category_transport
        CategoryIcon.BILLS -> R.drawable.ic_category_bills
        CategoryIcon.RENT -> R.drawable.ic_category_rent
        CategoryIcon.SHOPPING -> R.drawable.ic_category_shopping
        CategoryIcon.HEALTH -> R.drawable.ic_category_health
        CategoryIcon.EDUCATION -> R.drawable.ic_category_education
        CategoryIcon.FAMILY -> R.drawable.ic_category_family
        CategoryIcon.TRAVEL -> R.drawable.ic_category_travel
        CategoryIcon.SALARY -> R.drawable.ic_category_salary
        CategoryIcon.BUSINESS -> R.drawable.ic_category_business
        CategoryIcon.FREELANCE -> R.drawable.ic_category_freelance
        CategoryIcon.GIFT -> R.drawable.ic_category_gift
        CategoryIcon.MONEY -> R.drawable.ic_category_money
        CategoryIcon.OTHER -> R.drawable.ic_category_other
    }

@get:StringRes
val CategoryIcon.labelRes: Int
    get() = when (this) {
        CategoryIcon.FOOD -> R.string.icon_food
        CategoryIcon.GROCERIES -> R.string.icon_groceries
        CategoryIcon.TRANSPORT -> R.string.icon_transport
        CategoryIcon.BILLS -> R.string.icon_bills
        CategoryIcon.RENT -> R.string.icon_rent
        CategoryIcon.SHOPPING -> R.string.icon_shopping
        CategoryIcon.HEALTH -> R.string.icon_health
        CategoryIcon.EDUCATION -> R.string.icon_education
        CategoryIcon.FAMILY -> R.string.icon_family
        CategoryIcon.TRAVEL -> R.string.icon_travel
        CategoryIcon.SALARY -> R.string.icon_salary
        CategoryIcon.BUSINESS -> R.string.icon_business
        CategoryIcon.FREELANCE -> R.string.icon_freelance
        CategoryIcon.GIFT -> R.string.icon_gift
        CategoryIcon.MONEY -> R.string.icon_money
        CategoryIcon.OTHER -> R.string.icon_other
    }

@get:StringRes
val CategoryColor.labelRes: Int
    get() = when (this) {
        CategoryColor.ORANGE -> R.string.color_orange
        CategoryColor.RED -> R.string.color_red
        CategoryColor.PINK -> R.string.color_pink
        CategoryColor.PURPLE -> R.string.color_purple
        CategoryColor.BLUE -> R.string.color_blue
        CategoryColor.TEAL -> R.string.color_teal
        CategoryColor.GREEN -> R.string.color_green
        CategoryColor.MUSTARD -> R.string.color_mustard
        CategoryColor.BROWN -> R.string.color_brown
        CategoryColor.SLATE -> R.string.color_slate
    }

/** The category's icon on a tile of its colour. Decorative: the name is always shown beside it. */
@Composable
fun CategoryTile(icon: String, color: Int, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(40.dp).background(Color(color), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(CategoryIcon.fromKey(icon).drawableRes),
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(20.dp),
        )
    }
}
