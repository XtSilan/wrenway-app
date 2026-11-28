package com.wrenway.feature.auth

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.wrenway.core.auth.CaptchaChallenge
import com.wrenway.core.network.CaptchaPayload
import org.json.JSONObject

/**
 * Hosts the Geetest v4 widget in a transparent full-screen WebView. The widget
 * opens as soon as it is ready, so the user goes straight from tapping the
 * submit button to the slider/click challenge without an intermediate form.
 */
@Composable
fun CaptchaDialog(
    challenge: CaptchaChallenge,
    onResult: (CaptchaPayload?) -> Unit,
) {
    var message by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var finished by remember { mutableStateOf(false) }

    val finish: (CaptchaPayload?) -> Unit = { payload ->
        if (!finished) {
            finished = true
            onResult(payload)
        }
    }

    Dialog(
        onDismissRequest = { finish(null) },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ComposeColor.Black.copy(alpha = 0.18f)),
        ) {
            CaptchaWebView(
                captchaId = challenge.captchaId,
                modifier = Modifier.fillMaxSize(),
                onReady = { loading = false },
                onSuccess = { payload -> finish(payload) },
                onFailure = { detail -> message = detail },
                onClosed = { finish(null) },
            )
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            message?.let { text ->
                Card(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(text, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(12.dp))
                        TextButton(onClick = { finish(null) }) {
                            Text(stringResource(R.string.captcha_close))
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun CaptchaWebView(
    captchaId: String,
    modifier: Modifier,
    onReady: () -> Unit,
    onSuccess: (CaptchaPayload) -> Unit,
    onFailure: (String) -> Unit,
    onClosed: () -> Unit,
) {
    val safeId = remember(captchaId) { captchaId.filter { it.isLetterOrDigit() } }
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                setBackgroundColor(Color.TRANSPARENT)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.javaScriptCanOpenWindowsAutomatically = false
                settings.mediaPlaybackRequiresUserGesture = false
                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun ready() {
                            Handler(Looper.getMainLooper()).post { onReady() }
                        }

                        @JavascriptInterface
                        fun success(payload: String) {
                            val parsed = runCatching {
                                val obj = JSONObject(payload)
                                CaptchaPayload(
                                    lotNumber = obj.optString("lot_number"),
                                    captchaOutput = obj.optString("captcha_output"),
                                    passToken = obj.optString("pass_token"),
                                    genTime = obj.optString("gen_time"),
                                )
                            }.getOrNull()?.takeIf {
                                it.lotNumber.isNotBlank() &&
                                    it.captchaOutput.isNotBlank() &&
                                    it.passToken.isNotBlank() &&
                                    it.genTime.isNotBlank()
                            }
                            Handler(Looper.getMainLooper()).post {
                                if (parsed == null) {
                                    onFailure(context.getString(R.string.captcha_invalid_result))
                                } else {
                                    onSuccess(parsed)
                                }
                            }
                        }

                        @JavascriptInterface
                        fun fail(reason: String) {
                            Handler(Looper.getMainLooper()).post {
                                if (reason == "closed") {
                                    onClosed()
                                    return@post
                                }
                                onFailure(
                                    when (reason) {
                                        "script_load_failed" -> context.getString(R.string.captcha_script_failed)
                                        "widget_error" -> context.getString(R.string.captcha_widget_failed)
                                        else -> context.getString(R.string.captcha_failed)
                                    },
                                )
                            }
                        }
                    },
                    "WrenwayCaptcha",
                )
                loadDataWithBaseURL(
                    "https://wren.rqyun.com.cn/",
                    captchaHtml(safeId),
                    "text/html",
                    "UTF-8",
                    null,
                )
            }
        },
        onRelease = { webView ->
            webView.removeJavascriptInterface("WrenwayCaptcha")
            webView.destroy()
        },
    )
}

private fun captchaHtml(captchaId: String): String = """
<!DOCTYPE html>
<html lang="zh-CN">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1">
<style>
  html, body {
    margin: 0;
    padding: 0;
    height: 100%;
    background: transparent;
    overflow: hidden;
  }
</style>
<script src="https://static.geetest.com/v4/gt4.js"></script>
</head>
<body>
<script>
  (function () {
    if (!window.initGeetest4) {
      WrenwayCaptcha.fail('script_load_failed');
      return;
    }
    initGeetest4(
      { captchaId: '$captchaId', product: 'bind', language: 'zho', hideSuccess: true },
      function (captcha) {
        captcha.onReady(function () {
          WrenwayCaptcha.ready();
          captcha.showCaptcha();
        });
        captcha.onSuccess(function () {
          var result = captcha.getValidate();
          if (!result) {
            WrenwayCaptcha.fail('empty_result');
            return;
          }
          WrenwayCaptcha.success(JSON.stringify(result));
        });
        captcha.onError(function () {
          WrenwayCaptcha.fail('widget_error');
        });
        captcha.onClose(function () {
          WrenwayCaptcha.fail('closed');
        });
      }
    );
  })();
</script>
</body>
</html>
""".trimIndent()
