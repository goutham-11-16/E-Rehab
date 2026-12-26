package com.rehabbrace.app.ui

import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.rehabbrace.app.model.ArmSide
import com.rehabbrace.app.model.BraceTelemetry
import com.rehabbrace.app.model.PainMarker
import org.json.JSONArray
import org.json.JSONObject

/**
 * Interactive Three.js WebView showing the live Left / Right 3D arm + hand
 * driven directly by 50 Hz dual-IMU telemetry (zero camera).
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun Arm3DWebView(
    telemetry: BraceTelemetry,
    armSide: ArmSide,
    painMarkers: List<PainMarker>,
    isFrozen: Boolean,
    painModeEnabled: Boolean,
    onPainSpotPicked: (region: String, x: Float, y: Float, z: Float, elbowDeg: Float, twistDeg: Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentCallback by rememberUpdatedState(onPainSpotPicked)
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                setBackgroundColor(0xFF000000.toInt())
                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun onPainSpotPicked(
                            region: String,
                            x: Double,
                            y: Double,
                            z: Double,
                            elbowDeg: Double,
                            twistDeg: Double,
                        ) {
                            post {
                                currentCallback(
                                    region,
                                    x.toFloat(),
                                    y.toFloat(),
                                    z.toFloat(),
                                    elbowDeg.toFloat(),
                                    twistDeg.toFloat(),
                                )
                            }
                        }
                    },
                    "AndroidBridge",
                )
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        view?.evaluateJavascript("window.setArmSide && window.setArmSide('${armSide.name}')", null)
                        view?.evaluateJavascript("window.setPainMode && window.setPainMode($painModeEnabled)", null)
                    }
                }
                loadUrl("file:///android_asset/web3d/index.html")
                webViewRef = this
            }
        },
        update = { wv ->
            webViewRef = wv
        },
    )

    // Push live telemetry updates at smooth cadence
    LaunchedEffect(telemetry, isFrozen) {
        val js = "window.updateTelemetry && window.updateTelemetry(" +
            "${telemetry.elbowAngleDeg}, ${telemetry.twistAngleDeg}, ${telemetry.upperPitchDeg}, " +
            "${telemetry.alertFlag}, $isFrozen)"
        webViewRef?.evaluateJavascript(js, null)
    }

    LaunchedEffect(armSide) {
        webViewRef?.evaluateJavascript("window.setArmSide && window.setArmSide('${armSide.name}')", null)
    }

    LaunchedEffect(painModeEnabled) {
        webViewRef?.evaluateJavascript("window.setPainMode && window.setPainMode($painModeEnabled)", null)
    }

    LaunchedEffect(painMarkers, armSide) {
        val arr = JSONArray()
        painMarkers.filter { it.side == armSide }.forEach { m ->
            arr.put(
                JSONObject()
                    .put("x", m.x.toDouble())
                    .put("y", m.y.toDouble())
                    .put("z", m.z.toDouble())
                    .put("intensity", m.intensity)
            )
        }
        webViewRef?.evaluateJavascript("window.setMarkers && window.setMarkers($arr)", null)
    }
}
