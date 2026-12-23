package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Color
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.theme.GlassStrokeSubtle
import com.example.ui.theme.HoloCyan
import com.example.ui.theme.HoloIce
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianElevated
import java.util.Locale

enum class WebGlPreset(val index: Int, val label: String) {
    PRISMATIC(0, "Prismatic"),
    QUANTUM(1, "Quantum"),
    CHROME(2, "Chrome"),
    SOLAR(3, "Solar")
}

/**
 * Hardware-accelerated local WebGL GLSL raymarched holographic sphere view.
 * Loads strictly the bundled asset `file:///android_asset/holographic_sphere.html`
 * with external navigation blocked and file-URL cross-access disabled.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebGlHolographicSphere(
    tilt: MotionTilt,
    preset: WebGlPreset = WebGlPreset.PRISMATIC,
    lightingIntensity: Float = 0.92f,
    energy: Float = 0.25f,
    size: Dp = 260.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val webView = remember(context) {
        WebView(context).apply {
            setBackgroundColor(Color.TRANSPARENT)
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = false
                allowContentAccess = false
                allowFileAccess = true
                @Suppress("DEPRECATION")
                allowFileAccessFromFileURLs = false
                @Suppress("DEPRECATION")
                allowUniversalAccessFromFileURLs = false
                cacheMode = WebSettings.LOAD_NO_CACHE
            }
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean = true
            }
            loadUrl("file:///android_asset/holographic_sphere.html")
        }.also { webViewRef = it }
    }

    LaunchedEffect(tilt.x, tilt.y, preset.index, lightingIntensity, energy) {
        val js = String.format(
            Locale.US,
            "window.MananSphere && window.MananSphere.setState({tiltX:%.3f,tiltY:%.3f,preset:%d,glow:%.3f,energy:%.3f});",
            tilt.x,
            tilt.y,
            preset.index,
            lightingIntensity.coerceIn(0.25f, 1f),
            energy.coerceIn(0f, 1f)
        )
        webViewRef?.evaluateJavascript(js, null)
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.stopLoading()
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(28.dp)),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            factory = { webView },
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun WebGlSourceCodeDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    val snippet = remember(context) {
        try {
            context.assets.open("holographic_sphere.html").bufferedReader().use { it.readText() }
        } catch (_: Exception) {
            "/* Source asset unavailable */"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianElevated,
        titleContentColor = HoloIce,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Code, contentDescription = null, tint = HoloCyan)
                Text("CSS & WebGL GLSL Source")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Standalone zero-dependency raymarched holographic sphere with CSS3 orbital halos and touch ripples.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(androidx.compose.ui.graphics.Color(0xFF040711))
                        .border(1.dp, GlassStrokeSubtle, RoundedCornerShape(14.dp))
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    Text(
                        text = snippet,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            lineHeight = 16.sp
                        ),
                        color = InkPrimary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    clipboard.setText(AnnotatedString(snippet))
                    copied = true
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = HoloCyan,
                    contentColor = androidx.compose.ui.graphics.Color(0xFF041021)
                )
            ) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(if (copied) "  Copied!" else "  Copy All")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = InkSecondary)
            }
        }
    )
}
