package com.personal.expensetracker.data.database.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.personal.expensetracker.domain.model.Category

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val name: String,
    val iconName: String,
    val colorHex: String,
    val isDefault: Boolean
) {
    fun toDomain(): Category = Category(
        name = name,
        iconName = iconName,
        colorHex = colorHex,
        isDefault = isDefault
    )

    companion object {
        fun fromDomain(category: Category): CategoryEntity = CategoryEntity(
            name = category.name,
            iconName = category.iconName,
            colorHex = category.colorHex,
            isDefault = category.isDefault
        )
    }
}
