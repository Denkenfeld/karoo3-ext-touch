package com.example.karooshifter

import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.ParcelUuid
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList

object KickrController {
    private val FTMS_SERVICE_UUID = UUID.fromString("00001826-0000-1000-8000-00805f9b34fb")
    private val FTMS_CONTROL_POINT_UUID = UUID.fromString("00002ad9-0000-1000-8000-00805f9b34fb")
    private val CCCD_UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    const val MIN_GEAR = 1
    const val MAX_GEAR = 24

    @Volatile var currentGear: Int = 10
        private set
    @Volatile var status: String = "Nicht verbunden"
        private set

    private var hasControl = false
    private var scanning = false
    private var gatt: BluetoothGatt? = null
    private var controlChar: BluetoothGattCharacteristic? = null
    private val listeners = CopyOnWriteArrayList<(Int, String) -> Unit>()

    fun addListener(listener: (Int, String) -> Unit) {
        listeners.add(listener)
        listener(currentGear, status)
    }

    fun removeListener(listener: (Int, String) -> Unit) {
        listeners.remove(listener)
    }

    private fun notifyListeners() {
        listeners.forEach { it(currentGear, status) }
    }

    fun gearToGrade(gear: Int): Double = -2.0 + (gear - 1) * 0.5

    fun shift(context: Context, delta: Int) {
        currentGear = (currentGear + delta).coerceIn(MIN_GEAR, MAX_GEAR)
        if (!hasControl && gatt == null) {
            connect(context)
        } else if (hasControl) {
            sendGrade(gearToGrade(currentGear))
        }
        notifyListeners()
    }

    @SuppressLint("MissingPermission")
    fun connect(context: Context) {
        if (scanning || gatt != null) return
        val appCtx = context.applicationContext
        val manager = appCtx.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return
        val scanner = manager.adapter?.bluetoothLeScanner ?: return

        scanning = true
        status = "Suche KICKR CORE..."
        notifyListeners()

        val filter = ScanFilter.Builder().setServiceUuid(ParcelUuid(FTMS_SERVICE_UUID)).build()
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()

        scanner.startScan(listOf(filter), settings, object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                if (!scanning) return
                scanning = false
                scanner.stopScan(this)
                status = "Verbinde..."
                notifyListeners()
                gatt = result.device.connectGatt(appCtx, false, gattCallback(appCtx))
            }
        })
    }

    private fun gattCallback(appCtx: Context) = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(g: BluetoothGatt, st: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                status = "Initialisiere..."
                notifyListeners()
                g.discoverServices()
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                hasControl = false
                gatt = null
                controlChar = null
                status = "Getrennt"
                notifyListeners()
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(g: BluetoothGatt, st: Int) {
            val service = g.getService(FTMS_SERVICE_UUID) ?: return
            controlChar = service.getCharacteristic(FTMS_CONTROL_POINT_UUID) ?: return
            g.setCharacteristicNotification(controlChar, true)
            val cccd = controlChar!!.getDescriptor(CCCD_UUID) ?: return
            cccd.value = BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
            g.writeDescriptor(cccd)
        }

        @SuppressLint("MissingPermission")
        override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, st: Int) {
            if (d.uuid == CCCD_UUID && st == BluetoothGatt.GATT_SUCCESS) {
                writeControl(byteArrayOf(0x00))
            }
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
            val data = c.value ?: return
            if (data.size >= 3 && data[0] == 0x80.toByte() && data[1] == 0x00.toByte() && data[2] == 0x01.toByte()) {
                hasControl = true
                status = "KICKR CORE bereit"
                notifyListeners()
                sendGrade(gearToGrade(currentGear))
            }
        }
    }

    private fun sendGrade(gradePercent: Double) {
        val raw = (gradePercent * 100.0).toInt().coerceIn(-32768, 32767)
        writeControl(
            byteArrayOf(
                0x11, 0x00, 0x00,
                (raw and 0xFF).toByte(),
                ((raw shr 8) and 0xFF).toByte(),
                0x28, 0x33
            )
        )
    }

    @SuppressLint("MissingPermission")
    private fun writeControl(payload: ByteArray) {
        val g = gatt ?: return
        val c = controlChar ?: return
        c.value = payload
        c.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        g.writeCharacteristic(c)
    }
}
