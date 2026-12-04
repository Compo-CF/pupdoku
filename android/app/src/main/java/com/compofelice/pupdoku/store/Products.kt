package com.compofelice.pupdoku.store

/**
 * Google Play products. Mirrors the iOS catalogue (com.centricfiber.pupdoku.*) with snake_case ids,
 * because Play ids are package-scoped and the dotted iOS suffixes read oddly there.
 * android/play/products.json is the Play Console source of truth; keep the two in step.
 */
enum class ProductId(
    val id: String, val title: String, val fallbackPrice: String,
    val bones: Int = 0, val hints: Int = 0, val isConsumable: Boolean = false, val isSubscription: Boolean = false,
) {
    PARADE_PASS("paradepass_monthly", "Parade Pass", "$2.99", isSubscription = true),
    REMOVE_ADS("removeads", "Remove Ads", "$2.99"),
    STARTER_PACK("starterpack", "Starter Pack", "$1.99"),
    BONES_80("bones_80", "80 Bones", "$0.99", bones = 80, isConsumable = true),
    BONES_500("bones_500", "500 Bones", "$4.99", bones = 500, isConsumable = true),
    BONES_1200("bones_1200", "1,200 Bones", "$9.99", bones = 1200, isConsumable = true),
    BONES_2800("bones_2800", "2,800 Bones", "$19.99", bones = 2800, isConsumable = true),
    HINTS_SMALL("hints_small", "10 Hints", "$0.99", hints = 10, isConsumable = true),
    HINTS_LARGE("hints_large", "50 Hints", "$2.99", hints = 50, isConsumable = true),
    EVENTPASS_SPOOKY_2026("eventpass_spooky2026", "Spooky Pass 2026", "$2.99"),
    EVENTPASS_WINTER_2026("eventpass_winter2026", "Winter Pass 2026", "$2.99"),
    TIP_SMALL("tip_small", "Small Tip", "$0.99", isConsumable = true),
    TIP_MEDIUM("tip_medium", "Medium Tip", "$2.99", isConsumable = true),
    TIP_LARGE("tip_large", "Big Tip", "$4.99", isConsumable = true);

    val isTip get() = this in tips

    companion object {
        fun fromId(id: String) = entries.firstOrNull { it.id == id }
        val bonePacks = listOf(BONES_80, BONES_500, BONES_1200, BONES_2800)
        val hintPacks = listOf(HINTS_SMALL, HINTS_LARGE)
        val tips = listOf(TIP_SMALL, TIP_MEDIUM, TIP_LARGE)
        /** Base plan id of the Parade Pass subscription in Play Console. */
        const val PARADE_BASE_PLAN = "monthly"
    }
}
