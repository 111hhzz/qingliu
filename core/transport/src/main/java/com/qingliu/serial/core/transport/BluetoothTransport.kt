package com.qingliu.serial.core.transport

import com.qingliu.serial.core.model.DeviceProfile
import com.qingliu.serial.core.model.LinkType

interface BluetoothTransport {
    val linkType: LinkType
    var onData: ((ByteArray) -> Unit)?
    var onClosed: ((String) -> Unit)?
    suspend fun connect(profile: DeviceProfile)
    suspend fun disconnect()
    suspend fun write(bytes: ByteArray)
}

sealed interface ConnectionState {
    data object Disconnected : ConnectionState
    data class Connecting(val profile: DeviceProfile) : ConnectionState
    data class Connected(val profile: DeviceProfile, val rssi: Int? = null) : ConnectionState
    data class Reconnecting(val profile: DeviceProfile, val attempt: Int, val maxAttempts: Int) : ConnectionState
    data class Failed(val profile: DeviceProfile, val message: String) : ConnectionState
}
