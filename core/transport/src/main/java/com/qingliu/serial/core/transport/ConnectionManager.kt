package com.qingliu.serial.core.transport

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import com.qingliu.serial.core.model.DeviceProfile
import com.qingliu.serial.core.model.LinkType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException

class ConnectionManager(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val adapter: BluetoothAdapter?
        get() = try {
            (appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
        } catch (_: Exception) {
            null
        }

    private val _state = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val state: StateFlow<ConnectionState> = _state

    private val _incoming = MutableSharedFlow<ByteArray>(extraBufferCapacity = 256)
    val incoming: SharedFlow<ByteArray> = _incoming

    private val writeMutex = Mutex()
    @Volatile
    private var transport: BluetoothTransport? = null
    private var connectJob: Job? = null
    private var reconnectJob: Job? = null
    private var reconnectScheduled = false
    @Volatile
    private var manualDisconnect = false

    fun connect(profile: DeviceProfile) {
        manualDisconnect = false
        reconnectScheduled = false
        reconnectJob?.cancel()
        reconnectJob = null
        connectJob?.cancel()
        connectJob = scope.launch {
            closeTransportInternal()
            _state.value = ConnectionState.Connecting(profile)
            val result = openTransport(profile)
            if (result.isSuccess) {
                _state.value = ConnectionState.Connected(profile)
            } else {
                _state.value = ConnectionState.Failed(profile, result.exceptionOrNull()?.message ?: "连接失败")
            }
        }
    }

    fun disconnect() {
        manualDisconnect = true
        reconnectScheduled = false
        reconnectJob?.cancel()
        reconnectJob = null
        connectJob?.cancel()
        connectJob = null
        scope.launch {
            closeTransportInternal()
            _state.value = ConnectionState.Disconnected
        }
    }

    suspend fun send(bytes: ByteArray): Result<Unit> = withContext(Dispatchers.IO) {
        if (_state.value !is ConnectionState.Connected) {
            return@withContext Result.failure(IOException("未连接设备"))
        }
        val t = transport ?: return@withContext Result.failure(IOException("未连接设备"))
        writeMutex.withLock {
            try {
                t.write(bytes)
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(IOException(e.message ?: "发送失败"))
            }
        }
    }

    private suspend fun openTransport(profile: DeviceProfile): Result<Unit> {
        val a = adapter ?: return Result.failure(IOException("此设备不支持蓝牙"))
        if (!a.isEnabled) return Result.failure(IOException("蓝牙未开启"))
        val t: BluetoothTransport = when (profile.linkType) {
            LinkType.SPP -> SppTransport(a)
            LinkType.BLE -> BleTransport(appContext, a)
        }
        t.onData = { bytes -> _incoming.tryEmit(bytes) }
        t.onClosed = { reason -> onLinkClosed(profile, reason) }
        transport = t
        return try {
            t.connect(profile)
            Result.success(Unit)
        } catch (e: CancellationException) {
            t.onData = null
            t.onClosed = null
            try {
                t.disconnect()
            } catch (_: Exception) {
            }
            if (transport === t) transport = null
            throw e
        } catch (e: Exception) {
            t.onData = null
            t.onClosed = null
            try {
                t.disconnect()
            } catch (_: Exception) {
            }
            if (transport === t) transport = null
            Result.failure(IOException(friendlyError(e)))
        }
    }

    private fun onLinkClosed(profile: DeviceProfile, reason: String) {
        scope.launch {
            if (manualDisconnect) return@launch
            if (reconnectScheduled) return@launch
            closeTransportInternal()
            if (!profile.autoReconnect) {
                _state.value = ConnectionState.Failed(profile, reason)
                return@launch
            }
            reconnectScheduled = true
            reconnectJob = scope.launch {
                try {
                    val maxAttempts = 3
                    for (attempt in 1..maxAttempts) {
                        if (manualDisconnect) return@launch
                        _state.value = ConnectionState.Reconnecting(profile, attempt, maxAttempts)
                        delay(1000L * (1L shl (attempt - 1)))
                        if (manualDisconnect) return@launch
                        val res = openTransport(profile)
                        if (res.isSuccess) {
                            _state.value = ConnectionState.Connected(profile)
                            return@launch
                        }
                    }
                    if (!manualDisconnect) {
                        _state.value = ConnectionState.Failed(profile, "重连失败，请检查设备")
                    }
                } finally {
                    reconnectScheduled = false
                }
            }
        }
    }

    private suspend fun closeTransportInternal() {
        val t = transport
        transport = null
        if (t != null) {
            t.onData = null
            t.onClosed = null
            try {
                t.disconnect()
            } catch (_: Exception) {
            }
        }
    }

    private fun friendlyError(e: Exception): String {
        if (e is SecurityException) return "缺少蓝牙权限"
        val raw = e.message ?: ""
        return when {
            raw.contains("timeout", true) || raw.contains("超时") || raw.contains("timed out", true) -> "连接超时"
            raw.contains("permission", true) -> "缺少蓝牙权限"
            raw.contains("socket", true) || raw.contains("read failed", true) ||
                raw.contains("refused", true) || raw.contains("closed", true) -> "无法连接设备，请确认设备已开启并在范围内"
            raw.isBlank() -> "连接失败"
            else -> raw
        }
    }
}
