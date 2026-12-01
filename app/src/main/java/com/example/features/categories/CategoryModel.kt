package com.example.features.categories

import androidx.annotation.Keep
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Redeem
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class Category(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val iconKey: String = "category",
    val colorHex: Long = 0xFF0B6E4FL,
    val custom: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun composeColor(): Color = Color(colorHex.toInt())
}

/**
 * Default categories built into PaisaFlow so users can log expenses immediately even offline.
 */
object DefaultCategories {
    val ALL: List<Category> = listOf(
        Category(id = "cat_food", name = "Food", iconKey = "restaurant", colorHex = 0xFFE67E22L, custom = false),
        Category(id = "cat_transport", name = "Transport", iconKey = "directions_car", colorHex = 0xFF2563EBL, custom = false),
        Category(id = "cat_rent", name = "Rent", iconKey = "home", colorHex = 0xFF7C3AEDL, custom = false),
        Category(id = "cat_shopping", name = "Shopping", iconKey = "shopping_bag", colorHex = 0xFFDB2777L, custom = false),
        Category(id = "cat_bills", name = "Bills", iconKey = "receipt", colorHex = 0xFF0D9488L, custom = false),
        Category(id = "cat_health", name = "Health", iconKey = "medical", colorHex = 0xFFDC2626L, custom = false),
        Category(id = "cat_other", name = "Other", iconKey = "category", colorHex = 0xFF64748BL, custom = false)
    )

    val FALLBACK: Category = ALL.last()
}

data class CategoryIconOption(
    val key: String,
    val label: String,
    val icon: ImageVector
)

object CategoryIconRegistry {
    val OPTIONS: List<CategoryIconOption> = listOf(
        CategoryIconOption("restaurant", "Food", Icons.Rounded.Restaurant),
        CategoryIconOption("directions_car", "Transport", Icons.Rounded.DirectionsCar),
        CategoryIconOption("home", "Home", Icons.Rounded.Home),
        CategoryIconOption("shopping_bag", "Shopping", Icons.Rounded.ShoppingBag),
        CategoryIconOption("receipt", "Bills", Icons.Rounded.ReceiptLong),
        CategoryIconOption("medical", "Health", Icons.Rounded.LocalHospital),
        CategoryIconOption("coffee", "Coffee", Icons.Rounded.Coffee),
        CategoryIconOption("movie", "Fun", Icons.Rounded.Movie),
        CategoryIconOption("subscriptions", "Subs", Icons.Rounded.Subscriptions),
        CategoryIconOption("flight", "Travel", Icons.Rounded.Flight),
        CategoryIconOption("school", "Study", Icons.Rounded.School),
        CategoryIconOption("fitness", "Fitness", Icons.Rounded.FitnessCenter),
        CategoryIconOption("pets", "Pets", Icons.Rounded.Pets),
        CategoryIconOption("gift", "Gifts", Icons.Rounded.Redeem),
        CategoryIconOption("phone", "Tech", Icons.Rounded.PhoneAndroid),
        CategoryIconOption("savings", "Savings", Icons.Rounded.Savings),
        CategoryIconOption("category", "Other", Icons.Rounded.Category)
    )

    val COLOR_SWATCHES: List<Long> = listOf(
        0xFF0B6E4FL,
        0xFFE67E22L,
        0xFF2563EBL,
        0xFF7C3AEDL,
        0xFFDB2777L,
        0xFF0D9488L,
        0xFFDC2626L,
        0xFFCA8A04L,
        0xFF0284C7L,
        0xFF4F46E5L,
        0xFF059669L,
        0xFF64748BL
    )

    fun iconForKey(key: String): ImageVector {
        return OPTIONS.firstOrNull { it.key == key }?.icon ?: Icons.Rounded.Category
    }
}
