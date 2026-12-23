package com.dualwave.player.data.model

enum class BluetoothTransport {
    A2DP_CLASSIC,
    LE_AUDIO_UNICAST,
    LE_AUDIO_BROADCAST
}

enum class DualOutputStatus {
    NO_DEVICE,
    ONE_DEVICE_CONNECTED,
    DUAL_ACTIVE,
    LE_AUDIO_BROADCAST_READY,
    SINGLE_DEVICE_OS_LIMIT,
    PERMISSION_REQUIRED
}

data class BluetoothAudioDevice(
    val id: String,
    val name: String,
    val address: String?,
    val transport: BluetoothTransport,
    val isActiveOutput: Boolean,
    val isSelectedForDual: Boolean,
    val batteryPercent: Int? = null
)

data class BluetoothOutputState(
    val isBluetoothEnabled: Boolean = false,
    val hasConnectPermission: Boolean = false,
    val connectedDevices: List<BluetoothAudioDevice> = emptyList(),
    val activeAudioRouteLabel: String = "Haut-parleur interne",
    val dualModeRequested: Boolean = false,
    val leAudioSupported: Boolean = false,
    val leAudioBroadcastSupported: Boolean = false,
    val status: DualOutputStatus = DualOutputStatus.NO_DEVICE,
    val statusMessage: String = "Aucun périphérique audio Bluetooth détecté.",
    val technicalDetail: String = ""
)
