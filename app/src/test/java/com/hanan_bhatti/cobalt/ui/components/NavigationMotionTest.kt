package com.hanan_bhatti.cobalt.ui.components

import com.hanan_bhatti.cobalt.ui.components.common.DETAIL_MOTION_ROUTE
import com.hanan_bhatti.cobalt.ui.components.common.NavigationMotion
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationMotionTest {
    @Test
    fun onlyMatchingCardParticipatesOnOpenAndReturn() {
        val home = NavigationMotion()
        assertFalse(home.isDetailTransitionFor("selected"))
        val detail = home.moveTo(DETAIL_MOTION_ROUTE, "selected")
        assertTrue(detail.isDetailTransitionFor("selected"))
        assertFalse(detail.isDetailTransitionFor("unrelated"))
        val returning = detail.moveTo("home", null)
        assertTrue(returning.isDetailTransitionFor("selected"))
        assertFalse(returning.isDetailTransitionFor("unrelated"))
        assertFalse(returning.moveTo("folders", null).isDetailTransitionFor("selected"))
    }

    @Test
    fun bothDetailEndpointsAreRecognizedForMentionNavigation() {
        val transition = NavigationMotion()
            .moveTo(DETAIL_MOTION_ROUTE, "origin")
            .moveTo(DETAIL_MOTION_ROUTE, "target")
        assertTrue(transition.isDetailTransitionFor("origin"))
        assertTrue(transition.isDetailTransitionFor("target"))
        assertFalse(transition.isDetailTransitionFor("unrelated"))
    }

    @Test
    fun homeHubMotionIsIndependentOfAnItemId() {
        val hub = NavigationMotion().moveTo("media_hub", "not-a-detail")
        assertTrue(hub.isHomeHubTransition())
        assertFalse(hub.isDetailTransitionFor("not-a-detail"))
        assertTrue(hub.moveTo("home", null).isHomeHubTransition())
        assertFalse(hub.moveTo("folders", null).isHomeHubTransition())
    }
}
