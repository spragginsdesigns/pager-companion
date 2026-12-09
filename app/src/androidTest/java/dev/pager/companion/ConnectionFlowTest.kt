package dev.pager.companion

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.view.ViewGroup
import android.webkit.WebView
import androidx.core.view.descendants
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.lifecycle.Lifecycle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ConnectionFlowTest {
    @get:Rule val screen = createAndroidComposeRule<MainActivity>()

    @Test fun connectChecksTheActualRouteAndRestoresTheRequestAfterRecreation() {
        screen.onNodeWithText("Connect to Pager").performClick()
        val initial = awaitRouteResult()
        val verifyHomePage = InstrumentationRegistry.getArguments().getString("verifyHomePage") == "true"
        if (verifyHomePage) {
            verifyLiveHomePage(initial)
            verifyLivePageContinuity()
        }
        screen.activityRule.scenario.recreate()
        assertEquals(initial, awaitRouteResult())
        if (verifyHomePage) verifyLiveHomePage(initial)
        println("Pager connection result before and after activity recreation: $initial")
    }

    private fun verifyLivePageContinuity() {
        val scenario = screen.activityRule.scenario
        // A reload changes timeOrigin. Reading it avoids accessing page text or session data.
        fun pageStart(): String {
            val ready = CountDownLatch(1)
            var value = ""
            scenario.onActivity { activity ->
                val web = (activity.window.decorView as ViewGroup).descendants.filterIsInstance<WebView>().single()
                web.evaluateJavascript("performance.timeOrigin") {
                    value = it
                    ready.countDown()
                }
            }
            assertTrue(ready.await(5, TimeUnit.SECONDS))
            assertTrue(value.toDoubleOrNull() != null)
            return value
        }

        val start = pageStart()
        scenario.moveToState(Lifecycle.State.CREATED)
        scenario.moveToState(Lifecycle.State.RESUMED)
        verifyLiveHomePage(awaitRouteResult())
        val original = screen.activity.requestedOrientation
        val landscape = screen.activity.resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
        try {
            scenario.onActivity {
                it.requestedOrientation = if (landscape) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                    else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
            screen.waitUntil(timeoutMillis = 10_000) {
                (screen.activity.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) == landscape
            }
            verifyLiveHomePage(awaitRouteResult())
            assertEquals(start, pageStart())
        } finally {
            scenario.onActivity { it.requestedOrientation = original }
        }
    }

    // Opt in on a reachable personal-build endpoint. Inspect only page identity and layout.
    private fun verifyLiveHomePage(state: String) {
        assertEquals("Live Pager", state)
        require(BuildConfig.PAGER_LAN_HOST.isNotEmpty())
        val origin = "http://${BuildConfig.PAGER_LAN_HOST}:1471/"
        screen.waitUntil(timeoutMillis = 15_000) {
            var loaded = false
            screen.activityRule.scenario.onActivity { activity ->
                val web = (activity.window.decorView as ViewGroup).descendants.filterIsInstance<WebView>().firstOrNull()
                loaded = web != null && web.isShown && web.height > 0 && web.width > 0 &&
                    isPagerUrl(web.url.orEmpty(), origin) && web.title.orEmpty().contains("Virtual Pager", ignoreCase = true)
            }
            loaded
        }
    }

    // Works both on a development device away from the Pager and on its management Wi-Fi.
    private fun awaitRouteResult(): String {
        val result = hasText("Pager unreachable") or hasText("Live Pager") or hasText("Confirm your Pager")
        screen.waitUntil(timeoutMillis = 20_000) {
            screen.onAllNodes(result).fetchSemanticsNodes().isNotEmpty()
        }
        return listOf("Confirm your Pager", "Live Pager", "Pager unreachable").first {
            screen.onAllNodes(hasText(it)).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
