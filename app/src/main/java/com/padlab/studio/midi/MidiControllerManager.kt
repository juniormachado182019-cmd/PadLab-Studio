package com.padlab.studio.midi

import android.bluetooth.BluetoothDevice
import android.content.Context
import android.content.pm.PackageManager
import android.media.midi.MidiDevice
import android.media.midi.MidiDeviceInfo
import android.media.midi.MidiManager
import android.media.midi.MidiOutputPort
import android.media.midi.MidiReceiver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.padlab.studio.model.MidiDeviceInfoUi

interface MidiEventListener {
    fun onMidiNoteOn(channel: Int, note: Int, velocity: Int)
    fun onMidiNoteOff(channel: Int, note: Int)
    fun onMidiCC(channel: Int, cc: Int, value: Int)
    fun onMidiPitchBend(channel: Int, value14bit: Int)
    fun onMidiProgramChange(channel: Int, program: Int)
    fun onDevicesChanged(devices: List<MidiDeviceInfoUi>)
}

class MidiControllerManager(
    private val context: Context,
    private val listener: MidiEventListener
) {
    private val TAG = "PadLabMidi"
    private val handler = Handler(Looper.getMainLooper())
    private val midiManager: MidiManager? =
        if (context.packageManager.hasSystemFeature(PackageManager.FEATURE_MIDI)) {
            context.getSystemService(Context.MIDI_SERVICE) as? MidiManager
        } else null

    private val openDevices = mutableMapOf<Int, MidiDevice>()
    private val openPorts = mutableMapOf<Int, MutableList<MidiOutputPort>>()
    private var registered = false

    private val deviceCallback = object : MidiManager.DeviceCallback() {
        override fun onDeviceAdded(device: MidiDeviceInfo) {
            Log.i(TAG, "MIDI device added: ${device.properties.getString(MidiDeviceInfo.PROPERTY_NAME)}")
            connectDevice(device)
            notifyDevices()
        }

        override fun onDeviceRemoved(device: MidiDeviceInfo) {
            Log.i(TAG, "MIDI device removed: ${device.id}")
            disconnectDevice(device.id)
            notifyDevices()
        }
    }

    fun start() {
        val mm = midiManager ?: return
        if (!registered) {
            mm.registerDeviceCallback(deviceCallback, handler)
            registered = true
        }
        refreshDevices()
    }

    fun stop() {
        val mm = midiManager ?: return
        if (registered) {
            try { mm.unregisterDeviceCallback(deviceCallback) } catch (_: Throwable) {}
            registered = false
        }
        openPorts.values.flatten().forEach { port ->
            try { port.close() } catch (_: Throwable) {}
        }
        openPorts.clear()
        openDevices.values.forEach { dev ->
            try { dev.close() } catch (_: Throwable) {}
        }
        openDevices.clear()
    }

    @Suppress("DEPRECATION")
    fun refreshDevices() {
        val mm = midiManager ?: return
        val infos = mm.devices
        infos.forEach { info ->
            if (!openDevices.containsKey(info.id) && info.outputPortCount > 0) {
                connectDevice(info)
            }
        }
        notifyDevices()
    }

    fun connectBluetoothDevice(btDevice: BluetoothDevice) {
        val mm = midiManager ?: return
        try {
            mm.openBluetoothDevice(btDevice, { midiDevice ->
                if (midiDevice != null) {
                    handleOpenedDevice(midiDevice)
                    notifyDevices()
                }
            }, handler)
        } catch (e: Throwable) {
            Log.e(TAG, "BLE MIDI connect failed", e)
        }
    }

    private fun connectDevice(info: MidiDeviceInfo) {
        val mm = midiManager ?: return
        if (info.outputPortCount <= 0) return
        if (openDevices.containsKey(info.id)) return
        mm.openDevice(info, { device ->
            if (device != null) {
                handleOpenedDevice(device)
                notifyDevices()
            }
        }, handler)
    }

    private fun handleOpenedDevice(device: MidiDevice) {
        val info = device.info
        openDevices[info.id] = device
        val ports = mutableListOf<MidiOutputPort>()
        for (portIndex in 0 until info.outputPortCount) {
            val port = device.openOutputPort(portIndex)
            if (port != null) {
                port.connect(createReceiver())
                ports.add(port)
            }
        }
        openPorts[info.id] = ports
        Log.i(TAG, "Connected ${ports.size} MIDI output port(s) from ${info.properties.getString(MidiDeviceInfo.PROPERTY_NAME)}")
    }

    private fun disconnectDevice(id: Int) {
        openPorts.remove(id)?.forEach { try { it.close() } catch (_: Throwable) {} }
        openDevices.remove(id)?.let { try { it.close() } catch (_: Throwable) {} }
    }

    @Suppress("DEPRECATION")
    private fun notifyDevices() {
        val mm = midiManager ?: run {
            listener.onDevicesChanged(emptyList())
            return
        }
        val list = mm.devices
            .filter { it.outputPortCount > 0 }
            .map { info ->
                val props = info.properties
                val name = props.getString(MidiDeviceInfo.PROPERTY_NAME)
                    ?: props.getString(MidiDeviceInfo.PROPERTY_PRODUCT)
                    ?: "MIDI Controller"
                val mfr = props.getString(MidiDeviceInfo.PROPERTY_MANUFACTURER) ?: ""
                val typeStr = when (info.type) {
                    MidiDeviceInfo.TYPE_USB -> "USB"
                    MidiDeviceInfo.TYPE_BLUETOOTH -> "Bluetooth"
                    MidiDeviceInfo.TYPE_VIRTUAL -> "Virtual"
                    else -> "MIDI"
                }
                MidiDeviceInfoUi(
                    id = info.id,
                    name = name,
                    manufacturer = mfr,
                    typeLabel = typeStr,
                    isConnected = openDevices.containsKey(info.id)
                )
            }
        listener.onDevicesChanged(list)
    }

    private fun createReceiver(): MidiReceiver = object : MidiReceiver() {
        private var runningStatus = 0
        private var data1 = -1
        private var neededData = 0

        override fun onSend(msg: ByteArray, offset: Int, count: Int, timestamp: Long) {
            var i = offset
            val end = offset + count
            while (i < end) {
                val b = msg[i].toInt() and 0xFF
                i++
                // Ignore real-time bytes (0xF8..0xFF)
                if (b >= 0xF8) continue
                if (b >= 0x80) {
                    if (b >= 0xF0) {
                        // System common / SysEx reset running status
                        runningStatus = 0
                        data1 = -1
                        neededData = 0
                        continue
                    }
                    runningStatus = b
                    data1 = -1
                    neededData = when (b and 0xF0) {
                        0xC0, 0xD0 -> 1
                        else -> 2
                    }
                    continue
                }
                if (runningStatus == 0 || neededData == 0) continue
                if (neededData == 1) {
                    dispatch(runningStatus, b, 0)
                    data1 = -1
                } else {
                    if (data1 < 0) {
                        data1 = b
                    } else {
                        dispatch(runningStatus, data1, b)
                        data1 = -1
                    }
                }
            }
        }

        private fun dispatch(status: Int, d1: Int, d2: Int) {
            val type = status and 0xF0
            val ch = status and 0x0F
            when (type) {
                0x90 -> {
                    if (d2 > 0) listener.onMidiNoteOn(ch, d1, d2)
                    else listener.onMidiNoteOff(ch, d1)
                }
                0x80 -> listener.onMidiNoteOff(ch, d1)
                0xB0 -> listener.onMidiCC(ch, d1, d2)
                0xC0 -> listener.onMidiProgramChange(ch, d1)
                0xE0 -> {
                    val value14 = (d2 shl 7) or d1
                    listener.onMidiPitchBend(ch, value14)
                }
            }
        }
    }

    fun isMidiSupported(): Boolean = midiManager != null
    fun isBleSupported(): Boolean =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE) &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
}
