package com.dualwave.player.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dualwave.player.data.model.BluetoothOutputState
import com.dualwave.player.data.model.BluetoothTransport
import com.dualwave.player.data.model.DualOutputStatus
import com.dualwave.player.ui.theme.AccentBlue
import com.dualwave.player.ui.theme.SuccessGreen
import com.dualwave.player.ui.theme.SurfaceDark
import com.dualwave.player.ui.theme.SurfaceElevated
import com.dualwave.player.ui.theme.TextPrimary
import com.dualwave.player.ui.theme.TextSecondary
import com.dualwave.player.ui.theme.WarningAmber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BluetoothSheet(
    state: BluetoothOutputState,
    feedbackMessage: String?,
    onDismiss: () -> Unit,
    onToggleDualMode: (Boolean) -> Unit,
    onSelectDevice: (String) -> Unit,
    onSwitchOutput: (String, String) -> Unit,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
    onRequestPermission: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Sortie audio Double Bluetooth",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
                TextButton(onClick = onRefresh) {
                    Text("Actualiser", color = AccentBlue)
                }
            }

            val statusColor = when (state.status) {
                DualOutputStatus.DUAL_ACTIVE -> SuccessGreen
                DualOutputStatus.LE_AUDIO_BROADCAST_READY -> AccentBlue
                DualOutputStatus.SINGLE_DEVICE_OS_LIMIT,
                DualOutputStatus.PERMISSION_REQUIRED -> WarningAmber
                else -> TextSecondary
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfaceElevated, RoundedCornerShape(10.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = state.statusMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = statusColor
                )
                if (state.technicalDetail.isNotBlank()) {
                    Text(
                        text = state.technicalDetail,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            if (!state.hasConnectPermission) {
                Button(
                    onClick = onRequestPermission,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentBlue)
                ) {
                    Text("Autoriser Bluetooth (Appareils à proximité)")
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Orchestration Double Sortie",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = if (state.leAudioBroadcastSupported) {
                                "LE Audio / Auracast détecté sur cet appareil"
                            } else {
                                "Basé sur A2DP Dual Audio du constructeur"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = state.dualModeRequested,
                        onCheckedChange = onToggleDualMode
                    )
                }

                HorizontalDivider(color = SurfaceElevated)

                if (state.connectedDevices.isEmpty()) {
                    Text(
                        text = "Aucun casque ou enceinte Bluetooth connecté actuellement.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                } else {
                    state.connectedDevices.forEach { device ->
                        val transportLabel = when (device.transport) {
                            BluetoothTransport.A2DP_CLASSIC -> "A2DP Classique"
                            BluetoothTransport.LE_AUDIO_UNICAST -> "LE Audio"
                            BluetoothTransport.LE_AUDIO_BROADCAST -> "Auracast"
                        }
                        val batterySuffix = device.batteryPercent?.let { " · $it%" } ?: ""

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(SurfaceElevated, RoundedCornerShape(10.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = device.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "$transportLabel$batterySuffix · ${if (device.isActiveOutput) "Actif" else "En veille"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (device.isActiveOutput) SuccessGreen else TextSecondary
                                )
                            }
                            if (!device.isActiveOutput && state.connectedDevices.size >= 2) {
                                OutlinedButton(
                                    onClick = { onSwitchOutput(device.id, device.name) }
                                ) {
                                    Text("Basculer")
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                            } else {
                                TextButton(onClick = { onSelectDevice(device.id) }) {
                                    Text(
                                        text = if (device.isSelectedForDual) "Ciblé" else "Cibler",
                                        color = AccentBlue
                                    )
                                }
                            }
                        }
                    }
                }

                if (!feedbackMessage.isNullOrBlank()) {
                    Text(
                        text = feedbackMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = WarningAmber
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Ouvrir les paramètres Bluetooth Android")
                }
            }
        }
    }
}
