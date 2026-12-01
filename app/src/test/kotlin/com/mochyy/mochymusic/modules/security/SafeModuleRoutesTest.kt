package com.mochyy.mochymusic.modules.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// a module asking for "explore" gets Search: this app has no explore screen, and opening one crashed
class SafeModuleRoutesTest {
    @Test fun exploreOpensSearch() {
        assertEquals("search_input", SafeModuleRoutes.sanitize("explore"))
        assertEquals("search_input", SafeModuleRoutes.sanitize("Explore"))
    }

    @Test fun unsafeRoutesStayClosed() {
        assertNull(SafeModuleRoutes.sanitize("login"))
        assertNull(SafeModuleRoutes.sanitize("../backup"))
    }

    // a module's page can link to chassis's own screens: who fills each block, and the Home shelves
    @Test fun chassisScreensOpen() {
        assertEquals("block_fillers", SafeModuleRoutes.sanitize("block_fillers"))
        assertEquals("home_shelves", SafeModuleRoutes.sanitize("home_shelves"))
        org.junit.Assert.assertTrue(SafeModuleRoutes.isSafeSettingsRoute("block_fillers"))
    }
}
