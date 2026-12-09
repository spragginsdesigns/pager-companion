package dev.pager.companion

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PagerOriginTest {
    @Test fun permitsDashboardAndItsResources() {
        assertTrue(isPagerUrl(PAGER_URL))
        assertTrue(isPagerUrl(PAGER_URL + "assets/app.js?v=2"))
    }

    @Test fun liveViewStaysOnSelectedPagerOrigin() {
        val alternate = "http://192.168.60.40:1471/"
        assertTrue(isPagerUrl(alternate + "login", alternate))
        assertFalse(isPagerUrl(PAGER_URL, alternate))
        assertFalse(isPagerUrl(alternate, PAGER_URL))
    }

    @Test fun rejectsOtherOriginsAndAmbiguousAuthorities() {
        listOf(
            "https://172.16.52.1:1471", "http://172.16.52.1/", "http://172.16.52.1:80/",
            "http://172.16.52.1:1471.example.com", "http://172.16.52.1:1471@external.test/",
            "http://user@172.16.52.1:1471/", "file:///etc/hosts", "intent://172.16.52.1:1471",
            "//172.16.52.1:1471/", "http://172.16.52.1:1471\\@example.com"
        ).forEach { assertFalse(it, isPagerUrl(it)) }
    }
}
