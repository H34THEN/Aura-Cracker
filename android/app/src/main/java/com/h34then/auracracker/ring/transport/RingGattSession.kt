package com.h34then.auracracker.ring.transport

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.content.Context
import com.h34then.auracracker.ring.protocol.OuraBleUuids
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

class RingGattSession(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private val mutex = Mutex()
    private val sessionId = UUID.randomUUID().toString()
    private val activeSessionId = AtomicReference(sessionId)
    private val closed = AtomicBoolean(false)

    private var gatt: BluetoothGatt? = null
    private var writeCharacteristic: BluetoothGattCharacteristic? = null
    private var notifyCharacteristic: BluetoothGattCharacteristic? = null

    private var connectDeferred: CompletableDeferred<Boolean>? = null
    private var servicesDeferred: CompletableDeferred<Boolean>? = null
    private var mtuDeferred: CompletableDeferred<Int>? = null
    private var descriptorDeferred: CompletableDeferred<Boolean>? = null
    private var writeDeferred: CompletableDeferred<Boolean>? = null
    private var responseDeferred: CompletableDeferred<ByteArray>? = null

    var negotiatedMtu: Int = 23
        private set

    private val callback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (!isCurrent(gatt)) return
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                RingLog.i("RING_GATT_CONNECTED", "session=$sessionId")
                connectDeferred?.complete(status == BluetoothGatt.GATT_SUCCESS)
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                RingLog.i("RING_DISCONNECTED", "session=$sessionId")
                failPending("disconnected")
                connectDeferred?.complete(false)
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (!isCurrent(gatt)) return
            if (status != BluetoothGatt.GATT_SUCCESS) {
                servicesDeferred?.complete(false)
                return
            }
            val service = gatt.getService(OuraBleUuids.SERVICE)
            writeCharacteristic = service?.getCharacteristic(OuraBleUuids.WRITE)
            notifyCharacteristic = service?.getCharacteristic(OuraBleUuids.NOTIFY)
            val ok = writeCharacteristic != null && notifyCharacteristic != null
            RingLog.i(
                "RING_SERVICES_DISCOVERED",
                "service=${service != null} write=${writeCharacteristic != null} notify=${notifyCharacteristic != null}",
            )
            servicesDeferred?.complete(ok)
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            if (!isCurrent(gatt)) return
            if (status == BluetoothGatt.GATT_SUCCESS) {
                negotiatedMtu = mtu
            }
            mtuDeferred?.complete(negotiatedMtu)
        }

        override fun onDescriptorWrite(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int,
        ) {
            if (!isCurrent(gatt)) return
            descriptorDeferred?.complete(status == BluetoothGatt.GATT_SUCCESS)
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            if (!isCurrent(gatt)) return
            writeDeferred?.complete(status == BluetoothGatt.GATT_SUCCESS)
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            if (!isCurrent(gatt)) return
            if (characteristic.uuid != OuraBleUuids.NOTIFY) return
            responseDeferred?.complete(value)
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun connect(device: BluetoothDevice, timeoutMs: Long = 15_000L): Boolean = mutex.withLock {
        checkNotClosed()
        invalidateGatt()
        connectDeferred = CompletableDeferred()
        gatt = device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
        return try {
            withTimeout(timeoutMs) { connectDeferred?.await() == true }
        } catch (_: Exception) {
            false
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun discoverServices(timeoutMs: Long = 10_000L): Boolean = runStep(timeoutMs) {
        servicesDeferred = CompletableDeferred()
        if (gatt?.discoverServices() != true) return@runStep false
        servicesDeferred?.await() == true
    }

    @SuppressLint("MissingPermission")
    suspend fun requestMtu(mtu: Int = 517, timeoutMs: Long = 5_000L): Int = runStep(timeoutMs) {
        mtuDeferred = CompletableDeferred()
        if (gatt?.requestMtu(mtu) != true) return@runStep negotiatedMtu
        mtuDeferred?.await() ?: negotiatedMtu
    }

    @SuppressLint("MissingPermission")
    suspend fun enableNotifications(timeoutMs: Long = 8_000L): Boolean = runStep(timeoutMs) {
        val g = gatt ?: return@runStep false
        val notify = notifyCharacteristic ?: return@runStep false
        if (!g.setCharacteristicNotification(notify, true)) return@runStep false
        val cccd = notify.getDescriptor(CCCD_UUID) ?: return@runStep false
        cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        descriptorDeferred = CompletableDeferred()
        if (!g.writeDescriptor(cccd)) return@runStep false
        val ok = descriptorDeferred?.await() == true
        if (ok) RingLog.i("RING_NOTIFY_READY", "session=$sessionId")
        ok
    }

    @SuppressLint("MissingPermission")
    suspend fun writeAndAwaitResponse(
        request: ByteArray,
        timeoutMs: Long = 8_000L,
    ): ByteArray? = runStep(timeoutMs) {
        val g = gatt ?: return@runStep null
        val write = writeCharacteristic ?: return@runStep null
        responseDeferred = CompletableDeferred()
        writeDeferred = CompletableDeferred()
        write.value = request
        write.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        if (!g.writeCharacteristic(write)) {
            responseDeferred = null
            return@runStep null
        }
        if (writeDeferred?.await() != true) {
            responseDeferred = null
            return@runStep null
        }
        responseDeferred?.await()
    }

    @SuppressLint("MissingPermission")
    suspend fun disconnect() {
        mutex.withLock {
            closed.set(true)
            activeSessionId.set(UUID.randomUUID().toString())
            failPending("disconnect")
            gatt?.disconnect()
            gatt?.close()
            gatt = null
            writeCharacteristic = null
            notifyCharacteristic = null
        }
    }

    fun hasExpectedService(): Boolean =
        writeCharacteristic != null && notifyCharacteristic != null

    private suspend fun <T> runStep(timeoutMs: Long, block: suspend () -> T): T {
        checkNotClosed()
        return withTimeout(timeoutMs) { block() }
    }

    private fun isCurrent(gatt: BluetoothGatt): Boolean =
        !closed.get() && this.gatt == gatt && activeSessionId.get() == sessionId

    private fun invalidateGatt() {
        failPending("invalidate")
        gatt?.close()
        gatt = null
    }

    private fun failPending(reason: String) {
        connectDeferred?.completeExceptionally(IllegalStateException(reason))
        servicesDeferred?.complete(false)
        mtuDeferred?.complete(negotiatedMtu)
        descriptorDeferred?.complete(false)
        writeDeferred?.complete(false)
        responseDeferred?.completeExceptionally(IllegalStateException(reason))
        connectDeferred = null
        servicesDeferred = null
        mtuDeferred = null
        descriptorDeferred = null
        writeDeferred = null
        responseDeferred = null
    }

    private fun checkNotClosed() {
        check(!closed.get()) { "session closed" }
    }

    companion object {
        private val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }
}
