package dev.noloquideus.nothingplayer.download

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewAssetLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import android.os.Handler
import android.os.Looper
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class PoToken(val value: String)

interface PoTokenProvider {
    suspend fun tokenFor(videoId: YoutubeVideoId): PoToken
}

class WebViewPoTokenProvider(private val context: Context) : PoTokenProvider {
    @SuppressLint("SetJavaScriptEnabled")
    override suspend fun tokenFor(videoId: YoutubeVideoId): PoToken = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { continuation ->
            val assetLoader = WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
                .build()
            val webView = WebView(context)
            var finished = false
            fun finish(block: () -> Unit) {
                if (Looper.myLooper() != Looper.getMainLooper()) {
                    Handler(Looper.getMainLooper()).post { finish(block) }
                    return
                }
                if (finished) return
                finished = true
                webView.stopLoading()
                block()
                webView.postDelayed({ webView.destroy() }, 100)
            }
            val bridge = object {
                @JavascriptInterface
                fun onToken(token: String) = finish { continuation.resume(PoToken(token)) }

                @JavascriptInterface
                fun onError(message: String) = finish { continuation.resumeWithException(IllegalStateException(message)) }
            }
            webView.settings.javaScriptEnabled = true
            webView.settings.domStorageEnabled = false
            webView.settings.allowFileAccess = false
            webView.settings.allowContentAccess = false
            webView.settings.setSupportMultipleWindows(false)
            webView.addJavascriptInterface(bridge, "AndroidPoToken")
            webView.webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                    assetLoader.shouldInterceptRequest(request.url)

                override fun onPageFinished(view: WebView, url: String) {
                    val id = JSONObject.quote(videoId.value)
                    view.evaluateJavascript(
                        "NothingPoToken.mint($id).then(token => AndroidPoToken.onToken(token)).catch(e => AndroidPoToken.onError(String(e)))",
                        null,
                    )
                }
            }
            continuation.invokeOnCancellation { webView.post { finish { } } }
            webView.loadUrl("https://appassets.androidplatform.net/assets/po/index.html")
        }
    }
}
