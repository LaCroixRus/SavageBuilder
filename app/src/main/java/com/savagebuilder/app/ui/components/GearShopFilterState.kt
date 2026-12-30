package com.savagebuilder.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.savagebuilder.app.model.GearCategory
import com.savagebuilder.app.model.GearSortOption

@Stable
internal class GearShopFilterState(initialPurchaseMode: Boolean = true) {
    var purchaseMode by mutableStateOf(initialPurchaseMode)
    var searchQuery by mutableStateOf("")
    var selectedCategory by mutableStateOf<GearCategory?>(null)
    var selectedGroup by mutableStateOf<String?>(null)
    var showOwnedOnly by mutableStateOf(false)
    var sortOption by mutableStateOf(GearSortOption.DEFAULT)
    var selectedContainerOverride by mutableStateOf<String?>(null)
    var shopEditTick by mutableIntStateOf(0)

    val buyDeltas = mutableStateMapOf<String, Int>()
    val lootDeltas = mutableStateMapOf<String, Int>()

    val activeDeltas: MutableMap<String, Int>
        get() = if (purchaseMode) buyDeltas else lootDeltas

    fun resetFilters() {
        selectedCategory = null
        selectedGroup = null
        showOwnedOnly = false
    }

    fun toggleCategory(category: GearCategory) {
        selectedCategory = if (selectedCategory == category) null else category
        selectedGroup = null
    }

    fun toggleGroup(groupKey: String) {
        selectedGroup = if (selectedGroup == groupKey) null else groupKey
    }

    fun incrementDelta(gearId: String, currentDelta: Int) {
        activeDeltas[gearId] = currentDelta + 1
        shopEditTick++
    }

    fun decrementDelta(gearId: String, currentDelta: Int, displayCount: Int) {
        if (displayCount > 0) {
            val nextDelta = currentDelta - 1
            if (nextDelta == 0) activeDeltas.remove(gearId)
            else activeDeltas[gearId] = nextDelta
            shopEditTick++
        }
    }
}

@Composable
internal fun rememberGearShopFilterState(initialPurchaseMode: Boolean = true): GearShopFilterState =
    remember(initialPurchaseMode) {
        GearShopFilterState(initialPurchaseMode = initialPurchaseMode)
    }
