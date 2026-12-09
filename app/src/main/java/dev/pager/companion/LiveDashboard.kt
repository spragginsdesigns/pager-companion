package dev.pager.companion

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import android.graphics.Color
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.ByteArrayInputStream

private const val PAGER_MANUAL = "https://docs.hak5.org/wifi-pineapple-pager/"

@SuppressLint("SetJavaScriptEnabled")
internal fun createDashboard(context: Context, origin: String = PAGER_URL, onFailure: (WebView) -> Unit): WebView =
    WebView(context).apply {
        // A wrap-content WebView can give CSS viewport units a zero height even when
        // Compose measures its AndroidView to fill the screen.
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )
        setBackgroundColor(Color.rgb(16, 21, 26))
        settings.apply {
            // Hak5's dashboard renders its display and controls with JavaScript.
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            setSupportMultipleWindows(false)
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val url = request.url.toString()
                if (isPagerUrl(url, origin)) return false
                if (request.isForMainFrame && request.hasGesture() && url == PAGER_MANUAL) {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PAGER_MANUAL)))
                    } catch (_: ActivityNotFoundException) {
                        Toast.makeText(context, "Install a browser to open the Pager manual.", Toast.LENGTH_LONG).show()
                    }
                }
                return true
            }

            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                if (isPagerUrl(request.url.toString(), origin)) return null
                return WebResourceResponse("text/plain", "utf-8", 403, "Blocked", emptyMap(),
                    ByteArrayInputStream(ByteArray(0)))
            }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) onFailure(view)
            }

            override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
                if (request.isForMainFrame && response.statusCode >= 500) onFailure(view)
            }

            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                onFailure(view)
                return true
            }
        }
    }

// Give the dashboard's topmost dialog or mobile navigation drawer the first Back press.
internal fun WebView.dismissPagerOverlay(onResult: (Boolean) -> Unit) {
    evaluateJavascript(
        """
        (() => {
          const dialogs = document.querySelectorAll('dialog[open]');
          const top = document.activeElement?.closest('dialog[open]') || dialogs[dialogs.length - 1];
          if (top) {
            if (typeof top.requestClose === 'function') top.requestClose();
            else if (top.dispatchEvent(new Event('cancel', { cancelable: true }))) top.close();
            return true;
          }
          const scrim = document.querySelector('#scrim');
          if (scrim && document.body.classList.contains('drawer-open')) {
            scrim.click();
            return true;
          }
          return false;
        })()
        """.trimIndent(),
    ) { onResult(it == "true") }
}
