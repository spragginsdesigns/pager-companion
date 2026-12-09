package dev.pager.companion

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.viewinterop.AndroidView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class DashboardViewportTest {
    @get:Rule val screen = createAndroidComposeRule<ComponentActivity>()

    @Test fun viewportUnitsFillVisibleDashboardAndDrawerReceivesTap() {
        lateinit var dashboard: WebView
        val loadFailure = AtomicReference(false)
        screen.runOnUiThread { screen.activity.enableEdgeToEdge() }
        screen.setContent {
            PagerScreen(Phase.Live, onConnect = {}, onWifi = {}, onDisconnect = {}) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context ->
                        createDashboard(context, fixtureOrigin) { loadFailure.set(true) }.also {
                            dashboard = it
                            val policy = it.webViewClient
                            it.webViewClient = object : WebViewClient() {
                                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse {
                                    return policy.shouldInterceptRequest(view, request)
                                        ?: WebResourceResponse("text/html", "utf-8", fixtureHtml.byteInputStream())
                                }
                            }
                            it.loadUrl(fixtureOrigin)
                        }
                    },
                    onRelease = WebView::destroy,
                    update = {},
                )
            }
        }
        screen.waitUntil(timeoutMillis = 12_000) {
            assertFalse("Fixture load failed", loadFailure.get())
            evaluate(
                dashboard,
                "document.getElementById('menu-item') !== null && document.readyState === 'complete'",
            ) == "true"
        }

        val metrics = JSONObject(evaluate(dashboard, """
            (() => {
              const item = document.getElementById("menu-item").getBoundingClientRect();
              return {
                height: window.innerHeight,
                width: window.innerWidth,
                scale: window.devicePixelRatio,
                vh: document.getElementById("vh").getBoundingClientRect().height,
                dvh: document.getElementById("drawer").getBoundingClientRect().height,
                x: (item.left + item.right) / 2,
                y: (item.top + item.bottom) / 2
              };
            })()
        """.trimIndent()))
        val height = metrics.getDouble("height")
        val width = metrics.getDouble("width")
        assertTrue("Dashboard has a visible viewport: $metrics", height > 0 && width > 0)
        assertEquals("100vh matches the viewport", height, metrics.getDouble("vh"), 1.0)
        assertEquals("100dvh matches the viewport", height, metrics.getDouble("dvh"), 1.0)

        val origin = IntArray(2)
        var touchX = 0f
        var touchY = 0f
        screen.runOnUiThread {
            assertTrue("Dashboard WebView is visible", dashboard.isShown)
            assertEquals("CSS viewport matches the native view", dashboard.height / metrics.getDouble("scale"), height, 2.0)
            dashboard.getLocationOnScreen(origin)
            touchX = origin[0] + (metrics.getDouble("x") * dashboard.width / width).toFloat()
            touchY = origin[1] + (metrics.getDouble("y") * dashboard.height / height).toFloat()
        }

        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val downTime = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, touchX, touchY, 0)
            try {
                event.source = InputDevice.SOURCE_TOUCHSCREEN
                instrumentation.sendPointerSync(event)
            } finally {
                event.recycle()
            }
        }
        screen.waitUntil(timeoutMillis = 5_000) {
            val tapped = evaluate(dashboard, "document.body.dataset.tapped")
            assertFalse("Tap reached the control behind the drawer", tapped == "\"behind\"")
            tapped == "\"menu\""
        }
    }

    private fun evaluate(view: WebView, script: String): String {
        val result = AtomicReference<String>()
        val evaluated = CountDownLatch(1)
        screen.runOnUiThread {
            view.evaluateJavascript(script) {
                result.set(it)
                evaluated.countDown()
            }
        }
        assertTrue("Fixture JavaScript completed", evaluated.await(5, TimeUnit.SECONDS))
        return requireNotNull(result.get())
    }

    private companion object {
        const val fixtureOrigin = PAGER_URL
        val fixtureHtml = """
            <!doctype html>
            <html>
              <head>
                <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
                <meta http-equiv="Content-Security-Policy"
                  content="default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'">
                <style>
                  body { margin: 0; }
                  #behind { position: fixed; inset: 0; width: 100%; height: 100%; }
                  #vh { position: fixed; height: 100vh; width: 1px; pointer-events: none; }
                  #drawer {
                    position: fixed; inset: 0 0 auto; height: 100vh; height: 100dvh;
                    display: flex; flex-direction: column; overflow: hidden;
                    background: white; z-index: 1;
                  }
                  #menu-item { position: absolute; bottom: 16px; left: 12px; padding: 12px; }
                </style>
              </head>
              <body>
                <button id="behind" onclick="document.body.dataset.tapped = 'behind'">Behind drawer</button>
                <div id="vh"></div>
                <aside id="drawer">
                  <button id="menu-item" onclick="document.body.dataset.tapped = 'menu'">Settings</button>
                </aside>
              </body>
            </html>
        """.trimIndent()
    }
}
