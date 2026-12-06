package com.hanan_bhatti.cobalt.ui.components.common

internal const val DETAIL_MOTION_ROUTE = "detail/{itemId}"

internal data class NavigationMotion(
    private val from: Destination = Destination("home"),
    private val to: Destination = Destination("home")
) {
    internal data class Destination(val route: String, val itemId: String? = null) {
        fun matchesDetail(id: String): Boolean = route == DETAIL_MOTION_ROUTE && itemId == id
    }

    fun moveTo(route: String, itemId: String?): NavigationMotion =
        NavigationMotion(from = to, to = Destination(route, itemId))

    fun isHomeHubTransition(): Boolean =
        (from.route == "home" && to.route == "media_hub") ||
            (from.route == "media_hub" && to.route == "home")

    fun isDetailTransitionFor(itemId: String): Boolean =
        from.matchesDetail(itemId) || to.matchesDetail(itemId)
}
