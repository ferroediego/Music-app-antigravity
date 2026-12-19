package com.personal.musicapp.ui.player

import android.content.Context
import android.content.Intent
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

private data class OutputDeviceUi(
    val id: Int,
    val name: String,
    val subtitle: String,
    val icon: ImageVector,
    val priority: Int
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioOutputBottomSheet(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }

    val maxVolume = remember(audioManager) {
        audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    }
    var currentVolume by remember(audioManager) {
        mutableIntStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC))
    }

    val devices = remember(audioManager) {
        queryOutputDevices(audioManager)
    }
    val activeDeviceId = devices.maxByOrNull { it.priority }?.id

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Volume e Saída de Áudio",
                style = MaterialTheme.typography.headlineSmall
            )

            // Media volume slider
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Volume de mídia",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        val pct = ((currentVolume.toFloat() / maxVolume.toFloat()) * 100f).roundToInt()
                        Text(
                            text = "$pct%",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = currentVolume.toFloat(),
                        onValueChange = { value ->
                            val target = value.roundToInt().coerceIn(0, maxVolume)
                            currentVolume = target
                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                        },
                        valueRange = 0f..maxVolume.toFloat(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Connected output devices list
            Text(
                text = "Dispositivos de saída detectados",
                style = MaterialTheme.typography.titleMedium
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                devices.forEach { device ->
                    val isLikelyActive = device.id == activeDeviceId
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isLikelyActive) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = device.icon,
                                contentDescription = null,
                                tint = if (isLikelyActive) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = device.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = device.subtitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isLikelyActive) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Rota ativa",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Native Android Output/Volume Panel & Bluetooth Settings shortcuts
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = { openNativeVolumePanel(context, audioManager) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Painel de Saída", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Bluetooth", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}

private fun openNativeVolumePanel(context: Context, audioManager: AudioManager) {
    val launched = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        runCatching {
            val intent = Intent(Settings.Panel.ACTION_VOLUME).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    } else {
        false
    }
    if (!launched) {
        audioManager.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            AudioManager.ADJUST_SAME,
            AudioManager.FLAG_SHOW_UI
        )
    }
}

private fun queryOutputDevices(audioManager: AudioManager): List<OutputDeviceUi> {
    val raw = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
    val seenTypes = mutableSetOf<String>()
    val result = mutableListOf<OutputDeviceUi>()

    raw.forEach { info ->
        val product = info.productName?.toString()?.trim().orEmpty()
        val mapped: OutputDeviceUi? = when (info.type) {
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLE_SPEAKER -> OutputDeviceUi(
                id = info.id,
                name = product.ifBlank { "Dispositivo Bluetooth" },
                subtitle = "Áudio Bluetooth (A2DP / LE)",
                icon = Icons.Rounded.BluetoothAudio,
                priority = 40
            )
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> OutputDeviceUi(
                id = info.id,
                name = product.ifBlank { "Bluetooth Hands-Free" },
                subtitle = "Bluetooth SCO",
                icon = Icons.Rounded.BluetoothAudio,
                priority = 30
            )
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> OutputDeviceUi(
                id = info.id,
                name = "Fone com fio",
                subtitle = "Conector P2 / 3.5 mm",
                icon = Icons.Rounded.Headphones,
                priority = 35
            )
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_USB_DEVICE -> OutputDeviceUi(
                id = info.id,
                name = product.ifBlank { "Áudio USB-C" },
                subtitle = "Saída digital USB",
                icon = Icons.Rounded.Usb,
                priority = 35
            )
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> OutputDeviceUi(
                id = info.id,
                name = "Alto-falante do aparelho",
                subtitle = "Saída interna",
                icon = Icons.Rounded.Speaker,
                priority = 10
            )
            else -> null
        }

        if (mapped != null) {
            val dedupKey = "${mapped.name}_${mapped.subtitle}"
            if (seenTypes.add(dedupKey)) {
                result.add(mapped)
            }
        }
    }

    if (result.isEmpty()) {
        result.add(
            OutputDeviceUi(
                id = -1,
                name = "Alto-falante do aparelho",
                subtitle = "Saída padrão",
                icon = Icons.Rounded.Speaker,
                priority = 10
            )
        )
    }

    return result.sortedByDescending { it.priority }
}
