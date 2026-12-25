package com.paisaflow.app.domain.model

/** Longest category name the app accepts. */
const val MAX_CATEGORY_NAME_LENGTH = 30

/** Keys of the bundled category icons, as stored in the database. Never rename one. */
enum class CategoryIcon(val key: String) {
    FOOD("food"),
    GROCERIES("groceries"),
    TRANSPORT("transport"),
    BILLS("bills"),
    RENT("rent"),
    SHOPPING("shopping"),
    HEALTH("health"),
    EDUCATION("education"),
    FAMILY("family"),
    TRAVEL("travel"),
    SALARY("salary"),
    BUSINESS("business"),
    FREELANCE("freelance"),
    GIFT("gift"),
    MONEY("money"),
    OTHER("other"),
    RESTAURANT_FAST("restaurant_fast"),
    COFFEE("coffee"),
    PIZZA("pizza"),
    BAKERY("bakery"),
    SWEETS("sweets"),
    DRINKS("drinks"),
    FRUIT("fruit"),
    CAR("car"),
    MOTORBIKE("motorbike"),
    FUEL("fuel"),
    TAXI("taxi"),
    BUS("bus"),
    TRAIN("train"),
    FLIGHT("flight"),
    PARKING("parking"),
    REPAIRS("repairs"),
    BICYCLE("bicycle"),
    ELECTRICITY("electricity"),
    WATER("water"),
    GAS("gas"),
    INTERNET("internet"),
    PHONE("phone"),
    TV("tv"),
    FURNITURE("furniture"),
    CLEANING("cleaning"),
    MEDICINE("medicine"),
    FITNESS("fitness"),
    BOOKS("books"),
    CHILDREN("children"),
    PETS("pets"),
    CLOTHES("clothes"),
    HAIRCUT("haircut"),
    GAMES("games"),
    MOVIES("movies"),
    MOSQUE("mosque"),
    CHARITY("charity"),
    MUSIC("music"),
    SPORTS("sports"),
    HOTEL("hotel"),
    OFFICE("office"),
    SUBSCRIPTIONS("subscriptions"),
    TAX("tax"),
    INVESTMENT("investment"),
    SAVINGS("savings"),
    ;

    companion object {
        fun fromKey(key: String): CategoryIcon = entries.firstOrNull { it.key == key } ?: OTHER
    }
}

/** The colours a category can have. All are dark enough for a white icon on top. */
enum class CategoryColor(val argb: Int) {
    ORANGE(0xFFB3561D.toInt()),
    RED(0xFFC62828.toInt()),
    PINK(0xFFAD1457.toInt()),
    PURPLE(0xFF6A1B9A.toInt()),
    BLUE(0xFF1565C0.toInt()),
    TEAL(0xFF00796B.toInt()),
    GREEN(0xFF2E7D32.toInt()),
    MUSTARD(0xFF8D6E00.toInt()),
    BROWN(0xFF5D4037.toInt()),
    SLATE(0xFF455A64.toInt()),
}
