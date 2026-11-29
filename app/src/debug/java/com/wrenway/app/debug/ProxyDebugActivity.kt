package com.wrenway.app.debug

import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.wrenway.app.ui.screen.home.formatBytes
import com.wrenway.proxy.ProxyController
import com.wrenway.proxy.ProxyMode
import com.wrenway.proxy.ProxyRuntime
import com.wrenway.proxy.ProxyState
import com.wrenway.proxy.WrenwayVpnService
import kotlinx.coroutines.launch

class ProxyDebugActivity : ComponentActivity() {

    private lateinit var statusView: TextView
    private lateinit var trafficView: TextView

    private val vpnPermission = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == RESULT_OK) {
            WrenwayVpnService.start(this)
        } else {
            statusView.text = "状态：VPN 授权被拒绝"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(64, 240, 64, 64)
        }

        statusView = TextView(this).apply {
            textSize = 16f
            text = "状态：初始化"
        }
        trafficView = TextView(this).apply {
            textSize = 14f
            text = "流量：—"
        }

        root.addView(statusView)
        root.addView(trafficView)
        root.addView(Button(this).apply {
            text = "连接"
            setOnClickListener { connect() }
        })
        root.addView(Button(this).apply {
            text = "断开"
            setOnClickListener { ProxyController.stop(this@ProxyDebugActivity) }
        })
        root.addView(Button(this).apply {
            text = "全局代理"
            setOnClickListener { switchMode(ProxyMode.GLOBAL) }
        })
        root.addView(Button(this).apply {
            text = "内网代理"
            setOnClickListener { switchMode(ProxyMode.LAN) }
        })

        setContentView(root)

        lifecycleScope.launch {
            ProxyRuntime.state.collect { state ->
                statusView.text = "状态：${describe(state)}"
            }
        }
        lifecycleScope.launch {
            ProxyRuntime.traffic.collect { traffic ->
                trafficView.text = "流量：↑ ${formatBytes(traffic.uploadTotal)}  ↓ ${formatBytes(traffic.downloadTotal)}" +
                    "    速度：↑ ${formatBytes(traffic.uploadSpeed)}/s  ↓ ${formatBytes(traffic.downloadSpeed)}/s"
            }
        }

        connect()
    }

    private fun connect() {
        val intent = ProxyController.prepare(this)
        if (intent != null) {
            vpnPermission.launch(intent)
        } else {
            WrenwayVpnService.start(this)
        }
    }

    private fun describe(state: ProxyState): String = when (state) {
        ProxyState.Disconnected -> "已断开"
        ProxyState.Connecting -> "正在连接"
        ProxyState.Connected -> "已连接（TUN）"
        is ProxyState.Failed -> "失败：${state.message}"
    }

    private fun switchMode(mode: ProxyMode) {
        lifecycleScope.launch {
            val applied = ProxyController.applyMode(this@ProxyDebugActivity, mode)
            statusView.text = if (applied) "模式：${mode.name}" else "模式切换失败"
        }
    }
}
