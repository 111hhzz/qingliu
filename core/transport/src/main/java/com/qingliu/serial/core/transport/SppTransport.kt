package com.qingliu.serial.core.transport

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothSocket
import com.qingliu.serial.core.model.DeviceProfile
import com.qingliu.serial.core.model.LinkType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.util.UUID

class SppTransport(private val adapter: BluetoothAdapter) : BluetoothTransport {
    override val linkType: LinkType = LinkType.SPP
    override var onData: ((ByteArray) -> Unit)? = null
    override var onClosed: ((String) -> Unit)? = null

    private var socket: BluetoothSocket? = null
    private var readScope: CoroutineScope? = null
    @Volatile
    private var closing = false

    @SuppressLint("MissingPermission")
    override suspend fun connect(profile: DeviceProfile) {
        val device = adapter.getRemoteDevice(profile.mac)
        val uuid = try {
            UUID.fromString(profile.sppUuid.ifBlank { DeviceProfile.DEFAULT_SPP_UUID })
        } catch (e: Exception) {
            UUID.fromString(DeviceProfile.DEFAULT_SPP_UUID)
        }
        try {
            adapter.cancelDiscovery()
        } catch (_: Exception) {
        }
        val s = device.createRfcommSocketToServiceRecord(uuid)
        socket = s
        closing = false
        val timeoutMs = profile.connectTimeoutSec.coerceIn(2, 60) * 1000L
        val connectJob = CoroutineScope(Dispatchers.IO).async { s.connect() }
        try {
            withTimeout(timeoutMs) { connectJob.await() }
        } catch (e: TimeoutCancellationException) {
            try {
                s.close()
            } catch (_: Exception) {
            }
            connectJob.cancel()
            socket = null
            throw IOException("连接超时")
        } catch (e: CancellationException) {
            try {
                s.close()
            } catch (_: Exception) {
            }
            connectJob.cancel()
            socket = null
            throw e
        } catch (e: Exception) {
            try {
                s.close()
            } catch (_: Exception) {
            }
            connectJob.cancel()
            socket = null
            throw IOException(e.message ?: "连接失败")
        }

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        readScope = scope
        scope.launch {
            val buf = ByteArray(1024)
            try {
                val input = s.inputStream
                while (isActive) {
                    val n = input.read(buf)
                    if (n < 0) break
                    if (n > 0) onData?.invoke(buf.copyOf(n))
                }
                if (!closing) onClosed?.invoke("连接已断开")
            } catch (e: Exception) {
                if (!closing) onClosed?.invoke(e.message ?: "连接中断")
            }
        }
    }

    override suspend fun write(bytes: ByteArray) {
        val s = socket ?: throw IOException("未连接设备")
        withContext(Dispatchers.IO) {
            try {
                val out = s.outputStream
                out.write(bytes)
                out.flush()
            } catch (e: Exception) {
                throw IOException(e.message ?: "写入失败")
            }
        }
    }

    override suspend fun disconnect() {
        closing = true
        val scope = readScope
        readScope = null
        scope?.cancel()
        val s = socket
        socket = null
        if (s != null) {
            withContext(Dispatchers.IO) {
                try {
                    s.close()
                } catch (_: Exception) {
                }
            }
        }
        onData = null
        onClosed = null
    }
}
