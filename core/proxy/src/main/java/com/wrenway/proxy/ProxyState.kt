package com.wrenway.proxy

sealed interface ProxyState {
    data object Disconnected : ProxyState
    data object Connecting : ProxyState
    data object Connected : ProxyState
    data class Failed(val message: String) : ProxyState
}
