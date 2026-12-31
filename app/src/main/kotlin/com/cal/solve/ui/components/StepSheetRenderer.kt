package com.cal.solve.ui.components

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader
import com.cal.solve.math.model.SolveResult
import com.cal.solve.math.model.StepCategory
import com.cal.solve.ui.theme.LocalCalSolvePalette
import org.json.JSONArray
import org.json.JSONObject

/**
 * Single hardened offline KaTeX WebView displaying inline bare step-by-step math lines.
 *
 * Security & performance guarantees:
 * - Zero internet access (`blockNetworkLoads = true`, `allowFileAccess = false`, `allowContentAccess = false`).
 * - Loads strictly bundled assets via `WebViewAssetLoader` from `assets/katex/`.
 * - One pooled WebView renders ALL steps simultaneously (never one WebView per step row).
 */
@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
fun StepSheetRenderer(
    result: SolveResult,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val palette = LocalCalSolvePalette.current
    var pageReady by remember { mutableStateOf(false) }

    val assetLoader = remember(context) {
        WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
            .build()
    }

    val payloadJson = remember(result, palette.isDark) {
        val mathOnlySteps = result.steps.filter { it.category != StepCategory.VERIFY }.ifEmpty { result.steps }
        JSONObject().apply {
            put("theme", if (palette.isDark) "dark" else "light")
            put("answerLatex", result.finalAnswerLatex)
            put(
                "steps",
                JSONArray().apply {
                    mathOnlySteps.forEach { step ->
                        put(
                            JSONObject().apply {
                                put("expressionLatex", step.expressionLatex)
                                put("expressionPlain", step.expressionPlain)
                            },
                        )
                    }
                },
            )
            put(
                "warnings",
                JSONArray().apply {
                    result.warnings.forEach { put(it) }
                },
            )
        }.toString()
    }

    val webView = remember(context) {
        WebView(context).apply {
            setBackgroundColor(AndroidColor.TRANSPARENT)
            isVerticalScrollBarEnabled = false
            overScrollMode = WebView.OVER_SCROLL_NEVER
            setOnTouchListener { v, _ ->
                v.parent?.requestDisallowInterceptTouchEvent(true)
                false
            }
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = false
                allowFileAccess = false
                allowContentAccess = false
                blockNetworkLoads = true
                blockNetworkImage = true
                cacheMode = WebSettings.LOAD_NO_CACHE
            }
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView,
                    request: WebResourceRequest,
                ): WebResourceResponse? = assetLoader.shouldInterceptRequest(request.url)

                override fun shouldOverrideUrlLoading(
                    view: WebView,
                    request: WebResourceRequest,
                ): Boolean = true

                override fun onPageFinished(view: WebView, url: String) {
                    pageReady = true
                }
            }
            loadUrl("https://appassets.androidplatform.net/assets/katex/step_sheet.html")
        }
    }

    LaunchedEffect(pageReady, payloadJson) {
        if (pageReady) {
            webView.evaluateJavascript("window.renderStepSheet($payloadJson);", null)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webView.destroy()
        }
    }

    AndroidView(
        factory = { webView },
        modifier = modifier,
    )
}
