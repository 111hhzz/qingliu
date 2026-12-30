package com.qingliu.serial.core.transport

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Build
import com.qingliu.serial.core.model.DeviceProfile
import com.qingliu.serial.core.model.LinkType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.util.UUID

@SuppressLint("MissingPermission")
class BleTransport(
    private val context: Context,
    private val adapter: BluetoothAdapter
) : BluetoothTransport {
    override val linkType: LinkType = LinkType.BLE
    override var onData: ((ByteArray) -> Unit)? = null
    override var onClosed: ((String) -> Unit)? = null

    private var gatt: BluetoothGatt? = null
    private var rxChar: BluetoothGattCharacteristic? = null
    private var txChar: BluetoothGattCharacteristic? = null
    private var connectedDeferred: CompletableDeferred<Unit>? = null
    private var discoveredDeferred: CompletableDeferred<Unit>? = null
    private var writeDeferred: CompletableDeferred<Unit>? = null
    private var writeWithResponse = true
    private var mtu = 23
    private var profile: DeviceProfile? = null
    @Volatile
    private var closing = false

    private val callback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt?, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                connectedDeferred?.complete(Unit)
                try {
                    g?.discoverServices()
                } catch (_: Exception) {
                }
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                val err = IOException(if (status == BluetoothGatt.GATT_SUCCESS) "设备已断开" else "连接中断（状态 $status）")
                connectedDeferred?.completeExceptionally(err)
                discoveredDeferred?.completeExceptionally(err)
                writeDeferred?.completeExceptionally(err)
                if (!closing) onClosed?.invoke("连接已断开")
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt?, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                discoveredDeferred?.completeExceptionally(IOException("服务发现失败（$status）"))
                return
            }
            val p = profile
            val service = try {
                g?.getService(UUID.fromString(p?.bleServiceUuid?.ifBlank { DeviceProfile.NUS_SERVICE } ?: DeviceProfile.NUS_SERVICE))
            } catch (_: Exception) {
                null
            }
            val rx = try {
                service?.getCharacteristic(UUID.fromString(p?.bleRxUuid?.ifBlank { DeviceProfile.NUS_RX } ?: DeviceProfile.NUS_RX))
            } catch (_: Exception) {
                null
            }
            val tx = try {
                service?.getCharacteristic(UUID.fromString(p?.bleTxUuid?.ifBlank { DeviceProfile.NUS_TX } ?: DeviceProfile.NUS_TX))
            } catch (_: Exception) {
                null
            }
            if (rx == null) {
                discoveredDeferred?.completeExceptionally(IOException("未找到写入特征，请检查 UUID 配置"))
                return
            }
            rxChar = rx
            txChar = tx
            if (tx != null && g != null) {
                try {
                    g.setCharacteristicNotification(tx, true)
                    val cccd = tx.getDescriptor(UUID.fromString("00002902-0000-1000-8000-00805f9b34fb"))
                    if (cccd != null) {
                        @Suppress("DEPRECATION")
                        cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                        @Suppress("DEPRECATION")
                        g.writeDescriptor(cccd)
                    }
                } catch (_: Exception) {
                }
            }
            discoveredDeferred?.complete(Unit)
        }

        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            if (value.isNotEmpty()) onData?.invoke(value)
        }

        // Android 13+ 走上面的新签名；Android 8–12 系统回调旧签名。
        @Deprecated("Deprecated in Java")
        override fun onCharacteristicChanged(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            val value = characteristic.value
            if (value != null && value.isNotEmpty()) onData?.invoke(value)
        }

        override fun onCharacteristicWrite(g: BluetoothGatt?, characteristic: BluetoothGattCharacteristic?, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                writeDeferred?.complete(Unit)
            } else {
                writeDeferred?.completeExceptionally(IOException("写入失败（$status）"))
            }
        }

        override fun onMtuChanged(g: BluetoothGatt?, mtu: Int, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                this@BleTransport.mtu = mtu
            }
        }
    }

    override suspend fun connect(profile: DeviceProfile) {
        this.profile = profile
        this.writeWithResponse = profile.writeWithResponse
        this.mtu = 23
        this.closing = false
        val device = adapter.getRemoteDevice(profile.mac)
        val timeoutMs = profile.connectTimeoutSec.coerceIn(2, 60) * 1000L
        val connected = CompletableDeferred<Unit>().also { connectedDeferred = it }
        val discovered = CompletableDeferred<Unit>().also { discoveredDeferred = it }
        val g = try {
            device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
        } catch (e: SecurityException) {
            throw IOException("缺少蓝牙权限")
        }
        if (g == null) throw IOException("无法建立 BLE 连接")
        gatt = g
        try {
            withTimeout(timeoutMs) { connected.await() }
            withTimeout(timeoutMs) { discovered.await() }
        } catch (e: TimeoutCancellationException) {
            cleanupGatt(g)
            throw IOException("连接超时")
        } catch (e: CancellationException) {
            cleanupGatt(g)
            throw e
        } catch (e: Exception) {
            cleanupGatt(g)
            throw IOException(e.message ?: "连接失败")
        }
        try {
            g.requestMtu(profile.bleMtu.coerceIn(23, 517))
        } catch (_: Exception) {
        }
    }

    override suspend fun write(bytes: ByteArray) {
        val g = gatt ?: throw IOException("未连接设备")
        val rx = rxChar ?: throw IOException("未找到写入特征")
        val chunkSize = (mtu - 3).coerceIn(20, 512)
        var offset = 0
        while (offset < bytes.size) {
            val end = minOf(offset + chunkSize, bytes.size)
            val chunk = bytes.copyOfRange(offset, end)
            if (writeWithResponse) {
                val deferred = CompletableDeferred<Unit>()
                writeDeferred = deferred
                val accepted = writeChunk(g, rx, chunk, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT)
                if (!accepted) {
                    writeDeferred = null
                    throw IOException("写入请求失败")
                }
                try {
                    withTimeout(2000) { deferred.await() }
                } catch (e: Exception) {
                    writeDeferred = null
                    throw IOException(if (e is TimeoutCancellationException) "写入超时" else (e.message ?: "写入失败"))
                }
                writeDeferred = null
            } else {
                val accepted = writeChunk(g, rx, chunk, BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE)
                if (!accepted) throw IOException("写入请求失败")
                delay(12)
            }
            offset = end
        }
    }

    private suspend fun writeChunk(
        g: BluetoothGatt,
        rx: BluetoothGattCharacteristic,
        chunk: ByteArray,
        writeType: Int
    ): Boolean = withContext(Dispatchers.Main.immediate) {
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                g.writeCharacteristic(rx, chunk, writeType) == BluetoothGatt.GATT_SUCCESS
            } else {
                @Suppress("DEPRECATION")
                rx.writeType = writeType
                @Suppress("DEPRECATION")
                rx.value = chunk
                g.writeCharacteristic(rx)
            }
        } catch (e: SecurityException) {
            false
        } catch (e: Exception) {
            false
        }
    }

    private fun cleanupGatt(g: BluetoothGatt) {
        try {
            g.disconnect()
            g.close()
        } catch (_: Exception) {
        }
        if (gatt === g) gatt = null
        rxChar = null
        txChar = null
        connectedDeferred = null
        discoveredDeferred = null
        writeDeferred = null
    }

    override suspend fun disconnect() {
        closing = true
        connectedDeferred?.cancel()
        discoveredDeferred?.cancel()
        writeDeferred?.cancel()
        connectedDeferred = null
        discoveredDeferred = null
        writeDeferred = null
        val g = gatt
        gatt = null
        rxChar = null
        txChar = null
        if (g != null) {
            try {
                g.disconnect()
            } catch (_: Exception) {
            }
            try {
                g.close()
            } catch (_: Exception) {
            }
        }
        onData = null
        onClosed = null
    }
}
