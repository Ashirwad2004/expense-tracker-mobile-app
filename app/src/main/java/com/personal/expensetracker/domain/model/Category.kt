package com.personal.expensetracker.domain.model

data class Category(
    val name: String,
    val iconName: String,
    val colorHex: String,
    val isDefault: Boolean = false
) {
    companion object {
        val defaultCategories = listOf(
            Category("Food", "restaurant", "#FF5733", true),
            Category("Travel", "directions_car", "#33FF57", true),
            Category("Shopping", "shopping_bag", "#3357FF", true),
            Category("Rent", "home", "#F3FF33", true),
            Category("Health", "medical_services", "#FF33F3", true),
            Category("Bills", "receipt", "#33FFF3", true),
            Category("Entertainment", "sports_esports", "#F59E0B", true),
            Category("Custom", "star", "#9CA3AF", true)
        )
    }
}
