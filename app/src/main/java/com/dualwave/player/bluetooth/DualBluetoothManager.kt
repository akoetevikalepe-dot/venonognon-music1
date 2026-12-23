package com.dualwave.player.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.dualwave.player.data.model.BluetoothAudioDevice
import com.dualwave.player.data.model.BluetoothOutputState
import com.dualwave.player.data.model.BluetoothTransport
import com.dualwave.player.data.model.DualOutputStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.lang.reflect.Method

class DualBluetoothManager(private val context: Context) {

    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter
    private val audioManager: AudioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private var a2dpProxy: BluetoothA2dp? = null
    private val selectedDualIds = linkedSetOf<String>()
    private var dualModeRequested = false

    private val _state = MutableStateFlow(BluetoothOutputState())
    val state: StateFlow<BluetoothOutputState> = _state.asStateFlow()

    private val mainHandler = Handler(Looper.getMainLooper())

    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            refreshDevices()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            refreshDevices()
        }
    }

    private val btReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED,
                BluetoothA2dp.ACTION_PLAYING_STATE_CHANGED,
                BluetoothAdapter.ACTION_STATE_CHANGED -> refreshDevices()
            }
        }
    }

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (profile == BluetoothProfile.A2DP) {
                a2dpProxy = proxy as? BluetoothA2dp
                refreshDevices()
            }
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile == BluetoothProfile.A2DP) {
                a2dpProxy = null
                refreshDevices()
            }
        }
    }

    fun startMonitoring() {
        audioManager.registerAudioDeviceCallback(audioDeviceCallback, mainHandler)

        val filter = IntentFilter().apply {
            addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothA2dp.ACTION_PLAYING_STATE_CHANGED)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
        }
        ContextCompat.registerReceiver(
            context,
            btReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        bluetoothAdapter?.getProfileProxy(context, profileListener, BluetoothProfile.A2DP)
        refreshDevices()
    }

    fun stopMonitoring() {
        runCatching { audioManager.unregisterAudioDeviceCallback(audioDeviceCallback) }
        runCatching { context.unregisterReceiver(btReceiver) }
        a2dpProxy?.let {
            runCatching { bluetoothAdapter?.closeProfileProxy(BluetoothProfile.A2DP, it) }
        }
        a2dpProxy = null
    }

    fun hasBluetoothConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun toggleDualMode(enabled: Boolean) {
        dualModeRequested = enabled
        if (enabled) {
            val current = _state.value.connectedDevices
            if (current.size >= 2 && selectedDualIds.size < 2) {
                selectedDualIds.clear()
                current.take(2).forEach { selectedDualIds.add(it.id) }
            }
        }
        refreshDevices()
    }

    fun toggleDeviceSelection(deviceId: String) {
        if (selectedDualIds.contains(deviceId)) {
            selectedDualIds.remove(deviceId)
        } else {
            if (selectedDualIds.size >= 2) {
                val oldest = selectedDualIds.firstOrNull()
                if (oldest != null) selectedDualIds.remove(oldest)
            }
            selectedDualIds.add(deviceId)
        }
        refreshDevices()
    }

    /**
     * Tente de router l'audio vers un périphérique A2DP précis lorsque l'utilisateur
     * bascule manuellement entre deux appareils sur un OS ne supportant pas le double flux.
     */
    @SuppressLint("MissingPermission")
    fun switchActiveOutputTo(deviceId: String): Boolean {
        if (!hasBluetoothConnectPermission()) return false
        val proxy = a2dpProxy ?: return false
        val targetDevice = proxy.connectedDevices.firstOrNull { it.address == deviceId } ?: return false

        val invoked = runCatching {
            val setActiveMethod: Method = proxy.javaClass.getMethod(
                "setActiveDevice",
                BluetoothDevice::class.java
            )
            setActiveMethod.invoke(proxy, targetDevice) as? Boolean ?: true
        }.getOrDefault(false)

        if (invoked) {
            refreshDevices()
        }
        return invoked
    }

    fun openSystemBluetoothSettings() {
        val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    @SuppressLint("MissingPermission")
    fun refreshDevices() {
        val hasPerm = hasBluetoothConnectPermission()
        val adapter = bluetoothAdapter
        val btEnabled = adapter?.isEnabled == true

        if (!hasPerm) {
            _state.value = BluetoothOutputState(
                isBluetoothEnabled = btEnabled,
                hasConnectPermission = false,
                status = DualOutputStatus.PERMISSION_REQUIRED,
                statusMessage = "Autorisation BLUETOOTH_CONNECT requise pour inspecter les sorties Bluetooth.",
                technicalDetail = "Accordez la permission « Appareils à proximité » dans les paramètres Android."
            )
            return
        }

        val leSupported = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                adapter?.isLeAudioSupported == BluetoothStatusCodesCompat.FEATURE_SUPPORTED
            }.getOrDefault(false)
        } else {
            false
        }

        val leBroadcastSupported = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                adapter?.isLeAudioBroadcastSourceSupported == BluetoothStatusCodesCompat.FEATURE_SUPPORTED
            }.getOrDefault(false)
        } else {
            false
        }

        val discovered = linkedMapOf<String, BluetoothAudioDevice>()

        // 1. Périphériques exposés par AudioManager (source fiable pour le routage actif)
        val audioOutputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        audioOutputs.forEach { info ->
            val transport = when {
                info.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> BluetoothTransport.A2DP_CLASSIC
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    info.type == AudioDeviceInfo.TYPE_BLE_HEADSET -> BluetoothTransport.LE_AUDIO_UNICAST
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    info.type == AudioDeviceInfo.TYPE_BLE_SPEAKER -> BluetoothTransport.LE_AUDIO_UNICAST
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    info.type == AudioDeviceInfo.TYPE_BLE_BROADCAST -> BluetoothTransport.LE_AUDIO_BROADCAST
                else -> null
            } ?: return@forEach

            val address = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.address.takeIf { it.isNotBlank() }
            } else null

            val key = address ?: "audio_${info.id}"
            val name = info.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Appareil Bluetooth"
            discovered[key] = BluetoothAudioDevice(
                id = key,
                name = name,
                address = address,
                transport = transport,
                isActiveOutput = true,
                isSelectedForDual = key in selectedDualIds
            )
        }

        // 2. Compléter avec les périphériques connectés via le profil A2DP (même s'ils sont en veille)
        a2dpProxy?.connectedDevices?.forEach { btDevice ->
            val key = btDevice.address ?: return@forEach
            val existing = discovered[key]
            val isPlaying = runCatching { a2dpProxy?.isA2dpPlaying(btDevice) == true }.getOrDefault(false)
            val battery = readBatteryLevelSafely(btDevice)
            if (existing == null) {
                discovered[key] = BluetoothAudioDevice(
                    id = key,
                    name = btDevice.name ?: "Enceinte Bluetooth",
                    address = key,
                    transport = BluetoothTransport.A2DP_CLASSIC,
                    isActiveOutput = isPlaying,
                    isSelectedForDual = key in selectedDualIds,
                    batteryPercent = battery
                )
            } else {
                discovered[key] = existing.copy(
                    name = btDevice.name ?: existing.name,
                    batteryPercent = battery
                )
            }
        }

        val devices = discovered.values.toList()
        val validIds = devices.map { it.id }.toSet()
        selectedDualIds.retainAll(validIds)

        val activeCount = devices.count { it.isActiveOutput }
        val activeLabel = when {
            activeCount >= 2 -> "${activeCount} sorties Bluetooth actives"
            activeCount == 1 -> devices.first { it.isActiveOutput }.name
            devices.isNotEmpty() -> devices.first().name
            else -> "Haut-parleur interne"
        }

        val (status, message, detail) = evaluateStatus(
            devices = devices,
            activeCount = activeCount,
            leBroadcastSupported = leBroadcastSupported
        )

        _state.update {
            BluetoothOutputState(
                isBluetoothEnabled = btEnabled,
                hasConnectPermission = true,
                connectedDevices = devices,
                activeAudioRouteLabel = activeLabel,
                dualModeRequested = dualModeRequested,
                leAudioSupported = leSupported,
                leAudioBroadcastSupported = leBroadcastSupported,
                status = status,
                statusMessage = message,
                technicalDetail = detail
            )
        }
    }

    private fun evaluateStatus(
        devices: List<BluetoothAudioDevice>,
        activeCount: Int,
        leBroadcastSupported: Boolean
    ): Triple<DualOutputStatus, String, String> {
        return when {
            devices.isEmpty() -> Triple(
                DualOutputStatus.NO_DEVICE,
                "Aucun appareil audio Bluetooth connecté.",
                "Connectez deux enceintes ou casques dans les paramètres Bluetooth pour activer la sortie double."
            )
            devices.size == 1 -> Triple(
                DualOutputStatus.ONE_DEVICE_CONNECTED,
                "1 appareil Bluetooth détecté (${devices.first().name}).",
                "Connectez un second périphérique compatible A2DP ou LE Audio pour diffuser en simultané."
            )
            activeCount >= 2 -> Triple(
                DualOutputStatus.DUAL_ACTIVE,
                "Double sortie Bluetooth active sur ${activeCount} appareils.",
                "Le système expose simultanément plusieurs flux actifs (Dual Audio constructeur ou LE Audio)."
            )
            leBroadcastSupported && dualModeRequested -> Triple(
                DualOutputStatus.LE_AUDIO_BROADCAST_READY,
                "Diffusion Bluetooth LE Audio (Auracast) disponible.",
                "Activez le partage audio Auracast dans les paramètres Bluetooth Android pour diffuser vers les deux appareils."
            )
            else -> Triple(
                DualOutputStatus.SINGLE_DEVICE_OS_LIMIT,
                "2 appareils connectés, mais le système n’achemine le son que vers 1 sortie.",
                "La pile AOSP stock restreint l’A2DP classique à un seul flux actif sans privilèges système. Utilisez la bascule manuelle ci-dessous, Samsung Dual Audio, ou Bluetooth LE Audio / Auracast (Android 13+)."
            )
        }
    }

    private fun readBatteryLevelSafely(device: BluetoothDevice): Int? {
        return runCatching {
            val method = device.javaClass.getMethod("getBatteryLevel")
            val level = method.invoke(device) as? Int
            if (level != null && level in 0..100) level else null
        }.getOrNull()
    }

    private object BluetoothStatusCodesCompat {
        const val FEATURE_SUPPORTED = 10
    }
}
