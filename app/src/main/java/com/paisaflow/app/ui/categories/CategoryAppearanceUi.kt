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
        CategoryIcon.RESTAURANT_FAST -> R.drawable.ic_category_restaurant_fast
        CategoryIcon.COFFEE -> R.drawable.ic_category_coffee
        CategoryIcon.PIZZA -> R.drawable.ic_category_pizza
        CategoryIcon.BAKERY -> R.drawable.ic_category_bakery
        CategoryIcon.SWEETS -> R.drawable.ic_category_sweets
        CategoryIcon.DRINKS -> R.drawable.ic_category_drinks
        CategoryIcon.FRUIT -> R.drawable.ic_category_fruit
        CategoryIcon.CAR -> R.drawable.ic_category_car
        CategoryIcon.MOTORBIKE -> R.drawable.ic_category_motorbike
        CategoryIcon.FUEL -> R.drawable.ic_category_fuel
        CategoryIcon.TAXI -> R.drawable.ic_category_taxi
        CategoryIcon.BUS -> R.drawable.ic_category_bus
        CategoryIcon.TRAIN -> R.drawable.ic_category_train
        CategoryIcon.FLIGHT -> R.drawable.ic_category_flight
        CategoryIcon.PARKING -> R.drawable.ic_category_parking
        CategoryIcon.REPAIRS -> R.drawable.ic_category_repairs
        CategoryIcon.BICYCLE -> R.drawable.ic_category_bicycle
        CategoryIcon.ELECTRICITY -> R.drawable.ic_category_electricity
        CategoryIcon.WATER -> R.drawable.ic_category_water
        CategoryIcon.GAS -> R.drawable.ic_category_gas
        CategoryIcon.INTERNET -> R.drawable.ic_category_internet
        CategoryIcon.PHONE -> R.drawable.ic_category_phone
        CategoryIcon.TV -> R.drawable.ic_category_tv
        CategoryIcon.FURNITURE -> R.drawable.ic_category_furniture
        CategoryIcon.CLEANING -> R.drawable.ic_category_cleaning
        CategoryIcon.MEDICINE -> R.drawable.ic_category_medicine
        CategoryIcon.FITNESS -> R.drawable.ic_category_fitness
        CategoryIcon.BOOKS -> R.drawable.ic_category_books
        CategoryIcon.CHILDREN -> R.drawable.ic_category_children
        CategoryIcon.PETS -> R.drawable.ic_category_pets
        CategoryIcon.CLOTHES -> R.drawable.ic_category_clothes
        CategoryIcon.HAIRCUT -> R.drawable.ic_category_haircut
        CategoryIcon.GAMES -> R.drawable.ic_category_games
        CategoryIcon.MOVIES -> R.drawable.ic_category_movies
        CategoryIcon.MOSQUE -> R.drawable.ic_category_mosque
        CategoryIcon.CHARITY -> R.drawable.ic_category_charity
        CategoryIcon.MUSIC -> R.drawable.ic_category_music
        CategoryIcon.SPORTS -> R.drawable.ic_category_sports
        CategoryIcon.HOTEL -> R.drawable.ic_category_hotel
        CategoryIcon.OFFICE -> R.drawable.ic_category_office
        CategoryIcon.SUBSCRIPTIONS -> R.drawable.ic_category_subscriptions
        CategoryIcon.TAX -> R.drawable.ic_category_tax
        CategoryIcon.INVESTMENT -> R.drawable.ic_category_investment
        CategoryIcon.SAVINGS -> R.drawable.ic_category_savings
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
        CategoryIcon.RESTAURANT_FAST -> R.string.icon_restaurant_fast
        CategoryIcon.COFFEE -> R.string.icon_coffee
        CategoryIcon.PIZZA -> R.string.icon_pizza
        CategoryIcon.BAKERY -> R.string.icon_bakery
        CategoryIcon.SWEETS -> R.string.icon_sweets
        CategoryIcon.DRINKS -> R.string.icon_drinks
        CategoryIcon.FRUIT -> R.string.icon_fruit
        CategoryIcon.CAR -> R.string.icon_car
        CategoryIcon.MOTORBIKE -> R.string.icon_motorbike
        CategoryIcon.FUEL -> R.string.icon_fuel
        CategoryIcon.TAXI -> R.string.icon_taxi
        CategoryIcon.BUS -> R.string.icon_bus
        CategoryIcon.TRAIN -> R.string.icon_train
        CategoryIcon.FLIGHT -> R.string.icon_flight
        CategoryIcon.PARKING -> R.string.icon_parking
        CategoryIcon.REPAIRS -> R.string.icon_repairs
        CategoryIcon.BICYCLE -> R.string.icon_bicycle
        CategoryIcon.ELECTRICITY -> R.string.icon_electricity
        CategoryIcon.WATER -> R.string.icon_water
        CategoryIcon.GAS -> R.string.icon_gas
        CategoryIcon.INTERNET -> R.string.icon_internet
        CategoryIcon.PHONE -> R.string.icon_phone
        CategoryIcon.TV -> R.string.icon_tv
        CategoryIcon.FURNITURE -> R.string.icon_furniture
        CategoryIcon.CLEANING -> R.string.icon_cleaning
        CategoryIcon.MEDICINE -> R.string.icon_medicine
        CategoryIcon.FITNESS -> R.string.icon_fitness
        CategoryIcon.BOOKS -> R.string.icon_books
        CategoryIcon.CHILDREN -> R.string.icon_children
        CategoryIcon.PETS -> R.string.icon_pets
        CategoryIcon.CLOTHES -> R.string.icon_clothes
        CategoryIcon.HAIRCUT -> R.string.icon_haircut
        CategoryIcon.GAMES -> R.string.icon_games
        CategoryIcon.MOVIES -> R.string.icon_movies
        CategoryIcon.MOSQUE -> R.string.icon_mosque
        CategoryIcon.CHARITY -> R.string.icon_charity
        CategoryIcon.MUSIC -> R.string.icon_music
        CategoryIcon.SPORTS -> R.string.icon_sports
        CategoryIcon.HOTEL -> R.string.icon_hotel
        CategoryIcon.OFFICE -> R.string.icon_office
        CategoryIcon.SUBSCRIPTIONS -> R.string.icon_subscriptions
        CategoryIcon.TAX -> R.string.icon_tax
        CategoryIcon.INVESTMENT -> R.string.icon_investment
        CategoryIcon.SAVINGS -> R.string.icon_savings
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
