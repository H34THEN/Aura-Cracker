package com.h34then.auracracker.ring.transport

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.os.ParcelUuid
import com.h34then.auracracker.ring.protocol.OuraBleUuids
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeout
import java.util.concurrent.atomic.AtomicBoolean

class RingScanner(
    private val adapter: BluetoothAdapter,
) {
    @SuppressLint("MissingPermission")
    suspend fun scanOnce(timeoutMs: Long = 12_000L): RingCandidate? {
        val scanner = adapter.bluetoothLeScanner ?: return null
        val found = CompletableDeferred<RingCandidate?>()
        val delivered = AtomicBoolean(false)

        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val candidate = candidateFrom(result) ?: return
                if (delivered.compareAndSet(false, true)) {
                    RingLog.i(
                        "RING_CANDIDATE_FOUND",
                        "service_match=${candidate.matchServiceUuid} manufacturer_match=${candidate.matchManufacturer}",
                    )
                    found.complete(candidate)
                }
            }

            override fun onScanFailed(errorCode: Int) {
                RingLog.e("RING_ERROR", "category=scan_failed code=$errorCode")
                if (delivered.compareAndSet(false, true)) {
                    found.complete(null)
                }
            }
        }

        val filters = listOf(
            ScanFilter.Builder()
                .setServiceUuid(ParcelUuid(OuraBleUuids.SERVICE))
                .build(),
        )
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        RingLog.i("RING_SCAN_STARTED")
        scanner.startScan(filters, settings, callback)
        return try {
            withTimeout(timeoutMs) { found.await() }
        } catch (_: Exception) {
            null
        } finally {
            scanner.stopScan(callback)
            RingLog.i("RING_SCAN_STOPPED")
        }
    }

    private fun candidateFrom(result: ScanResult): RingCandidate? {
        val record = result.scanRecord ?: return null
        val serviceMatch = record.serviceUuids?.any { it.uuid == OuraBleUuids.SERVICE } == true
        val manufacturerMatch = record.manufacturerSpecificData
            ?.get(OuraBleUuids.COMPANY_ID) != null
        if (!serviceMatch && !manufacturerMatch) return null
        val name = record.deviceName?.takeIf { it.isNotBlank() } ?: "Oura Ring"
        return RingCandidate(
            transportAddress = result.device.address,
            matchServiceUuid = serviceMatch,
            matchManufacturer = manufacturerMatch,
            displayHint = name,
        )
    }
}
