package dev.pager.companion

import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class DashboardWebViewTest {
    // Supply only the page bytes locally. Android WebView executes the fixture JavaScript.
    @Test fun dashboardKeepsSessionStorageWhenLiveViewReloads() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            lateinit var dashboard: WebView
            val pageLoaded = AtomicReference(CountDownLatch(1))
            try {
                scenario.onActivity { activity ->
                    dashboard = createDashboard(activity) { throw AssertionError("Fixture load failed") }
                    val policy = dashboard.webViewClient
                    dashboard.webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse {
                            policy.shouldInterceptRequest(view, request)?.let { return it }
                            val html = """<!doctype html><html><title>Fixture</title><script>
                                sessionStorage.visits = Number(sessionStorage.visits || 0) + 1;
                                </script></html>"""
                            return WebResourceResponse("text/html", "utf-8", html.byteInputStream())
                        }

                        override fun onPageFinished(view: WebView, url: String) {
                            pageLoaded.get().countDown()
                        }
                    }
                    activity.setContentView(dashboard)
                    dashboard.loadUrl(PAGER_URL)
                }
                assertTrue("Initial fixture load", pageLoaded.get().await(12, TimeUnit.SECONDS))
                pageLoaded.set(CountDownLatch(1))
                scenario.onActivity {
                    dashboard.onPause()
                    dashboard.onResume()
                    dashboard.reload()
                }
                assertTrue("Fixture reload", pageLoaded.get().await(12, TimeUnit.SECONDS))
                val result = AtomicReference<String>()
                val evaluated = CountDownLatch(1)
                scenario.onActivity {
                    dashboard.evaluateJavascript("Number(sessionStorage.visits)") {
                        result.set(it)
                        evaluated.countDown()
                    }
                }
                assertTrue(evaluated.await(5, TimeUnit.SECONDS))
                assertEquals("2", result.get())
            } finally {
                scenario.onActivity { activity ->
                    activity.setContentView(android.widget.FrameLayout(activity))
                    dashboard.destroy()
                }
            }
        }
    }
}
