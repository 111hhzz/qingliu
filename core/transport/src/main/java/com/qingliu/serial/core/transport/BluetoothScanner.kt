package com.qingliu.serial.core.transport

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import com.qingliu.serial.core.model.LinkType
import com.qingliu.serial.core.model.ScannedDevice
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import java.io.IOException

class BluetoothScanner(context: Context) {
    private val appContext = context.applicationContext

    private val adapter: BluetoothAdapter?
        get() = try {
            (appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
        } catch (_: Exception) {
            null
        }

    fun isBluetoothSupported(): Boolean = adapter != null

    fun isBluetoothEnabled(): Boolean = try {
        adapter?.isEnabled == true
    } catch (_: Exception) {
        false
    }

    fun bondedDevices(): List<ScannedDevice> {
        val a = adapter ?: return emptyList()
        return try {
            a.bondedDevices?.map { d ->
                ScannedDevice(
                    name = d.name ?: "",
                    mac = d.address,
                    linkType = LinkType.SPP,
                    bonded = true,
                    lastSeen = System.currentTimeMillis()
                )
            } ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    @SuppressLint("MissingPermission")
    fun scan(durationMs: Long = 12000): Flow<ScannedDevice> = callbackFlow {
        val a = adapter ?: throw IOException("此设备不支持蓝牙")
        if (!a.isEnabled) throw IOException("蓝牙未开启")

        val seen = HashMap<String, ScannedDevice>()
        fun publish(d: ScannedDevice) {
            val prev = seen[d.mac]
            val merged = if (prev == null) d else {
                val preferBle = (d.linkType == LinkType.BLE && d.hasNus) ||
                    (prev.linkType == LinkType.SPP && d.linkType == LinkType.BLE && d.serviceUuids.isNotEmpty())
                prev.copy(
                    name = d.name.ifBlank { prev.name },
                    rssi = d.rssi ?: prev.rssi,
                    linkType = if (preferBle) d.linkType else prev.linkType,
                    bonded = prev.bonded || d.bonded,
                    serviceUuids = (prev.serviceUuids + d.serviceUuids).distinct(),
                    lastSeen = d.lastSeen
                )
            }
            seen[d.mac] = merged
            trySend(merged)
        }

        try {
            a.bondedDevices?.forEach { dev ->
                publish(
                    ScannedDevice(
                        name = dev.name ?: "",
                        mac = dev.address,
                        linkType = LinkType.SPP,
                        bonded = true,
                        lastSeen = System.currentTimeMillis()
                    )
                )
            }
        } catch (_: Exception) {
        }

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == BluetoothDevice.ACTION_FOUND) {
                    val dev: BluetoothDevice? = if (Build.VERSION.SDK_INT >= 33) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }
                    if (dev != null) {
                        val rawRssi = intent.getShortExtra(BluetoothDevice.EXTRA_RSSI, Short.MIN_VALUE).toInt()
                        val rssi = if (rawRssi != Short.MIN_VALUE.toInt()) rawRssi else null
                        val name = try {
                            dev.name ?: ""
                        } catch (_: Exception) {
                            ""
                        }
                        publish(
                            ScannedDevice(
                                name = name,
                                mac = dev.address,
                                rssi = rssi,
                                linkType = LinkType.SPP,
                                bonded = dev.bondState == BluetoothDevice.BOND_BONDED,
                                lastSeen = System.currentTimeMillis()
                            )
                        )
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
        }
        try {
            appContext.registerReceiver(receiver, filter)
        } catch (_: Exception) {
        }
        try {
            a.cancelDiscovery()
            a.startDiscovery()
        } catch (_: Exception) {
        }

        val leScanner = try {
            a.bluetoothLeScanner
        } catch (_: Exception) {
            null
        }
        val bleCallback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult?) {
                val r = result ?: return
                val dev = r.device ?: return
                val uuids = r.scanRecord?.serviceUuids?.map { it.uuid.toString().uppercase() } ?: emptyList()
                val name = try {
                    dev.name ?: r.scanRecord?.deviceName ?: ""
                } catch (_: Exception) {
                    r.scanRecord?.deviceName ?: ""
                }
                publish(
                    ScannedDevice(
                        name = name,
                        mac = dev.address,
                        rssi = r.rssi,
                        linkType = LinkType.BLE,
                        serviceUuids = uuids,
                        lastSeen = System.currentTimeMillis()
                    )
                )
            }

            override fun onScanFailed(errorCode: Int) {
            }
        }
        try {
            leScanner?.startScan(bleCallback)
        } catch (_: Exception) {
        }

        val timeoutJob = launch {
            delay(durationMs)
            close()
        }
        awaitClose {
            timeoutJob.cancel()
            try {
                a.cancelDiscovery()
            } catch (_: Exception) {
            }
            try {
                leScanner?.stopScan(bleCallback)
            } catch (_: Exception) {
            }
            try {
                appContext.unregisterReceiver(receiver)
            } catch (_: Exception) {
            }
        }
    }
}
